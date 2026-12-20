package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap

enum class LightingStyle(val displayName: String, val description: String) {
    SAMSUNG_BASIC("Samsung Basic", "Signature One UI soft luminous edge glow"),
    RAINBOW_FLOW("Rainbow Flow", "Continuous fluid spectrum sweeping every bezel"),
    NEON_PULSE("Neon Pulse", "High-contrast rhythmic electric heartbeat border"),
    COMET_TRAIL("Comet Trail", "Twin radiant comets racing with tapered glowing tails"),
    AURORA("Aurora", "Organic northern-lights ribbons drifting around the frame"),
    GALAXY("Galaxy", "Deep cosmic indigo nebula shimmer with orbiting highlights"),
    DUAL_COLOR_WAVE("Dual Color Wave", "Opposing sine waves undulating down left & right edges"),
    TRIPLE_GRADIENT("Triple Gradient", "Lush three-stop gradient rotating seamlessly"),
    FIREFLY("Firefly", "Warm wandering luminous fireflies fading along edges"),
    SPARKLE("Sparkle", "Crisp multi-point diamond glints shimmering continuously"),
    WATERFALL("Waterfall", "Cascading vertical light curtains pouring down both sides"),
    ELECTRIC_GLOW("Electric Glow", "Crackling micro-arc plasma filaments pulsing on the border"),
    BREATHING_LIGHT("Breathing Light", "Calm slow sinusoidal inhale/exhale ambient halo"),
    SPECTRUM("Spectrum", "Segmented equalizer-style luminous frequency bars on edges"),
    ROTATING_GRADIENT("Rotating Gradient", "Smooth 360-degree sweep gradient revolving around screen"),
    METEOR("Meteor", "Fast diagonal shooting streaks with incandescent heads"),
    LIQUID_FLOW("Liquid Flow", "Silky viscous color blobs sliding smoothly around corners"),
    CRYSTAL_GLOW("Crystal Glow", "Sharp faceted prism reflections gliding along frame edges"),
    STARLIGHT("Starlight", "Deep-sky twinkling constellation clusters framing screen"),
    CUSTOM_ANIMATION("Custom Animation", "Tune pulse cadence, dash ratio & shimmer manually"),
}

fun resolveLightingStyle(name: String): LightingStyle {
    LightingStyle.entries.firstOrNull { it.name == name }?.let { return it }
    // Preserve upgrades from v1 saved style names
    return when (name) {
        "GLOW" -> LightingStyle.SAMSUNG_BASIC
        "WAVE" -> LightingStyle.DUAL_COLOR_WAVE
        "BUBBLE" -> LightingStyle.LIQUID_FLOW
        "MULTICOLOR" -> LightingStyle.COMET_TRAIL
        "ECLIPSE" -> LightingStyle.GALAXY
        "PULSE" -> LightingStyle.NEON_PULSE
        "SPOTLIGHT" -> LightingStyle.AURORA
        "GLITTER" -> LightingStyle.SPARKLE
        "HEART" -> LightingStyle.BREATHING_LIGHT
        "RIBBON" -> LightingStyle.ROTATING_GRADIENT
        else -> LightingStyle.SAMSUNG_BASIC
    }
}

enum class ColorMode(val displayName: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    RAINBOW("Rainbow"),
}

enum class GradientDirection(val displayName: String) {
    CLOCKWISE("Sweep"),
    HORIZONTAL("Horizontal"),
    VERTICAL("Vertical"),
    DIAGONAL("Diagonal"),
    RADIAL("Radial"),
}

enum class AnimationDirection(val displayName: String) {
    CLOCKWISE("Clockwise"),
    COUNTER_CLOCKWISE("Counter"),
    SYMMETRIC("Symmetric"),
    TOP_TO_BOTTOM("Top→Down"),
}

enum class LightingPosition(val displayName: String) {
    FULL_BORDER("Full Border"),
    TOP_ONLY("Top Edge"),
    SIDES_ONLY("Sides Only"),
    TOP_AND_SIDES("Top & Sides"),
    CAMERA_NOTCH("Camera Cutout"),
}

enum class StackingBehavior(val displayName: String, val description: String) {
    REPLACE("Replace", "Immediately swap to the latest notification's color"),
    QUEUE("Queue", "Play each notification's lighting sequentially"),
    PULSE_MULTI("Pulse Multi", "Blend brightness burst when multiple alerts arrive"),
}

enum class LockScreenBehavior(val displayName: String, val description: String) {
    SHOW_OVER_LOCK_SCREEN(
        "Show over lock screen",
        "Display glowing animation and brief notification card over lock screen",
    ),
    ICON_ONLY_ON_LOCK(
        "Icon & glow only",
        "Hide message previews on lock screen for privacy",
    ),
    UNLOCKED_ONLY(
        "Unlocked only",
        "Show edge lighting only when the device is already unlocked",
    ),
    NOTIFICATION_ONLY(
        "Notification only",
        "Post a standard alert notification without launching the wake screen",
    ),
}

enum class SoundEffect(val displayName: String, val description: String) {
    SILENT("Silent", "Visual lighting only"),
    CHIME("Chime", "Warm soft single chime"),
    CRYSTAL("Crystal", "Bright high-clarity ping"),
    PULSE_TONE("Pulse", "Modern dual-note electronic tap"),
    SYSTEM_DEFAULT("System default", "Uses your device notification tone"),
}

enum class ThemePreference(val displayName: String) {
    DARK("OLED Dark"),
    LIGHT("One UI Light"),
    SYSTEM("System"),
}

enum class PreviewMode(val displayName: String) {
    SCREEN_OFF("Always On"),
    LOCK_SCREEN("Lock Screen"),
    HOME_SCREEN("Screen On"),
}

enum class WakeResultStatus(val displayName: String) {
    SHOWN_IN_APP("Shown immediately over screen"),
    OVERLAY_SHOWN("Shown via system overlay"),
    FULL_SCREEN_INTENT_SENT("Wake screen intent sent"),
    DIRECT_WAKE_LAUNCHED("Edge wake display launched"),
    FALLBACK_NOTIFICATION_ONLY("Posted as standard notification"),
    SKIPPED_DISABLED("Edge lighting or wake disabled"),
    SKIPPED_DUPLICATE("Duplicate notification ignored"),
    SKIPPED_LOCKED_POLICY("Skipped due to lock-screen setting"),
    LIMITATION_NO_FSI_PERMISSION("Limited: full-screen intent permission off"),
    LIMITATION_NO_OVERLAY_PERMISSION("Limited: overlay permission off"),
    LIMITATION_NO_NOTIF_PERMISSION("Limited: notifications permission off"),
}

data class ResolvedEdgeConfig(
    val packageName: String,
    val appLabel: String,
    val isCustomOverride: Boolean,
    val enabled: Boolean,
    val style: LightingStyle,
    val colorMode: ColorMode,
    val solidColorArgb: Long,
    val gradientStartArgb: Long,
    val gradientMidArgb: Long,
    val gradientEndArgb: Long,
    val gradientColorCount: Int,
    val speedFactor: Float,
    val durationMs: Int,
    val thicknessDp: Float,
    val glowIntensity: Float,
    val brightness: Float,
    val transparency: Float,
    val colorIntensity: Float,
    val gradientDirection: GradientDirection,
    val animationDirection: AnimationDirection,
    val screenMarginDp: Float,
    val lightingPosition: LightingPosition,
    val stackingBehavior: StackingBehavior,
    val screenWakeEnabled: Boolean,
    val lockScreenBehavior: LockScreenBehavior,
    val soundEffect: SoundEffect,
    val showBriefPopup: Boolean,
    val vibrateEnabled: Boolean,
    val cornerRadiusDp: Float,
    val customPulseRate: Float = 1.6f,
    val customDashRatio: Float = 0.35f,
    val customShimmerAmount: Float = 0.55f,
    val appearance: ResolvedAppearanceConfig = ResolvedAppearanceConfig(),
    val isExcluded: Boolean = false,
) {
    fun resolvedColorArgbs(): List<Long> = when (colorMode) {
        ColorMode.SOLID -> listOf(solidColorArgb, solidColorArgb)
        ColorMode.GRADIENT -> when (gradientColorCount.coerceIn(1, 3)) {
            1 -> listOf(gradientStartArgb, gradientStartArgb)
            2 -> listOf(gradientStartArgb, gradientEndArgb)
            else -> listOf(gradientStartArgb, gradientMidArgb, gradientEndArgb)
        }
        ColorMode.RAINBOW -> RainbowSpectrumArgbs
    }

    fun resolvedColors(): List<Color> = resolvedColorArgbs().map { Color(it).applyIntensity(colorIntensity) }

    fun primaryColor(): Color = Color(resolvedColorArgbs().first()).applyIntensity(colorIntensity)

    fun secondaryColor(): Color = Color(resolvedColorArgbs().last()).applyIntensity(colorIntensity)

    private fun Color.applyIntensity(intensity: Float): Color {
        val factor = intensity.coerceIn(0.25f, 1.5f)
        if (factor == 1f) return this
        val r = (red * factor).coerceIn(0f, 1f)
        val g = (green * factor).coerceIn(0f, 1f)
        val b = (blue * factor).coerceIn(0f, 1f)
        return copy(red = r, green = g, blue = b)
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String,
    val icon: ImageBitmap?,
    val isSelf: Boolean = false,
)

data class ColorPreset(val name: String, val argb: Long)

data class GradientPreset(
    val name: String,
    val startArgb: Long,
    val midArgb: Long,
    val endArgb: Long,
)

val SolidColorPresets = listOf(
    ColorPreset("Galaxy Blue", 0xFF3E91FF),
    ColorPreset("Electric Cyan", 0xFF00E5FF),
    ColorPreset("Prism Violet", 0xFF9C6BFF),
    ColorPreset("Neon Rose", 0xFFFF4DA6),
    ColorPreset("Coral Pulse", 0xFFFF5C77),
    ColorPreset("Solar Amber", 0xFFFFB020),
    ColorPreset("Mint Emerald", 0xFF28D17C),
    ColorPreset("Arctic White", 0xFFF2F6FF),
    ColorPreset("Lime Flash", 0xFFA3FF12),
    ColorPreset("Deep Indigo", 0xFF536DFE),
)

val GradientPresets = listOf(
    GradientPreset("One UI Aurora", 0xFF3E91FF, 0xFF6B5BFF, 0xFF00E5FF),
    GradientPreset("Cyber Orchid", 0xFF8E54FF, 0xFFD946EF, 0xFFFF4DA6),
    GradientPreset("Sunset Flare", 0xFFFF7A18, 0xFFFF4E50, 0xFFFF2E93),
    GradientPreset("Emerald Wave", 0xFF00E5A0, 0xFF00C2D1, 0xFF0099FF),
    GradientPreset("Hyper Gold", 0xFFFFD60A, 0xFFFF9F1C, 0xFFFF5D35),
    GradientPreset("Cosmic Mist", 0xFF4FACFE, 0xFF8E7CFF, 0xFFA18CD1),
)

val RainbowSpectrumArgbs = listOf(
    0xFF3E91FFL,
    0xFF00E5FFL,
    0xFF28D17CL,
    0xFFFFD60AL,
    0xFFFF6B35L,
    0xFFFF4DA6L,
    0xFF9C6BFFL,
    0xFF3E91FFL,
)

val RainbowSpectrum = RainbowSpectrumArgbs.map { Color(it) }

inline fun <reified T : Enum<T>> enumValueOrDefault(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
