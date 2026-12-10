package com.dumbaar.heartcharge

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class HeartChargingView(
    context: Context,
    private val themeMode: String = "heart"
) : View(context) {

    private var batteryPct = 50
    private var isFastCharge = true
    private var pulsePhase = 0f
    private var energyFlow = 0f
    private var gearAngle = 0f
    private var cascadeProgress = 0f

    private val heartPath = Path()
    private val stitchPath = Path()
    private val leatherShaderBitmap: Bitmap by lazy { createLeatherTexture() }

    private data class Spark(
        var angle: Float,
        var dist: Float,
        var speed: Float,
        var size: Float,
        var alpha: Int
    )

    private val sparks = List(28) {
        Spark(
            angle = Random.nextFloat() * 360f,
            dist = Random.nextFloat() * 140f,
            speed = 0.6f + Random.nextFloat() * 1.4f,
            size = 2f + Random.nextFloat() * 3.5f,
            alpha = Random.nextInt(90, 255)
        )
    }

    private val cascadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1150L
        interpolator = DecelerateInterpolator(1.6f)
        addUpdateListener {
            cascadeProgress = it.animatedValue as Float
            invalidate()
        }
    }

    private val loopAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            val v = it.animatedValue as Float
            pulsePhase = sin(v * Math.PI * 2).toFloat()
            energyFlow = v
            gearAngle = (gearAngle + 0.9f) % 360f
            updateSparks()
            invalidate()
        }
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        cascadeProgress = 0f
        cascadeAnimator.start()
        loopAnimator.start()
    }

    override fun onDetachedFromWindow() {
        cascadeAnimator.cancel()
        loopAnimator.cancel()
        super.onDetachedFromWindow()
    }

    fun updateBattery(pct: Int, fast: Boolean) {
        batteryPct = pct.coerceIn(0, 100)
        isFastCharge = fast
        invalidate()
    }

    private fun stageAlpha(startAt: Float, span: Float): Float {
        return ((cascadeProgress - startAt) / span).coerceIn(0f, 1f)
    }

    private fun updateSparks() {
        for (s in sparks) {

            s.dist += s.speed
            s.alpha -= 3
            if (s.alpha <= 10 || s.dist > 220f) {
                s.angle = Random.nextFloat() * 360f
                s.dist = 30f + Random.nextFloat() * 50f
                s.alpha = Random.nextInt(160, 255)
            }
        }
    }

    private fun createLeatherTexture(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.parseColor("#0D0D0F"))
        for (y in 0 until size step 4) {
            for (x in 0 until size step 4) {
                val offset = if ((y / 4) % 2 == 0) 0 else 2
                p.color = Color.parseColor("#1B1B20")
                c.drawCircle((x + offset).toFloat(), y.toFloat(), 1.4f, p)
                p.color = Color.parseColor("#050506")
                c.drawCircle((x + offset + 1).toFloat(), (y + 1).toFloat(), 1.1f, p)
            }
        }
        return bmp
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val centerY = h * 0.44f

        canvas.drawColor(Color.BLACK)

        val bottomFade = stageAlpha(0.0f, 0.30f)
        val cableRise = stageAlpha(0.05f, 0.38f)
        drawBottomStatus(canvas, cx, h * 0.875f, bottomFade)

        val centerBottomY = centerY + w * 0.24f
        drawCableAndPlug(canvas, cx, centerBottomY + 28f, h * 0.84f, cableRise)

        val centerFade = stageAlpha(0.30f, 0.42f)
        if (centerFade > 0f) {
            drawNeonTendrils(canvas, cx, centerBottomY + 26f, centerY + w * 0.14f, centerFade)

            val glowRadius = ((w * 0.43f) + (pulsePhase * 18f)) * (0.6f + 0.4f * centerFade)
            val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, centerY, glowRadius,
                    intArrayOf(
                        Color.argb((120 * centerFade).toInt(), 255, 25, 25),
                        Color.argb((38 * centerFade).toInt(), 180, 0, 0),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, centerY, glowRadius, auraPaint)

            val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (s in sparks) {
                val rad = Math.toRadians(s.angle.toDouble())
                val sx = cx + (cos(rad) * (w * 0.22f + s.dist * 0.5f)).toFloat()
                val sy = centerY + (sin(rad) * (w * 0.20f + s.dist * 0.5f)).toFloat()
                sparkPaint.color = Color.argb((s.alpha * centerFade).toInt().coerceIn(0, 255), 255, 65, 50)
                canvas.drawCircle(sx, sy, s.size, sparkPaint)
            }

            val scale = (0.86f + 0.14f * centerFade) + (pulsePhase * 0.024f)
            canvas.save()
            canvas.scale(scale, scale, cx, centerY)
            when (themeMode) {
                "gear" -> drawSteampunkGear(canvas, cx, centerY, w * 0.30f, centerFade)
                "eye" -> drawHyperrealisticEye(canvas, cx, centerY, w * 0.38f, centerFade)
                else -> drawLeatherHeart(canvas, cx, centerY, w * 0.25f, centerFade)
            }
            canvas.restore()
        }

        val pctFade = stageAlpha(0.55f, 0.35f)
        if (pctFade > 0f) {
            drawNeonPercentage(canvas, cx, centerY, pctFade)
        }

        val headerFade = stageAlpha(0.68f, 0.32f)
        if (headerFade > 0f) {
            drawClockHeader(canvas, cx, h * 0.14f, headerFade)
        }

        if (cascadeProgress < 0.99f) {
            val scanY = h * (1f - cascadeProgress)
            val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, scanY - 45f, 0f, scanY + 45f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(130, 255, 45, 45), Color.TRANSPARENT),
                    null,

                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, scanY - 45f, w, scanY + 45f, scanPaint)
        }
    }

    private fun buildHeartPath(path: Path, cx: Float, cy: Float, size: Float) {
        path.reset()
        val topDipY = cy - size * 0.42f
        val bottomTipY = cy + size * 0.92f
        path.moveTo(cx, topDipY)
        path.cubicTo(
            cx - size * 0.55f, cy - size * 1.15f,
            cx - size * 1.38f, cy - size * 0.25f,
            cx, bottomTipY
        )
        path.cubicTo(
            cx + size * 1.38f, cy - size * 0.25f,
            cx + size * 0.55f, cy - size * 1.15f,
            cx, topDipY
        )
        path.close()
    }

    private fun drawLeatherHeart(canvas: Canvas, cx: Float, cy: Float, radius: Float, alpha: Float) {
        val a = (255 * alpha).toInt()
        buildHeartPath(heartPath, cx, cy, radius)

        val borderGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = Color.argb(a, 255, 36, 36)
            setShadowLayer(26f, 0f, 0f, Color.argb(a, 255, 30, 30))
        }
        canvas.drawPath(heartPath, borderGlow)

        val leatherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.alpha = a
            shader = BitmapShader(leatherShaderBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        canvas.drawPath(heartPath, leatherPaint)

        val volumePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = RadialGradient(
                cx - radius * 0.35f, cy - radius * 0.35f, radius * 1.45f,
                intArrayOf(
                    Color.argb((95 * alpha).toInt(), 255, 255, 255),
                    Color.argb((20 * alpha).toInt(), 40, 40, 45),
                    Color.argb((190 * alpha).toInt(), 0, 0, 0)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(heartPath, volumePaint)

        buildHeartPath(stitchPath, cx, cy + 2f, radius * 0.90f)
        val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            color = Color.argb(a, 255, 74, 74)
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            setShadowLayer(8f, 0f, 0f, Color.argb(a, 255, 0, 0))
        }
        canvas.drawPath(stitchPath, stitchPaint)
    }

    private fun drawSteampunkGear(canvas: Canvas, cx: Float, cy: Float, outerR: Float, alpha: Float) {
        val a = (255 * alpha).toInt()
        canvas.save()
        canvas.rotate(gearAngle, cx, cy)

        val teeth = 16
        val innerToothR = outerR * 0.84f
        val gearPath = Path()
        for (i in 0 until teeth) {
            val step = (2.0 * Math.PI) / teeth
            val a0 = i * step
            val a1 = a0 + step * 0.22
            val a2 = a0 + step * 0.50
            val a3 = a0 + step * 0.72

            val p0x = cx + (cos(a0) * innerToothR).toFloat()
            val p0y = cy + (sin(a0) * innerToothR).toFloat()
            if (i == 0) gearPath.moveTo(p0x, p0y) else gearPath.lineTo(p0x, p0y)

            gearPath.lineTo(cx + (cos(a1) * outerR).toFloat(), cy + (sin(a1) * outerR).toFloat())
            gearPath.lineTo(cx + (cos(a2) * outerR).toFloat(), cy + (sin(a2) * outerR).toFloat())
            gearPath.lineTo(cx + (cos(a3) * innerToothR).toFloat(), cy + (sin(a3) * innerToothR).toFloat())
        }
        gearPath.close()

        val metalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx - outerR, cy - outerR, cx + outerR, cy + outerR,
                intArrayOf(

                    Color.argb(a, 72, 74, 80),
                    Color.argb(a, 26, 27, 30),
                    Color.argb(a, 55, 57, 62)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(gearPath, metalPaint)

        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(a, 140, 142, 150)
        }
        canvas.drawPath(gearPath, edgePaint)

        val cutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 8, 8, 10)
            style = Paint.Style.FILL
        }
        for (k in 0 until 6) {
            val ang = Math.toRadians(k * 60.0)
            val hx = cx + (cos(ang) * outerR * 0.58f).toFloat()
            val hy = cy + (sin(ang) * outerR * 0.58f).toFloat()
            canvas.drawCircle(hx, hy, outerR * 0.13f, cutoutPaint)
        }
        canvas.restore()

        val coreR = outerR * 0.40f
        val coreFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 18, 12, 12)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, coreR, coreFill)

        val coreNeon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 7f
            color = Color.argb(a, 255, 38, 38)
            setShadowLayer(22f, 0f, 0f, Color.argb(a, 255, 25, 25))
        }
        canvas.drawCircle(cx, cy, coreR, coreNeon)
    }

    private fun drawHyperrealisticEye(canvas: Canvas, cx: Float, cy: Float, eyeHalfW: Float, alpha: Float) {
        val a = (255 * alpha).toInt()
        val eyeHalfH = eyeHalfW * 0.54f

        val skinGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, eyeHalfW * 1.35f,
                intArrayOf(
                    Color.argb((180 * alpha).toInt(), 58, 36, 30),
                    Color.argb((70 * alpha).toInt(), 25, 15, 14),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawOval(cx - eyeHalfW * 1.3f, cy - eyeHalfH * 1.5f, cx + eyeHalfW * 1.3f, cy + eyeHalfH * 1.5f, skinGlow)

        val eyeShape = Path().apply {
            moveTo(cx - eyeHalfW, cy)
            quadTo(cx, cy - eyeHalfH * 1.35f, cx + eyeHalfW, cy)
            quadTo(cx, cy + eyeHalfH * 1.25f, cx - eyeHalfW, cy)
            close()
        }

        canvas.save()
        canvas.clipPath(eyeShape)

        val scleraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, eyeHalfW,
                intArrayOf(
                    Color.argb(a, 215, 205, 205),
                    Color.argb(a, 135, 115, 115),
                    Color.argb(a, 45, 25, 25)
                ),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cx - eyeHalfW, cy - eyeHalfH, cx + eyeHalfW, cy + eyeHalfH, scleraPaint)

        val irisR = eyeHalfH * 0.86f
        val irisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, irisR,
                intArrayOf(
                    Color.argb(a, 255, 55, 55),
                    Color.argb(a, 155, 15, 18),
                    Color.argb(a, 35, 5, 8)
                ),
                floatArrayOf(0.25f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }

        canvas.drawCircle(cx, cy, irisR, irisPaint)

        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((120 * alpha).toInt(), 255, 120, 120)
            strokeWidth = 2f
        }
        for (deg in 0 until 360 step 10) {
            val rad = Math.toRadians(deg.toDouble())
            val r1 = irisR * 0.48f
            val r2 = irisR * 0.90f
            canvas.drawLine(
                cx + (cos(rad) * r1).toFloat(),
                cy + (sin(rad) * r1).toFloat(),
                cx + (cos(rad) * r2).toFloat(),
                cy + (sin(rad) * r2).toFloat(),
                fiberPaint
            )
        }

        val pupilR = irisR * (0.48f + pulsePhase * 0.03f)
        val pupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 8, 4, 6)
        }
        canvas.drawCircle(cx, cy, pupilR, pupilPaint)

        val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((190 * alpha).toInt(), 255, 255, 255)
        }
        canvas.drawCircle(cx - irisR * 0.42f, cy - irisR * 0.38f, irisR * 0.13f, highlightPaint)
        canvas.drawCircle(cx - irisR * 0.25f, cy - irisR * 0.52f, irisR * 0.06f, highlightPaint)

        canvas.restore()

        val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.argb(a, 25, 15, 15)
        }
        canvas.drawPath(eyeShape, lidPaint)
    }

    private fun drawNeonTendrils(canvas: Canvas, cx: Float, fromY: Float, toY: Float, alpha: Float) {
        val a = (200 * alpha).toInt()
        val boltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = Color.argb(a, 255, 55, 55)
            setShadowLayer(12f, 0f, 0f, Color.argb(a, 255, 20, 20))
        }
        val offsets = floatArrayOf(-55f, -22f, 22f, 55f)
        for ((idx, off) in offsets.withIndex()) {
            val path = Path()
            path.moveTo(cx + off * 0.2f, fromY)
            val midY = (fromY + toY) / 2f
            val wave = sin((energyFlow * 6.28) + idx).toFloat() * 14f
            path.quadTo(cx + off + wave, midY, cx + off * 1.3f, toY)
            canvas.drawPath(path, boltPaint)
        }
    }

    private fun drawNeonPercentage(canvas: Canvas, cx: Float, cy: Float, alpha: Float) {
        val a = (255 * alpha).toInt()
        val numText = "$batteryPct"
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 255, 245, 245)
            textSize = if (themeMode == "heart") width * 0.115f else width * 0.105f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(28f, 0f, 0f, Color.argb(a, 255, 24, 24))
        }

        if (themeMode == "heart") {
            val yOffset = (mainPaint.descent() + mainPaint.ascent()) / 2f
            canvas.drawText("$batteryPct %", cx, cy - yOffset + 6f, mainPaint)
        } else {
            canvas.drawText(numText, cx, cy + width * 0.015f, mainPaint)
            val pctSignPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(a, 255, 210, 210)
                textSize = width * 0.044f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setShadowLayer(16f, 0f, 0f, Color.argb(a, 255, 24, 24))
            }
            canvas.drawText("%", cx, cy + width * 0.068f, pctSignPaint)
        }
    }

    private fun drawClockHeader(canvas: Canvas, cx: Float, topY: Float, alpha: Float) {
        val a = (255 * alpha).toInt()
        val now = Date()
        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val dateRaw = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "MX")).format(now)
        val dateStr = dateRaw.replaceFirstChar { it.uppercase() }

        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 234, 234, 234)
            textSize = width * 0.165f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }

        canvas.drawText(timeStr, cx, topY, timePaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 181, 181, 181)
            textSize = width * 0.036f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(dateStr, cx, topY + width * 0.062f, datePaint)

        val lockY = topY + width * 0.115f
        val lockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 204, 204, 204)
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        val bw = 28f
        val bh = 22f
        canvas.drawRoundRect(cx - bw / 2, lockY, cx + bw / 2, lockY + bh, 5f, 5f, lockPaint)
        canvas.drawArc(cx - 9f, lockY - 14f, cx + 9f, lockY + 6f, 180f, 180f, false, lockPaint)
    }

    private fun drawCableAndPlug(canvas: Canvas, cx: Float, plugTopY: Float, endY: Float, riseProgress: Float) {
        if (riseProgress <= 0f) return
        val a = (255 * riseProgress).toInt()
        val slideOffset = (1f - riseProgress) * 90f

        canvas.save()
        canvas.translate(0f, slideOffset)

        val neonRed = Color.argb(a, 255, 46, 46)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            color = neonRed
            setShadowLayer(16f, 0f, 0f, neonRed)
        }
        val bodyFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#141416")
            this.alpha = a
        }

        val tipW = 34f
        val tipH = 30f
        val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 122, 122, 130)
            style = Paint.Style.FILL
        }
        canvas.drawRect(cx - tipW / 2, plugTopY, cx + tipW / 2, plugTopY + tipH, tipPaint)
        canvas.drawRect(cx - tipW / 2, plugTopY, cx + tipW / 2, plugTopY + tipH, glowPaint)

        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(a, 24, 24, 26) }
        canvas.drawRect(cx - 10f, plugTopY + 10f, cx - 3f, plugTopY + 17f, pinPaint)
        canvas.drawRect(cx + 3f, plugTopY + 10f, cx + 10f, plugTopY + 17f, pinPaint)

        val bodyTop = plugTopY + tipH
        val bodyW = 48f
        val bodyH = 66f
        val bodyRect = RectF(cx - bodyW / 2, bodyTop, cx + bodyW / 2, bodyTop + bodyH)
        canvas.drawRoundRect(bodyRect, 6f, 6f, bodyFill)
        canvas.drawRoundRect(bodyRect, 6f, 6f, glowPaint)

        val neckTop = bodyTop + bodyH
        val neckW = 22f
        val neckH = 26f
        val neckRect = RectF(cx - neckW / 2, neckTop, cx + neckW / 2, neckTop + neckH)
        canvas.drawRect(neckRect, bodyFill)
        canvas.drawRect(neckRect, glowPaint)

        val cordTop = neckTop + neckH
        val cordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 42, 21, 21)
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(cx, cordTop, cx, endY, cordPaint)

        val pulseY = endY - (energyFlow * (endY - cordTop))
        val energyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 6f
            shader = LinearGradient(
                cx, pulseY + 55f, cx, pulseY - 55f,
                intArrayOf(Color.TRANSPARENT, neonRed, Color.argb(a, 255, 255, 255), neonRed, Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
            setShadowLayer(18f, 0f, 0f, neonRed)
        }
        canvas.drawLine(cx, cordTop, cx, endY, energyPaint)

        canvas.restore()
    }

    private fun drawBottomStatus(canvas: Canvas, cx: Float, baseY: Float, alpha: Float) {
        if (alpha <= 0f) return
        val a = (255 * alpha).toInt()
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 255, 69, 69)
            textSize = width * 0.044f
            textAlign = Paint.Align.CENTER

            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(12f, 0f, 0f, Color.argb(a, 255, 0, 0))
        }
        canvas.drawText("Cargando... $batteryPct%", cx, baseY, mainPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(a, 158, 158, 158)
            textSize = width * 0.034f
            textAlign = Paint.Align.CENTER
        }
        val modeLabel = if (isFastCharge) "Carga rápida activa" else "Carga estándar activa"
        canvas.drawText(modeLabel, cx, baseY + width * 0.048f, subPaint)
    }
}


