package com.mooncyer.minielement.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrownZoomMathTest {
    @Test fun clockwisePositiveDyPixelsZoomsInAndCounterClockwiseZoomsOut() {
        val zoomIn = crownZoomFactor(12)
        val zoomOut = crownZoomFactor(-12)
        assertTrue("Expected positive dyPixels (clockwise) to zoom in, got $zoomIn", zoomIn > 1f)
        assertTrue("Expected negative dyPixels (counter-clockwise) to zoom out, got $zoomOut", zoomOut < 1f)
        assertEquals(1f, zoomIn * zoomOut, 0.001f)
        assertEquals(1f, crownZoomFactor(0), 0.0001f)
    }

    @Test fun crownZoomFactorClampsExtremeSteps() {
        assertEquals(1.18f, crownZoomFactor(1000), 0.0001f)
        assertEquals(0.85f, crownZoomFactor(-1000), 0.0001f)
    }
}
