package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BannerPosition
import com.example.data.model.LockScreenBehavior
import com.example.data.model.PreviewMode
import com.example.data.model.ResolvedEdgeConfig
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InteractivePhonePreview(
    config: ResolvedEdgeConfig,
    previewMode: PreviewMode,
    appIcon: ImageBitmap? = null,
    sampleTitle: String = config.appLabel,
    sampleMessage: String = "New edge lighting alert",
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    replayTrigger: Long = 0L,
    groupCount: Int = 1,
    onTapPreview: (() -> Unit)? = null,
) {
    val timeText = remember { mutableStateOf(formatCurrentTime()) }
    val dateText = remember { mutableStateOf(formatCurrentDate()) }

    LaunchedEffect(Unit) {
        while (true) {
            timeText.value = formatCurrentTime()
            dateText.value = formatCurrentDate()
            delay(30_000L)
        }
    }

    val outerRadius = if (compact) 30.dp else 44.dp
    val screenRadius = if (compact) 25.dp else 38.dp
    val scaleFactor = if (compact) 0.62f else 0.85f
    val cornerScale = if (compact) 0.66f else 0.90f

    Box(
        modifier = modifier
            .aspectRatio(9f / 19.4f)
            .clip(RoundedCornerShape(outerRadius))
            .background(Color(0xFF0B0B0D))
            .border(
                width = if (compact) 2.5.dp else 3.dp,
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF56565E), Color(0xFF232327), Color(0xFF3E3E44))
                ),
                shape = RoundedCornerShape(outerRadius),
            )
            .padding(if (compact) 5.dp else 6.5.dp)
            .clip(RoundedCornerShape(screenRadius))
            .then(
                if (onTapPreview != null) Modifier.clickable(onClick = onTapPreview) else Modifier
            ),
    ) {
        // Screen backdrop
        when (previewMode) {
            PreviewMode.SCREEN_OFF -> {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF000000)))
            }
            PreviewMode.LOCK_SCREEN -> {
                Image(
                    painter = painterResource(id = R.drawable.preview_wallpaper_1797712681041),
                    contentDescription = "Lock screen wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f)))
            }
            PreviewMode.HOME_SCREEN -> {
                Image(
                    painter = painterResource(id = R.drawable.preview_wallpaper_1797712681041),
                    contentDescription = "Home screen wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Modifier.blur(6.dp)
                            } else Modifier
                        ),
                )
                MockIosHomeGrid(compact = compact)
            }
        }

        // Top iPhone-inspired status bar with Dynamic Island pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 11.dp else 18.dp, vertical = if (compact) 6.dp else 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeText.value,
                color = Color.White.copy(alpha = if (previewMode == PreviewMode.SCREEN_OFF) 0.55f else 0.9f),
                fontSize = if (compact) 7.sp else 9.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            // Dynamic Island pill cutout
            Box(
                modifier = Modifier
                    .width(if (compact) 34.dp else 56.dp)
                    .height(if (compact) 10.dp else 16.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.Black)
                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(percent = 50)),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (previewMode == PreviewMode.SCREEN_OFF) 0.48f else 0.85f),
                    modifier = Modifier.size(if (compact) 7.dp else 10.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (previewMode == PreviewMode.SCREEN_OFF) 0.48f else 0.85f),
                    modifier = Modifier.size(if (compact) 8.dp else 11.dp),
                )
            }
        }

        // Lock screen / AOD iOS clock stack
        if (previewMode != PreviewMode.HOME_SCREEN) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compact) 46.dp else 82.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (previewMode == PreviewMode.LOCK_SCREEN) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(if (compact) 9.dp else 13.dp),
                    )
                    Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))
                }
                Text(
                    text = dateText.value,
                    color = Color.White.copy(alpha = if (previewMode == PreviewMode.SCREEN_OFF) 0.56f else 0.82f),
                    fontSize = if (compact) 7.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = timeText.value,
                    color = Color.White.copy(alpha = if (previewMode == PreviewMode.SCREEN_OFF) 0.76f else 0.96f),
                    fontSize = if (compact) 24.sp else 42.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp,
                )
            }
        }

        // Floating Notification Banner (App Icon First + 11 brand presets + 9 designs)
        if (config.showBriefPopup) {
            val isLocked = previewMode == PreviewMode.LOCK_SCREEN
            val privacyHide = isLocked && config.lockScreenBehavior == LockScreenBehavior.ICON_ONLY_ON_LOCK
            val bannerAlignment = when (config.appearance.position) {
                BannerPosition.TOP -> Alignment.TopCenter
                BannerPosition.BOTTOM -> Alignment.BottomCenter
                BannerPosition.FLOATING -> Alignment.Center
            }
            val topPad = when (config.appearance.position) {
                BannerPosition.TOP -> if (compact) 23.dp else 36.dp
                else -> 0.dp
            }
            val bottomPad = when (config.appearance.position) {
                BannerPosition.BOTTOM -> if (compact) 16.dp else 26.dp
                else -> 0.dp
            }
            AnimatedNotificationBanner(
                config = config,
                title = if (privacyHide) config.appLabel else sampleTitle,
                message = if (privacyHide) "Notification content hidden" else sampleMessage,
                appIcon = appIcon,
                groupCount = groupCount,
                compact = compact,
                isOnLockScreen = isLocked,
                replayTrigger = replayTrigger,
                modifier = Modifier
                    .align(bannerAlignment)
                    .padding(
                        top = topPad,
                        bottom = bottomPad,
                        start = if (compact) 6.dp else 10.dp,
                        end = if (compact) 6.dp else 10.dp,
                    ),
            )
        }

        // Live Samsung-style Edge Lighting Canvas
        EdgeLightingCanvas(
            config = config,
            scaleFactor = scaleFactor,
            cornerRadiusScale = cornerScale,
            active = config.enabled,
            modifier = Modifier.fillMaxSize(),
        )

        // iOS Home Indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (compact) 5.dp else 7.dp)
                .width(if (compact) 38.dp else 66.dp)
                .height(if (compact) 2.5.dp else 4.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(Color.White.copy(alpha = 0.55f)),
        )

        if (!config.enabled) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    text = "Paused",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * Translucent iOS-inspired floating notification banner card with subtle luminous edge accent.
 */
@Composable
fun BriefNotificationPill(
    config: ResolvedEdgeConfig,
    title: String,
    message: String,
    appIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val accent = config.primaryColor()
    val secondary = config.secondaryColor()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 13.dp else 19.dp))
            .background(Color(0xD91E1E22))
            .border(
                width = if (compact) 0.7.dp else 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.16f),
                        secondary.copy(alpha = 0.65f),
                    )
                ),
                shape = RoundedCornerShape(if (compact) 13.dp else 19.dp),
            )
            .padding(
                horizontal = if (compact) 7.dp else 12.dp,
                vertical = if (compact) 5.dp else 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (appIcon != null) {
            Image(
                bitmap = appIcon,
                contentDescription = config.appLabel,
                modifier = Modifier
                    .size(if (compact) 16.dp else 28.dp)
                    .clip(RoundedCornerShape(if (compact) 4.dp else 7.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (compact) 16.dp else 28.dp)
                    .clip(RoundedCornerShape(if (compact) 4.dp else 7.dp))
                    .background(accent.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(if (compact) 9.dp else 15.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(if (compact) 6.dp else 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (compact) 7.5.sp else 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!compact) {
                    Text(
                        text = "now",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.sp,
                    )
                }
            }
            Text(
                text = message,
                color = Color(0xFFD0D0D6),
                fontSize = if (compact) 6.5.sp else 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MockIosHomeGrid(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = if (compact) 54.dp else 88.dp, start = 14.dp, end = 14.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)) {
            repeat(2) { rowIdx ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(4) { colIdx ->
                        val alpha = 0.22f + ((rowIdx * 4 + colIdx) % 3) * 0.08f
                        Box(
                            modifier = Modifier
                                .size(if (compact) 14.dp else 26.dp)
                                .clip(RoundedCornerShape(if (compact) 4.dp else 7.dp))
                                .background(Color.White.copy(alpha = alpha)),
                        )
                    }
                }
            }
        }
        // Translucent iOS Dock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 10.dp else 18.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(vertical = if (compact) 5.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 13.dp else 24.dp)
                        .clip(RoundedCornerShape(if (compact) 4.dp else 6.dp))
                        .background(Color.White.copy(alpha = 0.28f)),
                )
            }
        }
    }
}

@Composable
fun FullScreenEdgeOverlayHost(
    config: ResolvedEdgeConfig?,
    title: String,
    message: String,
    appIcon: ImageBitmap?,
    triggerId: Long,
    onDismiss: () -> Unit,
) {
    var visible by remember(triggerId) { mutableStateOf(config != null) }

    LaunchedEffect(triggerId, config) {
        if (config != null) {
            visible = true
            val duration = maxOf(config.durationMs, config.appearance.bannerDurationMs)
                .toLong()
                .coerceIn(2000L, 15_000L)
            delay(duration)
            visible = false
            delay(280L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible && config != null,
        enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
    ) {
        config?.let { activeConfig ->
            val bannerAlignment = when (activeConfig.appearance.position) {
                BannerPosition.TOP -> Alignment.TopCenter
                BannerPosition.BOTTOM -> Alignment.BottomCenter
                BannerPosition.FLOATING -> Alignment.Center
            }
            Box(modifier = Modifier.fillMaxSize()) {
                EdgeLightingCanvas(
                    config = activeConfig,
                    scaleFactor = 1.0f,
                    cornerRadiusScale = 1.0f,
                    active = true,
                    modifier = Modifier.fillMaxSize(),
                )
                if (activeConfig.showBriefPopup && visible) {
                    AnimatedNotificationBanner(
                        config = activeConfig,
                        title = title,
                        message = message,
                        appIcon = appIcon,
                        compact = false,
                        replayTrigger = triggerId,
                        onTap = {
                            visible = false
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(bannerAlignment)
                            .padding(
                                top = if (activeConfig.appearance.position == BannerPosition.TOP) 56.dp else 0.dp,
                                bottom = if (activeConfig.appearance.position == BannerPosition.BOTTOM) 56.dp else 0.dp,
                                start = 16.dp,
                                end = 16.dp,
                            ),
                    )
                }
            }
        }
    }
}

fun formatCurrentTime(): String =
    SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())

fun formatCurrentDate(): String =
    SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
