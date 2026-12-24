package com.airwave.gestures.gesture

import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.HandPoint
import com.airwave.gestures.model.Sensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureClassifierTest {

    /**
     * Builds a synthetic 21-point hand centered at (cx, cy) scaled by [scale].
     */
    private fun buildHand(
        cx: Float = 0.5f,
        cy: Float = 0.6f,
        scale: Float = 1.0f,
        thumbExt: Boolean = true,
        thumbDir: Float = -1f, // -1 = up, +1 = down
        indexExt: Boolean = true,
        middleExt: Boolean = true,
        ringExt: Boolean = true,
        pinkyExt: Boolean = true,
        pinch: Boolean = false
    ): List<HandPoint> {
        val pts = MutableList(21) { HandPoint(cx, cy) }
        fun p(dx: Float, dy: Float) = HandPoint(cx + dx * scale, cy + dy * scale)

        // Wrist
        pts[GestureClassifier.WRIST] = p(0f, 0.20f)

        // Palm MCP knuckles
        pts[GestureClassifier.INDEX_MCP] = p(-0.07f, 0.02f)
        pts[GestureClassifier.MIDDLE_MCP] = p(-0.02f, 0.00f)
        pts[GestureClassifier.RING_MCP] = p(0.03f, 0.02f)
        pts[GestureClassifier.PINKY_MCP] = p(0.08f, 0.05f)

        // Thumb
        pts[GestureClassifier.THUMB_CMC] = p(-0.06f, 0.14f)
        pts[GestureClassifier.THUMB_MCP] = p(-0.10f, 0.09f)
        if (pinch) {
            pts[GestureClassifier.THUMB_IP] = p(-0.09f, 0.02f)
            pts[GestureClassifier.THUMB_TIP] = p(-0.07f, -0.05f)
        } else if (thumbExt) {
            if (!indexExt && !middleExt && !ringExt && !pinkyExt) {
                // Vertical thumb for thumbs up / thumbs down
                pts[GestureClassifier.THUMB_IP] = p(-0.12f, 0.09f + thumbDir * 0.07f)
                pts[GestureClassifier.THUMB_TIP] = p(-0.12f, 0.09f + thumbDir * 0.14f)
            } else {
                pts[GestureClassifier.THUMB_IP] = p(-0.15f, 0.05f)
                pts[GestureClassifier.THUMB_TIP] = p(-0.20f, 0.01f)
            }
        } else {
            pts[GestureClassifier.THUMB_IP] = p(-0.05f, 0.06f)
            pts[GestureClassifier.THUMB_TIP] = p(-0.01f, 0.05f)
        }

        fun setFinger(mcp: Int, pip: Int, dip: Int, tip: Int, x: Float, mcpY: Float, ext: Boolean) {
            if (ext) {
                pts[pip] = p(x, mcpY - 0.07f)
                pts[dip] = p(x, mcpY - 0.12f)
                pts[tip] = p(x, mcpY - 0.17f)
            } else {
                pts[pip] = p(x, mcpY - 0.04f)
                pts[dip] = p(x, mcpY + 0.02f)
                pts[tip] = p(x, mcpY + 0.05f)
            }
        }

        if (pinch) {
            pts[GestureClassifier.INDEX_PIP] = p(-0.09f, -0.04f)
            pts[GestureClassifier.INDEX_DIP] = p(-0.08f, -0.06f)
            pts[GestureClassifier.INDEX_TIP] = p(-0.07f, -0.06f)
        } else {
            setFinger(5, 6, 7, 8, -0.07f, 0.02f, indexExt)
        }
        setFinger(9, 10, 11, 12, -0.02f, 0.00f, middleExt)
        setFinger(13, 14, 15, 16, 0.03f, 0.02f, ringExt)
        setFinger(17, 18, 19, 20, 0.08f, 0.05f, pinkyExt)

        return pts
    }

    @Test
    fun classifiesAllStaticPosesAccurately() {
        val c = GestureClassifier()

        assertEquals(GestureType.OPEN_PALM, c.classifyStaticPose(buildHand()))
        assertEquals(
            GestureType.CLOSED_FIST,
            c.classifyStaticPose(buildHand(thumbExt = false, indexExt = false, middleExt = false, ringExt = false, pinkyExt = false))
        )
        assertEquals(
            GestureType.THUMBS_UP,
            c.classifyStaticPose(buildHand(thumbExt = true, thumbDir = -1f, indexExt = false, middleExt = false, ringExt = false, pinkyExt = false))
        )
        assertEquals(
            GestureType.THUMBS_DOWN,
            c.classifyStaticPose(buildHand(thumbExt = true, thumbDir = 1f, indexExt = false, middleExt = false, ringExt = false, pinkyExt = false))
        )
        assertEquals(
            GestureType.VICTORY,
            c.classifyStaticPose(buildHand(thumbExt = false, indexExt = true, middleExt = true, ringExt = false, pinkyExt = false))
        )
        assertEquals(
            GestureType.THREE_FINGERS,
            c.classifyStaticPose(buildHand(thumbExt = false, indexExt = true, middleExt = true, ringExt = true, pinkyExt = false))
        )
        assertEquals(
            GestureType.POINT_UP,
            c.classifyStaticPose(buildHand(thumbExt = false, indexExt = true, middleExt = false, ringExt = false, pinkyExt = false))
        )
        assertEquals(
            GestureType.PINCH,
            c.classifyStaticPose(buildHand(pinch = true, middleExt = true, ringExt = true, pinkyExt = true))
        )
    }

    @Test
    fun poseClassificationIsScaleInvariant() {
        val c = GestureClassifier()
        val smallHand = buildHand(scale = 0.5f, thumbExt = false, indexExt = true, middleExt = true, ringExt = false, pinkyExt = false)
        val largeHand = buildHand(scale = 1.6f, thumbExt = false, indexExt = true, middleExt = true, ringExt = false, pinkyExt = false)
        assertEquals(GestureType.VICTORY, c.classifyStaticPose(smallHand))
        assertEquals(GestureType.VICTORY, c.classifyStaticPose(largeHand))
    }

    @Test
    fun staticPoseRequiresHoldAndDoesNotRepeatWhileHeld() {
        val c = GestureClassifier()
        val openPalm = buildHand()

        val r1 = c.processFrame(openPalm, timestampMs = 100L, holdDurationMs = 300L, cooldownMs = 500L)
        assertEquals(GestureType.OPEN_PALM, r1.detectedPose)
        assertNull(r1.triggeredGesture)
        assertEquals(0f, r1.poseHoldProgress, 0.01f)

        val r2 = c.processFrame(openPalm, timestampMs = 250L, holdDurationMs = 300L, cooldownMs = 500L)
        assertNull(r2.triggeredGesture)
        assertEquals(0.5f, r2.poseHoldProgress, 0.05f)

        val r3 = c.processFrame(openPalm, timestampMs = 420L, holdDurationMs = 300L, cooldownMs = 500L)
        assertEquals(GestureType.OPEN_PALM, r3.triggeredGesture)

        // Holding even past cooldown must NOT spam re-trigger
        val r4 = c.processFrame(openPalm, timestampMs = 1500L, holdDurationMs = 300L, cooldownMs = 500L)
        assertNull(r4.triggeredGesture)

        // Release hand, then hold again -> triggers cleanly
        c.processFrame(emptyList(), timestampMs = 1600L, holdDurationMs = 300L, cooldownMs = 500L)
        c.processFrame(openPalm, timestampMs = 1700L, holdDurationMs = 300L, cooldownMs = 500L)
        val r5 = c.processFrame(openPalm, timestampMs = 2050L, holdDurationMs = 300L, cooldownMs = 500L)
        assertEquals(GestureType.OPEN_PALM, r5.triggeredGesture)
    }

    @Test
    fun detectsAllFourDynamicSwipes() {
        val cases = listOf(
            Triple(0f, -0.25f, GestureType.SWIPE_UP),
            Triple(0f, 0.25f, GestureType.SWIPE_DOWN),
            Triple(-0.25f, 0f, GestureType.SWIPE_LEFT),
            Triple(0.25f, 0f, GestureType.SWIPE_RIGHT)
        )

        for ((dx, dy, expected) in cases) {
            val c = GestureClassifier()
            var triggered: GestureType? = null
            for (step in 0..4) {
                val frac = step / 4f
                val hand = buildHand(cx = 0.5f + dx * frac, cy = 0.5f + dy * frac)
                val res = c.processFrame(hand, timestampMs = 100L + step * 50L, sensitivity = Sensitivity.MEDIUM)
                if (res.triggeredGesture != null) {
                    triggered = res.triggeredGesture
                    break
                }
            }
            assertEquals("Expected $expected for ($dx, $dy)", expected, triggered)
        }
    }

    @Test
    fun rejectsAmbiguousDiagonalMovement() {
        val c = GestureClassifier()
        var triggered: GestureType? = null
        for (step in 0..4) {
            val frac = step / 4f
            val hand = buildHand(cx = 0.4f + 0.20f * frac, cy = 0.4f + 0.20f * frac)
            val res = c.processFrame(hand, timestampMs = 100L + step * 50L, sensitivity = Sensitivity.HIGH)
            if (res.triggeredGesture != null) triggered = res.triggeredGesture
        }
        assertNull("Diagonal motion should not trigger cardinal swipe", triggered)
    }

    @Test
    fun airCursorModeEmitsSinglePinchTapEdge() {
        val c = GestureClassifier()
        val pointing = buildHand(cx = 0.5f, cy = 0.5f, pinch = false)
        val pinching = buildHand(cx = 0.5f, cy = 0.5f, pinch = true)

        val r1 = c.processFrame(pointing, timestampMs = 100L, airCursorMode = true)
        assertFalse(r1.isPinching)
        assertFalse(r1.pinchTapTriggered)

        val r2 = c.processFrame(pinching, timestampMs = 160L, airCursorMode = true)
        assertTrue(r2.isPinching)
        assertTrue(r2.pinchTapTriggered)
        assertNull(r2.triggeredGesture)

        // Holding pinch should NOT re-fire tap
        val r3 = c.processFrame(pinching, timestampMs = 240L, airCursorMode = true)
        assertTrue(r3.isPinching)
        assertFalse(r3.pinchTapTriggered)
        assertNotNull(r3.detectedPose)
    }
}
