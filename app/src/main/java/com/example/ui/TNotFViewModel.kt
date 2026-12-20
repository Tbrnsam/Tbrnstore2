package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InstalledAppsRepository
import com.example.data.TNotFRepository
import com.example.data.db.AlertEventEntity
import com.example.data.db.AppEdgeConfigEntity
import com.example.data.db.GlobalConfigEntity
import com.example.data.db.TNotFDatabase
import com.example.data.model.AnimationDirection
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerPosition
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.IconAnimation
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LightingPosition
import com.example.data.model.LightingStyle
import com.example.data.model.LockScreenBehavior
import com.example.data.model.NotificationPreset
import com.example.data.model.PopupDesign
import com.example.data.model.PreviewMode
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.SoundEffect
import com.example.data.model.StackingBehavior
import com.example.data.model.SystemEventEffect
import com.example.data.model.ThemePreference
import com.example.service.EdgeLightingForegroundService
import com.example.service.LiveServiceStatus
import com.example.service.ServiceHealthStore
import com.example.service.TNotFNotificationListenerService
import com.example.sound.SoundEffectsPlayer
import com.example.wake.ActiveEdgeOverlay
import com.example.wake.ScreenWakeEngine
import com.example.wake.SystemDuplicateGuard
import com.example.wake.SystemPermissionHelper
import com.example.wake.SystemReadinessState
import com.example.wake.WakeDispatchResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TNotFTab(val label: String) {
    HOME("Home"),
    LIGHTING("Lighting"),
    APPLICATIONS("Applications"),
    PREVIEW("Preview"),
    SETTINGS("Settings"),
}

data class TNotFUiState(
    val globalConfig: GlobalConfigEntity = GlobalConfigEntity(),
    val appConfigs: Map<String, AppEdgeConfigEntity> = emptyMap(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val recentAlerts: List<AlertEventEntity> = emptyList(),
    val serviceStatus: LiveServiceStatus = LiveServiceStatus(),
    val isLoadingApps: Boolean = true,
    val readiness: SystemReadinessState = SystemReadinessState(),
    val previewMode: PreviewMode = PreviewMode.SCREEN_OFF,
    val activeOverlay: ActiveEdgeOverlay? = null,
    val lastDispatchBanner: String? = null,
    val countdownSecondsLeft: Int? = null,
    val selectedTab: TNotFTab = TNotFTab.HOME,
    val showAppearanceStudio: Boolean = false,
) {
    val customOverrideCount: Int
        get() = appConfigs.values.count { it.useCustomOverride }
}

class TNotFViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TNotFDatabase.getInstance(application)
    val appsRepository = InstalledAppsRepository(application)
    val repository = TNotFRepository(database.tnotfDao(), appsRepository)
    private val soundEffectsPlayer = SoundEffectsPlayer(application)
    val wakeEngine = ScreenWakeEngine(application, repository, soundEffectsPlayer)

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _isLoadingApps = MutableStateFlow(true)
    private val _readiness = MutableStateFlow(SystemPermissionHelper.inspectReadiness(application))
    private val _previewMode = MutableStateFlow(PreviewMode.SCREEN_OFF)
    private val _activeOverlay = MutableStateFlow<ActiveEdgeOverlay?>(null)
    private val _lastDispatchBanner = MutableStateFlow<String?>(null)
    private val _countdownSecondsLeft = MutableStateFlow<Int?>(null)
    private val _selectedTab = MutableStateFlow(TNotFTab.HOME)
    private val _showAppearanceStudio = MutableStateFlow(false)

    private var countdownJob: Job? = null

    val uiState: StateFlow<TNotFUiState> = combine(
        combine(
            repository.globalConfig,
            repository.appConfigs,
            repository.recentAlerts,
            ServiceHealthStore.status,
        ) { global, apps, alerts, health ->
            DbAndHealth(global, apps.associateBy { it.packageName }, alerts, health)
        },
        combine(
            _installedApps,
            _isLoadingApps,
            _readiness,
            _previewMode,
        ) { installed, loading, ready, pMode -> Quad(installed, loading, ready, pMode) },
        combine(
            _activeOverlay,
            _lastDispatchBanner,
            _countdownSecondsLeft,
            _selectedTab,
            _showAppearanceStudio,
        ) { overlay, banner, countdown, tab, showStudio -> Quint(overlay, banner, countdown, tab, showStudio) },
    ) { dbData, sysData, uiData ->
        TNotFUiState(
            globalConfig = dbData.global,
            appConfigs = dbData.apps,
            recentAlerts = dbData.alerts,
            serviceStatus = dbData.health,
            installedApps = sysData.first,
            isLoadingApps = sysData.second,
            readiness = sysData.third,
            previewMode = sysData.fourth,
            activeOverlay = uiData.first,
            lastDispatchBanner = uiData.second,
            countdownSecondsLeft = uiData.third,
            selectedTab = uiData.fourth,
            showAppearanceStudio = uiData.fifth,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TNotFUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultsInitialized()
            val savedHealth = repository.getServiceHealthOnce()
            ServiceHealthStore.hydrateFromEntity(savedHealth)
            loadInstalledApps()
            syncBackgroundEngineState()
        }
        viewModelScope.launch {
            ScreenWakeEngine.inAppOverlayEvents.collect { overlay ->
                _activeOverlay.value = overlay
            }
        }
        viewModelScope.launch {
            InstalledAppsRepository.packageChanges.collect { changedPkg ->
                appsRepository.evictPackage(changedPkg)
                loadInstalledApps()
            }
        }
    }

    fun selectTab(tab: TNotFTab) {
        _showAppearanceStudio.value = false
        _selectedTab.value = tab
    }

    fun openAppearanceStudio() {
        _showAppearanceStudio.value = true
    }

    fun closeAppearanceStudio() {
        _showAppearanceStudio.value = false
    }

    fun setPreviewMode(mode: PreviewMode) {
        _previewMode.value = mode
    }

    fun refreshReadiness() {
        val app = getApplication<Application>()
        val freshInitial = SystemPermissionHelper.inspectReadiness(app)
        _readiness.value = freshInitial
        if (freshInitial.notificationListenerGranted && !ServiceHealthStore.status.value.listenerConnected) {
            TNotFNotificationListenerService.requestSafeRebind(app)
        }
        viewModelScope.launch {
            val global = repository.getGlobalConfigOnce()
            SystemDuplicateGuard.sync(
                context = app,
                edgeLightingEnabled = global.edgeLightingEnabled,
                replaceSystemPopup = global.replaceSystemPopup,
            )
            _readiness.value = SystemPermissionHelper.inspectReadiness(app)
        }
    }

    fun syncBackgroundEngineState() {
        viewModelScope.launch {
            val global = repository.getGlobalConfigOnce()
            val app = getApplication<Application>()
            if (global.backgroundMonitoringEnabled && global.foregroundServiceEnabled) {
                EdgeLightingForegroundService.start(app)
            } else {
                EdgeLightingForegroundService.stop(app)
            }
        }
    }

    fun recoverBackgroundEngine() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            TNotFNotificationListenerService.requestSafeRebind(app)
            EdgeLightingForegroundService.start(app)
            ServiceHealthStore.recordRecovery(repository, "Manual recovery check triggered.")
            refreshReadiness()
            _lastDispatchBanner.value = "Background engine recovery requested."
        }
    }

    fun startForegroundEngine() {
        updateGlobal { it.copy(foregroundServiceEnabled = true, backgroundMonitoringEnabled = true) }
        EdgeLightingForegroundService.start(getApplication())
    }

    fun stopForegroundEngine() {
        updateGlobal { it.copy(foregroundServiceEnabled = false) }
        EdgeLightingForegroundService.stop(getApplication())
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            _installedApps.value = appsRepository.loadInstalledApps()
            _isLoadingApps.value = false
        }
    }

    fun resolveGlobalPreviewConfig(): ResolvedEdgeConfig {
        val state = uiState.value
        val selfPkg = getApplication<Application>().packageName
        return repository.resolveConfig(
            global = state.globalConfig,
            appOverride = null,
            packageName = selfPkg,
            appLabel = "T-NotF",
        )
    }

    fun resolveConfigForApp(app: InstalledAppInfo): ResolvedEdgeConfig {
        val state = uiState.value
        return repository.resolveConfig(
            global = state.globalConfig,
            appOverride = state.appConfigs[app.packageName],
            packageName = app.packageName,
            appLabel = app.appLabel,
        )
    }

    fun resolveConfigForEntity(
        app: InstalledAppInfo,
        entity: AppEdgeConfigEntity,
    ): ResolvedEdgeConfig {
        return repository.resolveConfig(
            global = uiState.value.globalConfig,
            appOverride = entity,
            packageName = app.packageName,
            appLabel = app.appLabel,
        )
    }

    // Global config updates
    fun setEdgeLightingEnabled(enabled: Boolean) {
        updateGlobal { it.copy(edgeLightingEnabled = enabled) }
        val app = getApplication<Application>()
        SystemDuplicateGuard.sync(
            context = app,
            edgeLightingEnabled = enabled,
            replaceSystemPopup = uiState.value.globalConfig.replaceSystemPopup,
        )
        _readiness.value = SystemPermissionHelper.inspectReadiness(app)
    }
    fun setLightingStyle(style: LightingStyle) = updateGlobal { it.copy(lightingStyle = style.name) }
    fun setColorMode(mode: ColorMode) = updateGlobal { it.copy(colorMode = mode.name) }
    fun setSolidColor(argb: Long) = updateGlobal { it.copy(solidColorArgb = argb, colorMode = ColorMode.SOLID.name) }
    fun setGradientColors(startArgb: Long, midArgb: Long, endArgb: Long) = updateGlobal {
        it.copy(
            gradientStartArgb = startArgb,
            gradientMidArgb = midArgb,
            gradientEndArgb = endArgb,
            colorMode = ColorMode.GRADIENT.name,
        )
    }
    fun setGradientColorCount(count: Int) = updateGlobal {
        it.copy(gradientColorCount = count.coerceIn(1, 3), colorMode = ColorMode.GRADIENT.name)
    }
    fun setGradientDirection(dir: GradientDirection) = updateGlobal { it.copy(gradientDirection = dir.name) }
    fun setAnimationDirection(dir: AnimationDirection) = updateGlobal { it.copy(animationDirection = dir.name) }
    fun setLightingPosition(pos: LightingPosition) = updateGlobal { it.copy(lightingPosition = pos.name) }
    fun setStackingBehavior(behavior: StackingBehavior) = updateGlobal { it.copy(stackingBehavior = behavior.name) }
    fun setSpeedFactor(speed: Float) = updateGlobal { it.copy(speedFactor = speed.coerceIn(0.4f, 2.5f)) }
    fun setDurationMs(durationMs: Int) = updateGlobal { it.copy(durationMs = durationMs.coerceIn(2000, 15000)) }
    fun setThicknessDp(thickness: Float) = updateGlobal { it.copy(thicknessDp = thickness.coerceIn(2f, 16f)) }
    fun setGlowIntensity(glow: Float) = updateGlobal { it.copy(glowIntensity = glow.coerceIn(0.15f, 1.0f)) }
    fun setBrightness(brightness: Float) = updateGlobal { it.copy(brightness = brightness.coerceIn(0.25f, 1.0f)) }
    fun setTransparency(alpha: Float) = updateGlobal { it.copy(transparency = alpha.coerceIn(0.15f, 1.0f)) }
    fun setColorIntensity(intensity: Float) = updateGlobal { it.copy(colorIntensity = intensity.coerceIn(0.25f, 1.5f)) }
    fun setScreenMarginDp(marginDp: Float) = updateGlobal { it.copy(screenMarginDp = marginDp.coerceIn(0f, 24f)) }
    fun setCornerRadiusDp(radius: Float) = updateGlobal { it.copy(cornerRadiusDp = radius.coerceIn(8f, 52f)) }
    fun setCustomPulseRate(rate: Float) = updateGlobal { it.copy(customPulseRate = rate.coerceIn(0.5f, 4.0f)) }
    fun setCustomDashRatio(ratio: Float) = updateGlobal { it.copy(customDashRatio = ratio.coerceIn(0.1f, 0.85f)) }
    fun setCustomShimmerAmount(amount: Float) = updateGlobal { it.copy(customShimmerAmount = amount.coerceIn(0f, 1.0f)) }
    fun setScreenWakeEnabled(enabled: Boolean) = updateGlobal { it.copy(screenWakeEnabled = enabled) }
    fun setLockScreenBehavior(behavior: LockScreenBehavior) = updateGlobal { it.copy(lockScreenBehavior = behavior.name) }
    fun setBackgroundMonitoringEnabled(enabled: Boolean) {
        updateGlobal { it.copy(backgroundMonitoringEnabled = enabled) }
        val app = getApplication<Application>()
        if (enabled && uiState.value.globalConfig.foregroundServiceEnabled) {
            EdgeLightingForegroundService.start(app)
        } else {
            EdgeLightingForegroundService.stop(app)
        }
    }
    fun setForegroundServiceEnabled(enabled: Boolean) {
        if (enabled) startForegroundEngine() else stopForegroundEngine()
    }
    fun setRestoreOnBoot(enabled: Boolean) = updateGlobal { it.copy(restoreOnBoot = enabled) }
    fun setSoundEffect(effect: SoundEffect, preview: Boolean = true) {
        updateGlobal { it.copy(soundEffect = effect.name) }
        if (preview) {
            soundEffectsPlayer.play(effect, uiState.value.globalConfig.vibrateEnabled)
        }
    }
    fun previewSound(effect: SoundEffect) {
        soundEffectsPlayer.play(effect, uiState.value.globalConfig.vibrateEnabled)
    }
    fun setVibrateEnabled(enabled: Boolean) = updateGlobal { it.copy(vibrateEnabled = enabled) }
    fun setShowBriefPopup(show: Boolean) = updateGlobal { it.copy(showBriefPopup = show) }
    fun setThemePreference(pref: ThemePreference) = updateGlobal { it.copy(themePreference = pref.name) }

    // Notification Appearance Studio setters
    fun applyNotificationPreset(preset: NotificationPreset) = updateGlobal {
        it.copy(
            appearancePreset = preset.name,
            popupDesign = preset.popupDesign.name,
            bannerAnimation = preset.bannerAnimation.name,
            iconAnimation = preset.iconAnimation.name,
            bannerPosition = preset.position.name,
            bannerBgColorArgb = preset.bgColorArgb,
            bannerTransparency = preset.transparency,
            bannerCornerRadiusDp = preset.cornerRadiusDp,
            bannerBorderThicknessDp = preset.borderThicknessDp,
            bannerShadowIntensity = preset.shadowIntensity,
            bannerBlurEnabled = preset.blurEnabled,
            bannerTextColorArgb = preset.textColorArgb,
            bannerWidthFraction = preset.widthFraction,
            bannerHeightDp = preset.heightDp,
            lightingStyle = preset.lightingStyle.name,
            solidColorArgb = preset.accentColorArgb,
            showBriefPopup = true,
        )
    }

    fun resetAppearanceDefaults() = updateGlobal {
        val d = GlobalConfigEntity()
        it.copy(
            appearancePreset = d.appearancePreset,
            popupDesign = d.popupDesign,
            bannerAnimation = d.bannerAnimation,
            iconAnimation = d.iconAnimation,
            bannerPosition = d.bannerPosition,
            bannerWidthFraction = d.bannerWidthFraction,
            bannerHeightDp = d.bannerHeightDp,
            bannerBgColorArgb = d.bannerBgColorArgb,
            bannerTransparency = d.bannerTransparency,
            bannerCornerRadiusDp = d.bannerCornerRadiusDp,
            bannerBorderThicknessDp = d.bannerBorderThicknessDp,
            bannerShadowIntensity = d.bannerShadowIntensity,
            bannerBlurEnabled = d.bannerBlurEnabled,
            iconSizeDp = d.iconSizeDp,
            iconInitialDelayMs = d.iconInitialDelayMs,
            iconExpandSpeedMs = d.iconExpandSpeedMs,
            bannerDurationMs = d.bannerDurationMs,
            showAppIcon = d.showAppIcon,
            showAppName = d.showAppName,
            showTitle = d.showTitle,
            showMessage = d.showMessage,
            showTimestamp = d.showTimestamp,
            bannerTextSizeSp = d.bannerTextSizeSp,
            bannerTextColorArgb = d.bannerTextColorArgb,
            groupNotifications = d.groupNotifications,
            hideSensitiveContent = d.hideSensitiveContent,
            iconOnlyPrivacy = d.iconOnlyPrivacy,
            hidePreviewsOnLockScreen = d.hidePreviewsOnLockScreen,
            preventSystemDuplicates = d.preventSystemDuplicates,
            replaceSystemPopup = d.replaceSystemPopup,
            notificationBubblesEnabled = d.notificationBubblesEnabled,
        )
    }

    fun setPopupDesign(design: PopupDesign) = updateGlobal { it.copy(popupDesign = design.name) }
    fun setBannerAnimation(animation: BannerAnimation) = updateGlobal { it.copy(bannerAnimation = animation.name) }
    fun setIconAnimation(animation: IconAnimation) = updateGlobal { it.copy(iconAnimation = animation.name) }
    fun setBannerPosition(position: BannerPosition) = updateGlobal { it.copy(bannerPosition = position.name) }
    fun setBannerWidthFraction(width: Float) = updateGlobal { it.copy(bannerWidthFraction = width.coerceIn(0.65f, 1.0f)) }
    fun setBannerHeightDp(heightDp: Float) = updateGlobal { it.copy(bannerHeightDp = heightDp.coerceIn(48f, 120f)) }
    fun setBannerBgColor(argb: Long) = updateGlobal { it.copy(bannerBgColorArgb = argb) }
    fun setBannerTransparency(alpha: Float) = updateGlobal { it.copy(bannerTransparency = alpha.coerceIn(0.25f, 1.0f)) }
    fun setBannerCornerRadiusDp(radius: Float) = updateGlobal { it.copy(bannerCornerRadiusDp = radius.coerceIn(6f, 40f)) }
    fun setBannerBorderThicknessDp(width: Float) = updateGlobal { it.copy(bannerBorderThicknessDp = width.coerceIn(0f, 4f)) }
    fun setBannerShadowIntensity(shadow: Float) = updateGlobal { it.copy(bannerShadowIntensity = shadow.coerceIn(0f, 1.0f)) }
    fun setBannerBlurEnabled(enabled: Boolean) = updateGlobal { it.copy(bannerBlurEnabled = enabled) }
    fun setIconSizeDp(size: Float) = updateGlobal { it.copy(iconSizeDp = size.coerceIn(24f, 56f)) }
    fun setIconInitialDelayMs(delayMs: Int) = updateGlobal { it.copy(iconInitialDelayMs = delayMs.coerceIn(150, 2000)) }
    fun setIconExpandSpeedMs(speedMs: Int) = updateGlobal { it.copy(iconExpandSpeedMs = speedMs.coerceIn(150, 1200)) }
    fun setBannerDurationMs(durationMs: Int) = updateGlobal { it.copy(bannerDurationMs = durationMs.coerceIn(2000, 15000)) }
    fun setShowAppIcon(show: Boolean) = updateGlobal { it.copy(showAppIcon = show) }
    fun setShowAppName(show: Boolean) = updateGlobal { it.copy(showAppName = show) }
    fun setShowTitle(show: Boolean) = updateGlobal { it.copy(showTitle = show) }
    fun setShowMessage(show: Boolean) = updateGlobal { it.copy(showMessage = show) }
    fun setShowTimestamp(show: Boolean) = updateGlobal { it.copy(showTimestamp = show) }
    fun setBannerTextSizeSp(size: Float) = updateGlobal { it.copy(bannerTextSizeSp = size.coerceIn(10f, 18f)) }
    fun setBannerTextColor(argb: Long) = updateGlobal { it.copy(bannerTextColorArgb = argb) }
    fun setGroupNotifications(enabled: Boolean) = updateGlobal { it.copy(groupNotifications = enabled) }
    fun setHideSensitiveContent(hide: Boolean) = updateGlobal { it.copy(hideSensitiveContent = hide) }
    fun setIconOnlyPrivacy(enabled: Boolean) = updateGlobal { it.copy(iconOnlyPrivacy = enabled) }
    fun setHidePreviewsOnLockScreen(hide: Boolean) = updateGlobal { it.copy(hidePreviewsOnLockScreen = hide) }
    fun setPreventSystemDuplicates(enabled: Boolean) = updateGlobal { it.copy(preventSystemDuplicates = enabled) }
    fun setReplaceSystemPopup(enabled: Boolean) {
        updateGlobal { it.copy(replaceSystemPopup = enabled) }
        val app = getApplication<Application>()
        val applied = SystemDuplicateGuard.sync(
            context = app,
            edgeLightingEnabled = uiState.value.globalConfig.edgeLightingEnabled,
            replaceSystemPopup = enabled,
        )
        _readiness.value = SystemPermissionHelper.inspectReadiness(app)
        if (enabled && !applied) {
            _lastDispatchBanner.value = "Grant Do Not Disturb Access to hide floating system pop-ups automatically."
            SystemDuplicateGuard.openDndPolicyAccessSettings(app)
        } else if (enabled && applied) {
            _lastDispatchBanner.value = "System heads-up pop-ups hidden. Sounds, calls & shade alerts remain active."
        } else {
            _lastDispatchBanner.value = "Restored default system notification pop-ups."
        }
    }
    fun openDndPolicySettings() {
        SystemDuplicateGuard.openDndPolicyAccessSettings(getApplication())
    }
    fun openAppSystemNotificationSettings(packageName: String) {
        SystemDuplicateGuard.openAppNotificationSettings(getApplication(), packageName)
    }
    fun setChargingEdgeEnabled(enabled: Boolean) = updateGlobal { it.copy(chargingEdgeEnabled = enabled) }
    fun setChargingColor(argb: Long) = updateGlobal { it.copy(chargingColorArgb = argb) }
    fun setLowBatteryEdgeEnabled(enabled: Boolean) = updateGlobal { it.copy(lowBatteryEdgeEnabled = enabled) }
    fun setLowBatteryThreshold(pct: Int) = updateGlobal { it.copy(lowBatteryThreshold = pct.coerceIn(5, 50)) }
    fun setLowBatteryColor(argb: Long) = updateGlobal { it.copy(lowBatteryColorArgb = argb) }
    fun setMusicReactiveEnabled(enabled: Boolean) = updateGlobal { it.copy(musicReactiveEnabled = enabled) }
    fun setIncomingCallEdgeEnabled(enabled: Boolean) = updateGlobal { it.copy(incomingCallEdgeEnabled = enabled) }
    fun setIncomingCallColor(argb: Long) = updateGlobal { it.copy(incomingCallColorArgb = argb) }
    fun setNotificationBubblesEnabled(enabled: Boolean) = updateGlobal { it.copy(notificationBubblesEnabled = enabled) }

    fun triggerSystemEventPreview(effect: SystemEventEffect) {
        val g = uiState.value.globalConfig
        val base = resolveGlobalPreviewConfig()
        val (title, msg, cfg) = when (effect) {
            SystemEventEffect.CHARGING -> Triple(
                "Charging",
                "Power cable connected — breathing green glow",
                base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.chargingColorArgb,
                    style = LightingStyle.BREATHING_LIGHT,
                ),
            )
            SystemEventEffect.LOW_BATTERY -> Triple(
                "Low Battery",
                "Battery below ${g.lowBatteryThreshold}% threshold",
                base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.lowBatteryColorArgb,
                    style = LightingStyle.NEON_PULSE,
                ),
            )
            SystemEventEffect.MUSIC_REACTIVE -> Triple(
                "Music Reactive",
                "Live spectrum wave synced to audio playback",
                base.copy(
                    colorMode = ColorMode.RAINBOW,
                    style = LightingStyle.SPECTRUM,
                ),
            )
            SystemEventEffect.INCOMING_CALL -> Triple(
                "Incoming Call",
                "Full edge wave for incoming voice calls",
                base.copy(
                    colorMode = ColorMode.SOLID,
                    solidColorArgb = g.incomingCallColorArgb,
                    style = LightingStyle.DUAL_COLOR_WAVE,
                ),
            )
        }
        _activeOverlay.value = ActiveEdgeOverlay(config = cfg, title = title, message = msg)
    }

    private fun updateGlobal(transform: (GlobalConfigEntity) -> GlobalConfigEntity) {
        viewModelScope.launch {
            repository.updateGlobalConfig(transform)
        }
    }

    // Per-app config mutations
    fun saveAppConfig(config: AppEdgeConfigEntity) {
        viewModelScope.launch {
            repository.saveAppConfig(config)
        }
    }

    fun duplicateAppProfile(
        source: AppEdgeConfigEntity,
        targetPackageName: String,
        targetAppLabel: String,
    ) {
        viewModelScope.launch {
            repository.duplicateAppProfile(source, targetPackageName, targetAppLabel)
            _lastDispatchBanner.value = "Copied profile from ${source.appLabel} to $targetAppLabel."
        }
    }

    fun toggleAppEnabled(app: InstalledAppInfo, enabled: Boolean) {
        viewModelScope.launch {
            val existing = uiState.value.appConfigs[app.packageName]
            val global = uiState.value.globalConfig
            val updated = existing?.copy(enabled = enabled) ?: AppEdgeConfigEntity(
                packageName = app.packageName,
                appLabel = app.appLabel,
                useCustomOverride = false,
                enabled = enabled,
                colorMode = global.colorMode,
                solidColorArgb = global.solidColorArgb,
                gradientStartArgb = global.gradientStartArgb,
                gradientMidArgb = global.gradientMidArgb,
                gradientEndArgb = global.gradientEndArgb,
                gradientColorCount = global.gradientColorCount,
                lightingStyle = global.lightingStyle,
                durationMs = global.durationMs,
                brightness = global.brightness,
                screenWakeEnabled = global.screenWakeEnabled,
                soundEffect = global.soundEffect,
            )
            repository.saveAppConfig(updated)
        }
    }

    fun resetAppConfig(packageName: String) {
        viewModelScope.launch {
            repository.resetAppConfig(packageName)
        }
    }

    fun resetAllAppConfigs() {
        viewModelScope.launch {
            repository.resetAllAppConfigs()
            _lastDispatchBanner.value = "All individual app overrides have been reset to global defaults."
        }
    }

    fun clearAlertHistory() {
        viewModelScope.launch {
            repository.clearAlertHistory()
        }
    }

    fun dismissOverlay() {
        _activeOverlay.value = null
    }

    fun dismissBanner() {
        _lastDispatchBanner.value = null
    }

    // Live edge lighting & wake dispatch
    fun triggerScreenOnAlert(
        packageName: String = getApplication<Application>().packageName,
        title: String = "Edge Lighting Active",
        message: String = "Live edge lighting overlay rendered over the current screen.",
    ) {
        viewModelScope.launch {
            refreshReadiness()
            val result = wakeEngine.dispatchAlert(
                packageName = packageName,
                title = title,
                message = message,
                forceWakeActivity = false,
                preferInAppOverlay = true,
                playAudio = true,
            )
            _lastDispatchBanner.value = formatBanner(result)
        }
    }

    fun triggerSystemOverlayTest(
        packageName: String = getApplication<Application>().packageName,
    ) {
        val app = getApplication<Application>()
        refreshReadiness()
        if (!SystemPermissionHelper.inspectReadiness(app).canDrawOverlays) {
            _lastDispatchBanner.value = "Overlay permission is off. Enable Draw Over Other Apps to test system overlays."
            return
        }
        EdgeLightingForegroundService.showEdgeForPackage(app, packageName)
        _lastDispatchBanner.value = "System overlay triggered via EdgeLightingForegroundService."
    }

    fun triggerWakeScreenDemo(
        packageName: String = getApplication<Application>().packageName,
        title: String = "Screen Wake Display",
        message: String = "Using Android setTurnScreenOn and setShowWhenLocked safely.",
    ) {
        viewModelScope.launch {
            refreshReadiness()
            val result = wakeEngine.dispatchAlert(
                packageName = packageName,
                title = title,
                message = message,
                forceWakeActivity = true,
                preferInAppOverlay = false,
                playAudio = true,
            )
            _lastDispatchBanner.value = formatBanner(result)
        }
    }

    fun triggerRealSystemNotification(
        packageName: String = getApplication<Application>().packageName,
        title: String = "T-NotF Alert",
        message: String = "Real Android notification dispatched via Screen Wake Engine.",
    ) {
        viewModelScope.launch {
            refreshReadiness()
            val result = wakeEngine.dispatchAlert(
                packageName = packageName,
                title = title,
                message = message,
                forceWakeActivity = false,
                preferInAppOverlay = false,
                playAudio = true,
            )
            _lastDispatchBanner.value = formatBanner(result)
        }
    }

    fun startDelayedScreenOffWakeTest(
        delaySeconds: Int = 5,
        packageName: String = getApplication<Application>().packageName,
    ) {
        countdownJob?.cancel()
        val label = appsRepository.getAppLabel(packageName)
        val scheduled = wakeEngine.scheduleDelayedWakeTest(
            delaySeconds = delaySeconds,
            packageName = packageName,
            title = "$label Edge Alert",
            message = "Delayed Screen Wake Engine test triggered after ${delaySeconds}s.",
        )
        if (!scheduled) {
            _lastDispatchBanner.value = "Could not schedule the delayed screen-off test on this device."
            return
        }
        countdownJob = viewModelScope.launch {
            for (sec in delaySeconds downTo 1) {
                _countdownSecondsLeft.value = sec
                delay(1000L)
            }
            _countdownSecondsLeft.value = null
            _lastDispatchBanner.value = "Wake test alert dispatched. Check your lock screen or notification shade."
        }
    }

    fun cancelDelayedWakeTest() {
        countdownJob?.cancel()
        _countdownSecondsLeft.value = null
    }

    private fun formatBanner(result: WakeDispatchResult): String {
        return result.limitationBanner ?: result.explanation
    }
}

private data class DbAndHealth(
    val global: GlobalConfigEntity,
    val apps: Map<String, AppEdgeConfigEntity>,
    val alerts: List<AlertEventEntity>,
    val health: LiveServiceStatus,
)

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)

private data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
)
