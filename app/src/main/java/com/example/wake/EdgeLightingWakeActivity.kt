package com.example.wake

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InstalledAppsRepository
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
import com.example.data.model.enumValueOrDefault
import com.example.data.model.resolveLightingStyle
import com.example.ui.components.AnimatedNotificationBanner
import com.example.ui.components.EdgeLightingCanvas
import com.example.ui.components.formatCurrentDate
import com.example.ui.components.formatCurrentTime
import com.example.ui.theme.TNotFTheme
import kotlinx.coroutines.delay

class EdgeLightingWakeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureWakeWindowFlags()

        val config = parseConfigFromIntent()
        val title = intent.getStringExtra(ScreenWakeEngine.EXTRA_TITLE) ?: config.appLabel
        val message = intent.getStringExtra(ScreenWakeEngine.EXTRA_MESSAGE) ?: "Edge lighting alert"
        val isLockPreview = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_IS_LOCK_PREVIEW, false)

        val appsRepository = InstalledAppsRepository(this)
        val appIcon = appsRepository.getAppIcon(config.packageName)

        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        val hidePrivateText = (isLocked || isLockPreview) &&
            config.lockScreenBehavior == LockScreenBehavior.ICON_ONLY_ON_LOCK

        setContent {
            TNotFTheme(darkTheme = true) {
                LaunchedEffect(config.durationMs, config.appearance.bannerDurationMs) {
                    val waitMs = maxOf(config.durationMs, config.appearance.bannerDurationMs)
                        .toLong()
                        .coerceIn(2000L, 15_000L)
                    delay(waitMs)
                    clearKeepScreenOnAndFinish()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            clearKeepScreenOnAndFinish()
                        },
                ) {
                    EdgeLightingCanvas(
                        config = config,
                        scaleFactor = 1.0f,
                        cornerRadiusScale = 1.0f,
                        active = true,
                        modifier = Modifier.fillMaxSize(),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (config.showBriefPopup) {
                            AnimatedNotificationBanner(
                                config = config,
                                title = if (hidePrivateText) config.appLabel else title,
                                message = if (hidePrivateText) "Locked preview hidden for privacy" else message,
                                appIcon = appIcon,
                                compact = false,
                                isOnLockScreen = isLocked || isLockPreview,
                                replayTrigger = 1L,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (isLocked || isLockPreview) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Lock screen security respected",
                                    tint = Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Text(
                                text = remember { formatCurrentTime() },
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 68.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-2).sp,
                            )
                            Text(
                                text = remember { formatCurrentDate() },
                                color = Color.White.copy(alpha = 0.68f),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(percent = 50),
                        ) {
                            Text(
                                text = "Auto-stops in ${config.durationMs / 1000}s · Tap to dismiss",
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun configureWakeWindowFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun clearKeepScreenOnAndFinish() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        finish()
    }

    override fun onDestroy() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    private fun parseConfigFromIntent(): ResolvedEdgeConfig {
        val pkg = intent.getStringExtra(ScreenWakeEngine.EXTRA_PACKAGE_NAME) ?: packageName
        val label = intent.getStringExtra(ScreenWakeEngine.EXTRA_APP_LABEL) ?: "T-NotF"
        return ResolvedEdgeConfig(
            packageName = pkg,
            appLabel = label,
            isCustomOverride = true,
            enabled = true,
            style = resolveLightingStyle(intent.getStringExtra(ScreenWakeEngine.EXTRA_STYLE) ?: ""),
            colorMode = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_COLOR_MODE) ?: "",
                ColorMode.GRADIENT,
            ),
            solidColorArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_SOLID_COLOR, 0xFF3E91FF),
            gradientStartArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_GRADIENT_START, 0xFF3E91FF),
            gradientMidArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_GRADIENT_MID, 0xFF6B5BFF),
            gradientEndArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_GRADIENT_END, 0xFF00E5FF),
            gradientColorCount = intent.getIntExtra(ScreenWakeEngine.EXTRA_GRADIENT_COUNT, 2).coerceIn(1, 3),
            speedFactor = intent.getFloatExtra(ScreenWakeEngine.EXTRA_SPEED, 1.0f),
            durationMs = intent.getIntExtra(ScreenWakeEngine.EXTRA_DURATION_MS, 5000).coerceIn(2000, 15000),
            thicknessDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_THICKNESS_DP, 5.5f),
            glowIntensity = intent.getFloatExtra(ScreenWakeEngine.EXTRA_GLOW_INTENSITY, 0.85f),
            brightness = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BRIGHTNESS, 1.0f),
            transparency = intent.getFloatExtra(ScreenWakeEngine.EXTRA_TRANSPARENCY, 1.0f),
            colorIntensity = intent.getFloatExtra(ScreenWakeEngine.EXTRA_COLOR_INTENSITY, 1.0f),
            gradientDirection = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_GRADIENT_DIRECTION) ?: "",
                GradientDirection.CLOCKWISE,
            ),
            animationDirection = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_ANIMATION_DIRECTION) ?: "",
                AnimationDirection.CLOCKWISE,
            ),
            screenMarginDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_SCREEN_MARGIN_DP, 0f),
            lightingPosition = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_LIGHTING_POSITION) ?: "",
                LightingPosition.FULL_BORDER,
            ),
            stackingBehavior = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_STACKING_BEHAVIOR) ?: "",
                StackingBehavior.REPLACE,
            ),
            screenWakeEnabled = true,
            lockScreenBehavior = enumValueOrDefault(
                intent.getStringExtra(ScreenWakeEngine.EXTRA_LOCK_BEHAVIOR) ?: "",
                LockScreenBehavior.SHOW_OVER_LOCK_SCREEN,
            ),
            soundEffect = SoundEffect.SILENT,
            showBriefPopup = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_POPUP, true),
            vibrateEnabled = false,
            cornerRadiusDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_CORNER_RADIUS_DP, 36f),
            customPulseRate = intent.getFloatExtra(ScreenWakeEngine.EXTRA_CUSTOM_PULSE_RATE, 1.6f),
            customDashRatio = intent.getFloatExtra(ScreenWakeEngine.EXTRA_CUSTOM_DASH_RATIO, 0.35f),
            customShimmerAmount = intent.getFloatExtra(ScreenWakeEngine.EXTRA_CUSTOM_SHIMMER, 0.55f),
            appearance = ResolvedAppearanceConfig(
                preset = enumValueOrDefault(
                    intent.getStringExtra(ScreenWakeEngine.EXTRA_APPEARANCE_PRESET) ?: "",
                    NotificationPreset.CUSTOM_TNOTF,
                ),
                popupDesign = enumValueOrDefault(
                    intent.getStringExtra(ScreenWakeEngine.EXTRA_POPUP_DESIGN) ?: "",
                    PopupDesign.APP_ICON_FIRST,
                ),
                bannerAnimation = enumValueOrDefault(
                    intent.getStringExtra(ScreenWakeEngine.EXTRA_BANNER_ANIMATION) ?: "",
                    BannerAnimation.APP_ICON_FIRST,
                ),
                iconAnimation = enumValueOrDefault(
                    intent.getStringExtra(ScreenWakeEngine.EXTRA_ICON_ANIMATION) ?: "",
                    IconAnimation.SPRING_POP,
                ),
                position = enumValueOrDefault(
                    intent.getStringExtra(ScreenWakeEngine.EXTRA_BANNER_POSITION) ?: "",
                    BannerPosition.TOP,
                ),
                widthFraction = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_WIDTH, 0.92f).coerceIn(0.65f, 1.0f),
                heightDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_HEIGHT_DP, 68f).coerceIn(48f, 120f),
                backgroundColorArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_BANNER_BG_COLOR, 0xFF1A1D24),
                transparency = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_TRANSPARENCY, 0.90f).coerceIn(0.25f, 1.0f),
                cornerRadiusDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_CORNER_DP, 24f).coerceIn(6f, 40f),
                borderThicknessDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_BORDER_DP, 1.2f).coerceIn(0f, 4f),
                shadowIntensity = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_SHADOW, 0.55f).coerceIn(0f, 1f),
                blurEnabled = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_BANNER_BLUR, true),
                iconSizeDp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_ICON_SIZE_DP, 36f).coerceIn(24f, 56f),
                iconInitialDelayMs = intent.getIntExtra(ScreenWakeEngine.EXTRA_ICON_DELAY_MS, 550).coerceIn(150, 2000),
                iconExpandSpeedMs = intent.getIntExtra(ScreenWakeEngine.EXTRA_ICON_EXPAND_MS, 420).coerceIn(150, 1200),
                bannerDurationMs = intent.getIntExtra(ScreenWakeEngine.EXTRA_BANNER_DURATION_MS, 4500).coerceIn(2000, 15000),
                showAppIcon = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_APP_ICON, true),
                showAppName = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_APP_NAME, true),
                showTitle = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_TITLE, true),
                showMessage = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_MESSAGE, true),
                showTimestamp = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_SHOW_TIMESTAMP, true),
                textSizeSp = intent.getFloatExtra(ScreenWakeEngine.EXTRA_BANNER_TEXT_SIZE, 13f).coerceIn(10f, 18f),
                textColorArgb = intent.getLongExtra(ScreenWakeEngine.EXTRA_BANNER_TEXT_COLOR, 0xFFFFFFFF),
                groupNotifications = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_GROUP_NOTIFICATIONS, true),
                hideSensitiveContent = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_HIDE_SENSITIVE, false),
                iconOnlyPrivacy = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_ICON_ONLY_PRIVACY, false),
                hidePreviewsOnLockScreen = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_HIDE_PREVIEWS_LOCK, false),
                notificationBubblesEnabled = intent.getBooleanExtra(ScreenWakeEngine.EXTRA_BUBBLES_ENABLED, true),
            ),
        )
    }
}
