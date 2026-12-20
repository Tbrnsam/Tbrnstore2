package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AppEdgeConfigEntity
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerBackgroundPresets
import com.example.data.model.ColorMode
import com.example.data.model.IconAnimation
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LightingStyle
import com.example.data.model.NotificationPreset
import com.example.data.model.PopupDesign
import com.example.data.model.PreviewMode
import com.example.data.model.RainbowSpectrum
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.SoundEffect
import com.example.data.model.enumValueOrDefault
import com.example.data.model.resolveLightingStyle
import com.example.ui.TNotFUiState
import com.example.ui.components.ColorModeSegmentedPicker
import com.example.ui.components.ColorPresetStrip
import com.example.ui.components.InteractivePhonePreview
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosLargeHeader
import com.example.ui.components.IosRowSeparator
import com.example.ui.components.IosSwitch
import com.example.ui.components.IosSwitchRow
import com.example.ui.components.OneUiSliderControl
import com.example.ui.components.RgbColorSliders

private enum class AppFilter(val label: String) {
    ALL("All"),
    CUSTOM("Custom"),
    DEFAULT("Default"),
    MUTED("Muted"),
}

@Composable
fun AppColorsScreen(
    state: TNotFUiState,
    resolveAppConfig: (InstalledAppInfo) -> ResolvedEdgeConfig,
    resolveEntityConfig: (InstalledAppInfo, AppEdgeConfigEntity) -> ResolvedEdgeConfig,
    onSaveAppConfig: (AppEdgeConfigEntity) -> Unit,
    onDuplicateAppProfile: (AppEdgeConfigEntity, String, String) -> Unit,
    onToggleAppEnabled: (InstalledAppInfo, Boolean) -> Unit,
    onResetAppConfig: (String) -> Unit,
    onResetAllConfigs: () -> Unit,
    onRefreshApps: () -> Unit,
    onPreviewAppSound: (SoundEffect) -> Unit,
    onTestAppAlert: (InstalledAppInfo) -> Unit,
    onOpenAppNotificationSettings: (String) -> Unit,
) {
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    BackHandler(enabled = selectedApp != null) {
        selectedApp = null
    }

    AnimatedContent(
        targetState = selectedApp,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 3 } + fadeOut())
            }
        },
        label = "app_list_detail_transition",
    ) { activeApp ->
        if (activeApp == null) {
            ApplicationsListView(
                state = state,
                resolveAppConfig = resolveAppConfig,
                onToggleAppEnabled = onToggleAppEnabled,
                onOpenAppDetail = { selectedApp = it },
                onResetAllConfigs = onResetAllConfigs,
                onRefreshApps = onRefreshApps,
            )
        } else {
            val existing = state.appConfigs[activeApp.packageName]
            val global = state.globalConfig
            val initialDraft = existing ?: AppEdgeConfigEntity(
                packageName = activeApp.packageName,
                appLabel = activeApp.appLabel,
                useCustomOverride = true,
                enabled = true,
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
                appearancePreset = global.appearancePreset,
                popupDesign = global.popupDesign,
                bannerAnimation = global.bannerAnimation,
                iconAnimation = global.iconAnimation,
                bannerBgColorArgb = global.bannerBgColorArgb,
                bannerTransparency = global.bannerTransparency,
                replaceSystemPopup = global.replaceSystemPopup,
                hideSensitiveContent = global.hideSensitiveContent,
            )
            AppDetailScreen(
                app = activeApp,
                otherApps = state.installedApps.filter { it.packageName != activeApp.packageName },
                initialEntity = initialDraft,
                hasSavedOverride = existing?.useCustomOverride == true,
                resolveEntityConfig = resolveEntityConfig,
                onBack = { selectedApp = null },
                onSave = { updated ->
                    onSaveAppConfig(updated)
                    selectedApp = null
                },
                onDuplicateToApp = { updated, target ->
                    onDuplicateAppProfile(updated, target.packageName, target.appLabel)
                },
                onResetToGlobal = {
                    onResetAppConfig(activeApp.packageName)
                    selectedApp = null
                },
                onPreviewSound = onPreviewAppSound,
                onTestAlert = { updated ->
                    onSaveAppConfig(updated)
                    onTestAppAlert(activeApp)
                },
                onOpenSystemNotificationSettings = {
                    onOpenAppNotificationSettings(activeApp.packageName)
                },
            )
        }
    }
}

@Composable
private fun ApplicationsListView(
    state: TNotFUiState,
    resolveAppConfig: (InstalledAppInfo) -> ResolvedEdgeConfig,
    onToggleAppEnabled: (InstalledAppInfo, Boolean) -> Unit,
    onOpenAppDetail: (InstalledAppInfo) -> Unit,
    onResetAllConfigs: () -> Unit,
    onRefreshApps: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AppFilter.ALL) }
    var sortAscending by remember { mutableStateOf(true) }
    var showResetAllDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(state.installedApps, state.appConfigs, searchQuery, selectedFilter, sortAscending) {
        val base = state.installedApps.filter { app ->
            val cfg = state.appConfigs[app.packageName]
            val matchesSearch = searchQuery.isBlank() ||
                app.appLabel.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                AppFilter.ALL -> true
                AppFilter.CUSTOM -> cfg?.useCustomOverride == true
                AppFilter.DEFAULT -> cfg == null || !cfg.useCustomOverride
                AppFilter.MUTED -> cfg?.enabled == false
            }
            matchesSearch && matchesFilter
        }
        if (sortAscending) {
            base.sortedWith(compareByDescending<InstalledAppInfo> { it.isSelf }.thenBy { it.appLabel.lowercase() })
        } else {
            base.sortedWith(compareByDescending<InstalledAppInfo> { it.isSelf }.thenByDescending { it.appLabel.lowercase() })
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            IosLargeHeader(
                title = "Applications",
                subtitle = "${state.installedApps.size} installed · ${state.customOverrideCount} customized",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { sortAscending = !sortAscending },
                            modifier = Modifier.testTag("sort_apps_button"),
                        ) {
                            Icon(
                                Icons.Rounded.SortByAlpha,
                                contentDescription = if (sortAscending) "Sort Z to A" else "Sort A to Z",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = onRefreshApps, modifier = Modifier.testTag("refresh_apps_button")) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh installed apps",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (state.customOverrideCount > 0) {
                            IconButton(
                                onClick = { showResetAllDialog = true },
                                modifier = Modifier.testTag("reset_all_apps_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.RestartAlt,
                                    contentDescription = "Reset all overrides",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                },
            )
        }

        // iOS-style rounded search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .testTag("app_search_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AppFilter.entries, key = { it.name }) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("app_filter_${filter.name.lowercase()}"),
                )
            }
        }

        if (state.isLoadingApps) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (filteredApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(42.dp),
                    )
                    Text(
                        text = "No matching apps found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Try a different search term or clear your filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            filteredApps.forEachIndexed { idx, app ->
                                val resolved = resolveAppConfig(app)
                                val appEntity = state.appConfigs[app.packageName]
                                IosAppRow(
                                    app = app,
                                    resolved = resolved,
                                    appEnabled = appEntity?.enabled ?: true,
                                    isCustom = appEntity?.useCustomOverride == true,
                                    onToggleEnabled = { enabled -> onToggleAppEnabled(app, enabled) },
                                    onClick = { onOpenAppDetail(app) },
                                )
                                if (idx < filteredApps.lastIndex) {
                                    IosRowSeparator(hasIcon = true)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }

    if (showResetAllDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("Reset all app overrides?") },
            text = {
                Text("Every installed app will revert to your global default lighting style, color, duration, and wake settings.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllConfigs()
                        showResetAllDialog = false
                    }
                ) {
                    Text("Reset All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun IosAppRow(
    app: InstalledAppInfo,
    resolved: ResolvedEdgeConfig,
    appEnabled: Boolean,
    isCustom: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val colorBrush = when (resolved.colorMode) {
        ColorMode.SOLID -> Brush.linearGradient(listOf(Color(resolved.solidColorArgb), Color(resolved.solidColorArgb)))
        ColorMode.GRADIENT -> Brush.linearGradient(resolved.resolvedColors())
        ColorMode.RAINBOW -> Brush.sweepGradient(RainbowSpectrum)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp)
            .testTag("app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // App Icon in iOS rounded-square style
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.appLabel,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = resolved.primaryColor(),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = app.appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // Color indicator dot
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (appEnabled) colorBrush else Brush.linearGradient(listOf(Color.Gray, Color.Gray)))
                        .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = when {
                    !appEnabled -> "Muted"
                    isCustom -> "Custom · ${resolved.style.displayName} · ${resolved.durationMs / 1000}s"
                    else -> "Global · ${resolved.style.displayName}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (!appEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        IosSwitch(
            checked = appEnabled,
            onCheckedChange = onToggleEnabled,
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Customize ${app.appLabel}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Full dedicated iOS-style customization page for a single installed application.
 */
@Composable
private fun AppDetailScreen(
    app: InstalledAppInfo,
    otherApps: List<InstalledAppInfo>,
    initialEntity: AppEdgeConfigEntity,
    hasSavedOverride: Boolean,
    resolveEntityConfig: (InstalledAppInfo, AppEdgeConfigEntity) -> ResolvedEdgeConfig,
    onBack: () -> Unit,
    onSave: (AppEdgeConfigEntity) -> Unit,
    onDuplicateToApp: (AppEdgeConfigEntity, InstalledAppInfo) -> Unit,
    onResetToGlobal: () -> Unit,
    onPreviewSound: (SoundEffect) -> Unit,
    onTestAlert: (AppEdgeConfigEntity) -> Unit,
    onOpenSystemNotificationSettings: () -> Unit,
) {
    var draft by remember(app.packageName) { mutableStateOf(initialEntity) }
    var editingSlot by remember { mutableIntStateOf(0) }
    var showDuplicateDialog by remember { mutableStateOf(false) }

    val previewResolved = resolveEntityConfig(app, draft)
    val selectedStyle = resolveLightingStyle(draft.lightingStyle)
    val selectedMode = enumValueOrDefault(draft.colorMode, ColorMode.SOLID)
    val selectedSound = enumValueOrDefault(draft.soundEffect, SoundEffect.CHIME)
    val selectedPreset = enumValueOrDefault(draft.appearancePreset, NotificationPreset.CUSTOM_TNOTF)
    val selectedDesign = enumValueOrDefault(draft.popupDesign, PopupDesign.APP_ICON_FIRST)
    val selectedBannerAnim = enumValueOrDefault(draft.bannerAnimation, BannerAnimation.APP_ICON_FIRST)
    val selectedIconAnim = enumValueOrDefault(draft.iconAnimation, IconAnimation.SPRING_POP)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // iOS Navigation Bar with "< Applications" back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("app_detail_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back to Applications",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text("Applications", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(
                onClick = { onSave(draft) },
                modifier = Modifier.testTag("save_app_config_button"),
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // App Hero Preview Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InteractivePhonePreview(
                        config = previewResolved.copy(enabled = draft.enabled),
                        previewMode = PreviewMode.SCREEN_OFF,
                        appIcon = app.icon,
                        sampleTitle = app.appLabel,
                        sampleMessage = "Custom app alert",
                        compact = true,
                        modifier = Modifier.width(92.dp),
                        onTapPreview = { onTestAlert(draft) },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.appLabel,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp)),
                                )
                            }
                            Text(
                                text = app.appLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // General Profile Toggles
            IosGroupedSection(header = "Profile") {
                IosSwitchRow(
                    title = "Enable Lighting",
                    subtitle = "Show edge lighting when ${app.appLabel} notifies",
                    checked = draft.enabled,
                    onCheckedChange = { draft = draft.copy(enabled = it) },
                )
                IosRowSeparator(hasIcon = false)
                IosSwitchRow(
                    title = "Use Custom Profile",
                    subtitle = "Override global style, color, wake & audio settings",
                    checked = draft.useCustomOverride,
                    onCheckedChange = { draft = draft.copy(useCustomOverride = it) },
                )
                IosRowSeparator(hasIcon = false)
                IosSwitchRow(
                    title = "Exclude This App",
                    subtitle = "Never show edge lighting or pop-up for ${app.appLabel}",
                    checked = draft.excluded,
                    onCheckedChange = { draft = draft.copy(excluded = it) },
                )
            }

            if (draft.useCustomOverride) {
                // Color Customization
                IosGroupedSection(header = "Color & Gradient") {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ColorModeSegmentedPicker(
                            selectedMode = selectedMode,
                            onSelectMode = { draft = draft.copy(colorMode = it.name) },
                        )
                        if (selectedMode == ColorMode.GRADIENT) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3).forEach { count ->
                                    FilterChip(
                                        selected = draft.gradientColorCount == count,
                                        onClick = { draft = draft.copy(gradientColorCount = count) },
                                        label = { Text("$count Colors") },
                                    )
                                }
                            }
                        }
                        ColorPresetStrip(
                            colorMode = selectedMode,
                            solidColorArgb = draft.solidColorArgb,
                            gradientStartArgb = draft.gradientStartArgb,
                            gradientEndArgb = draft.gradientEndArgb,
                            onSelectSolid = { draft = draft.copy(solidColorArgb = it, colorMode = ColorMode.SOLID.name) },
                            onSelectGradient = { s, e ->
                                draft = draft.copy(
                                    gradientStartArgb = s,
                                    gradientEndArgb = e,
                                    colorMode = ColorMode.GRADIENT.name,
                                )
                            },
                        )
                        if (selectedMode == ColorMode.SOLID) {
                            RgbColorSliders(
                                label = "Fine-tune Solid Color",
                                argb = draft.solidColorArgb,
                                onColorChange = { draft = draft.copy(solidColorArgb = it) },
                            )
                        } else if (selectedMode == ColorMode.GRADIENT) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = editingSlot == 0,
                                    onClick = { editingSlot = 0 },
                                    label = { Text("Start") },
                                )
                                if (draft.gradientColorCount >= 3) {
                                    FilterChip(
                                        selected = editingSlot == 1,
                                        onClick = { editingSlot = 1 },
                                        label = { Text("Mid") },
                                    )
                                }
                                FilterChip(
                                    selected = editingSlot == 2,
                                    onClick = { editingSlot = 2 },
                                    label = { Text("End") },
                                )
                            }
                            when (if (draft.gradientColorCount < 3 && editingSlot == 1) 2 else editingSlot) {
                                0 -> RgbColorSliders("Gradient Start", draft.gradientStartArgb) {
                                    draft = draft.copy(gradientStartArgb = it)
                                }
                                1 -> RgbColorSliders("Gradient Middle", draft.gradientMidArgb) {
                                    draft = draft.copy(gradientMidArgb = it)
                                }
                                else -> RgbColorSliders("Gradient End", draft.gradientEndArgb) {
                                    draft = draft.copy(gradientEndArgb = it)
                                }
                            }
                        }
                    }
                }

                // Animation & Timing
                IosGroupedSection(header = "Animation & Timing") {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Lighting Style (${LightingStyle.entries.size} Effects)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LightingStyle.entries, key = { it.name }) { style ->
                                FilterChip(
                                    selected = selectedStyle == style,
                                    onClick = { draft = draft.copy(lightingStyle = style.name) },
                                    label = { Text(style.displayName) },
                                )
                            }
                        }
                        OneUiSliderControl(
                            title = "Duration",
                            valueLabel = "${draft.durationMs / 1000}s",
                            value = draft.durationMs / 1000f,
                            valueRange = 2f..15f,
                            steps = 12,
                            onValueChange = { draft = draft.copy(durationMs = it.toInt().coerceIn(2, 15) * 1000) },
                        )
                        OneUiSliderControl(
                            title = "Brightness",
                            valueLabel = "${(draft.brightness * 100).toInt()}%",
                            value = draft.brightness,
                            valueRange = 0.25f..1.0f,
                            onValueChange = { draft = draft.copy(brightness = it) },
                        )
                    }
                }

                // Screen Wake & Sound
                IosGroupedSection(header = "Wake & Sound") {
                    IosSwitchRow(
                        title = "Wake Screen",
                        subtitle = "Attempt to wake display for ${app.appLabel}",
                        checked = draft.screenWakeEnabled,
                        onCheckedChange = { draft = draft.copy(screenWakeEnabled = it) },
                    )
                    IosRowSeparator(hasIcon = false)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Sound Effect",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SoundEffect.entries, key = { it.name }) { effect ->
                                FilterChip(
                                    selected = selectedSound == effect,
                                    onClick = {
                                        draft = draft.copy(soundEffect = effect.name)
                                        onPreviewSound(effect)
                                    },
                                    label = { Text(effect.displayName) },
                                )
                            }
                        }
                    }
                }

                // Per-App Appearance Studio Overrides
                IosGroupedSection(header = "Notification Appearance") {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Brand Preset", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(NotificationPreset.entries, key = { it.name }) { preset ->
                                FilterChip(
                                    selected = selectedPreset == preset,
                                    onClick = {
                                        draft = draft.copy(
                                            appearancePreset = preset.name,
                                            popupDesign = preset.popupDesign.name,
                                            bannerAnimation = preset.bannerAnimation.name,
                                            iconAnimation = preset.iconAnimation.name,
                                            bannerBgColorArgb = preset.bgColorArgb,
                                            bannerTransparency = preset.transparency,
                                        )
                                    },
                                    label = { Text(preset.displayName) },
                                )
                            }
                        }
                        Text("Popup Design", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PopupDesign.entries, key = { it.name }) { design ->
                                FilterChip(
                                    selected = selectedDesign == design,
                                    onClick = { draft = draft.copy(popupDesign = design.name) },
                                    label = { Text(design.displayName) },
                                )
                            }
                        }
                        Text("Banner Animation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BannerAnimation.entries, key = { it.name }) { anim ->
                                FilterChip(
                                    selected = selectedBannerAnim == anim,
                                    onClick = { draft = draft.copy(bannerAnimation = anim.name) },
                                    label = { Text(anim.displayName) },
                                )
                            }
                        }
                        Text("Icon Animation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(IconAnimation.entries, key = { it.name }) { anim ->
                                FilterChip(
                                    selected = selectedIconAnim == anim,
                                    onClick = { draft = draft.copy(iconAnimation = anim.name) },
                                    label = { Text(anim.displayName) },
                                )
                            }
                        }
                        Text("Banner Background", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(BannerBackgroundPresets, key = { it.name }) { bg ->
                                FilterChip(
                                    selected = draft.bannerBgColorArgb == bg.argb,
                                    onClick = { draft = draft.copy(bannerBgColorArgb = bg.argb) },
                                    label = { Text(bg.name) },
                                )
                            }
                        }
                        OneUiSliderControl(
                            title = "Banner Opacity",
                            valueLabel = "${(draft.bannerTransparency * 100).toInt()}%",
                            value = draft.bannerTransparency,
                            valueRange = 0.25f..1.0f,
                            onValueChange = { draft = draft.copy(bannerTransparency = it) },
                        )
                    }
                    IosRowSeparator(hasIcon = false)
                    IosSwitchRow(
                        title = "Hide Sensitive Content",
                        subtitle = "Mask message body for ${app.appLabel}",
                        checked = draft.hideSensitiveContent,
                        onCheckedChange = { draft = draft.copy(hideSensitiveContent = it) },
                    )
                    IosRowSeparator(hasIcon = false)
                    IosSwitchRow(
                        title = "Prefer Custom Pop-up",
                        subtitle = "Suppress double banner when Do Not Disturb Access is granted",
                        checked = draft.replaceSystemPopup,
                        onCheckedChange = { draft = draft.copy(replaceSystemPopup = it) },
                    )
                    IosRowSeparator(hasIcon = false)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSystemNotificationSettings)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("open_app_system_notif_settings"),
                    ) {
                        Text(
                            text = "Open System Pop-Up Settings for ${app.appLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { onTestAlert(draft) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test App")
                }
                Button(
                    onClick = { onSave(draft) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Save Profile")
                }
            }

            if (otherApps.isNotEmpty()) {
                OutlinedButton(
                    onClick = { showDuplicateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_app_profile_button"),
                ) {
                    Text("Duplicate Profile to Another App")
                }
            }

            if (hasSavedOverride) {
                IosGroupedSection {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onResetToGlobal)
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Reset ${app.appLabel} to Global Defaults",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    if (showDuplicateDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            title = { Text("Duplicate ${app.appLabel}'s Profile") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    otherApps.forEach { target ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDuplicateToApp(draft, target)
                                    showDuplicateDialog = false
                                },
                        ) {
                            Text(
                                text = target.appLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDuplicateDialog = false }) {
                    Text("Close")
                }
            },
        )
    }
}
