package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ColorMode
import com.example.data.model.LightingStyle
import com.example.data.model.PreviewMode
import com.example.data.model.ResolvedEdgeConfig
import com.example.ui.TNotFUiState
import com.example.ui.components.ColorPresetStrip
import com.example.ui.components.EdgeLightingCanvas
import com.example.ui.components.InteractivePhonePreview
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosLargeHeader
import com.example.ui.components.IosSegmentedControl

@Composable
fun PreviewScreen(
    state: TNotFUiState,
    previewConfig: ResolvedEdgeConfig,
    onSetPreviewMode: (PreviewMode) -> Unit,
    onSelectStyle: (LightingStyle) -> Unit,
    onSelectSolidColor: (Long) -> Unit,
    onSelectGradientColors: (Long, Long, Long) -> Unit,
    onTestScreenOn: () -> Unit,
    onTestOverlay: () -> Unit,
    onTestWakeScreen: () -> Unit,
    onStartDelayedWakeTest: () -> Unit,
    onCancelDelayedWakeTest: () -> Unit,
) {
    val modes = PreviewMode.entries

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            IosLargeHeader(
                title = "Preview",
                subtitle = "${previewConfig.style.displayName} · ${previewConfig.colorMode.displayName} · ${previewConfig.durationMs / 1000}s",
            )
        }

        // Mode Switcher
        item {
            IosSegmentedControl(
                options = modes.map {
                    when (it) {
                        PreviewMode.SCREEN_OFF -> "Always On"
                        PreviewMode.LOCK_SCREEN -> "Lock Screen"
                        PreviewMode.HOME_SCREEN -> "Screen On"
                    }
                },
                selectedIndex = modes.indexOf(state.previewMode).coerceAtLeast(0),
                onSelect = { idx -> onSetPreviewMode(modes[idx]) },
                modifier = Modifier.testTag("preview_mode_segmented"),
            )
        }

        // Centerpiece iPhone Preview Stage
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    InteractivePhonePreview(
                        config = previewConfig,
                        previewMode = state.previewMode,
                        sampleTitle = "Messages",
                        sampleMessage = "${previewConfig.style.displayName} · ${previewConfig.lightingPosition.displayName}",
                        compact = false,
                        modifier = Modifier
                            .width(226.dp)
                            .testTag("studio_phone_preview"),
                        onTapPreview = onTestScreenOn,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onTestScreenOn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_play_fullscreen_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Over Screen", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = onTestOverlay,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_system_overlay_button"),
                        ) {
                            Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("System Overlay", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onTestWakeScreen,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_wake_demo_button"),
                        ) {
                            Icon(Icons.Rounded.ScreenLockPortrait, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Wake Demo", maxLines = 1)
                        }
                        if (state.countdownSecondsLeft != null) {
                            Button(
                                onClick = onCancelDelayedWakeTest,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Cancel (${state.countdownSecondsLeft}s)", maxLines = 1)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onStartDelayedWakeTest,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("5s Lock Test", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Quick Effect Switcher
        item {
            IosGroupedSection(header = "Quick Switch Style") {
                LazyRow(
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(LightingStyle.entries, key = { it.name }) { style ->
                        val selected = previewConfig.style == style
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(66.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectStyle(style) }
                                .padding(vertical = 2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black)
                                    .border(
                                        width = if (selected) 2.dp else 0.7.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                EdgeLightingCanvas(
                                    config = previewConfig.copy(style = style, thicknessDp = 3.5f, glowIntensity = 0.85f, screenMarginDp = 0f, enabled = true),
                                    scaleFactor = 0.5f,
                                    cornerRadiusScale = 0.36f,
                                    active = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Quick Palette Strip
        if (previewConfig.colorMode != ColorMode.RAINBOW) {
            item {
                IosGroupedSection(header = "Quick Switch Color") {
                    Box(modifier = Modifier.padding(14.dp)) {
                        ColorPresetStrip(
                            colorMode = previewConfig.colorMode,
                            solidColorArgb = previewConfig.solidColorArgb,
                            gradientStartArgb = previewConfig.gradientStartArgb,
                            gradientEndArgb = previewConfig.gradientEndArgb,
                            onSelectSolid = onSelectSolidColor,
                            onSelectGradient = { start, end ->
                                onSelectGradientColors(start, previewConfig.gradientMidArgb, end)
                            },
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
