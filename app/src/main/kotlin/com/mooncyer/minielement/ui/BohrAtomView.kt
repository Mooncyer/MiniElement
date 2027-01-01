package com.mooncyer.minielement.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import mini.ui.MiniTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Static, hardware-accelerated Bohr electron shell diagram.
 * Zero idle animations or allocations in onDraw().
 */
class BohrAtomView(
    context: Context,
    private val symbol: String,
    private val shells: IntArray,
    private val tokens: MiniTokens,
    private val accentColor: Int,
) : View(context) {
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 1.1f
        color = (tokens.colors.outline and 0x00FFFFFF) or 0x77000000
    }
    private val nucleusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accentColor
    }
    private val electronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = tokens.colors.accent
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = tokens.colors.background
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val availW = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            (156f * density).toInt()
        } else {
            MeasureSpec.getSize(widthMeasureSpec)
        }
        val narrow = availW < (210f * density)
        val maxSize = ((if (narrow) 128f else 180f) * density).toInt()
        val desired = ((if (narrow) 120f else 156f) * density).toInt()
        val w = when (MeasureSpec.getMode(widthMeasureSpec)) {
            MeasureSpec.EXACTLY -> availW
            MeasureSpec.AT_MOST -> min(availW, maxSize)
            else -> desired
        }
        val size = min(w, maxSize).coerceAtLeast((92f * density).toInt())
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(size, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxRadius = min(width, height) * 0.45f
        if (maxRadius <= 0f) return

        val shellCount = shells.size.coerceAtLeast(1)
        val nucleusR = (maxRadius * 0.23f).coerceAtLeast(14f * resources.displayMetrics.density)
        val step = if (shellCount > 0) (maxRadius - nucleusR) / shellCount else 0f
        val electronR = (maxRadius * (if (shellCount >= 6) 0.030f else 0.042f))
            .coerceIn(1.8f * resources.displayMetrics.density, 4.2f * resources.displayMetrics.density)

        for (i in 0 until shellCount) {
            val r = nucleusR + step * (i + 1)
            canvas.drawCircle(cx, cy, r, ringPaint)
            val count = shells[i]
            if (count <= 0) continue
            val angleStep = (2.0 * PI) / count
            val phase = -PI / 2.0 + (i * 0.31)
            for (e in 0 until count) {
                val theta = phase + e * angleStep
                val ex = cx + (r * cos(theta)).toFloat()
                val ey = cy + (r * sin(theta)).toFloat()
                canvas.drawCircle(ex, ey, electronR, electronPaint)
            }
        }

        canvas.drawCircle(cx, cy, nucleusR, nucleusPaint)
        textPaint.textSize = nucleusR * 0.92f
        val fm = textPaint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(symbol, cx, baseline, textPaint)
    }
}
