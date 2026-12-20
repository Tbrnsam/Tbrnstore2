package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BannerAnimation
import com.example.data.model.IconAnimation
import com.example.data.model.PopupDesign
import com.example.data.model.ResolvedAppearanceConfig
import com.example.data.model.ResolvedEdgeConfig
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3-stage state machine for the signature App Icon First notification sequence.
 */
enum class IconFirstStage {
    ICON_ONLY,
    EXPANDED,
}

/**
 * Universal Compose notification banner supporting:
 * - Signature APP ICON FIRST 3-stage animation sequence
 * - All 11 phone-brand presets & 9 Edge Mask-inspired popup designs
 * - All 12 entrance/exit animations & 6 icon animations
 * - Floating halo notification bubbles
 * - Privacy masking, dynamic grouping badge, and blur-backed frosted glass
 */
@Composable
fun AnimatedNotificationBanner(
    config: ResolvedEdgeConfig,
    title: String,
    message: String,
    appIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
    timestamp: String = "now",
    groupCount: Int = 1,
    compact: Boolean = false,
    isOnLockScreen: Boolean = false,
    replayTrigger: Long = 0L,
    onTap: (() -> Unit)? = null,
) {
    val ap = config.appearance
    val accent = config.primaryColor()
    val secondary = config.secondaryColor()

    // Privacy resolution
    val hideBody = ap.hideSensitiveContent || (isOnLockScreen && ap.hidePreviewsOnLockScreen)
    val iconOnly = ap.iconOnlyPrivacy
    val displayTitle = when {
        !ap.showTitle -> ""
        hideBody -> config.appLabel
        else -> title.ifBlank { config.appLabel }
    }
    val displayMessage = when {
        !ap.showMessage -> ""
        hideBody -> "Notification hidden for privacy"
        groupCount > 1 && ap.groupNotifications -> "$groupCount new notifications · $message"
        else -> message
    }

    val isIconFirst = ap.bannerAnimation == BannerAnimation.APP_ICON_FIRST ||
        ap.popupDesign == PopupDesign.APP_ICON_FIRST ||
        ap.bannerAnimation == BannerAnimation.EXPAND

    var stage by remember(replayTrigger, ap.bannerAnimation, ap.popupDesign) {
        mutableStateOf(if (isIconFirst && !iconOnly) IconFirstStage.ICON_ONLY else IconFirstStage.EXPANDED)
    }

    val iconScale = remember(replayTrigger) { Animatable(0.2f) }
    val iconRotation = remember(replayTrigger) { Animatable(if (ap.iconAnimation == IconAnimation.SPIN_IN) -180f else 0f) }
    val iconOffsetY = remember(replayTrigger) { Animatable(if (ap.iconAnimation == IconAnimation.DROP_IN) -36f else 0f) }
    val cardAlpha = remember(replayTrigger) { Animatable(0f) }
    val cardScale = remember(replayTrigger) { Animatable(0.88f) }
    val cardOffsetY = remember(replayTrigger) { Animatable(0f) }

    LaunchedEffect(replayTrigger, ap.bannerAnimation, ap.iconAnimation, ap.popupDesign, iconOnly) {
        iconScale.snapTo(0.2f)
        iconRotation.snapTo(if (ap.iconAnimation == IconAnimation.SPIN_IN) -180f else 0f)
        iconOffsetY.snapTo(if (ap.iconAnimation == IconAnimation.DROP_IN) -36f else 0f)

        // Stage 1: Icon arrives
        when (ap.iconAnimation) {
            IconAnimation.SPRING_POP -> iconScale.animateTo(
                1f,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
            )
            IconAnimation.SPIN_IN -> {
                iconScale.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
                iconRotation.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
            }
            IconAnimation.DROP_IN -> {
                iconOffsetY.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium))
                iconScale.animateTo(1f, tween(240))
            }
            IconAnimation.SCALE_FADE,
            IconAnimation.PULSE_GLOW,
            IconAnimation.RIPPLE,
            -> iconScale.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
        }

        // Card entrance animation
        cardAlpha.snapTo(if (ap.bannerAnimation == BannerAnimation.FADE_IN) 0f else 1f)
        cardScale.snapTo(
            when (ap.bannerAnimation) {
                BannerAnimation.SMOOTH_SCALE, BannerAnimation.SAMSUNG_POPUP -> 0.80f
                BannerAnimation.BOUNCE -> 0.72f
                BannerAnimation.GLASS_REVEAL -> 0.94f
                else -> 1f
            }
        )
        cardOffsetY.snapTo(
            when (ap.bannerAnimation) {
                BannerAnimation.SLIDE_DOWN, BannerAnimation.IOS_BANNER -> -42f
                BannerAnimation.SLIDE_UP -> 42f
                BannerAnimation.FLOATING_CARD -> 18f
                else -> 0f
            }
        )

        if (isIconFirst && !iconOnly) {
            stage = IconFirstStage.ICON_ONLY
            delay(ap.iconInitialDelayMs.toLong().coerceIn(150L, 2000L))
            stage = IconFirstStage.EXPANDED
        } else {
            stage = if (iconOnly) IconFirstStage.ICON_ONLY else IconFirstStage.EXPANDED
        }

        // Complete banner transform
        cardAlpha.animateTo(1f, tween(ap.iconExpandSpeedMs.coerceIn(150, 900)))
        when (ap.bannerAnimation) {
            BannerAnimation.BOUNCE -> cardScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow))
            BannerAnimation.IOS_BANNER,
            BannerAnimation.SLIDE_DOWN,
            BannerAnimation.SLIDE_UP,
            BannerAnimation.FLOATING_CARD,
            -> cardOffsetY.animateTo(0f, spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow))
            else -> cardScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    val expansionProgress by animateFloatAsState(
        targetValue = if (stage == IconFirstStage.EXPANDED && !iconOnly) 1f else 0f,
        animationSpec = tween(
            durationMillis = ap.iconExpandSpeedMs.coerceIn(150, 1200),
            easing = FastOutSlowInEasing,
        ),
        label = "banner_expansion",
    )

    val sizeScale = if (compact) 0.56f else 1f
    val cornerRadius: Dp = (ap.cornerRadiusDp * sizeScale).dp
    val iconSize: Dp = (ap.iconSizeDp * sizeScale).dp
    val borderWidth: Dp = (ap.borderThicknessDp * (if (compact) 0.7f else 1f)).dp
    val minHeight: Dp = (ap.heightDp * sizeScale).dp
    val shadowElev: Dp = (ap.shadowIntensity * (if (compact) 6f else 16f)).dp

    val infiniteTransition = rememberInfiniteTransition(label = "popup_ambient")
    val bubblePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bubble_phase",
    )
    val ripplePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple_phase",
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // Optional subtle floating notification bubbles around banner
        if (ap.notificationBubblesEnabled && !compact) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(ap.widthFraction)
                    .height(minHeight + 28.dp),
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                for (i in 0 until 6) {
                    val angle = bubblePhase + i * 1.047f
                    val rx = size.width * 0.44f
                    val ry = size.height * 0.46f
                    val bx = cx + cos(angle).toFloat() * rx
                    val by = cy + sin(angle * 1.2f).toFloat() * ry
                    val r = (3.5f + (i % 3) * 2.2f) * density
                    val bubbleColor = if (i % 2 == 0) accent else secondary
                    drawCircle(
                        color = bubbleColor.copy(alpha = 0.28f),
                        radius = r,
                        center = Offset(bx, by),
                    )
                }
            }
        }

        // Card container
        val widthModifier = if (stage == IconFirstStage.EXPANDED && !iconOnly) {
            Modifier.fillMaxWidth(ap.widthFraction)
        } else {
            Modifier.widthIn(min = iconSize + (if (compact) 14.dp else 22.dp))
        }

        val bgBrush = resolveCardBackground(ap, accent, secondary)
        val borderBrush = resolveCardBorder(ap, accent, secondary)
        val isLedDesign = ap.popupDesign == PopupDesign.LED

        Box(
            modifier = widthModifier
                .offset(y = (cardOffsetY.value * sizeScale).dp)
                .scale(cardScale.value)
                .alpha(cardAlpha.value.coerceIn(0.05f, 1f))
                .shadow(
                    elevation = shadowElev,
                    shape = RoundedCornerShape(cornerRadius),
                    ambientColor = accent.copy(alpha = ap.shadowIntensity * 0.55f),
                    spotColor = accent.copy(alpha = ap.shadowIntensity * 0.7f),
                )
                .clip(RoundedCornerShape(cornerRadius))
                .then(
                    if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier
                ),
        ) {
            // Optional blurred glass backdrop layer
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bgBrush)
                    .then(
                        if (ap.blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(10.dp)
                        } else {
                            Modifier
                        }
                    ),
            )

            // Crisp border rim (or dashed LED rim)
            if (isLedDesign) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawRoundRect(
                        color = accent,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius.toPx()),
                        style = Stroke(
                            width = borderWidth.toPx().coerceAtLeast(1.8f),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), ripplePhase * 22f),
                        ),
                    )
                }
            } else if (ap.borderThicknessDp > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .border(borderWidth, borderBrush, RoundedCornerShape(cornerRadius)),
                )
            }

            // Content row
            Row(
                modifier = Modifier
                    .padding(
                        horizontal = if (compact) 7.dp else 13.dp,
                        vertical = if (compact) 6.dp else 10.dp,
                    )
                    .widthIn(min = iconSize),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                // App Icon with configurable entrance animation + pulse/ripple ring
                if (ap.showAppIcon || iconOnly) {
                    Box(
                        modifier = Modifier
                            .size(iconSize)
                            .offset(y = (iconOffsetY.value * sizeScale).dp)
                            .scale(iconScale.value)
                            .rotate(iconRotation.value),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ap.iconAnimation == IconAnimation.RIPPLE || ap.iconAnimation == IconAnimation.PULSE_GLOW) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scale(1f + ripplePhase * 0.35f)
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.5.dp,
                                        color = accent.copy(alpha = (1f - ripplePhase) * 0.7f),
                                        shape = CircleShape,
                                    ),
                            )
                        }
                        if (appIcon != null) {
                            Image(
                                bitmap = appIcon,
                                contentDescription = config.appLabel,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape((ap.iconSizeDp * 0.24f * sizeScale).dp))
                                    .border(
                                        width = if (compact) 0.7.dp else 1.dp,
                                        color = accent.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape((ap.iconSizeDp * 0.24f * sizeScale).dp),
                                    ),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape((ap.iconSizeDp * 0.24f * sizeScale).dp))
                                    .background(accent.copy(alpha = 0.26f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = config.appLabel,
                                    tint = accent,
                                    modifier = Modifier.size(iconSize * 0.56f),
                                )
                            }
                        }
                    }
                }

                // Expanding content section
                if (expansionProgress > 0.04f && !iconOnly) {
                    Spacer(modifier = Modifier.width((if (compact) 6.dp else 11.dp) * expansionProgress))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = true)
                            .alpha(expansionProgress),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val headerLabel = buildString {
                                if (ap.showAppName) append(config.appLabel)
                                if (ap.showTitle && displayTitle.isNotBlank() && displayTitle != config.appLabel) {
                                    if (isNotEmpty()) append(" · ")
                                    append(displayTitle)
                                }
                            }.ifBlank { displayTitle }

                            Text(
                                text = headerLabel.ifBlank { config.appLabel },
                                color = ap.textColor(),
                                fontSize = ((ap.textSizeSp) * (if (compact) 0.58f else 1f)).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (ap.showTimestamp && !compact) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = timestamp,
                                    color = ap.textColor().copy(alpha = 0.58f),
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (displayMessage.isNotBlank()) {
                            Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))
                            Text(
                                text = displayMessage,
                                color = ap.textColor().copy(alpha = 0.78f),
                                fontSize = ((ap.textSizeSp - 1.5f).coerceAtLeast(9f) * (if (compact) 0.58f else 1f)).sp,
                                maxLines = if (compact) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveCardBackground(
    ap: ResolvedAppearanceConfig,
    accent: Color,
    secondary: Color,
): Brush = when (ap.popupDesign) {
    PopupDesign.COLORFUL -> Brush.horizontalGradient(
        listOf(
            accent.copy(alpha = (ap.transparency * 0.85f).coerceIn(0.45f, 0.96f)),
            secondary.copy(alpha = (ap.transparency * 0.80f).coerceIn(0.45f, 0.96f)),
        )
    )
    PopupDesign.GLASS -> Brush.verticalGradient(
        listOf(
            Color(ap.backgroundColorArgb).copy(alpha = (ap.transparency * 0.78f).coerceIn(0.40f, 0.90f)),
            Color(ap.backgroundColorArgb).copy(alpha = (ap.transparency * 0.90f).coerceIn(0.50f, 0.95f)),
        )
    )
    PopupDesign.NEON -> Brush.verticalGradient(
        listOf(
            Color(0xFF0A0B10).copy(alpha = ap.transparency.coerceIn(0.75f, 0.98f)),
            accent.copy(alpha = 0.22f),
        )
    )
    else -> Brush.verticalGradient(
        listOf(
            Color(ap.backgroundColorArgb).copy(alpha = ap.transparency.coerceIn(0.28f, 1.0f)),
            Color(ap.backgroundColorArgb).copy(alpha = ap.transparency.coerceIn(0.28f, 1.0f)),
        )
    )
}

private fun resolveCardBorder(
    ap: ResolvedAppearanceConfig,
    accent: Color,
    secondary: Color,
): Brush = when (ap.popupDesign) {
    PopupDesign.MINIMAL -> Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.14f))
    )
    PopupDesign.NEON -> Brush.horizontalGradient(listOf(accent, Color.White.copy(alpha = 0.85f), secondary))
    PopupDesign.GLASS -> Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.35f), accent.copy(alpha = 0.45f), secondary.copy(alpha = 0.3f))
    )
    else -> Brush.horizontalGradient(listOf(accent.copy(alpha = 0.8f), Color.White.copy(alpha = 0.2f), secondary.copy(alpha = 0.8f)))
}
