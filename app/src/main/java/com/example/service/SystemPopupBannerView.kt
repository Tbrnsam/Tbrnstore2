package com.example.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.model.BannerAnimation
import com.example.data.model.BannerPosition
import com.example.data.model.IconAnimation
import com.example.data.model.PopupDesign
import com.example.data.model.ResolvedEdgeConfig

/**
 * Native WindowManager popup banner view implementing the App Icon First sequence
 * and preset/design styling over any running application without Compose overhead.
 */
class SystemPopupBannerView(context: Context) : FrameLayout(context) {

    private val density = context.resources.displayMetrics.density
    private val mainHandler = Handler(Looper.getMainLooper())

    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val iconView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
    }
    private val textContainer = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }
    private val titleView = TextView(context).apply {
        setTypeface(typeface, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }
    private val bodyView = TextView(context).apply {
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }

    private var expandRunnable: Runnable? = null
    private var activeAnimator: ValueAnimator? = null

    init {
        textContainer.addView(
            titleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        textContainer.addView(
            bodyView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        card.addView(iconView)
        card.addView(textContainer)
        addView(card)
        visibility = View.GONE
    }

    fun showNotification(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        iconBitmap: Bitmap?,
        isLocked: Boolean = false,
        groupCount: Int = 1,
    ) {
        cancelPending()
        val ap = config.appearance
        if (!config.showBriefPopup) {
            visibility = View.GONE
            return
        }

        val hideBody = ap.hideSensitiveContent || (isLocked && ap.hidePreviewsOnLockScreen)
        val iconOnly = ap.iconOnlyPrivacy

        // Style card container
        val accentInt = config.resolvedColorArgbs().first().toInt()
        val bgBase = ap.backgroundColorArgb.toInt()
        val alphaInt = (ap.transparency.coerceIn(0.3f, 1.0f) * 255).toInt()
        val bgWithAlpha = Color.argb(alphaInt, Color.red(bgBase), Color.green(bgBase), Color.blue(bgBase))
        val cornerPx = ap.cornerRadiusDp * density
        val borderPx = (ap.borderThicknessDp * density).toInt().coerceAtLeast(0)

        card.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(
                if (ap.popupDesign == PopupDesign.COLORFUL) {
                    Color.argb(alphaInt, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt))
                } else {
                    bgWithAlpha
                }
            )
            if (borderPx > 0) {
                setStroke(borderPx, accentInt)
            }
        }

        val padH = (13 * density).toInt()
        val padV = (10 * density).toInt()
        card.setPadding(padH, padV, padH, padV)
        card.elevation = ap.shadowIntensity * 14f * density

        val iconPx = (ap.iconSizeDp * density).toInt()
        iconView.layoutParams = LinearLayout.LayoutParams(iconPx, iconPx).apply {
            marginEnd = if (iconOnly) 0 else (11 * density).toInt()
        }
        iconView.visibility = if (ap.showAppIcon || iconOnly) View.VISIBLE else View.GONE
        if (iconBitmap != null) {
            iconView.setImageBitmap(iconBitmap)
        } else {
            iconView.setImageResource(android.R.drawable.sym_def_app_icon)
        }

        val headerText = buildString {
            if (ap.showAppName) append(config.appLabel)
            if (ap.showTitle && title.isNotBlank() && title != config.appLabel) {
                if (isNotEmpty()) append(" · ")
                append(title)
            }
        }.ifBlank { config.appLabel }

        titleView.text = if (hideBody) config.appLabel else headerText
        titleView.setTextColor(ap.textColorArgb.toInt())
        titleView.textSize = ap.textSizeSp

        val bodyText = when {
            !ap.showMessage -> ""
            hideBody -> "Notification hidden for privacy"
            groupCount > 1 && ap.groupNotifications -> "$groupCount new alerts · $message"
            else -> message
        }
        bodyView.text = bodyText
        bodyView.visibility = if (bodyText.isBlank()) View.GONE else View.VISIBLE
        bodyView.setTextColor(
            Color.argb(
                205,
                Color.red(ap.textColorArgb.toInt()),
                Color.green(ap.textColorArgb.toInt()),
                Color.blue(ap.textColorArgb.toInt()),
            )
        )
        bodyView.textSize = (ap.textSizeSp - 1.5f).coerceAtLeast(10f)

        // Position banner
        val lp = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
        ).apply {
            val hMargin = (18 * density).toInt()
            marginStart = hMargin
            marginEnd = hMargin
            when (ap.position) {
                BannerPosition.TOP -> {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    topMargin = (54 * density).toInt()
                }
                BannerPosition.BOTTOM -> {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    bottomMargin = (68 * density).toInt()
                }
                BannerPosition.FLOATING -> {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    topMargin = (118 * density).toInt()
                }
            }
        }
        card.layoutParams = lp

        val isIconFirst = ap.bannerAnimation == BannerAnimation.APP_ICON_FIRST ||
            ap.popupDesign == PopupDesign.APP_ICON_FIRST ||
            ap.bannerAnimation == BannerAnimation.EXPAND

        visibility = View.VISIBLE
        alpha = 1f

        if (isIconFirst || iconOnly) {
            textContainer.visibility = View.GONE
            textContainer.alpha = 0f
            card.scaleX = 0.25f
            card.scaleY = 0.25f
            card.rotation = if (ap.iconAnimation == IconAnimation.SPIN_IN) -180f else 0f
            card.translationY = if (ap.iconAnimation == IconAnimation.DROP_IN) -60f else 0f

            card.animate()
                .scaleX(1f)
                .scaleY(1f)
                .rotation(0f)
                .translationY(0f)
                .setDuration(320L)
                .setInterpolator(
                    if (ap.iconAnimation == IconAnimation.SPRING_POP) OvershootInterpolator(1.6f)
                    else DecelerateInterpolator()
                )
                .start()

            if (!iconOnly) {
                val expandTask = Runnable {
                    textContainer.visibility = View.VISIBLE
                    textContainer.alpha = 0f
                    textContainer.translationX = -16f * density
                    textContainer.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setDuration(ap.iconExpandSpeedMs.toLong().coerceIn(150L, 1200L))
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                expandRunnable = expandTask
                mainHandler.postDelayed(expandTask, ap.iconInitialDelayMs.toLong().coerceIn(150L, 2000L))
            }
        } else {
            textContainer.visibility = View.VISIBLE
            textContainer.alpha = 1f
            textContainer.translationX = 0f
            card.translationY = when (ap.bannerAnimation) {
                BannerAnimation.SLIDE_DOWN, BannerAnimation.IOS_BANNER -> -110f * density
                BannerAnimation.SLIDE_UP -> 110f * density
                else -> 0f
            }
            card.scaleX = if (ap.bannerAnimation == BannerAnimation.BOUNCE || ap.bannerAnimation == BannerAnimation.SMOOTH_SCALE) 0.8f else 1f
            card.scaleY = card.scaleX
            card.alpha = 0f
            card.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(ap.iconExpandSpeedMs.toLong().coerceIn(220L, 900L))
                .setInterpolator(
                    if (ap.bannerAnimation == BannerAnimation.BOUNCE) OvershootInterpolator(1.4f)
                    else DecelerateInterpolator()
                )
                .start()
        }
    }

    fun hideAndReset() {
        cancelPending()
        card.animate().cancel()
        visibility = View.GONE
    }

    private fun cancelPending() {
        expandRunnable?.let { mainHandler.removeCallbacks(it) }
        expandRunnable = null
        activeAnimator?.cancel()
        activeAnimator = null
    }

    override fun onDetachedFromWindow() {
        cancelPending()
        super.onDetachedFromWindow()
    }
}
