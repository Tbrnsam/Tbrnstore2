package com.example.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import android.view.animation.LinearInterpolator
import com.example.data.model.AnimationDirection
import com.example.data.model.ColorMode
import com.example.data.model.GradientDirection
import com.example.data.model.LightingPosition
import com.example.data.model.LightingStyle
import com.example.data.model.RainbowSpectrumArgbs
import com.example.data.model.ResolvedEdgeConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Hardware-accelerated native View implementing all 20 T-NotF edge lighting animations.
 * Shared across live Compose previews, the wake screen activity, and the WindowManager overlay.
 * Automatically stops its animator when inactive or detached to minimize CPU and battery usage.
 */
class EdgeLightingOverlayView(context: Context) : View(context) {

    private data class ParticleSeed(
        val t: Float,
        val offset: Float,
        val sizeRatio: Float,
        val speed: Float,
        val phaseShift: Float,
    )

    private var config: ResolvedEdgeConfig? = null
    private var scaleFactor: Float = 1f
    private var cornerRadiusScale: Float = 1f
    private var active: Boolean = false
    private var phase: Float = 0f
    private var pulseBoost: Float = 1f
    private var animator: ValueAnimator? = null

    private val density = context.resources.displayMetrics.density
    private val borderPath = Path()
    private val segmentPath = Path()
    private val waveLeftPath = Path()
    private val waveRightPath = Path()
    private val tempRect = RectF()
    private val pathMeasure = PathMeasure()
    private val shaderMatrix = Matrix()

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var lastGlowRadiusPx = -1f

    private val seeds = List(32) { i ->
        ParticleSeed(
            t = ((i * 37) % 100) / 100f,
            offset = (((i * 53) % 100) / 100f) - 0.5f,
            sizeRatio = 0.45f + ((i * 19) % 100) / 100f * 0.9f,
            speed = 0.65f + ((i * 29) % 100) / 100f * 0.85f,
            phaseShift = ((i * 41) % 100) / 100f,
        )
    }

    init {
        // Software layer ensures BlurMaskFilter works consistently on all GPU drivers
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun updateConfig(
        newConfig: ResolvedEdgeConfig,
        scaleFactor: Float = 1f,
        cornerRadiusScale: Float = 1f,
        isActive: Boolean = true,
    ) {
        val oldSpeed = config?.speedFactor
        this.config = newConfig
        this.scaleFactor = scaleFactor
        this.cornerRadiusScale = cornerRadiusScale
        this.active = isActive && newConfig.enabled

        if (this.active && isAttachedToWindow) {
            if (animator == null || oldSpeed != newConfig.speedFactor) {
                startAnimator()
            }
        } else {
            stopAnimator()
        }
        invalidate()
    }

    fun triggerPulseBoost() {
        pulseBoost = 1.45f
        invalidate()
    }

    fun stopAndReset() {
        active = false
        stopAnimator()
        pulseBoost = 1f
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active && config?.enabled == true) {
            startAnimator()
        }
    }

    override fun onDetachedFromWindow() {
        stopAnimator()
        super.onDetachedFromWindow()
    }

    private fun startAnimator() {
        stopAnimator()
        val speed = (config?.speedFactor ?: 1.0f).coerceIn(0.35f, 3.0f)
        val cycleMs = (2400f / speed).toLong().coerceIn(700L, 6800L)
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = cycleMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                phase = anim.animatedValue as Float
                if (pulseBoost > 1f) {
                    pulseBoost = (pulseBoost - 0.015f).coerceAtLeast(1f)
                }
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimator() {
        animator?.cancel()
        animator = null
    }

    /** Public helper allowing tests to step through a specific animation phase deterministically. */
    fun renderAtPhaseForTest(canvas: Canvas, testPhase: Float) {
        phase = testPhase.coerceIn(0f, 1f)
        draw(canvas)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cfg = config ?: return
        if (!active || !cfg.enabled) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 4f || h <= 4f) return

        val effectivePhase = applyAnimationDirection(phase, cfg.animationDirection)
        val marginPx = cfg.screenMarginDp * density * scaleFactor
        val strokePx = (cfg.thicknessDp * density * scaleFactor).coerceAtLeast(1.8f)
        val cornerPx = (cfg.cornerRadiusDp * density * cornerRadiusScale)
            .coerceIn(4f, min(w, h) * 0.28f)
        val glowStrength = (cfg.glowIntensity * pulseBoost).coerceIn(0.15f, 1.4f)
        val masterAlpha = (cfg.brightness * cfg.transparency * pulseBoost).coerceIn(0.12f, 1f)

        val colors = buildPaletteInts(cfg)
        val shader = buildShader(cfg.gradientDirection, colors, w, h, effectivePhase)

        updateBlurIfNeeded(strokePx * (1.2f + glowStrength * 2.2f))

        val inset = max(marginPx, strokePx * 0.65f)
        tempRect.set(inset, inset, (w - inset).coerceAtLeast(inset + 2f), (h - inset).coerceAtLeast(inset + 2f))
        buildPositionPath(cfg.lightingPosition, tempRect, cornerPx, strokePx)
        pathMeasure.setPath(borderPath, false)
        val totalLen = pathMeasure.length

        with(canvas) {
            when (cfg.style) {
                LightingStyle.SAMSUNG_BASIC -> drawLayeredBorder(shader, strokePx, glowStrength, masterAlpha, 1.0f)
                LightingStyle.RAINBOW_FLOW -> drawRainbowFlow(colors, w, h, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.NEON_PULSE -> drawNeonPulse(shader, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.COMET_TRAIL -> drawCometTrail(colors, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase, cometCount = 2, tailRatio = 0.28f)
                LightingStyle.AURORA -> drawAurora(colors, w, h, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.GALAXY -> drawGalaxy(colors, w, h, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.DUAL_COLOR_WAVE -> drawDualColorWave(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.TRIPLE_GRADIENT -> drawTripleGradient(cfg, strokePx, glowStrength, masterAlpha, effectivePhase, w, h)
                LightingStyle.FIREFLY -> drawFireflies(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.SPARKLE -> drawSparkles(colors, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase, shader)
                LightingStyle.WATERFALL -> drawWaterfall(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.ELECTRIC_GLOW -> drawElectricGlow(colors, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.BREATHING_LIGHT -> drawBreathingLight(shader, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.SPECTRUM -> drawSpectrumBars(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.ROTATING_GRADIENT -> drawRotatingGradient(colors, w, h, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.METEOR -> drawCometTrail(colors, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase, cometCount = 3, tailRatio = 0.16f)
                LightingStyle.LIQUID_FLOW -> drawLiquidFlow(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.CRYSTAL_GLOW -> drawCrystalGlow(colors, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase, shader)
                LightingStyle.STARLIGHT -> drawStarlight(colors, w, h, inset, strokePx, glowStrength, masterAlpha, effectivePhase)
                LightingStyle.CUSTOM_ANIMATION -> drawCustomAnimation(cfg, shader, totalLen, strokePx, glowStrength, masterAlpha, effectivePhase)
            }
        }
    }

    private fun updateBlurIfNeeded(radiusPx: Float) {
        val clamped = radiusPx.coerceIn(2f, 42f)
        if (abs(clamped - lastGlowRadiusPx) > 1.5f) {
            glowPaint.maskFilter = BlurMaskFilter(clamped, BlurMaskFilter.Blur.NORMAL)
            lastGlowRadiusPx = clamped
        }
    }

    private fun buildPositionPath(
        position: LightingPosition,
        rect: RectF,
        cornerPx: Float,
        strokePx: Float,
    ) {
        borderPath.reset()
        when (position) {
            LightingPosition.FULL_BORDER -> {
                borderPath.addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW)
            }
            LightingPosition.TOP_ONLY -> {
                borderPath.moveTo(rect.left + cornerPx * 0.5f, rect.top)
                borderPath.lineTo(rect.right - cornerPx * 0.5f, rect.top)
            }
            LightingPosition.SIDES_ONLY -> {
                borderPath.moveTo(rect.left, rect.top + cornerPx * 0.7f)
                borderPath.lineTo(rect.left, rect.bottom - cornerPx * 0.7f)
                borderPath.moveTo(rect.right, rect.top + cornerPx * 0.7f)
                borderPath.lineTo(rect.right, rect.bottom - cornerPx * 0.7f)
            }
            LightingPosition.TOP_AND_SIDES -> {
                borderPath.moveTo(rect.left, rect.bottom - cornerPx * 0.5f)
                borderPath.lineTo(rect.left, rect.top + cornerPx)
                borderPath.arcTo(
                    RectF(rect.left, rect.top, rect.left + cornerPx * 2f, rect.top + cornerPx * 2f),
                    180f,
                    90f,
                )
                borderPath.lineTo(rect.right - cornerPx, rect.top)
                borderPath.arcTo(
                    RectF(rect.right - cornerPx * 2f, rect.top, rect.right, rect.top + cornerPx * 2f),
                    270f,
                    90f,
                )
                borderPath.lineTo(rect.right, rect.bottom - cornerPx * 0.5f)
            }
            LightingPosition.CAMERA_NOTCH -> {
                val cx = (rect.left + rect.right) / 2f
                val cy = rect.top + max(strokePx * 3.2f, 16f * scaleFactor)
                val r = max(strokePx * 2.2f, 10f * scaleFactor)
                borderPath.addCircle(cx, cy, r, Path.Direction.CW)
            }
        }
    }

    private fun applyAnimationDirection(rawPhase: Float, dir: AnimationDirection): Float {
        return when (dir) {
            AnimationDirection.CLOCKWISE -> rawPhase
            AnimationDirection.COUNTER_CLOCKWISE -> (1f - rawPhase) % 1f
            AnimationDirection.SYMMETRIC -> sin(rawPhase * 2f * PI.toFloat()) * 0.5f + 0.5f
            AnimationDirection.TOP_TO_BOTTOM -> rawPhase
        }
    }

    private fun buildPaletteInts(cfg: ResolvedEdgeConfig): IntArray {
        val base = when (cfg.colorMode) {
            ColorMode.SOLID -> listOf(cfg.solidColorArgb, cfg.solidColorArgb, cfg.solidColorArgb)
            ColorMode.GRADIENT -> when (cfg.gradientColorCount.coerceIn(1, 3)) {
                1 -> listOf(cfg.gradientStartArgb, cfg.gradientStartArgb)
                2 -> listOf(cfg.gradientStartArgb, cfg.gradientEndArgb, cfg.gradientStartArgb)
                else -> listOf(cfg.gradientStartArgb, cfg.gradientMidArgb, cfg.gradientEndArgb, cfg.gradientStartArgb)
            }
            ColorMode.RAINBOW -> RainbowSpectrumArgbs
        }
        val intensity = cfg.colorIntensity.coerceIn(0.25f, 1.5f)
        return base.map { argb -> applyColorIntensity(argb.toInt(), intensity) }.toIntArray()
    }

    private fun applyColorIntensity(color: Int, intensity: Float): Int {
        val r = (Color.red(color) * intensity).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * intensity).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * intensity).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    private fun buildShader(
        direction: GradientDirection,
        colors: IntArray,
        w: Float,
        h: Float,
        phase: Float,
    ): Shader {
        val safeColors = if (colors.size >= 2) colors else intArrayOf(colors[0], colors[0])
        return when (direction) {
            GradientDirection.CLOCKWISE -> {
                val sweep = SweepGradient(w / 2f, h / 2f, safeColors, null)
                shaderMatrix.setRotate(phase * 360f, w / 2f, h / 2f)
                sweep.setLocalMatrix(shaderMatrix)
                sweep
            }
            GradientDirection.HORIZONTAL -> LinearGradient(
                0f, 0f, w, 0f, safeColors, null, Shader.TileMode.MIRROR,
            ).also {
                shaderMatrix.setTranslate(phase * w, 0f)
                it.setLocalMatrix(shaderMatrix)
            }
            GradientDirection.VERTICAL -> LinearGradient(
                0f, 0f, 0f, h, safeColors, null, Shader.TileMode.MIRROR,
            ).also {
                shaderMatrix.setTranslate(0f, phase * h)
                it.setLocalMatrix(shaderMatrix)
            }
            GradientDirection.DIAGONAL -> LinearGradient(
                0f, 0f, w, h, safeColors, null, Shader.TileMode.MIRROR,
            ).also {
                shaderMatrix.setTranslate(phase * w * 0.5f, phase * h * 0.5f)
                it.setLocalMatrix(shaderMatrix)
            }
            GradientDirection.RADIAL -> RadialGradient(
                w / 2f, h / 2f, max(w, h) * (0.45f + 0.15f * sin(phase * 2f * PI.toFloat())),
                safeColors, null, Shader.TileMode.MIRROR,
            )
        }
    }

    private fun Canvas.drawLayeredBorder(
        shader: Shader,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        pulseScale: Float,
    ) {
        glowPaint.shader = shader
        glowPaint.pathEffect = null
        glowPaint.strokeWidth = strokePx * 2.4f * pulseScale
        glowPaint.alpha = (255 * 0.42f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, glowPaint)

        strokePaint.shader = shader
        strokePaint.pathEffect = null
        strokePaint.strokeWidth = strokePx * 1.15f * pulseScale
        strokePaint.alpha = (255 * 0.94f * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)

        strokePaint.shader = null
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = (strokePx * 0.28f).coerceAtLeast(1f)
        strokePaint.alpha = (255 * 0.58f * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)
    }

    private fun Canvas.drawRainbowFlow(
        colors: IntArray,
        w: Float,
        h: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val spectrum = if (colors.size >= 4) colors else RainbowSpectrumArgbs.map { it.toInt() }.toIntArray()
        val sweep = SweepGradient(w / 2f, h / 2f, spectrum, null)
        shaderMatrix.setRotate(phase * 360f, w / 2f, h / 2f)
        sweep.setLocalMatrix(shaderMatrix)
        drawLayeredBorder(sweep, strokePx * 1.08f, glow * 1.1f, masterAlpha, 1.0f)
    }

    private fun Canvas.drawNeonPulse(
        shader: Shader,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val beat = sin(phase * 4f * PI.toFloat()) * 0.5f + 0.5f
        val scale = 0.65f + beat * 0.72f
        val alphaBoost = 0.48f + beat * 0.52f
        drawLayeredBorder(shader, strokePx, glow * 1.25f, masterAlpha * alphaBoost, scale)
    }

    private fun Canvas.drawCometTrail(
        colors: IntArray,
        totalLen: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
        cometCount: Int,
        tailRatio: Float,
    ) {
        if (totalLen <= 0f) return
        // Subtle base guide line
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = colors.first()
        strokePaint.strokeWidth = strokePx * 0.65f
        strokePaint.alpha = (255 * 0.16f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)

        for (i in 0 until cometCount) {
            val offset = i.toFloat() / cometCount
            val start = ((phase + offset) % 1f) * totalLen
            val segLen = totalLen * tailRatio
            val color = colors[i % colors.size]
            extractWrappedSegment(start, segLen, totalLen, segmentPath)

            glowPaint.shader = null
            glowPaint.pathEffect = null
            glowPaint.color = color
            glowPaint.strokeWidth = strokePx * 2.5f
            glowPaint.alpha = (255 * 0.48f * glow * masterAlpha).toInt().coerceIn(0, 255)
            drawPath(segmentPath, glowPaint)

            strokePaint.shader = null
            strokePaint.pathEffect = null
            strokePaint.color = color
            strokePaint.strokeWidth = strokePx * 1.2f
            strokePaint.alpha = (255 * 0.94f * masterAlpha).toInt().coerceIn(0, 255)
            drawPath(segmentPath, strokePaint)

            // Bright comet head
            val headPos = FloatArray(2)
            pathMeasure.getPosTan((start + segLen) % totalLen, headPos, null)
            fillPaint.color = Color.WHITE
            fillPaint.alpha = (255 * 0.92f * masterAlpha).toInt().coerceIn(0, 255)
            drawCircle(headPos[0], headPos[1], strokePx * 0.95f, fillPaint)
        }
    }

    private fun Canvas.drawAurora(
        colors: IntArray,
        w: Float,
        h: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val c1 = colors.first()
        val c2 = colors[min(1, colors.lastIndex)]
        val topY = h * (0.28f + 0.08f * sin(phase * 2f * PI.toFloat()))
        val topGlow = RadialGradient(
            w * (0.3f + 0.4f * sin(phase * 2f * PI.toFloat())),
            0f,
            w * 0.85f,
            intArrayOf(c1, Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
        fillPaint.shader = topGlow
        fillPaint.alpha = (255 * 0.55f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawRect(0f, 0f, w, topY, fillPaint)

        val bottomGlow = RadialGradient(
            w * (0.7f - 0.4f * sin(phase * 2f * PI.toFloat())),
            h,
            w * 0.85f,
            intArrayOf(c2, Color.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP,
        )
        fillPaint.shader = bottomGlow
        fillPaint.alpha = (255 * 0.50f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawRect(0f, h - topY, w, h, fillPaint)
        fillPaint.shader = null

        drawLayeredBorder(
            LinearGradient(0f, 0f, w, h, colors, null, Shader.TileMode.MIRROR),
            strokePx * 0.95f,
            glow,
            masterAlpha * 0.88f,
            1.0f,
        )
    }

    private fun Canvas.drawGalaxy(
        colors: IntArray,
        w: Float,
        h: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val sweep = SweepGradient(
            w / 2f,
            h / 2f,
            intArrayOf(colors.first(), Color.rgb(75, 0, 180), colors.last(), Color.rgb(18, 12, 60), colors.first()),
            null,
        )
        shaderMatrix.setRotate(phase * 360f, w / 2f, h / 2f)
        sweep.setLocalMatrix(shaderMatrix)
        drawLayeredBorder(sweep, strokePx * 1.1f, glow * 1.2f, masterAlpha, 1.0f)

        // Orbiting nebula dust dots along perimeter
        for (i in 0 until 14) {
            val seed = seeds[i]
            val t = (seed.t + phase * seed.speed * 0.25f) % 1f
            val pt = FloatArray(2)
            if (pathMeasure.length > 0f) {
                pathMeasure.getPosTan(t * pathMeasure.length, pt, null)
                val twinkle = sin((phase * 4f + seed.phaseShift * 6f) * PI.toFloat()) * 0.5f + 0.5f
                fillPaint.shader = null
                fillPaint.color = if (i % 2 == 0) Color.WHITE else colors[i % colors.size]
                fillPaint.alpha = (255 * (0.3f + 0.7f * twinkle) * masterAlpha).toInt().coerceIn(0, 255)
                drawCircle(pt[0], pt[1], strokePx * (0.35f + seed.sizeRatio * 0.45f), fillPaint)
            }
        }
    }

    private fun Canvas.drawDualColorWave(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val amp = strokePx * 2.2f
        waveLeftPath.reset()
        waveRightPath.reset()
        val steps = 56
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val y = inset + t * (h - inset * 2f)
            val env = sin(t * PI.toFloat()).coerceAtLeast(0.15f)
            val waveL = sin((t * 3.5f - phase * 2f) * PI.toFloat()) * 0.5f + 0.5f
            val waveR = sin((t * 3.5f + phase * 2f) * PI.toFloat()) * 0.5f + 0.5f
            val lx = inset + waveL * amp * env
            val rx = w - inset - waveR * amp * env
            if (i == 0) {
                waveLeftPath.moveTo(lx, y)
                waveRightPath.moveTo(rx, y)
            } else {
                waveLeftPath.lineTo(lx, y)
                waveRightPath.lineTo(rx, y)
            }
        }
        val leftGrad = LinearGradient(0f, 0f, 0f, h, colors.first(), colors.last(), Shader.TileMode.CLAMP)
        val rightGrad = LinearGradient(0f, 0f, 0f, h, colors.last(), colors.first(), Shader.TileMode.CLAMP)

        glowPaint.pathEffect = null
        glowPaint.strokeWidth = strokePx * 2.4f
        glowPaint.alpha = (255 * 0.45f * glow * masterAlpha).toInt().coerceIn(0, 255)
        glowPaint.shader = leftGrad
        drawPath(waveLeftPath, glowPaint)
        glowPaint.shader = rightGrad
        drawPath(waveRightPath, glowPaint)

        strokePaint.pathEffect = null
        strokePaint.strokeWidth = strokePx * 1.15f
        strokePaint.alpha = (255 * 0.94f * masterAlpha).toInt().coerceIn(0, 255)
        strokePaint.shader = leftGrad
        drawPath(waveLeftPath, strokePaint)
        strokePaint.shader = rightGrad
        drawPath(waveRightPath, strokePaint)
    }

    private fun Canvas.drawTripleGradient(
        cfg: ResolvedEdgeConfig,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
        w: Float,
        h: Float,
    ) {
        val tri = intArrayOf(
            applyColorIntensity(cfg.gradientStartArgb.toInt(), cfg.colorIntensity),
            applyColorIntensity(cfg.gradientMidArgb.toInt(), cfg.colorIntensity),
            applyColorIntensity(cfg.gradientEndArgb.toInt(), cfg.colorIntensity),
            applyColorIntensity(cfg.gradientStartArgb.toInt(), cfg.colorIntensity),
        )
        val sweep = SweepGradient(w / 2f, h / 2f, tri, null)
        shaderMatrix.setRotate(phase * 360f, w / 2f, h / 2f)
        sweep.setLocalMatrix(shaderMatrix)
        drawLayeredBorder(sweep, strokePx * 1.15f, glow * 1.1f, masterAlpha, 1.0f)
    }

    private fun Canvas.drawFireflies(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = colors.first()
        strokePaint.strokeWidth = strokePx * 0.55f
        strokePaint.alpha = (255 * 0.22f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)

        for (i in 0 until 18) {
            val seed = seeds[i]
            val prog = (phase * seed.speed + seed.phaseShift) % 1f
            val y = inset + (1f - prog) * (h - inset * 2f)
            val drift = sin((prog * 3f * PI.toFloat()) + i) * strokePx * 1.6f
            val x = if (i % 2 == 0) inset + strokePx * 1.2f + drift else w - inset - strokePx * 1.2f - drift
            val flicker = sin(prog * PI.toFloat()).coerceIn(0f, 1f) * (0.55f + 0.45f * sin(phase * 8f * PI.toFloat() + i))
            val radius = strokePx * (0.7f + seed.sizeRatio * 0.8f)

            fillPaint.shader = RadialGradient(
                x, y, radius * 2.2f,
                intArrayOf(colors[i % colors.size], Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP,
            )
            fillPaint.alpha = (255 * flicker * masterAlpha).toInt().coerceIn(0, 255)
            drawCircle(x, y, radius * 2.2f, fillPaint)
            fillPaint.shader = null
            fillPaint.color = Color.WHITE
            fillPaint.alpha = (255 * 0.85f * flicker * masterAlpha).toInt().coerceIn(0, 255)
            drawCircle(x, y, radius * 0.38f, fillPaint)
        }
    }

    private fun Canvas.drawSparkles(
        colors: IntArray,
        totalLen: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
        shader: Shader,
    ) {
        drawLayeredBorder(shader, strokePx * 0.72f, glow * 0.85f, masterAlpha * 0.65f, 1.0f)
        if (totalLen <= 0f) return
        val pt = FloatArray(2)
        for (i in 0 until 24) {
            val seed = seeds[i]
            val dist = ((seed.t + phase * 0.12f) % 1f) * totalLen
            pathMeasure.getPosTan(dist, pt, null)
            val twinkle = sin((phase * 4f + seed.phaseShift * 6f) * PI.toFloat()) * 0.5f + 0.5f
            val r = strokePx * (0.8f + seed.sizeRatio * 1.15f) * (0.35f + twinkle * 0.85f)
            strokePaint.shader = null
            strokePaint.pathEffect = null
            strokePaint.color = if (i % 3 == 0) Color.WHITE else colors[i % colors.size]
            strokePaint.strokeWidth = (strokePx * 0.3f).coerceAtLeast(1.2f)
            strokePaint.alpha = (255 * (0.25f + twinkle * 0.75f) * masterAlpha).toInt().coerceIn(0, 255)
            drawLine(pt[0] - r, pt[1], pt[0] + r, pt[1], strokePaint)
            drawLine(pt[0], pt[1] - r, pt[0], pt[1] + r, strokePaint)
        }
    }

    private fun Canvas.drawWaterfall(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val streamLen = h * 0.38f
        for (i in 0 until 8) {
            val sideRight = i % 2 == 1
            val lane = (i / 2) * strokePx * 0.9f
            val x = if (sideRight) w - inset - lane else inset + lane
            val startY = ((phase + i * 0.27f) % 1f) * (h + streamLen) - streamLen
            val color = colors[i % colors.size]
            val grad = LinearGradient(
                x, startY, x, startY + streamLen,
                intArrayOf(Color.TRANSPARENT, color, Color.WHITE),
                null,
                Shader.TileMode.CLAMP,
            )
            glowPaint.shader = grad
            glowPaint.strokeWidth = strokePx * 1.6f
            glowPaint.alpha = (255 * 0.55f * glow * masterAlpha).toInt().coerceIn(0, 255)
            drawLine(x, startY, x, startY + streamLen, glowPaint)

            strokePaint.shader = grad
            strokePaint.strokeWidth = strokePx * 0.72f
            strokePaint.alpha = (255 * 0.95f * masterAlpha).toInt().coerceIn(0, 255)
            drawLine(x, startY, x, startY + streamLen, strokePaint)
        }
    }

    private fun Canvas.drawElectricGlow(
        colors: IntArray,
        totalLen: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        if (totalLen <= 0f) return
        val flicker = 0.65f + 0.35f * sin(phase * 18f * PI.toFloat())
        val baseColor = colors.first()
        glowPaint.shader = null
        glowPaint.pathEffect = null
        glowPaint.color = baseColor
        glowPaint.strokeWidth = strokePx * 2.8f
        glowPaint.alpha = (255 * 0.52f * glow * flicker * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, glowPaint)

        // Jagged micro-arc segments around the frame
        segmentPath.reset()
        val pt = FloatArray(2)
        val tan = FloatArray(2)
        val segments = 56
        for (i in 0..segments) {
            val d = (i.toFloat() / segments) * totalLen
            pathMeasure.getPosTan(d, pt, tan)
            val jitter = sin((i * 1.7f + phase * 30f)) * strokePx * 0.85f
            val nx = -tan[1] * jitter
            val ny = tan[0] * jitter
            if (i == 0) segmentPath.moveTo(pt[0] + nx, pt[1] + ny)
            else segmentPath.lineTo(pt[0] + nx, pt[1] + ny)
        }
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = (strokePx * 0.55f).coerceAtLeast(1.2f)
        strokePaint.alpha = (255 * 0.9f * flicker * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(segmentPath, strokePaint)
    }

    private fun Canvas.drawBreathingLight(
        shader: Shader,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val inhale = (sin(phase * 2f * PI.toFloat() - PI.toFloat() / 2f) * 0.5f + 0.5f)
        val alphaFactor = 0.25f + inhale * 0.75f
        val thicknessScale = 0.6f + inhale * 0.95f
        drawLayeredBorder(shader, strokePx, glow * 1.3f, masterAlpha * alphaFactor, thicknessScale)
    }

    private fun Canvas.drawSpectrumBars(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val bars = 20
        val usableH = (h - inset * 2f).coerceAtLeast(10f)
        val stepY = usableH / bars
        strokePaint.shader = null
        strokePaint.pathEffect = null
        strokePaint.strokeWidth = (stepY * 0.58f).coerceAtLeast(2f)

        for (i in 0 until bars) {
            val y = inset + i * stepY + stepY / 2f
            val amp = abs(sin((phase * 2f + i * 0.22f) * PI.toFloat()))
            val len = strokePx * (0.9f + amp * 3.1f)
            val color = colors[i % colors.size]
            strokePaint.color = color
            strokePaint.alpha = (255 * (0.4f + amp * 0.6f) * glow * masterAlpha).toInt().coerceIn(0, 255)
            drawLine(inset, y, inset + len, y, strokePaint)
            drawLine(w - inset, y, w - inset - len, y, strokePaint)
        }
    }

    private fun Canvas.drawRotatingGradient(
        colors: IntArray,
        w: Float,
        h: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val sweep = SweepGradient(w / 2f, h / 2f, colors, null)
        shaderMatrix.setRotate(phase * 360f, w / 2f, h / 2f)
        sweep.setLocalMatrix(shaderMatrix)
        drawLayeredBorder(sweep, strokePx * 1.12f, glow * 1.1f, masterAlpha, 1.0f)
    }

    private fun Canvas.drawLiquidFlow(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        drawLayeredBorder(
            LinearGradient(0f, 0f, w, h, colors, null, Shader.TileMode.MIRROR),
            strokePx * 0.65f,
            glow * 0.7f,
            masterAlpha * 0.5f,
            1f,
        )
        for (i in 0 until 10) {
            val seed = seeds[i]
            val prog = (phase * seed.speed + seed.phaseShift) % 1f
            val y = inset + (1f - prog) * (h - inset * 2f)
            val x = if (i % 2 == 0) inset + strokePx * 0.9f else w - inset - strokePx * 0.9f
            val r = strokePx * (0.95f + seed.sizeRatio * 1.3f)
            val alpha = sin(prog * PI.toFloat()).coerceIn(0f, 1f) * masterAlpha
            val color = colors[i % colors.size]

            fillPaint.shader = null
            fillPaint.color = color
            fillPaint.alpha = (255 * 0.35f * glow * alpha).toInt().coerceIn(0, 255)
            drawCircle(x, y, r * 1.6f, fillPaint)
            strokePaint.shader = null
            strokePaint.color = color
            strokePaint.strokeWidth = strokePx * 0.45f
            strokePaint.alpha = (255 * 0.85f * alpha).toInt().coerceIn(0, 255)
            drawCircle(x, y, r, strokePaint)
        }
    }

    private fun Canvas.drawCrystalGlow(
        colors: IntArray,
        totalLen: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
        shader: Shader,
    ) {
        drawLayeredBorder(shader, strokePx * 0.9f, glow, masterAlpha * 0.85f, 1.0f)
        if (totalLen <= 0f) return
        val dashLen = (totalLen / 18f).coerceAtLeast(12f)
        strokePaint.shader = null
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = strokePx * 0.7f
        strokePaint.pathEffect = DashPathEffect(floatArrayOf(dashLen * 0.35f, dashLen * 0.65f), phase * dashLen * 4f)
        strokePaint.alpha = (255 * 0.72f * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)
        strokePaint.pathEffect = null
    }

    private fun Canvas.drawStarlight(
        colors: IntArray,
        w: Float,
        h: Float,
        inset: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        drawLayeredBorder(
            LinearGradient(0f, 0f, w, h, colors, null, Shader.TileMode.CLAMP),
            strokePx * 0.5f,
            glow * 0.6f,
            masterAlpha * 0.45f,
            1f,
        )
        for (i in 0 until 26) {
            val seed = seeds[i]
            val band = i % 4
            val x = when (band) {
                0 -> inset + seed.t * (w - inset * 2f)
                1 -> inset + seed.t * (w - inset * 2f)
                2 -> inset + strokePx * 1.1f + seed.offset * strokePx * 2f
                else -> w - inset - strokePx * 1.1f - seed.offset * strokePx * 2f
            }
            val y = when (band) {
                0 -> inset + strokePx * 1.1f + seed.offset * strokePx * 2f
                1 -> h - inset - strokePx * 1.1f - seed.offset * strokePx * 2f
                else -> inset + seed.t * (h - inset * 2f)
            }
            val twinkle = sin((phase * 6f + seed.phaseShift * 7f) * PI.toFloat()) * 0.5f + 0.5f
            fillPaint.shader = null
            fillPaint.color = if (i % 2 == 0) Color.WHITE else colors[i % colors.size]
            fillPaint.alpha = (255 * (0.2f + twinkle * 0.8f) * masterAlpha).toInt().coerceIn(0, 255)
            drawCircle(x, y, strokePx * (0.3f + seed.sizeRatio * 0.55f), fillPaint)
        }
    }

    private fun Canvas.drawCustomAnimation(
        cfg: ResolvedEdgeConfig,
        shader: Shader,
        totalLen: Float,
        strokePx: Float,
        glow: Float,
        masterAlpha: Float,
        phase: Float,
    ) {
        val pulseFreq = cfg.customPulseRate.coerceIn(0.5f, 4.0f)
        val beat = sin(phase * pulseFreq * 2f * PI.toFloat()) * 0.5f + 0.5f
        val shimmer = cfg.customShimmerAmount.coerceIn(0f, 1f)
        val scale = 0.7f + beat * (0.45f * shimmer + 0.25f)
        val dashRatio = cfg.customDashRatio.coerceIn(0.1f, 0.85f)

        if (totalLen > 0f && dashRatio < 0.82f) {
            val cycle = (totalLen / 6f).coerceAtLeast(24f)
            val onLen = cycle * dashRatio
            val offLen = cycle * (1f - dashRatio)
            strokePaint.pathEffect = DashPathEffect(floatArrayOf(onLen, offLen), phase * cycle * 2f)
            glowPaint.pathEffect = DashPathEffect(floatArrayOf(onLen, offLen), phase * cycle * 2f)
        } else {
            strokePaint.pathEffect = null
            glowPaint.pathEffect = null
        }

        glowPaint.shader = shader
        glowPaint.strokeWidth = strokePx * 2.5f * scale
        glowPaint.alpha = (255 * 0.45f * glow * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, glowPaint)

        strokePaint.shader = shader
        strokePaint.strokeWidth = strokePx * 1.2f * scale
        strokePaint.alpha = (255 * (0.6f + 0.4f * beat) * masterAlpha).toInt().coerceIn(0, 255)
        drawPath(borderPath, strokePaint)

        strokePaint.pathEffect = null
        glowPaint.pathEffect = null
    }

    private fun extractWrappedSegment(start: Float, len: Float, total: Float, outPath: Path) {
        outPath.reset()
        val s = ((start % total) + total) % total
        val end = s + len
        if (end <= total) {
            pathMeasure.getSegment(s, end, outPath, true)
        } else {
            pathMeasure.getSegment(s, total, outPath, true)
            pathMeasure.getSegment(0f, end - total, outPath, true)
        }
    }
}
