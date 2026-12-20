package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationPreset
import com.example.data.model.PreviewMode
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.SystemEventEffect
import com.example.ui.TNotFUiState
import com.example.ui.TNotFViewModel
import com.example.ui.components.InteractivePhonePreview
import com.example.ui.components.IosSegmentedControl

/**
 * Dedicated Notification Appearance Studio overlay screen.
 * Keeps the 5-tab navigation intact while providing full live editing for:
 * - 11 phone-brand inspired notification presets
 * - Signature App Icon First 3-stage animation timing & motion
 * - 9 popup designs, 12 animations, geometry, colors, blur & text visibility
 * - Advanced Edge Mask-inspired effects (Charging, Low Battery, Music, Calls) & Privacy
 */
@Composable
fun AppearanceStudioScreen(
    state: TNotFUiState,
    previewConfig: ResolvedEdgeConfig,
    appIcon: ImageBitmap?,
    viewModel: TNotFViewModel,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedSegment by remember { mutableIntStateOf(0) }
    var replayTrigger by remember { mutableLongStateOf(1L) }
    val segments = listOf("Presets", "Icon First", "Banner", "Effects")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // iOS-style Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("appearance_studio_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back",
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text("Back", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Appearance Studio",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = { viewModel.resetAppearanceDefaults() },
                modifier = Modifier.testTag("appearance_studio_reset_button"),
            ) {
                Text("Reset", color = MaterialTheme.colorScheme.error)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live Preview Hero Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    InteractivePhonePreview(
                        config = previewConfig,
                        previewMode = PreviewMode.LOCK_SCREEN,
                        appIcon = appIcon,
                        sampleTitle = "Messages",
                        sampleMessage = "Your App Icon First banner is live",
                        compact = true,
                        replayTrigger = replayTrigger,
                        groupCount = if (state.globalConfig.groupNotifications) 2 else 1,
                        modifier = Modifier
                            .width(126.dp)
                            .testTag("appearance_live_phone_preview"),
                        onTapPreview = { replayTrigger += 1L },
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = previewConfig.appearance.preset.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "${previewConfig.appearance.popupDesign.displayName} · ${previewConfig.appearance.bannerAnimation.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                        Button(
                            onClick = { replayTrigger += 1L },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("replay_icon_first_button"),
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Replay Sequence", maxLines = 1)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.triggerScreenOnAlert(
                                        title = "T-NotF Studio",
                                        message = "Live ${previewConfig.appearance.preset.displayName} preview",
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("appearance_test_screen_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = { viewModel.triggerSystemOverlayTest() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("appearance_test_overlay_button"),
                            ) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Segmented Studio Switcher
            IosSegmentedControl(
                options = segments,
                selectedIndex = selectedSegment,
                onSelect = { selectedSegment = it },
                modifier = Modifier.testTag("appearance_studio_tabs"),
            )

            when (selectedSegment) {
                0 -> AppearancePresetsSection(
                    global = state.globalConfig,
                    onSelectPreset = { preset: NotificationPreset ->
                        viewModel.applyNotificationPreset(preset)
                        replayTrigger += 1L
                    },
                    onSelectDesign = {
                        viewModel.setPopupDesign(it)
                        replayTrigger += 1L
                    },
                    onSelectBannerAnimation = {
                        viewModel.setBannerAnimation(it)
                        replayTrigger += 1L
                    },
                )
                1 -> AppearanceIconFirstSection(
                    global = state.globalConfig,
                    onToggleBriefPopup = viewModel::setShowBriefPopup,
                    onSetIconSizeDp = viewModel::setIconSizeDp,
                    onSelectIconAnimation = {
                        viewModel.setIconAnimation(it)
                        replayTrigger += 1L
                    },
                    onSetInitialDelayMs = {
                        viewModel.setIconInitialDelayMs(it)
                        replayTrigger += 1L
                    },
                    onSetExpandSpeedMs = {
                        viewModel.setIconExpandSpeedMs(it)
                        replayTrigger += 1L
                    },
                    onSetBannerDurationMs = viewModel::setBannerDurationMs,
                    onSelectPosition = {
                        viewModel.setBannerPosition(it)
                        replayTrigger += 1L
                    },
                )
                2 -> AppearanceBannerStyleSection(
                    global = state.globalConfig,
                    onSetWidthFraction = viewModel::setBannerWidthFraction,
                    onSetHeightDp = viewModel::setBannerHeightDp,
                    onSetBgColor = viewModel::setBannerBgColor,
                    onSetTransparency = viewModel::setBannerTransparency,
                    onSetCornerRadius = viewModel::setBannerCornerRadiusDp,
                    onSetBorderThickness = viewModel::setBannerBorderThicknessDp,
                    onSetShadowIntensity = viewModel::setBannerShadowIntensity,
                    onSetBlurEnabled = viewModel::setBannerBlurEnabled,
                    onSetTextSizeSp = viewModel::setBannerTextSizeSp,
                    onSetTextColor = viewModel::setBannerTextColor,
                    onSetShowAppIcon = viewModel::setShowAppIcon,
                    onSetShowAppName = viewModel::setShowAppName,
                    onSetShowTitle = viewModel::setShowTitle,
                    onSetShowMessage = viewModel::setShowMessage,
                    onSetShowTimestamp = viewModel::setShowTimestamp,
                    onSetGroupNotifications = viewModel::setGroupNotifications,
                )
                3 -> AppearanceEffectsAndPrivacySection(
                    global = state.globalConfig,
                    readiness = state.readiness,
                    onToggleCharging = viewModel::setChargingEdgeEnabled,
                    onToggleLowBattery = viewModel::setLowBatteryEdgeEnabled,
                    onSetLowBatteryThreshold = viewModel::setLowBatteryThreshold,
                    onToggleMusicReactive = viewModel::setMusicReactiveEnabled,
                    onToggleIncomingCall = viewModel::setIncomingCallEdgeEnabled,
                    onToggleBubbles = viewModel::setNotificationBubblesEnabled,
                    onPreviewEvent = { effect: SystemEventEffect ->
                        viewModel.triggerSystemEventPreview(effect)
                    },
                    onToggleHideSensitive = viewModel::setHideSensitiveContent,
                    onToggleIconOnlyPrivacy = viewModel::setIconOnlyPrivacy,
                    onToggleHidePreviewsLock = viewModel::setHidePreviewsOnLockScreen,
                    onTogglePreventDuplicates = viewModel::setPreventSystemDuplicates,
                    onToggleReplaceSystemPopup = viewModel::setReplaceSystemPopup,
                    onOpenDndSettings = viewModel::openDndPolicySettings,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
