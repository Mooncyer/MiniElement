package com.mooncyer.minielement.ui

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sign

private const val DOUBLE_TAP_ZOOM_RATE = 0.006f
internal const val CROWN_ZOOM_SENSITIVITY = 0.0045f

/**
 * Computes the multiplicative zoom factor for a [dyPixels] delta produced by `MiniUI`'s `CrownDispatcher`.
 * `CrownDispatcher` already maps `AXIS_VSCROLL` to `dyPixels = -delta * pixelsPerUnit`, so positive
 * [dyPixels] corresponds to clockwise ("increase / zoom in") and negative to counter-clockwise ("zoom out").
 */
internal fun crownZoomFactor(dyPixels: Int): Float =
    exp(dyPixels * CROWN_ZOOM_SENSITIVITY).coerceIn(0.85f, 1.18f)

/**
 * Shared canvas gesture helper implementing the MiniUI zoom contract:
 * - Pinch / spread zoom anchored at the midpoint of the two touch points.
 * - Double-tap-and-slide zoom anchored at the second press point (disambiguated via touch slop).
 * - Pure double-tap smooth reset callback.
 * - Pan / fling / single-tap callbacks isolated from active zoom gestures.
 */
internal class ZoomGestureHelper(
    context: Context,
    private val currentScale: () -> Float,
    private val onDownCancel: () -> Unit,
    private val onScroll: (distanceX: Float, distanceY: Float) -> Unit,
    private val onFling: (velocityX: Float, velocityY: Float) -> Unit,
    private val onScaleTo: (targetScale: Float, anchorX: Float, anchorY: Float, focusX: Float, focusY: Float) -> Unit,
    private val onDoubleTapReset: (tapX: Float, tapY: Float) -> Unit,
    private val onSingleTap: (tapX: Float, tapY: Float) -> Boolean,
) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    var doubleTapZooming: Boolean = false
        private set
    private var doubleTapMoved = false
    private var doubleTapStartX = 0f
    private var doubleTapStartY = 0f
    private var doubleTapAnchorX = 0f
    private var doubleTapAnchorY = 0f
    private var lastDoubleTapY = 0f
    private var pinchFocusX = 0f
    private var pinchFocusY = 0f

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            doubleTapZooming = false
            doubleTapMoved = false
            onDownCancel()
            pinchFocusX = detector.focusX
            pinchFocusY = detector.focusY
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            onDownCancel()
            onScaleTo(
                currentScale() * detector.scaleFactor,
                pinchFocusX,
                pinchFocusY,
                detector.focusX,
                detector.focusY,
            )
            pinchFocusX = detector.focusX
            pinchFocusY = detector.focusY
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            onDownCancel()
            return true
        }

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (scaleDetector.isInProgress || doubleTapZooming) return false
            onScroll(distanceX, distanceY)
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (scaleDetector.isInProgress || doubleTapZooming) return false
            onFling(velocityX, velocityY)
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (scaleDetector.isInProgress || doubleTapZooming) return false
            return onSingleTap(e.x, e.y)
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (scaleDetector.isInProgress) return false
            doubleTapZooming = true
            doubleTapMoved = false
            doubleTapStartX = e.x
            doubleTapStartY = e.y
            doubleTapAnchorX = e.x
            doubleTapAnchorY = e.y
            lastDoubleTapY = e.y
            return true
        }

        override fun onDoubleTapEvent(e: MotionEvent): Boolean {
            if (!doubleTapZooming) return false
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    doubleTapMoved = false
                    doubleTapStartX = e.x
                    doubleTapStartY = e.y
                    doubleTapAnchorX = e.x
                    doubleTapAnchorY = e.y
                    lastDoubleTapY = e.y
                }
                MotionEvent.ACTION_MOVE -> if (e.pointerCount == 1) {
                    if (!doubleTapMoved) {
                        val dyFromStart = doubleTapStartY - e.y
                        if (hypot(e.x - doubleTapStartX, dyFromStart) <= touchSlop) return true
                        doubleTapMoved = true
                        lastDoubleTapY = if (dyFromStart == 0f) {
                            e.y
                        } else {
                            doubleTapStartY - sign(dyFromStart) * minOf(abs(dyFromStart), touchSlop)
                        }
                    }
                    val logScale = (lastDoubleTapY - e.y) * DOUBLE_TAP_ZOOM_RATE
                    lastDoubleTapY = e.y
                    if (logScale != 0f) {
                        onScaleTo(
                            currentScale() * exp(logScale),
                            doubleTapAnchorX,
                            doubleTapAnchorY,
                            doubleTapAnchorX,
                            doubleTapAnchorY,
                        )
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val wasPureDoubleTap = !doubleTapMoved && !scaleDetector.isInProgress
                    doubleTapZooming = false
                    doubleTapMoved = false
                    if (wasPureDoubleTap) onDoubleTapReset(doubleTapAnchorX, doubleTapAnchorY)
                }
                MotionEvent.ACTION_CANCEL -> {
                    doubleTapZooming = false
                    doubleTapMoved = false
                }
            }
            return true
        }
    })

    val isScaling: Boolean get() = scaleDetector.isInProgress

    fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_POINTER_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            doubleTapZooming = false
            doubleTapMoved = false
        }
        val scaled = scaleDetector.onTouchEvent(event)
        val gestured = gestureDetector.onTouchEvent(event)
        return scaled || gestured
    }

    fun cancel() {
        doubleTapZooming = false
        doubleTapMoved = false
    }
}
