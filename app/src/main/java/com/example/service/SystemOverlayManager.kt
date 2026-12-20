package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import com.example.data.model.ResolvedEdgeConfig
import com.example.data.model.StackingBehavior
import java.util.ArrayDeque

private data class OverlayRequest(
    val config: ResolvedEdgeConfig,
    val title: String? = null,
    val message: String? = null,
    val iconBitmap: Bitmap? = null,
    val isLocked: Boolean = false,
    val groupCount: Int = 1,
)

/**
 * Thread-safe WindowManager overlay controller guaranteeing at most ONE active overlay window.
 * Wraps both EdgeLightingOverlayView and SystemPopupBannerView inside one FrameLayout so the
 * edge glow and App Icon First banner stay perfectly synchronized over any app.
 */
class SystemOverlayManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val queue = ArrayDeque<OverlayRequest>(MAX_QUEUE_SIZE)

    private var containerView: FrameLayout? = null
    private var overlayView: EdgeLightingOverlayView? = null
    private var bannerView: SystemPopupBannerView? = null
    private var isAttached: Boolean = false
    private var stopRunnable: Runnable? = null

    fun canShowOverlay(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun show(config: ResolvedEdgeConfig): Boolean =
        showWithBanner(
            config = config,
            title = config.appLabel,
            message = "Edge lighting active",
            iconBitmap = null,
            isLocked = false,
            groupCount = 1,
        )

    fun showWithBanner(
        config: ResolvedEdgeConfig,
        title: String,
        message: String,
        iconBitmap: Bitmap? = null,
        isLocked: Boolean = false,
        groupCount: Int = 1,
    ): Boolean {
        if (!canShowOverlay() || windowManager == null) {
            Log.w(TAG, "Cannot show system overlay: permission denied or WindowManager missing")
            return false
        }

        val request = OverlayRequest(
            config = config,
            title = title,
            message = message,
            iconBitmap = iconBitmap,
            isLocked = isLocked,
            groupCount = groupCount,
        )

        mainHandler.post {
            when (config.stackingBehavior) {
                StackingBehavior.REPLACE -> {
                    queue.clear()
                    displayNow(request)
                }
                StackingBehavior.PULSE_MULTI -> {
                    if (isAttached && overlayView != null) {
                        overlayView?.updateConfig(config, scaleFactor = 1f, cornerRadiusScale = 1f, isActive = true)
                        overlayView?.triggerPulseBoost()
                        bannerView?.showNotification(
                            config = config,
                            title = title,
                            message = message,
                            iconBitmap = iconBitmap,
                            isLocked = isLocked,
                            groupCount = groupCount,
                        )
                        scheduleAutoStop(config.durationMs.toLong())
                        ServiceHealthStore.setOverlayState(true, config.packageName, queue.size)
                    } else {
                        displayNow(request)
                    }
                }
                StackingBehavior.QUEUE -> {
                    if (isAttached) {
                        if (queue.size >= MAX_QUEUE_SIZE) {
                            queue.removeFirst()
                        }
                        queue.addLast(request)
                        ServiceHealthStore.setOverlayState(true, overlayView?.tag as? String, queue.size)
                    } else {
                        displayNow(request)
                    }
                }
            }
        }
        return true
    }

    private fun displayNow(request: OverlayRequest) {
        val wm = windowManager ?: return
        val config = request.config
        if (!canShowOverlay()) {
            dismissAllInternal()
            return
        }

        val appCtx = context.applicationContext
        val container = containerView ?: FrameLayout(appCtx).also { root ->
            val edge = EdgeLightingOverlayView(appCtx)
            val banner = SystemPopupBannerView(appCtx)
            root.addView(
                edge,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
            root.addView(
                banner,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
            overlayView = edge
            bannerView = banner
            containerView = root
        }

        val edge = overlayView ?: return
        val banner = bannerView ?: return

        edge.tag = config.packageName
        edge.updateConfig(config, scaleFactor = 1f, cornerRadiusScale = 1f, isActive = true)
        if (config.showBriefPopup && !request.title.isNullOrBlank()) {
            banner.showNotification(
                config = config,
                title = request.title,
                message = request.message.orEmpty(),
                iconBitmap = request.iconBitmap,
                isLocked = request.isLocked,
                groupCount = request.groupCount,
            )
        } else {
            banner.hideAndReset()
        }

        if (!isAttached) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
            }
            val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                flags,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            try {
                wm.addView(container, params)
                isAttached = true
            } catch (e: RuntimeException) {
                Log.e(TAG, "Failed to attach system edge overlay window", e)
                isAttached = false
                edge.stopAndReset()
                banner.hideAndReset()
                ServiceHealthStore.setOverlayState(false, null, 0)
                return
            }
        }

        ServiceHealthStore.setOverlayState(true, config.packageName, queue.size)
        val totalMs = maxOf(config.durationMs, config.appearance.bannerDurationMs).toLong()
        scheduleAutoStop(totalMs)
    }

    private fun scheduleAutoStop(durationMs: Long) {
        stopRunnable?.let { mainHandler.removeCallbacks(it) }
        val boundedMs = durationMs.coerceIn(2_000L, 15_000L)
        val task = Runnable {
            val next = queue.pollFirst()
            if (next != null) {
                displayNow(next)
            } else {
                dismissAllInternal()
            }
        }
        stopRunnable = task
        mainHandler.postDelayed(task, boundedMs)
    }

    fun dismissAll() {
        mainHandler.post { dismissAllInternal() }
    }

    private fun dismissAllInternal() {
        stopRunnable?.let { mainHandler.removeCallbacks(it) }
        stopRunnable = null
        queue.clear()

        overlayView?.stopAndReset()
        bannerView?.hideAndReset()
        if (isAttached) {
            try {
                windowManager?.removeViewImmediate(containerView)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Overlay view was already detached from WindowManager", e)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Unexpected error detaching overlay view", e)
            } finally {
                isAttached = false
            }
        }
        ServiceHealthStore.setOverlayState(false, null, 0)
    }

    fun release() {
        dismissAllInternal()
        overlayView = null
        bannerView = null
        containerView = null
    }

    companion object {
        private const val TAG = "SystemOverlayManager"
        private const val MAX_QUEUE_SIZE = 5
    }
}
