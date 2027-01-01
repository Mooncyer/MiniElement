package com.mooncyer.minielement.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.OverScroller
import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.SolubilityData
import mini.ui.MiniTokens
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compact 2D pannable solubility matrix with frozen row/column headers.
 * Optimized for zero idle redraws and smooth 60/120Hz scrolling.
 */
class SolubilityMatrixView(
    context: Context,
    private val data: SolubilityData,
    private val tokens: MiniTokens,
    private val onCellTap: (cationLabel: String, anionLabel: String, code: String) -> Unit,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val isLight = !tokens.isDark
    private val cellW = 40f * density
    private val cellH = 34f * density
    private val headerW = 50f * density
    private val headerH = 32f * density
    private val gap = 2f * density
    private val radius = 5f * density

    private var offsetX = 0f
    private var offsetY = 0f
    private var selectedRow = -1
    private var selectedCol = -1
    private val scroller = OverScroller(context)
    private val rect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val selectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = max(1.5f, density * 1.5f)
        color = tokens.colors.accent
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val codeLabels = mapOf(
        "S" to context.getString(R.string.sol_code_s),
        "SS" to context.getString(R.string.sol_code_ss),
        "I" to context.getString(R.string.sol_code_i),
        "D" to context.getString(R.string.sol_code_d),
        "N" to context.getString(R.string.sol_code_n),
    )

    private val gesture = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            scroller.forceFinished(true)
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            offsetX -= dx
            offsetY -= dy
            clamp()
            invalidate()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            val maxX = maxScrollX().roundToInt()
            val maxY = maxScrollY().roundToInt()
            scroller.fling(
                (-offsetX).roundToInt().coerceIn(0, maxX),
                (-offsetY).roundToInt().coerceIn(0, maxY),
                (-vx).roundToInt(), (-vy).roundToInt(),
                0, maxX, 0, maxY,
            )
            postOnAnimation(flingRunnable)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (e.x < headerW || e.y < headerH) return false
            val col = ((e.x - headerW - offsetX) / (cellW + gap)).toInt()
            val row = ((e.y - headerH - offsetY) / (cellH + gap)).toInt()
            if (row in data.cations.indices && col in data.anions.indices) {
                selectedRow = row
                selectedCol = col
                invalidate()
                val c = data.cations[row]
                val a = data.anions[col]
                val code = data.matrix[c.id]?.getOrNull(col) ?: "N"
                onCellTap(c.label, a.label, code)
                return true
            }
            return false
        }
    })

    private val flingRunnable = object : Runnable {
        override fun run() {
            if (scroller.computeScrollOffset()) {
                offsetX = -scroller.currX.toFloat()
                offsetY = -scroller.currY.toFloat()
                clamp()
                invalidate()
                postOnAnimation(this)
            }
        }
    }

    init {
        isClickable = true
        contentDescription = context.getString(R.string.solubility_title)
    }

    /** Reports whether the matrix can still scroll vertically along [direction] (+1 or -1). */
    fun canHandleCrown(direction: Int): Boolean =
        if (direction > 0) offsetY > -maxScrollY() + 0.5f else offsetY < -0.5f

    override fun scrollBy(x: Int, y: Int) {
        offsetX -= x
        offsetY -= y
        clamp()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(flingRunnable)
        scroller.forceFinished(true)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        clamp()
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            parent?.requestDisallowInterceptTouchEvent(false)
            performClick()
        } else if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return gesture.onTouchEvent(event) || super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun contentW(): Float = data.anions.size * (cellW + gap)
    private fun contentH(): Float = data.cations.size * (cellH + gap)
    private fun maxScrollX(): Float = max(0f, contentW() - (width - headerW))
    private fun maxScrollY(): Float = max(0f, contentH() - (height - headerH))

    private fun clamp() {
        offsetX = offsetX.coerceIn(-maxScrollX(), 0f)
        offsetY = offsetY.coerceIn(-maxScrollY(), 0f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(tokens.colors.background)
        val fm = textPaint.fontMetrics
        val textOffset = -(fm.ascent + fm.descent) * 0.5f

        // Data cells clipped below/right of frozen headers
        canvas.save()
        canvas.clipRect(headerW, headerH, width.toFloat(), height.toFloat())
        for (r in data.cations.indices) {
            val y = headerH + offsetY + r * (cellH + gap)
            if (y + cellH < headerH || y > height) continue
            val rowVals = data.matrix[data.cations[r].id] ?: continue
            for (c in data.anions.indices) {
                val x = headerW + offsetX + c * (cellW + gap)
                if (x + cellW < headerW || x > width) continue
                val code = rowVals.getOrElse(c) { "N" }
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                rect.set(x, y, x + cellW, y + cellH)
                fillPaint.color = bg
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                if (r == selectedRow && c == selectedCol) {
                    val half = selectPaint.strokeWidth * 0.5f
                    rect.inset(half, half)
                    canvas.drawRoundRect(rect, (radius - half).coerceAtLeast(1f), (radius - half).coerceAtLeast(1f), selectPaint)
                }
                textPaint.color = fg
                canvas.drawText(codeLabels[code] ?: code, x + cellW * 0.5f, y + cellH * 0.5f + textOffset, textPaint)
            }
        }
        canvas.restore()

        // Column headers (anions)
        canvas.save()
        canvas.clipRect(headerW, 0f, width.toFloat(), headerH)
        for (c in data.anions.indices) {
            val x = headerW + offsetX + c * (cellW + gap)
            if (x + cellW < headerW || x > width) continue
            rect.set(x, 0f, x + cellW, headerH - gap)
            fillPaint.color = tokens.colors.surface
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            textPaint.color = tokens.colors.accent
            canvas.drawText(data.anions[c].label, x + cellW * 0.5f, (headerH - gap) * 0.5f + textOffset, textPaint)
        }
        canvas.restore()

        // Row headers (cations)
        canvas.save()
        canvas.clipRect(0f, headerH, headerW, height.toFloat())
        for (r in data.cations.indices) {
            val y = headerH + offsetY + r * (cellH + gap)
            if (y + cellH < headerH || y > height) continue
            rect.set(0f, y, headerW - gap, y + cellH)
            fillPaint.color = tokens.colors.surface
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            textPaint.color = tokens.colors.onSurface
            canvas.drawText(data.cations[r].label, (headerW - gap) * 0.5f, y + cellH * 0.5f + textOffset, textPaint)
        }
        canvas.restore()

        // Top-left corner badge
        rect.set(0f, 0f, headerW - gap, headerH - gap)
        fillPaint.color = tokens.colors.background
        canvas.drawRect(rect, fillPaint)
        textPaint.color = tokens.colors.muted
        canvas.drawText("±", (headerW - gap) * 0.5f, (headerH - gap) * 0.5f + textOffset, textPaint)
    }
}
