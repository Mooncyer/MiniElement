package com.mooncyer.minielement.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import com.mooncyer.minielement.R
import com.mooncyer.minielement.data.ElementCategory
import com.mooncyer.minielement.data.ElementItem
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class TableFilter {
    ALL,
    RADIOACTIVE,
    ALKALI_METAL,
    ALKALINE_EARTH,
    TRANSITION_METAL,
    POST_TRANSITION,
    METALLOID,
    NONMETAL,
    NOBLE_GAS,
    LANTHANIDE,
    ACTINIDE;

    fun matches(item: ElementItem): Boolean = when (this) {
        ALL -> true
        RADIOACTIVE -> item.radioactive
        ALKALI_METAL -> item.category == ElementCategory.ALKALI_METAL
        ALKALINE_EARTH -> item.category == ElementCategory.ALKALINE_EARTH
        TRANSITION_METAL -> item.category == ElementCategory.TRANSITION_METAL
        POST_TRANSITION -> item.category == ElementCategory.POST_TRANSITION
        METALLOID -> item.category == ElementCategory.METALLOID
        NONMETAL -> item.category == ElementCategory.NONMETAL
        NOBLE_GAS -> item.category == ElementCategory.NOBLE_GAS
        LANTHANIDE -> item.category == ElementCategory.LANTHANIDE
        ACTINIDE -> item.category == ElementCategory.ACTINIDE
    }
}

enum class CrownAxis { Y, X, ZOOM }

/**
 * Hardware-accelerated 2D canvas periodic table (18 cols x 7 periods + La/Ac block).
 *
 * Performance & 60Hz/120Hz notes:
 * - Zero object allocations inside onDraw().
 * - Uses OverScroller + postOnAnimation (elapsed-time physics, identical feel on 60/90/120Hz).
 * - Zero idle redraws: only invalidates while panning, flinging, or zooming.
 * - Supports pan, pinch-zoom, double-tap fit/zoom, and OPPO/Standard crown scroll.
 */
class PeriodicTableView(
    context: Context,
    private val elements: List<ElementItem>,
    private val tokens: MiniTokens,
    private val isZh: Boolean,
    private val onElementClick: (ElementItem) -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val isLight = !tokens.isDark
    private val baseCellW = 46f * density
    private val baseCellH = 52f * density
    private val baseGap = 2.5f * density
    private val fBlockGapFactor = 0.45f
    private val cornerBase = 6f * density
    private val padBase = 8f * density
    private val headerHBase = 16f * density

    private val totalCols = 18
    private val totalRows = 10 // rows 0..6 main, row 7 spacer (shorter), rows 8..9 La/Ac

    private var scale = 1f
    private var minScale = 0.22f
    private var maxScale = 2.4f
    private var offsetX = 0f
    private var offsetY = 0f
    private var initializedViewport = false
    private var zoomAnimator: ValueAnimator? = null

    var activeFilter: TableFilter = TableFilter.ALL
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var motionEnabled: Boolean = true

    var crownAxis: CrownAxis = CrownAxis.Y

    private val scroller = OverScroller(context)
    private val cellRect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = max(1f, density * 1.1f)
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
    }
    private val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = tokens.colors.muted
    }
    private val radPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isLight) 0xFF9E2926.toInt() else 0xFFFFB4AB.toInt()
    }

    // Cached style table per category to avoid allocating CategoryStyle in onDraw.
    private val catStyles = ElementCategory.entries.map { ThemePalette.categoryStyle(it, isLight) }
    private val gridIndex: Array<Array<ElementItem?>> = Array(totalRows) { arrayOfNulls(totalCols) }

    // Pre-resolved strings to avoid Context.getString() inside onDraw.
    private val laSlot = context.getString(R.string.lanthanide_slot)
    private val acSlot = context.getString(R.string.actinide_slot)
    private val laRowLabel = context.getString(R.string.lanthanide_row)
    private val acRowLabel = context.getString(R.string.actinide_row)
    private val groupHeaders = Array(18) { (it + 1).toString() }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            zoomAnimator?.cancel()
            scroller.forceFinished(true)
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoomAnimator?.cancel()
            scroller.forceFinished(true)
            val prevScale = scale
            val nextScale = (prevScale * detector.scaleFactor).coerceIn(minScale, maxScale)
            if (nextScale != prevScale) {
                val fx = detector.focusX
                val fy = detector.focusY
                val worldX = (fx - offsetX) / prevScale
                val worldY = (fy - offsetY) / prevScale
                scale = nextScale
                offsetX = fx - worldX * nextScale
                offsetY = fy - worldY * nextScale
                clampOffsets()
                invalidate()
            }
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            zoomAnimator?.cancel()
            scroller.forceFinished(true)
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (scaleDetector.isInProgress) return false
            offsetX -= distanceX
            offsetY -= distanceY
            clampOffsets()
            invalidate()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (scaleDetector.isInProgress) return false
            val maxX = maxScrollX().roundToInt()
            val maxY = maxScrollY().roundToInt()
            val startX = (-offsetX).roundToInt().coerceIn(0, maxX)
            val startY = (-offsetY).roundToInt().coerceIn(0, maxY)
            scroller.fling(
                startX, startY,
                (-velocityX).roundToInt(), (-velocityY).roundToInt(),
                0, maxX, 0, maxY,
            )
            postOnAnimation(flingRunnable)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            hitTest(e.x, e.y)?.let { item ->
                onElementClick(item)
                return true
            }
            val slotRow = hitTestPlaceholderSlot(e.x, e.y)
            if (slotRow != null) {
                panToRow(slotRow)
                return true
            }
            return false
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val target = if (scale < minScale * 1.6f) {
                min(1.05f, maxScale)
            } else {
                minScale
            }
            animateZoomTo(target, e.x, e.y)
            return true
        }
    })

    private val flingRunnable = object : Runnable {
        override fun run() {
            if (scroller.computeScrollOffset()) {
                offsetX = -scroller.currX.toFloat()
                offsetY = -scroller.currY.toFloat()
                clampOffsets()
                invalidate()
                postOnAnimation(this)
            }
        }
    }

    init {
        isClickable = true
        isFocusable = true
        contentDescription = context.getString(R.string.table_title)
        for (el in elements) {
            if (el.row in 0 until totalRows && el.col in 0 until totalCols) {
                gridIndex[el.row][el.col] = el
            }
        }
    }

    fun viewportState(): FloatArray = floatArrayOf(scale, offsetX, offsetY)

    fun restoreViewportState(state: FloatArray?) {
        if (state != null && state.size == 3 && state[0].isFinite() && state[1].isFinite() && state[2].isFinite()) {
            scale = state[0]
            offsetX = state[1]
            offsetY = state[2]
            initializedViewport = true
            clampOffsets()
            invalidate()
        }
    }

    fun zoomIn() = animateZoomTo((scale * 1.32f).coerceIn(minScale, maxScale), width * 0.5f, height * 0.5f)
    fun zoomOut() = animateZoomTo((scale / 1.32f).coerceIn(minScale, maxScale), width * 0.5f, height * 0.5f)
    fun fitTable() = animateZoomTo(minScale, width * 0.5f, height * 0.5f)

    /** Reports whether the canvas can still scroll or zoom along [direction] (+1 or -1). */
    fun canHandleCrown(direction: Int): Boolean = when (crownAxis) {
        CrownAxis.Y -> if (direction > 0) offsetY > -maxScrollY() + 0.5f else offsetY < -0.5f
        CrownAxis.X -> if (direction > 0) offsetX > -maxScrollX() + 0.5f else offsetX < -0.5f
        CrownAxis.ZOOM -> if (direction > 0) scale > minScale + 0.005f else scale < maxScale - 0.005f
    }

    /** Consumes crown delta (called by Activity's CrownDispatcher target wrapper or direct route). */
    fun handleCrownPixels(dyPixels: Int) {
        if (dyPixels == 0) return
        zoomAnimator?.cancel()
        scroller.forceFinished(true)
        when (crownAxis) {
            CrownAxis.Y -> {
                offsetY -= dyPixels
                clampOffsets()
                invalidate()
            }
            CrownAxis.X -> {
                offsetX -= dyPixels
                clampOffsets()
                invalidate()
            }
            CrownAxis.ZOOM -> {
                val factor = (1f - dyPixels * 0.0045f).coerceIn(0.85f, 1.18f)
                val prevScale = scale
                val nextScale = (prevScale * factor).coerceIn(minScale, maxScale)
                if (nextScale != prevScale) {
                    val fx = width * 0.5f
                    val fy = height * 0.5f
                    val wx = (fx - offsetX) / prevScale
                    val wy = (fy - offsetY) / prevScale
                    scale = nextScale
                    offsetX = fx - wx * nextScale
                    offsetY = fy - wy * nextScale
                    clampOffsets()
                    invalidate()
                }
            }
        }
    }

    override fun scrollBy(x: Int, y: Int) {
        // Supports MiniUI CrownDispatcher calling view.scrollBy(0, pixels).
        if (x != 0) {
            offsetX -= x
            clampOffsets()
            invalidate()
        }
        if (y != 0) {
            handleCrownPixels(y)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(flingRunnable)
        scroller.forceFinished(true)
        zoomAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val fitX = w / contentWidthUnscaled()
        val fitY = h / contentHeightUnscaled()
        minScale = min(fitX, fitY).coerceIn(0.16f, 1.2f)
        if (!initializedViewport) {
            initializedViewport = true
            val widthDp = w / density
            // Wide tablets/cars fit nicely; tiny watches start zoomed to readable ~44dp tiles.
            scale = if (widthDp >= 720f) minScale else (0.94f).coerceIn(minScale, maxScale)
            offsetX = 0f
            offsetY = 0f
        } else {
            scale = scale.coerceIn(minScale, maxScale)
        }
        clampOffsets()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val scaled = scaleDetector.onTouchEvent(event)
        val gestured = gestureDetector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        } else if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return scaled || gestured || super.onTouchEvent(event)
    }

    private fun animateZoomTo(targetScale: Float, focusX: Float, focusY: Float) {
        zoomAnimator?.cancel()
        scroller.forceFinished(true)
        val startScale = scale
        if (!motionEnabled || !MiniTransitions.isEnabled(context) || kotlin.math.abs(targetScale - startScale) < 0.005f) {
            applyZoomAround(targetScale, focusX, focusY)
            return
        }
        val worldX = (focusX - offsetX) / startScale
        val worldY = (focusY - offsetY) / startScale
        zoomAnimator = ValueAnimator.ofFloat(startScale, targetScale).apply {
            // MiniUI 0.2.0-Beta keeps schemaVersion 2 without pageSwitchMs; reuse dialogEnterMs (160ms) for snappy zoom.
            duration = tokens.motion.dialogEnterMs.toLong()
            interpolator = MiniTransitions.interpolator(tokens.motion.standardEasing)
            addUpdateListener { anim ->
                val s = anim.animatedValue as Float
                scale = s
                offsetX = focusX - worldX * s
                offsetY = focusY - worldY * s
                clampOffsets()
                invalidate()
            }
            start()
        }
    }

    private fun applyZoomAround(nextScale: Float, focusX: Float, focusY: Float) {
        val wx = (focusX - offsetX) / scale
        val wy = (focusY - offsetY) / scale
        scale = nextScale
        offsetX = focusX - wx * nextScale
        offsetY = focusY - wy * nextScale
        clampOffsets()
        invalidate()
    }

    private fun rowTopUnscaled(row: Int): Float {
        val base = padBase + headerHBase
        return when {
            row <= 6 -> base + row * (baseCellH + baseGap)
            row == 8 -> base + 7 * (baseCellH + baseGap) + baseCellH * fBlockGapFactor
            row == 9 -> base + 8 * (baseCellH + baseGap) + baseCellH * fBlockGapFactor
            else -> base + 7 * (baseCellH + baseGap)
        }
    }

    private fun contentWidthUnscaled(): Float =
        padBase * 2f + totalCols * baseCellW + (totalCols - 1) * baseGap

    private fun contentHeightUnscaled(): Float =
        rowTopUnscaled(9) + baseCellH + padBase

    private fun maxScrollX(): Float = max(0f, contentWidthUnscaled() * scale - width)
    private fun maxScrollY(): Float = max(0f, contentHeightUnscaled() * scale - height)

    private fun clampOffsets() {
        if (width <= 0 || height <= 0) return
        val cw = contentWidthUnscaled() * scale
        val ch = contentHeightUnscaled() * scale
        offsetX = if (cw <= width) (width - cw) * 0.5f else offsetX.coerceIn(width - cw, 0f)
        offsetY = if (ch <= height) (height - ch) * 0.5f else offsetY.coerceIn(height - ch, 0f)
    }

    private fun hitTest(x: Float, y: Float): ElementItem? {
        val wx = (x - offsetX) / scale
        val wy = (y - offsetY) / scale
        val colFloat = (wx - padBase) / (baseCellW + baseGap)
        val col = floor(colFloat).toInt()
        if (col !in 0 until totalCols) return null
        val cellLeft = padBase + col * (baseCellW + baseGap)
        if (wx < cellLeft || wx > cellLeft + baseCellW) return null

        for (row in 0 until totalRows) {
            if (row == 7) continue
            val top = rowTopUnscaled(row)
            if (wy >= top && wy <= top + baseCellH) {
                return gridIndex[row][col]
            }
        }
        return null
    }

    private fun hitTestPlaceholderSlot(x: Float, y: Float): Int? {
        val wx = (x - offsetX) / scale
        val wy = (y - offsetY) / scale
        val col = floor((wx - padBase) / (baseCellW + baseGap)).toInt()
        if (col != 2) return null
        val cellLeft = padBase + col * (baseCellW + baseGap)
        if (wx < cellLeft || wx > cellLeft + baseCellW) return null
        val top5 = rowTopUnscaled(5)
        if (wy >= top5 && wy <= top5 + baseCellH) return 8
        val top6 = rowTopUnscaled(6)
        if (wy >= top6 && wy <= top6 + baseCellH) return 9
        return null
    }

    private fun panToRow(row: Int) {
        scroller.forceFinished(true)
        zoomAnimator?.cancel()
        offsetY = height * 0.35f - rowTopUnscaled(row) * scale
        clampOffsets()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(tokens.colors.background)
        if (width <= 0 || height <= 0) return

        val cw = baseCellW * scale
        val ch = baseCellH * scale
        val gap = baseGap * scale
        val radius = cornerBase * scale
        val leftOrigin = offsetX + padBase * scale
        val strideX = cw + gap
        val showNumbers = cw >= 18f * density
        val showNames = cw >= 31f * density
        val showHeaders = cw >= 13f * density

        numberPaint.textSize = (8.8f * density * scale).coerceAtLeast(6.5f)
        symbolPaint.textSize = (16f * density * scale).coerceAtLeast(7f)
        namePaint.textSize = (8.5f * density * scale).coerceAtLeast(6.5f)
        headerPaint.textSize = (9.5f * density * scale).coerceAtLeast(7f)

        val minCol = max(0, floor((-leftOrigin) / strideX).toInt())
        val maxCol = min(totalCols - 1, ceil((width - leftOrigin) / strideX).toInt())

        if (showHeaders) {
            val headerY = offsetY + (padBase + headerHBase * 0.68f) * scale
            if (headerY >= -headerPaint.textSize && headerY <= height + headerPaint.textSize) {
                for (c in minCol..maxCol) {
                    val cx = leftOrigin + c * strideX + cw * 0.5f
                    canvas.drawText(groupHeaders[c], cx, headerY, headerPaint)
                }
            }
        }

        // Draw La/Ac placeholders in group 3 rows 6 and 7
        if (2 in minCol..maxCol) {
            drawSlot(canvas, leftOrigin + 2 * strideX, offsetY + rowTopUnscaled(5) * scale, cw, ch, radius, laSlot, ElementCategory.LANTHANIDE, showNumbers)
            drawSlot(canvas, leftOrigin + 2 * strideX, offsetY + rowTopUnscaled(6) * scale, cw, ch, radius, acSlot, ElementCategory.ACTINIDE, showNumbers)
        }

        // Draw La-Lu / Ac-Lr labels to the left of rows 8 & 9
        if (showNames) {
            val labelX = leftOrigin + 1 * strideX + cw * 0.5f
            if (labelX >= -cw && labelX <= width + cw) {
                val y8 = offsetY + rowTopUnscaled(8) * scale + ch * 0.56f
                val y9 = offsetY + rowTopUnscaled(9) * scale + ch * 0.56f
                canvas.drawText(laRowLabel, labelX, y8, headerPaint)
                canvas.drawText(acRowLabel, labelX, y9, headerPaint)
            }
        }

        val numPadX = 3.5f * density * scale
        val numPadY = 10.5f * density * scale
        val radDotR = (2.1f * density * scale).coerceAtLeast(1.6f)
        val filter = activeFilter
        val filterActive = filter != TableFilter.ALL

        for (row in 0 until totalRows) {
            if (row == 7) continue
            val top = offsetY + rowTopUnscaled(row) * scale
            if (top + ch < 0f || top > height) continue
            val rowItems = gridIndex[row]
            for (col in minCol..maxCol) {
                val item = rowItems[col] ?: continue
                val left = leftOrigin + col * strideX
                cellRect.set(left, top, left + cw, top + ch)
                val style = catStyles[item.category.ordinal]
                val match = !filterActive || filter.matches(item)

                fillPaint.color = style.fill
                fillPaint.alpha = if (match) 255 else 58
                canvas.drawRoundRect(cellRect, radius, radius, fillPaint)

                if (filterActive && match) {
                    strokePaint.color = style.badge
                    val half = strokePaint.strokeWidth * 0.5f
                    cellRect.inset(half, half)
                    canvas.drawRoundRect(cellRect, (radius - half).coerceAtLeast(1f), (radius - half).coerceAtLeast(1f), strokePaint)
                }

                val textAlpha = if (match) 255 else 72
                symbolPaint.color = style.text
                symbolPaint.alpha = textAlpha
                val symBaseline = top + ch * (if (showNames) 0.61f else if (showNumbers) 0.66f else 0.64f)
                canvas.drawText(item.symbol, left + cw * 0.5f, symBaseline, symbolPaint)

                if (showNumbers) {
                    numberPaint.color = style.text
                    numberPaint.alpha = if (match) 210 else 65
                    canvas.drawText(item.z.toString(), left + numPadX, top + numPadY, numberPaint)
                }
                if (item.radioactive && cw >= 20f * density) {
                    radPaint.alpha = textAlpha
                    canvas.drawCircle(left + cw - numPadX - radDotR * 0.6f, top + numPadY - radDotR, radDotR, radPaint)
                }
                if (showNames) {
                    namePaint.color = style.text
                    namePaint.alpha = if (match) 225 else 65
                    val lbl = if (isZh) item.zh else item.en
                    val shown = if (!isZh && lbl.length > 7) lbl.substring(0, 6) + "…" else lbl
                    canvas.drawText(shown, left + cw * 0.5f, top + ch - 4.5f * density * scale, namePaint)
                }
            }
        }
    }

    private fun drawSlot(
        canvas: Canvas,
        left: Float,
        top: Float,
        cw: Float,
        ch: Float,
        radius: Float,
        label: String,
        cat: ElementCategory,
        showText: Boolean,
    ) {
        if (top + ch < 0f || top > height) return
        val style = catStyles[cat.ordinal]
        cellRect.set(left, top, left + cw, top + ch)
        strokePaint.color = style.badge
        strokePaint.alpha = if (activeFilter == TableFilter.ALL || activeFilter.name == cat.name) 160 else 45
        canvas.drawRoundRect(cellRect, radius, radius, strokePaint)
        strokePaint.alpha = 255
        if (showText) {
            namePaint.color = style.text
            namePaint.alpha = 200
            canvas.drawText(label, left + cw * 0.5f, top + ch * 0.56f, namePaint)
        }
    }
}
