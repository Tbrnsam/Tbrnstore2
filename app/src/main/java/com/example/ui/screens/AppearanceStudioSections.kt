package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.GlobalConfigEntity
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerBackgroundPresets
import com.example.data.model.BannerPosition
import com.example.data.model.BannerTextColorPresets
import com.example.data.model.IconAnimation
import com.example.data.model.NotificationPreset
import com.example.data.model.PopupDesign
import com.example.data.model.SystemEventEffect
import com.example.data.model.enumValueOrDefault
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosRowSeparator
import com.example.ui.components.IosSwitchRow
import com.example.ui.components.OneUiSliderControl
import com.example.ui.theme.IosBlueDark
import com.example.ui.theme.IosGreenDark
import com.example.ui.theme.IosOrangeDark
import com.example.ui.theme.IosPinkDark
import com.example.ui.theme.IosPurpleDark
import com.example.wake.SystemDuplicateGuard
import com.example.wake.SystemReadinessState

@Composable
internal fun AppearancePresetsSection(
    global: GlobalConfigEntity,
    onSelectPreset: (NotificationPreset) -> Unit,
    onSelectDesign: (PopupDesign) -> Unit,
    onSelectBannerAnimation: (BannerAnimation) -> Unit,
) {
    val activePreset = enumValueOrDefault(global.appearancePreset, NotificationPreset.CUSTOM_TNOTF)
    val activeDesign = enumValueOrDefault(global.popupDesign, PopupDesign.APP_ICON_FIRST)
    val activeAnim = enumValueOrDefault(global.bannerAnimation, BannerAnimation.APP_ICON_FIRST)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        IosGroupedSection(header = "Phone Brand Presets (11)") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NotificationPreset.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { preset ->
                            val selected = activePreset == preset
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (selected) 1.5.dp else 0.6.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onSelectPreset(preset) }
                                    .testTag("preset_${preset.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(preset.accentColorArgb)),
                                        )
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${preset.popupDesign.displayName} · ${preset.position.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        IosGroupedSection(header = "Popup Designs (9)") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PopupDesign.entries, key = { it.name }) { design ->
                        FilterChip(
                            selected = activeDesign == design,
                            onClick = { onSelectDesign(design) },
                            label = { Text(design.displayName) },
                            modifier = Modifier.testTag("design_${design.name.lowercase()}"),
                        )
                    }
                }
                Text(
                    text = activeDesign.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        IosGroupedSection(header = "Banner Animations (12)") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BannerAnimation.entries, key = { it.name }) { anim ->
                        FilterChip(
                            selected = activeAnim == anim,
                            onClick = { onSelectBannerAnimation(anim) },
                            label = { Text(anim.displayName) },
                            modifier = Modifier.testTag("banner_anim_${anim.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceIconFirstSection(
    global: GlobalConfigEntity,
    onToggleBriefPopup: (Boolean) -> Unit,
    onSetIconSizeDp: (Float) -> Unit,
    onSelectIconAnimation: (IconAnimation) -> Unit,
    onSetInitialDelayMs: (Int) -> Unit,
    onSetExpandSpeedMs: (Int) -> Unit,
    onSetBannerDurationMs: (Int) -> Unit,
    onSelectPosition: (BannerPosition) -> Unit,
) {
    val activeIconAnim = enumValueOrDefault(global.iconAnimation, IconAnimation.SPRING_POP)
    val activePos = enumValueOrDefault(global.bannerPosition, BannerPosition.TOP)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        IosGroupedSection(header = "App Icon First Engine") {
            IosSwitchRow(
                title = "Show Floating Notification Banner",
                subtitle = "Synchronized with edge lighting animation",
                checked = global.showBriefPopup,
                testTag = "appearance_banner_enabled_switch",
                onCheckedChange = onToggleBriefPopup,
            )
            IosRowSeparator(hasIcon = false)
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Icon Entrance Animation",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IconAnimation.entries, key = { it.name }) { anim ->
                        FilterChip(
                            selected = activeIconAnim == anim,
                            onClick = { onSelectIconAnimation(anim) },
                            label = { Text(anim.displayName) },
                        )
                    }
                }
                Text(
                    text = "Banner Position",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BannerPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = activePos == pos,
                            onClick = { onSelectPosition(pos) },
                            label = { Text(pos.displayName) },
                        )
                    }
                }
            }
        }

        IosGroupedSection(header = "Timing & Icon Size") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OneUiSliderControl(
                    title = "Icon Size",
                    valueLabel = "${global.iconSizeDp.toInt()} dp",
                    value = global.iconSizeDp,
                    valueRange = 24f..56f,
                    onValueChange = onSetIconSizeDp,
                )
                OneUiSliderControl(
                    title = "Initial Delay (Before Expand)",
                    valueLabel = "${global.iconInitialDelayMs} ms",
                    value = global.iconInitialDelayMs.toFloat(),
                    valueRange = 150f..2000f,
                    onValueChange = { onSetInitialDelayMs(it.toInt()) },
                )
                OneUiSliderControl(
                    title = "Expansion Speed",
                    valueLabel = "${global.iconExpandSpeedMs} ms",
                    value = global.iconExpandSpeedMs.toFloat(),
                    valueRange = 150f..1200f,
                    onValueChange = { onSetExpandSpeedMs(it.toInt()) },
                )
                OneUiSliderControl(
                    title = "Banner Duration",
                    valueLabel = "${global.bannerDurationMs / 1000}s",
                    value = global.bannerDurationMs / 1000f,
                    valueRange = 2f..15f,
                    steps = 12,
                    onValueChange = { onSetBannerDurationMs(it.toInt().coerceIn(2, 15) * 1000) },
                )
            }
        }
    }
}

@Composable
internal fun AppearanceBannerStyleSection(
    global: GlobalConfigEntity,
    onSetWidthFraction: (Float) -> Unit,
    onSetHeightDp: (Float) -> Unit,
    onSetBgColor: (Long) -> Unit,
    onSetTransparency: (Float) -> Unit,
    onSetCornerRadius: (Float) -> Unit,
    onSetBorderThickness: (Float) -> Unit,
    onSetShadowIntensity: (Float) -> Unit,
    onSetBlurEnabled: (Boolean) -> Unit,
    onSetTextSizeSp: (Float) -> Unit,
    onSetTextColor: (Long) -> Unit,
    onSetShowAppIcon: (Boolean) -> Unit,
    onSetShowAppName: (Boolean) -> Unit,
    onSetShowTitle: (Boolean) -> Unit,
    onSetShowMessage: (Boolean) -> Unit,
    onSetShowTimestamp: (Boolean) -> Unit,
    onSetGroupNotifications: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        IosGroupedSection(header = "Dimensions & Surface") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OneUiSliderControl(
                    title = "Banner Width",
                    valueLabel = "${(global.bannerWidthFraction * 100).toInt()}%",
                    value = global.bannerWidthFraction,
                    valueRange = 0.65f..1.0f,
                    onValueChange = onSetWidthFraction,
                )
                OneUiSliderControl(
                    title = "Banner Height",
                    valueLabel = "${global.bannerHeightDp.toInt()} dp",
                    value = global.bannerHeightDp,
                    valueRange = 48f..120f,
                    onValueChange = onSetHeightDp,
                )
                OneUiSliderControl(
                    title = "Corner Radius",
                    valueLabel = "${global.bannerCornerRadiusDp.toInt()} dp",
                    value = global.bannerCornerRadiusDp,
                    valueRange = 6f..40f,
                    onValueChange = onSetCornerRadius,
                )
                OneUiSliderControl(
                    title = "Border Thickness",
                    valueLabel = "${"%.1f".format(global.bannerBorderThicknessDp)} dp",
                    value = global.bannerBorderThicknessDp,
                    valueRange = 0f..4f,
                    onValueChange = onSetBorderThickness,
                )
                OneUiSliderControl(
                    title = "Shadow Intensity",
                    valueLabel = "${(global.bannerShadowIntensity * 100).toInt()}%",
                    value = global.bannerShadowIntensity,
                    valueRange = 0f..1f,
                    onValueChange = onSetShadowIntensity,
                )
                OneUiSliderControl(
                    title = "Background Opacity",
                    valueLabel = "${(global.bannerTransparency * 100).toInt()}%",
                    value = global.bannerTransparency,
                    valueRange = 0.25f..1.0f,
                    onValueChange = onSetTransparency,
                )
            }
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(
                title = "Background Blur (Android 12+)",
                subtitle = "Soft frosted glass look behind banner",
                checked = global.bannerBlurEnabled,
                onCheckedChange = onSetBlurEnabled,
            )
        }

        IosGroupedSection(header = "Colors & Text") {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Background Color", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(BannerBackgroundPresets, key = { it.name }) { preset ->
                        val selected = global.bannerBgColorArgb == preset.argb
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(preset.argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .clickable { onSetBgColor(preset.argb) },
                        )
                    }
                }
                Text("Text Color", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(BannerTextColorPresets, key = { it.name }) { preset ->
                        val selected = global.bannerTextColorArgb == preset.argb
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(preset.argb))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .clickable { onSetTextColor(preset.argb) },
                        )
                    }
                }
                OneUiSliderControl(
                    title = "Text Size",
                    valueLabel = "${global.bannerTextSizeSp.toInt()} sp",
                    value = global.bannerTextSizeSp,
                    valueRange = 10f..18f,
                    onValueChange = onSetTextSizeSp,
                )
            }
        }

        IosGroupedSection(header = "Banner Elements") {
            IosSwitchRow(title = "Show App Icon", checked = global.showAppIcon, onCheckedChange = onSetShowAppIcon)
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(title = "Show App Name", checked = global.showAppName, onCheckedChange = onSetShowAppName)
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(title = "Show Title", checked = global.showTitle, onCheckedChange = onSetShowTitle)
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(title = "Show Message", checked = global.showMessage, onCheckedChange = onSetShowMessage)
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(title = "Show Timestamp", checked = global.showTimestamp, onCheckedChange = onSetShowTimestamp)
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(
                title = "Group Repeated Alerts",
                subtitle = "Combine bursts from the same app with a counter badge",
                checked = global.groupNotifications,
                onCheckedChange = onSetGroupNotifications,
            )
        }
    }
}

@Composable
internal fun AppearanceEffectsAndPrivacySection(
    global: GlobalConfigEntity,
    readiness: SystemReadinessState,
    onToggleCharging: (Boolean) -> Unit,
    onToggleLowBattery: (Boolean) -> Unit,
    onSetLowBatteryThreshold: (Int) -> Unit,
    onToggleMusicReactive: (Boolean) -> Unit,
    onToggleIncomingCall: (Boolean) -> Unit,
    onToggleBubbles: (Boolean) -> Unit,
    onPreviewEvent: (SystemEventEffect) -> Unit,
    onToggleHideSensitive: (Boolean) -> Unit,
    onToggleIconOnlyPrivacy: (Boolean) -> Unit,
    onToggleHidePreviewsLock: (Boolean) -> Unit,
    onTogglePreventDuplicates: (Boolean) -> Unit,
    onToggleReplaceSystemPopup: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        IosGroupedSection(header = "Smart System Edge Effects") {
            IosSwitchRow(
                icon = Icons.Rounded.BatteryChargingFull,
                iconBackground = IosGreenDark,
                title = "Charging Edge Lighting",
                subtitle = "Animate when power cable connects",
                checked = global.chargingEdgeEnabled,
                onCheckedChange = onToggleCharging,
            )
            IosRowSeparator()
            IosSwitchRow(
                icon = Icons.Rounded.BatteryAlert,
                iconBackground = IosOrangeDark,
                title = "Low-Battery Alert Lighting",
                subtitle = "Pulse when battery drops below ${global.lowBatteryThreshold}%",
                checked = global.lowBatteryEdgeEnabled,
                onCheckedChange = onToggleLowBattery,
            )
            if (global.lowBatteryEdgeEnabled) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    OneUiSliderControl(
                        title = "Low-Battery Threshold",
                        valueLabel = "${global.lowBatteryThreshold}%",
                        value = global.lowBatteryThreshold.toFloat(),
                        valueRange = 5f..40f,
                        onValueChange = { onSetLowBatteryThreshold(it.toInt()) },
                    )
                }
            }
            IosRowSeparator()
            IosSwitchRow(
                icon = Icons.Rounded.MusicNote,
                iconBackground = IosPinkDark,
                title = "Music-Reactive Edge",
                subtitle = "Spectrum wave when media starts playing",
                checked = global.musicReactiveEnabled,
                onCheckedChange = onToggleMusicReactive,
            )
            IosRowSeparator()
            IosSwitchRow(
                icon = Icons.Rounded.Call,
                iconBackground = IosBlueDark,
                title = "Incoming Call Lighting",
                subtitle = "Distinct edge ripple for incoming calls",
                checked = global.incomingCallEdgeEnabled,
                onCheckedChange = onToggleIncomingCall,
            )
            IosRowSeparator()
            IosSwitchRow(
                icon = Icons.Rounded.BubbleChart,
                iconBackground = IosPurpleDark,
                title = "Notification Bubbles",
                subtitle = "Floating ambient orbs around banner pop-up",
                checked = global.notificationBubblesEnabled,
                onCheckedChange = onToggleBubbles,
            )
            IosRowSeparator(hasIcon = false)
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Preview System Event Effects",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SystemEventEffect.entries, key = { it.name }) { effect ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { onPreviewEvent(effect) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(effect.displayName, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        IosGroupedSection(header = "Privacy & Duplicate Prevention") {
            IosSwitchRow(
                title = "Hide Sensitive Content",
                subtitle = "Mask message body in floating banners",
                checked = global.hideSensitiveContent,
                onCheckedChange = onToggleHideSensitive,
            )
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(
                title = "Icon-Only Privacy Mode",
                subtitle = "Keep banner compact to app icon only",
                checked = global.iconOnlyPrivacy,
                onCheckedChange = onToggleIconOnlyPrivacy,
            )
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(
                title = "Hide Previews on Lock Screen",
                subtitle = "Mask notification body while device is locked",
                checked = global.hidePreviewsOnLockScreen,
                onCheckedChange = onToggleHidePreviewsLock,
            )
            IosRowSeparator(hasIcon = false)
            IosSwitchRow(
                title = "Prevent Duplicate Alerts",
                subtitle = "Deduplicate rapid updates & skip redundant shade alerts",
                checked = global.preventSystemDuplicates,
                testTag = "toggle_prevent_duplicates",
                onCheckedChange = onTogglePreventDuplicates,
            )
            IosRowSeparator(hasIcon = false)
            val popupSubtitle = when {
                !global.replaceSystemPopup -> "Hide Android floating pop-ups so only T-NotF shows"
                !readiness.systemHeadsUpEnabled -> "System heads-up pop-ups are already turned off"
                readiness.peekSuppressionActive -> "Active · System pop-ups hidden (calls & sounds kept)"
                !readiness.notificationPolicyAccessGranted -> "Needs Do Not Disturb Access to hide system pop-ups"
                else -> "Ready · Will activate with Edge Lighting"
            }
            IosSwitchRow(
                title = "Hide System Heads-Up Pop-Ups",
                subtitle = popupSubtitle,
                checked = global.replaceSystemPopup,
                testTag = "toggle_replace_system_popup",
                onCheckedChange = onToggleReplaceSystemPopup,
            )
            if (global.replaceSystemPopup && !readiness.notificationPolicyAccessGranted && readiness.systemHeadsUpEnabled) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onOpenDndSettings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_dnd_policy_button"),
                    ) {
                        Text("Grant Do Not Disturb Access")
                    }
                    Text(
                        text = SystemDuplicateGuard.oemPopupGuidance(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = SystemDuplicateGuard.oemPopupGuidance(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}
