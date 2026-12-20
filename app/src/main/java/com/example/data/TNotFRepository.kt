package com.example.data

import com.example.data.db.AlertEventEntity
import com.example.data.db.AppEdgeConfigEntity
import com.example.data.db.GlobalConfigEntity
import com.example.data.db.ServiceHealthEntity
import com.example.data.db.TNotFDao
import com.example.data.model.AnimationDirection
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerPosition
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.IconAnimation
import com.example.data.model.LightingPosition
import com.example.data.model.LockScreenBehavior
import com.example.data.model.NotificationPreset
import com.example.data.model.PopupDesign
import com.example.data.model.ResolvedAppearanceConfig
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.SoundEffect
import com.example.data.model.StackingBehavior
import com.example.data.model.WakeResultStatus
import com.example.data.model.enumValueOrDefault
import com.example.data.model.resolveLightingStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TNotFRepository(
    private val dao: TNotFDao,
    private val appsRepository: InstalledAppsRepository,
) {
    val globalConfig: Flow<GlobalConfigEntity> = dao.observeGlobalConfig()
        .map { it ?: GlobalConfigEntity() }

    val appConfigs: Flow<List<AppEdgeConfigEntity>> = dao.observeAllAppConfigs()

    val recentAlerts: Flow<List<AlertEventEntity>> = dao.observeRecentAlerts()

    val serviceHealth: Flow<ServiceHealthEntity> = dao.observeServiceHealth()
        .map { it ?: ServiceHealthEntity() }

    suspend fun ensureDefaultsInitialized() {
        if (dao.getGlobalConfigOnce() == null) {
            dao.upsertGlobalConfig(GlobalConfigEntity())
        }
        if (dao.getServiceHealthOnce() == null) {
            dao.upsertServiceHealth(ServiceHealthEntity())
        }
    }

    suspend fun getGlobalConfigOnce(): GlobalConfigEntity {
        return dao.getGlobalConfigOnce() ?: GlobalConfigEntity().also {
            dao.upsertGlobalConfig(it)
        }
    }

    suspend fun updateGlobalConfig(transform: (GlobalConfigEntity) -> GlobalConfigEntity) {
        val current = getGlobalConfigOnce()
        dao.upsertGlobalConfig(transform(current))
    }

    suspend fun getServiceHealthOnce(): ServiceHealthEntity {
        return dao.getServiceHealthOnce() ?: ServiceHealthEntity().also {
            dao.upsertServiceHealth(it)
        }
    }

    suspend fun updateServiceHealth(transform: (ServiceHealthEntity) -> ServiceHealthEntity) {
        val current = getServiceHealthOnce()
        dao.upsertServiceHealth(transform(current))
    }

    suspend fun saveAppConfig(config: AppEdgeConfigEntity) {
        dao.upsertAppConfig(config.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun duplicateAppProfile(
        source: AppEdgeConfigEntity,
        targetPackageName: String,
        targetAppLabel: String,
    ) {
        dao.upsertAppConfig(
            source.copy(
                packageName = targetPackageName,
                appLabel = targetAppLabel,
                useCustomOverride = true,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun resetAppConfig(packageName: String) {
        dao.deleteAppConfig(packageName)
    }

    suspend fun resetAllAppConfigs() {
        dao.clearAllAppConfigs()
    }

    suspend fun logAlertEvent(
        config: ResolvedEdgeConfig,
        wasScreenOn: Boolean,
        status: WakeResultStatus,
        message: String,
    ) {
        dao.insertAlertEvent(
            AlertEventEntity(
                packageName = config.packageName,
                appLabel = config.appLabel,
                colorMode = config.colorMode.name,
                primaryColorArgb = config.resolvedColorArgbs().first(),
                styleName = config.style.displayName,
                wasScreenOn = wasScreenOn,
                wakeStatus = status.name,
                message = message,
            )
        )
    }

    suspend fun clearAlertHistory() {
        dao.clearAlertEvents()
    }

    suspend fun resolveConfigForApp(packageName: String): ResolvedEdgeConfig {
        val global = getGlobalConfigOnce()
        val appOverride = dao.getAppConfig(packageName)
        val appLabel = appOverride?.appLabel?.takeIf { it.isNotBlank() }
            ?: appsRepository.getAppLabel(packageName)
        return resolveConfig(global, appOverride, packageName, appLabel)
    }

    fun resolveAppearance(
        global: GlobalConfigEntity,
        appOverride: AppEdgeConfigEntity?,
    ): ResolvedAppearanceConfig {
        val useOverride = appOverride != null && appOverride.useCustomOverride
        val basePreset = enumValueOrDefault(
            if (useOverride) appOverride!!.appearancePreset else global.appearancePreset,
            NotificationPreset.CUSTOM_TNOTF,
        )
        return ResolvedAppearanceConfig(
            preset = basePreset,
            popupDesign = enumValueOrDefault(
                if (useOverride) appOverride!!.popupDesign else global.popupDesign,
                basePreset.popupDesign,
            ),
            bannerAnimation = enumValueOrDefault(
                if (useOverride) appOverride!!.bannerAnimation else global.bannerAnimation,
                basePreset.bannerAnimation,
            ),
            iconAnimation = enumValueOrDefault(
                if (useOverride) appOverride!!.iconAnimation else global.iconAnimation,
                basePreset.iconAnimation,
            ),
            position = enumValueOrDefault(global.bannerPosition, basePreset.position),
            widthFraction = global.bannerWidthFraction.coerceIn(0.65f, 1.0f),
            heightDp = global.bannerHeightDp.coerceIn(48f, 120f),
            backgroundColorArgb = if (useOverride) appOverride!!.bannerBgColorArgb else global.bannerBgColorArgb,
            transparency = (if (useOverride) appOverride!!.bannerTransparency else global.bannerTransparency)
                .coerceIn(0.25f, 1.0f),
            cornerRadiusDp = global.bannerCornerRadiusDp.coerceIn(6f, 40f),
            borderThicknessDp = global.bannerBorderThicknessDp.coerceIn(0f, 4f),
            shadowIntensity = global.bannerShadowIntensity.coerceIn(0f, 1f),
            blurEnabled = global.bannerBlurEnabled,
            iconSizeDp = global.iconSizeDp.coerceIn(24f, 56f),
            iconInitialDelayMs = global.iconInitialDelayMs.coerceIn(150, 2000),
            iconExpandSpeedMs = global.iconExpandSpeedMs.coerceIn(150, 1200),
            bannerDurationMs = global.bannerDurationMs.coerceIn(2000, 15000),
            showAppIcon = global.showAppIcon,
            showAppName = global.showAppName,
            showTitle = global.showTitle,
            showMessage = global.showMessage,
            showTimestamp = global.showTimestamp,
            textSizeSp = global.bannerTextSizeSp.coerceIn(10f, 18f),
            textColorArgb = global.bannerTextColorArgb,
            groupNotifications = global.groupNotifications,
            hideSensitiveContent = global.hideSensitiveContent || (appOverride?.hideSensitiveContent == true),
            iconOnlyPrivacy = global.iconOnlyPrivacy,
            hidePreviewsOnLockScreen = global.hidePreviewsOnLockScreen,
            preventSystemDuplicates = global.preventSystemDuplicates,
            replaceSystemPopup = if (useOverride) appOverride!!.replaceSystemPopup else global.replaceSystemPopup,
            notificationBubblesEnabled = global.notificationBubblesEnabled,
        )
    }

    fun resolveConfig(
        global: GlobalConfigEntity,
        appOverride: AppEdgeConfigEntity?,
        packageName: String,
        appLabel: String,
    ): ResolvedEdgeConfig {
        val useOverride = appOverride != null && appOverride.useCustomOverride
        val isExcluded = appOverride?.excluded == true
        val globalStyle = resolveLightingStyle(global.lightingStyle)
        val globalColorMode = enumValueOrDefault(global.colorMode, ColorMode.GRADIENT)
        val globalLockBehavior = enumValueOrDefault(
            global.lockScreenBehavior,
            LockScreenBehavior.SHOW_OVER_LOCK_SCREEN,
        )
        val globalSound = enumValueOrDefault(global.soundEffect, SoundEffect.CHIME)
        val gradDir = enumValueOrDefault(global.gradientDirection, GradientDirection.CLOCKWISE)
        val animDir = enumValueOrDefault(global.animationDirection, AnimationDirection.CLOCKWISE)
        val position = enumValueOrDefault(global.lightingPosition, LightingPosition.FULL_BORDER)
        val stacking = enumValueOrDefault(global.stackingBehavior, StackingBehavior.REPLACE)
        val appearance = resolveAppearance(global, appOverride)

        return if (useOverride && appOverride != null) {
            ResolvedEdgeConfig(
                packageName = packageName,
                appLabel = appLabel,
                isCustomOverride = true,
                enabled = global.edgeLightingEnabled && appOverride.enabled && !isExcluded,
                style = resolveLightingStyle(appOverride.lightingStyle),
                colorMode = enumValueOrDefault(appOverride.colorMode, globalColorMode),
                solidColorArgb = appOverride.solidColorArgb,
                gradientStartArgb = appOverride.gradientStartArgb,
                gradientMidArgb = appOverride.gradientMidArgb,
                gradientEndArgb = appOverride.gradientEndArgb,
                gradientColorCount = appOverride.gradientColorCount.coerceIn(1, 3),
                speedFactor = global.speedFactor.coerceIn(0.4f, 2.5f),
                durationMs = appOverride.durationMs.coerceIn(2000, 15000),
                thicknessDp = global.thicknessDp.coerceIn(2f, 16f),
                glowIntensity = global.glowIntensity.coerceIn(0.15f, 1.0f),
                brightness = appOverride.brightness.coerceIn(0.25f, 1.0f),
                transparency = global.transparency.coerceIn(0.15f, 1.0f),
                colorIntensity = global.colorIntensity.coerceIn(0.25f, 1.5f),
                gradientDirection = gradDir,
                animationDirection = animDir,
                screenMarginDp = global.screenMarginDp.coerceIn(0f, 24f),
                lightingPosition = position,
                stackingBehavior = stacking,
                screenWakeEnabled = global.screenWakeEnabled && appOverride.screenWakeEnabled,
                lockScreenBehavior = globalLockBehavior,
                soundEffect = enumValueOrDefault(appOverride.soundEffect, globalSound),
                showBriefPopup = global.showBriefPopup,
                vibrateEnabled = global.vibrateEnabled,
                cornerRadiusDp = global.cornerRadiusDp.coerceIn(8f, 52f),
                customPulseRate = global.customPulseRate.coerceIn(0.5f, 4.0f),
                customDashRatio = global.customDashRatio.coerceIn(0.1f, 0.85f),
                customShimmerAmount = global.customShimmerAmount.coerceIn(0f, 1f),
                appearance = appearance,
                isExcluded = isExcluded,
            )
        } else {
            val enabledByApp = (appOverride?.enabled ?: true) && !isExcluded
            ResolvedEdgeConfig(
                packageName = packageName,
                appLabel = appLabel,
                isCustomOverride = false,
                enabled = global.edgeLightingEnabled && enabledByApp,
                style = globalStyle,
                colorMode = globalColorMode,
                solidColorArgb = global.solidColorArgb,
                gradientStartArgb = global.gradientStartArgb,
                gradientMidArgb = global.gradientMidArgb,
                gradientEndArgb = global.gradientEndArgb,
                gradientColorCount = global.gradientColorCount.coerceIn(1, 3),
                speedFactor = global.speedFactor.coerceIn(0.4f, 2.5f),
                durationMs = global.durationMs.coerceIn(2000, 15000),
                thicknessDp = global.thicknessDp.coerceIn(2f, 16f),
                glowIntensity = global.glowIntensity.coerceIn(0.15f, 1.0f),
                brightness = global.brightness.coerceIn(0.25f, 1.0f),
                transparency = global.transparency.coerceIn(0.15f, 1.0f),
                colorIntensity = global.colorIntensity.coerceIn(0.25f, 1.5f),
                gradientDirection = gradDir,
                animationDirection = animDir,
                screenMarginDp = global.screenMarginDp.coerceIn(0f, 24f),
                lightingPosition = position,
                stackingBehavior = stacking,
                screenWakeEnabled = global.screenWakeEnabled,
                lockScreenBehavior = globalLockBehavior,
                soundEffect = globalSound,
                showBriefPopup = global.showBriefPopup,
                vibrateEnabled = global.vibrateEnabled,
                cornerRadiusDp = global.cornerRadiusDp.coerceIn(8f, 52f),
                customPulseRate = global.customPulseRate.coerceIn(0.5f, 4.0f),
                customDashRatio = global.customDashRatio.coerceIn(0.1f, 0.85f),
                customShimmerAmount = global.customShimmerAmount.coerceIn(0f, 1f),
                appearance = appearance,
                isExcluded = isExcluded,
            )
        }
    }
}
