package com.mooncyer.minielement.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.widget.OverScroller
import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.SolubilityData
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Compact 2D pannable and zoomable solubility matrix with frozen row/column headers.
 * Optimized for zero idle redraws, zero per-frame allocations, and smooth 60/120Hz scrolling.
 */
class SolubilityMatrixView(
    context: Context,
    private val data: SolubilityData,
    private val tokens: MiniTokens,
    private val onCellTap: (cationLabel: String, anionLabel: String, code: String) -> Unit,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val isLight = !tokens.isDark
    private val baseCellW = 40f * density
    private val baseCellH = 34f * density
    private val baseHeaderW = 50f * density
    private val baseHeaderH = 32f * density
    private val baseGap = 2f * density
    private val baseRadius = 5f * density
    private val baseTextSize = 11.5f * density

    private var scale = 1f
    private var minScale = 0.45f
    private val maxScale = 2.6f
    private var offsetX = 0f
    private var offsetY = 0f
    private var selectedRow = -1
    private var selectedCol = -1
    private var zoomAnimator: ValueAnimator? = null

    var motionEnabled: Boolean = true
    var crownAxis: CrownAxis = CrownAxis.Y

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
        textSize = baseTextSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val codeLabels = mapOf(
        "S" to context.getString(R.string.sol_code_s),
        "SS" to context.getString(R.string.sol_code_ss),
        "I" to context.getString(R.string.sol_code_i),
        "D" to context.getString(R.string.sol_code_d),
        "N" to context.getString(R.string.sol_code_n),
    )

    private val zoomHelper = ZoomGestureHelper(
        context = context,
        currentScale = { scale },
        onDownCancel = {
            zoomAnimator?.cancel()
            scroller.forceFinished(true)
        },
        onScroll = { dx, dy ->
            offsetX -= dx
            offsetY -= dy
            clamp()
            invalidate()
        },
        onFling = { vx, vy ->
            val maxX = maxScrollX().roundToInt()
            val maxY = maxScrollY().roundToInt()
            scroller.fling(
                (-offsetX).roundToInt().coerceIn(0, maxX),
                (-offsetY).roundToInt().coerceIn(0, maxY),
                (-vx).roundToInt(), (-vy).roundToInt(),
                0, maxX, 0, maxY,
            )
            postOnAnimation(flingRunnable)
        },
        onScaleTo = { targetScale, anchorX, anchorY, focusX, focusY ->
            val prevScale = scale
            val nextScale = targetScale.coerceIn(minScale, maxScale)
            if (nextScale != prevScale) {
                val wx = (anchorX - baseHeaderW * prevScale - offsetX) / prevScale
                val wy = (anchorY - baseHeaderH * prevScale - offsetY) / prevScale
                scale = nextScale
                offsetX = focusX - baseHeaderW * nextScale - wx * nextScale
                offsetY = focusY - baseHeaderH * nextScale - wy * nextScale
                clamp()
                invalidate()
            }
        },
        onDoubleTapReset = { tapX, tapY ->
            if (abs(scale - 1f) > 0.02f) {
                animateZoomTo(1f, tapX, tapY)
            }
        },
        onSingleTap = { x, y ->
            val hw = baseHeaderW * scale
            val hh = baseHeaderH * scale
            if (x < hw || y < hh) return@ZoomGestureHelper false
            val col = ((x - hw - offsetX) / ((baseCellW + baseGap) * scale)).toInt()
            val row = ((y - hh - offsetY) / ((baseCellH + baseGap) * scale)).toInt()
            if (row in data.cations.indices && col in data.anions.indices) {
                selectedRow = row
                selectedCol = col
                invalidate()
                val c = data.cations[row]
                val a = data.anions[col]
                val code = data.matrix[c.id]?.getOrNull(col) ?: "N"
                onCellTap(c.label, a.label, code)
                return@ZoomGestureHelper true
            }
            false
        },
    )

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

    fun viewportState(): FloatArray = floatArrayOf(scale, offsetX, offsetY)

    fun restoreViewportState(state: FloatArray?) {
        if (state != null && state.size == 3 && state[0].isFinite() && state[1].isFinite() && state[2].isFinite()) {
            scale = state[0].coerceIn(minScale, maxScale)
            offsetX = state[1]
            offsetY = state[2]
            clamp()
            invalidate()
        }
    }

    fun zoomIn() = animateZoomTo((scale * 1.32f).coerceIn(minScale, maxScale), width * 0.5f, height * 0.5f)
    fun zoomOut() = animateZoomTo((scale / 1.32f).coerceIn(minScale, maxScale), width * 0.5f, height * 0.5f)
    fun fitMatrix() = animateZoomTo(minScale, width * 0.5f, height * 0.5f)

    /** Reports whether the matrix can still scroll or zoom along [direction] (+1 clockwise/down/in or -1). */
    fun canHandleCrown(direction: Int): Boolean = when (crownAxis) {
        CrownAxis.Y -> if (direction > 0) offsetY > -maxScrollY() + 0.5f else offsetY < -0.5f
        CrownAxis.X -> if (direction > 0) offsetX > -maxScrollX() + 0.5f else offsetX < -0.5f
        CrownAxis.ZOOM -> if (direction > 0) scale < maxScale - 0.005f else scale > minScale + 0.005f
    }

    fun handleCrownPixels(dyPixels: Int) {
        if (dyPixels == 0) return
        zoomAnimator?.cancel()
        scroller.forceFinished(true)
        when (crownAxis) {
            CrownAxis.Y -> {
                offsetY -= dyPixels
                clamp()
                invalidate()
            }
            CrownAxis.X -> {
                offsetX -= dyPixels
                clamp()
                invalidate()
            }
            CrownAxis.ZOOM -> {
                val factor = crownZoomFactor(dyPixels)
                val nextScale = (scale * factor).coerceIn(minScale, maxScale)
                if (nextScale != scale) {
                    applyZoomAround(nextScale, width * 0.5f, height * 0.5f)
                }
            }
        }
    }

    /** Stops pending zoom or fling motion when the host Activity enters background. */
    fun stopTransientMotion() {
        removeCallbacks(flingRunnable)
        scroller.forceFinished(true)
        zoomAnimator?.cancel()
        zoomAnimator = null
        zoomHelper.cancel()
    }

    override fun canScrollVertically(direction: Int): Boolean = canHandleCrown(direction)

    override fun scrollBy(x: Int, y: Int) {
        if (x != 0) {
            offsetX -= x
            clamp()
            invalidate()
        }
        if (y != 0) {
            handleCrownPixels(y)
        }
    }

    override fun onDetachedFromWindow() {
        stopTransientMotion()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val totalW = baseHeaderW + unscaledContentW()
        val totalH = baseHeaderH + unscaledContentH()
        minScale = min(w / totalW, h / totalH).coerceIn(0.30f, 1f)
        scale = scale.coerceIn(minScale, maxScale)
        clamp()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        val handled = zoomHelper.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            parent?.requestDisallowInterceptTouchEvent(false)
            performClick()
        } else if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled || super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun animateZoomTo(targetScale: Float, focusX: Float, focusY: Float) {
        zoomAnimator?.cancel()
        scroller.forceFinished(true)
        val startScale = scale
        if (!motionEnabled || !MiniTransitions.isEnabled(context) || abs(targetScale - startScale) < 0.005f) {
            applyZoomAround(targetScale, focusX, focusY)
            return
        }
        val wx = (focusX - baseHeaderW * startScale - offsetX) / startScale
        val wy = (focusY - baseHeaderH * startScale - offsetY) / startScale
        zoomAnimator = ValueAnimator.ofFloat(startScale, targetScale).apply {
            duration = tokens.motion.dialogEnterMs.toLong()
            interpolator = MiniTransitions.interpolator(tokens.motion.standardEasing)
            addUpdateListener { anim ->
                val s = anim.animatedValue as Float
                scale = s
                offsetX = focusX - baseHeaderW * s - wx * s
                offsetY = focusY - baseHeaderH * s - wy * s
                clamp()
                invalidate()
            }
            start()
        }
    }

    private fun applyZoomAround(nextScale: Float, focusX: Float, focusY: Float) {
        val prevScale = scale
        val wx = (focusX - baseHeaderW * prevScale - offsetX) / prevScale
        val wy = (focusY - baseHeaderH * prevScale - offsetY) / prevScale
        scale = nextScale
        offsetX = focusX - baseHeaderW * nextScale - wx * nextScale
        offsetY = focusY - baseHeaderH * nextScale - wy * nextScale
        clamp()
        invalidate()
    }

    private fun unscaledContentW(): Float = data.anions.size * (baseCellW + baseGap)
    private fun unscaledContentH(): Float = data.cations.size * (baseCellH + baseGap)
    private fun maxScrollX(): Float = max(0f, unscaledContentW() * scale - (width - baseHeaderW * scale))
    private fun maxScrollY(): Float = max(0f, unscaledContentH() * scale - (height - baseHeaderH * scale))

    private fun clamp() {
        offsetX = offsetX.coerceIn(-maxScrollX(), 0f)
        offsetY = offsetY.coerceIn(-maxScrollY(), 0f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(tokens.colors.background)
        val cw = baseCellW * scale
        val ch = baseCellH * scale
        val hw = baseHeaderW * scale
        val hh = baseHeaderH * scale
        val g = baseGap * scale
        val r = (baseRadius * scale).coerceAtLeast(1.5f)
        textPaint.textSize = (baseTextSize * scale).coerceAtLeast(6.5f)
        val fm = textPaint.fontMetrics
        val textOffset = -(fm.ascent + fm.descent) * 0.5f

        // Data cells clipped below/right of frozen headers
        canvas.save()
        canvas.clipRect(hw, hh, width.toFloat(), height.toFloat())
        for (rIdx in data.cations.indices) {
            val y = hh + offsetY + rIdx * (ch + g)
            if (y + ch < hh || y > height) continue
            val rowVals = data.matrix[data.cations[rIdx].id] ?: continue
            for (cIdx in data.anions.indices) {
                val x = hw + offsetX + cIdx * (cw + g)
                if (x + cw < hw || x > width) continue
                val code = rowVals.getOrElse(cIdx) { "N" }
                val (bg, fg) = ThemePalette.solubilityColors(code, isLight)
                rect.set(x, y, x + cw, y + ch)
                fillPaint.color = bg
                canvas.drawRoundRect(rect, r, r, fillPaint)
                if (rIdx == selectedRow && cIdx == selectedCol) {
                    val half = selectPaint.strokeWidth * 0.5f
                    rect.inset(half, half)
                    canvas.drawRoundRect(rect, (r - half).coerceAtLeast(1f), (r - half).coerceAtLeast(1f), selectPaint)
                }
                textPaint.color = fg
                canvas.drawText(codeLabels[code] ?: code, x + cw * 0.5f, y + ch * 0.5f + textOffset, textPaint)
            }
        }
        canvas.restore()

        // Column headers (anions)
        canvas.save()
        canvas.clipRect(hw, 0f, width.toFloat(), hh)
        for (cIdx in data.anions.indices) {
            val x = hw + offsetX + cIdx * (cw + g)
            if (x + cw < hw || x > width) continue
            rect.set(x, 0f, x + cw, (hh - g).coerceAtLeast(1f))
            fillPaint.color = tokens.colors.surface
            canvas.drawRoundRect(rect, r, r, fillPaint)
            textPaint.color = tokens.colors.accent
            canvas.drawText(data.anions[cIdx].label, x + cw * 0.5f, (hh - g) * 0.5f + textOffset, textPaint)
        }
        canvas.restore()

        // Row headers (cations)
        canvas.save()
        canvas.clipRect(0f, hh, hw, height.toFloat())
        for (rIdx in data.cations.indices) {
            val y = hh + offsetY + rIdx * (ch + g)
            if (y + ch < hh || y > height) continue
            rect.set(0f, y, (hw - g).coerceAtLeast(1f), y + ch)
            fillPaint.color = tokens.colors.surface
            canvas.drawRoundRect(rect, r, r, fillPaint)
            textPaint.color = tokens.colors.onSurface
            canvas.drawText(data.cations[rIdx].label, (hw - g) * 0.5f, y + ch * 0.5f + textOffset, textPaint)
        }
        canvas.restore()

        // Top-left corner badge
        rect.set(0f, 0f, (hw - g).coerceAtLeast(1f), (hh - g).coerceAtLeast(1f))
        fillPaint.color = tokens.colors.background
        canvas.drawRect(rect, fillPaint)
        textPaint.color = tokens.colors.muted
        canvas.drawText("±", (hw - g) * 0.5f, (hh - g) * 0.5f + textOffset, textPaint)
    }
}
