package com.example.steps.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders a crisp Apple Fitness Activity-style step ring into a tightly bounded Bitmap
 * for RemoteViews / Glance rendering (strictly well below Android's RemoteViews bitmap cap).
 */
object StepsWidgetRingRenderer {

    private const val MIN_SIZE_PX = 96
    private const val MAX_SIZE_PX = 240

    fun renderRingBitmap(
        progress: Float,
        baseColorArgb: Int,
        sizePx: Int = 180
    ): Bitmap {
        val clampedPx = sizePx.coerceIn(MIN_SIZE_PX, MAX_SIZE_PX)
        val bitmap = Bitmap.createBitmap(clampedPx, clampedPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokePx = max(12f, clampedPx * 0.145f)
        val center = clampedPx / 2f
        val radius = (clampedPx - strokePx) / 2f - 2f
        val oval = RectF(
            center - radius,
            center - radius,
            center + radius,
            center + radius
        )

        val trackColor = ColorUtils.setAlphaComponent(baseColorArgb, 51) // 20% opacity track
        val startTint = ColorUtils.blendARGB(baseColorArgb, Color.WHITE, 0.12f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            color = trackColor
        }
        canvas.drawArc(oval, -90f, 360f, false, trackPaint)

        val clamped = progress.coerceIn(0f, 2f)
        if (clamped <= 0f) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = startTint
            }
            canvas.drawCircle(center, center - radius, strokePx / 2f, dotPaint)
            return bitmap
        }

        val sweepGradient = SweepGradient(
            center,
            center,
            intArrayOf(startTint, baseColorArgb, baseColorArgb),
            floatArrayOf(0f, 0.75f, 1f)
        ).apply {
            val matrix = Matrix()
            matrix.setRotate(-90f, center, center)
            setLocalMatrix(matrix)
        }

        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeCap = Paint.Cap.ROUND
            shader = sweepGradient
        }

        if (clamped <= 1f) {
            val sweep = (clamped * 360f).coerceAtLeast(2f)
            canvas.drawArc(oval, -90f, sweep, false, arcPaint)
        } else {
            // Base completed lap
            val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokePx
                strokeCap = Paint.Cap.ROUND
                color = baseColorArgb
            }
            canvas.drawArc(oval, -90f, 360f, false, basePaint)

            // Wrap-over second lap with subtle dark depth shadow beneath the end cap
            val overSweep = (clamped - 1f).coerceIn(0.01f, 1f) * 360f
            val endRad = (-90f + overSweep) * PI / 180.0
            val capX = center + radius * cos(endRad).toFloat()
            val capY = center + radius * sin(endRad).toFloat()
            val shadowX = capX + (strokePx * 0.18f) * (-sin(endRad)).toFloat()
            val shadowY = capY + (strokePx * 0.18f) * cos(endRad).toFloat()
            val shadowRadius = strokePx * 0.78f

            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = RadialGradient(
                    shadowX,
                    shadowY,
                    shadowRadius,
                    intArrayOf(
                        Color.argb((0.45f * 255).roundToInt(), 0, 0, 0),
                        Color.argb((0.18f * 255).roundToInt(), 0, 0, 0),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(shadowX, shadowY, shadowRadius, shadowPaint)
            canvas.drawArc(oval, -90f, overSweep, false, arcPaint)
        }

        return bitmap
    }
}
