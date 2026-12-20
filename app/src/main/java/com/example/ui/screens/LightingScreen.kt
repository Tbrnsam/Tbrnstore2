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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnimationDirection
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.LightingPosition
import com.example.data.model.LightingStyle
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.StackingBehavior
import com.example.ui.TNotFUiState
import com.example.ui.components.ColorModeSegmentedPicker
import com.example.ui.components.ColorPresetStrip
import com.example.ui.components.EdgeLightingCanvas
import com.example.ui.components.InteractivePhonePreview
import com.example.ui.components.IosGroupedSection
import com.example.ui.components.IosLargeHeader
import com.example.ui.components.IosSegmentedControl
import com.example.ui.components.IosSwitch
import com.example.ui.components.OneUiSliderControl
import java.util.Locale

private enum class LightingSection(val label: String) {
    STYLE("Style"),
    COLOR("Color"),
    LAYOUT("Layout"),
    MOTION("Motion"),
}

@Composable
fun LightingScreen(
    state: TNotFUiState,
    previewConfig: ResolvedEdgeConfig,
    onSelectStyle: (LightingStyle) -> Unit,
    onSelectColorMode: (ColorMode) -> Unit,
    onSelectSolidColor: (Long) -> Unit,
    onSelectGradientColors: (Long, Long, Long) -> Unit,
    onSetGradientColorCount: (Int) -> Unit,
    onSetGradientDirection: (GradientDirection) -> Unit,
    onSetAnimationDirection: (AnimationDirection) -> Unit,
    onSetLightingPosition: (LightingPosition) -> Unit,
    onSetStackingBehavior: (StackingBehavior) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetDurationMs: (Int) -> Unit,
    onSetThicknessDp: (Float) -> Unit,
    onSetGlowIntensity: (Float) -> Unit,
    onSetBrightness: (Float) -> Unit,
    onSetTransparency: (Float) -> Unit,
    onSetColorIntensity: (Float) -> Unit,
    onSetScreenMarginDp: (Float) -> Unit,
    onSetCornerRadiusDp: (Float) -> Unit,
    onSetCustomPulseRate: (Float) -> Unit,
    onSetCustomDashRatio: (Float) -> Unit,
    onSetCustomShimmerAmount: (Float) -> Unit,
    onSetShowBriefPopup: (Boolean) -> Unit,
    onTestScreenOn: () -> Unit,
) {
    var activeSection by remember { mutableStateOf(LightingSection.STYLE) }
    var editingGradientSlot by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            IosLargeHeader(
                title = "Lighting",
                subtitle = "${LightingStyle.entries.size} Samsung Edge effects with live tuning",
            )
        }

        // Compact Live Preview Header Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(18.dp),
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
                        previewMode = state.previewMode,
                        sampleTitle = "Messages",
                        sampleMessage = previewConfig.style.displayName,
                        compact = true,
                        modifier = Modifier
                            .width(86.dp)
                            .testTag("lighting_mini_preview"),
                        onTapPreview = onTestScreenOn,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = previewConfig.style.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = previewConfig.style.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .clickable(onClick = onTestScreenOn)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Play Live",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // iOS Segmented Control
        item {
            val sections = LightingSection.entries
            IosSegmentedControl(
                options = sections.map { it.label },
                selectedIndex = sections.indexOf(activeSection),
                onSelect = { activeSection = sections[it] },
                modifier = Modifier.testTag("lighting_segmented_tabs"),
            )
        }

        when (activeSection) {
            LightingSection.STYLE -> {
                item {
                    IosGroupedSection(header = "Edge Effects (${LightingStyle.entries.size})") {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(LightingStyle.entries, key = { it.name }) { style ->
                                    StyleMiniCard(
                                        style = style,
                                        previewConfig = previewConfig.copy(style = style, enabled = true),
                                        selected = previewConfig.style == style,
                                        onClick = { onSelectStyle(style) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = previewConfig.style.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = previewConfig.style.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (previewConfig.style == LightingStyle.CUSTOM_ANIMATION) {
                    item {
                        IosGroupedSection(header = "Custom Animation Builder") {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OneUiSliderControl(
                                    title = "Pulse Rate",
                                    valueLabel = String.format(Locale.US, "%.1f Hz", previewConfig.customPulseRate),
                                    value = previewConfig.customPulseRate,
                                    valueRange = 0.5f..4.0f,
                                    onValueChange = onSetCustomPulseRate,
                                )
                                OneUiSliderControl(
                                    title = "Dash Coverage",
                                    valueLabel = "${(previewConfig.customDashRatio * 100).toInt()}%",
                                    value = previewConfig.customDashRatio,
                                    valueRange = 0.1f..0.85f,
                                    onValueChange = onSetCustomDashRatio,
                                )
                                OneUiSliderControl(
                                    title = "Shimmer Depth",
                                    valueLabel = "${(previewConfig.customShimmerAmount * 100).toInt()}%",
                                    value = previewConfig.customShimmerAmount,
                                    valueRange = 0f..1f,
                                    onValueChange = onSetCustomShimmerAmount,
                                )
                            }
                        }
                    }
                }
            }

            LightingSection.COLOR -> {
                item {
                    IosGroupedSection(header = "Color & Gradient") {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ColorModeSegmentedPicker(
                                selectedMode = previewConfig.colorMode,
                                onSelectMode = onSelectColorMode,
                            )

                            if (previewConfig.colorMode == ColorMode.GRADIENT) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1, 2, 3).forEach { count ->
                                        FilterChip(
                                            selected = previewConfig.gradientColorCount == count,
                                            onClick = { onSetGradientColorCount(count) },
                                            label = { Text("$count Color${if (count > 1) "s" else ""}") },
                                        )
                                    }
                                }
                                Text(
                                    text = "Gradient Direction",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(GradientDirection.entries, key = { it.name }) { dir ->
                                        FilterChip(
                                            selected = previewConfig.gradientDirection == dir,
                                            onClick = { onSetGradientDirection(dir) },
                                            label = { Text(dir.displayName) },
                                        )
                                    }
                                }
                            }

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

                            when (previewConfig.colorMode) {
                                ColorMode.SOLID -> {
                                    com.example.ui.components.RgbColorSliders(
                                        label = "Custom Solid Color",
                                        argb = previewConfig.solidColorArgb,
                                        onColorChange = onSelectSolidColor,
                                    )
                                }
                                ColorMode.GRADIENT -> {
                                    val count = previewConfig.gradientColorCount.coerceIn(1, 3)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = editingGradientSlot == 0,
                                            onClick = { editingGradientSlot = 0 },
                                            label = { Text("Start") },
                                        )
                                        if (count >= 3) {
                                            FilterChip(
                                                selected = editingGradientSlot == 1,
                                                onClick = { editingGradientSlot = 1 },
                                                label = { Text("Mid") },
                                            )
                                        }
                                        if (count >= 2) {
                                            FilterChip(
                                                selected = editingGradientSlot == 2,
                                                onClick = { editingGradientSlot = 2 },
                                                label = { Text("End") },
                                            )
                                        }
                                    }
                                    val safeSlot = when {
                                        count == 1 -> 0
                                        count == 2 && editingGradientSlot == 1 -> 2
                                        else -> editingGradientSlot
                                    }
                                    when (safeSlot) {
                                        0 -> com.example.ui.components.RgbColorSliders("Start Color", previewConfig.gradientStartArgb) {
                                            onSelectGradientColors(it, previewConfig.gradientMidArgb, previewConfig.gradientEndArgb)
                                        }
                                        1 -> com.example.ui.components.RgbColorSliders("Middle Color", previewConfig.gradientMidArgb) {
                                            onSelectGradientColors(previewConfig.gradientStartArgb, it, previewConfig.gradientEndArgb)
                                        }
                                        else -> com.example.ui.components.RgbColorSliders("End Color", previewConfig.gradientEndArgb) {
                                            onSelectGradientColors(previewConfig.gradientStartArgb, previewConfig.gradientMidArgb, it)
                                        }
                                    }
                                }
                                ColorMode.RAINBOW -> {
                                    Text(
                                        text = "Rainbow continuously cycles across the full luminous spectrum.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            OneUiSliderControl(
                                title = "Color Intensity",
                                valueLabel = "${(previewConfig.colorIntensity * 100).toInt()}%",
                                value = previewConfig.colorIntensity,
                                valueRange = 0.25f..1.5f,
                                onValueChange = onSetColorIntensity,
                            )
                            OneUiSliderControl(
                                title = "Transparency",
                                valueLabel = "${(previewConfig.transparency * 100).toInt()}%",
                                value = previewConfig.transparency,
                                valueRange = 0.15f..1.0f,
                                onValueChange = onSetTransparency,
                            )
                        }
                    }
                }
            }

            LightingSection.LAYOUT -> {
                item {
                    IosGroupedSection(header = "Position, Margins & Stacking") {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Lighting Position",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(LightingPosition.entries, key = { it.name }) { pos ->
                                    FilterChip(
                                        selected = previewConfig.lightingPosition == pos,
                                        onClick = { onSetLightingPosition(pos) },
                                        label = { Text(pos.displayName) },
                                    )
                                }
                            }
                            Text(
                                text = "Notification Stacking",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StackingBehavior.entries, key = { it.name }) { behavior ->
                                    FilterChip(
                                        selected = previewConfig.stackingBehavior == behavior,
                                        onClick = { onSetStackingBehavior(behavior) },
                                        label = { Text(behavior.displayName) },
                                    )
                                }
                            }
                            Text(
                                text = previewConfig.stackingBehavior.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OneUiSliderControl(
                                title = "Screen Margin Inset",
                                valueLabel = "${previewConfig.screenMarginDp.toInt()} dp",
                                value = previewConfig.screenMarginDp,
                                valueRange = 0f..24f,
                                onValueChange = onSetScreenMarginDp,
                            )
                            OneUiSliderControl(
                                title = "Screen Corner Radius",
                                valueLabel = "${previewConfig.cornerRadiusDp.toInt()} dp",
                                value = previewConfig.cornerRadiusDp,
                                valueRange = 8f..52f,
                                onValueChange = onSetCornerRadiusDp,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Brief Pop-Up Pill",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = "Floating translucent alert card at top",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IosSwitch(
                                    checked = previewConfig.showBriefPopup,
                                    onCheckedChange = onSetShowBriefPopup,
                                )
                            }
                        }
                    }
                }
            }

            LightingSection.MOTION -> {
                item {
                    IosGroupedSection(header = "Animation & Glow") {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Animation Direction",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnimationDirection.entries, key = { it.name }) { dir ->
                                    FilterChip(
                                        selected = previewConfig.animationDirection == dir,
                                        onClick = { onSetAnimationDirection(dir) },
                                        label = { Text(dir.displayName) },
                                    )
                                }
                            }
                            OneUiSliderControl(
                                title = "Animation Speed",
                                valueLabel = String.format(Locale.US, "%.1fx", previewConfig.speedFactor),
                                value = previewConfig.speedFactor,
                                valueRange = 0.4f..2.5f,
                                onValueChange = onSetSpeed,
                            )
                            OneUiSliderControl(
                                title = "Animation Duration",
                                valueLabel = "${previewConfig.durationMs / 1000}s",
                                value = previewConfig.durationMs / 1000f,
                                valueRange = 2f..15f,
                                steps = 12,
                                onValueChange = { onSetDurationMs((it.toInt().coerceIn(2, 15)) * 1000) },
                            )
                            OneUiSliderControl(
                                title = "Border Thickness",
                                valueLabel = String.format(Locale.US, "%.1f dp", previewConfig.thicknessDp),
                                value = previewConfig.thicknessDp,
                                valueRange = 2f..16f,
                                onValueChange = onSetThicknessDp,
                            )
                            OneUiSliderControl(
                                title = "Glow Radius",
                                valueLabel = "${(previewConfig.glowIntensity * 100).toInt()}%",
                                value = previewConfig.glowIntensity,
                                valueRange = 0.15f..1.0f,
                                onValueChange = onSetGlowIntensity,
                            )
                            OneUiSliderControl(
                                title = "Global Brightness",
                                valueLabel = "${(previewConfig.brightness * 100).toInt()}%",
                                value = previewConfig.brightness,
                                valueRange = 0.25f..1.0f,
                                onValueChange = onSetBrightness,
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun StyleMiniCard(
    style: LightingStyle,
    previewConfig: ResolvedEdgeConfig,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("style_card_${style.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .width(66.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(
                    width = if (selected) 2.2.dp else 0.8.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                ),
        ) {
            EdgeLightingCanvas(
                config = previewConfig.copy(thicknessDp = 3.8f, glowIntensity = 0.9f, screenMarginDp = 0f),
                scaleFactor = 0.56f,
                cornerRadiusScale = 0.4f,
                active = true,
                modifier = Modifier.fillMaxSize(),
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(22.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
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
