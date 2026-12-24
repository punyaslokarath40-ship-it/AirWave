package com.airwave.gestures.gesture

import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.HandPoint
import com.airwave.gestures.model.Sensitivity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Result produced by [GestureClassifier.processFrame] for a single camera frame.
 */
data class ClassificationResult(
    val detectedPose: GestureType?,
    val triggeredGesture: GestureType?,
    val poseHoldProgress: Float,
    val cooldownProgress: Float,
    val cursorX: Float,
    val cursorY: Float,
    val isPinching: Boolean,
    val pinchTapTriggered: Boolean,
    val swipeTrail: List<HandPoint>
)

/**
 * Scale-invariant hand gesture classifier with:
 * - 8 static poses (with hold-to-confirm dwell timer + release re-arming)
 * - 4 dynamic air swipes (sliding window velocity + directional dominance)
 * - Smooth Air Cursor position + pinch-to-tap edge detector
 */
class GestureClassifier {

    companion object {
        // MediaPipe 21-point hand landmark indices
        const val WRIST = 0
        const val THUMB_CMC = 1
        const val THUMB_MCP = 2
        const val THUMB_IP = 3
        const val THUMB_TIP = 4
        const val INDEX_MCP = 5
        const val INDEX_PIP = 6
        const val INDEX_DIP = 7
        const val INDEX_TIP = 8
        const val MIDDLE_MCP = 9
        const val MIDDLE_PIP = 10
        const val MIDDLE_DIP = 11
        const val MIDDLE_TIP = 12
        const val RING_MCP = 13
        const val RING_PIP = 14
        const val RING_DIP = 15
        const val RING_TIP = 16
        const val PINKY_MCP = 17
        const val PINKY_PIP = 18
        const val PINKY_DIP = 19
        const val PINKY_TIP = 20

        val HAND_CONNECTIONS: List<Pair<Int, Int>> = listOf(
            WRIST to THUMB_CMC, THUMB_CMC to THUMB_MCP, THUMB_MCP to THUMB_IP, THUMB_IP to THUMB_TIP,
            WRIST to INDEX_MCP, INDEX_MCP to INDEX_PIP, INDEX_PIP to INDEX_DIP, INDEX_DIP to INDEX_TIP,
            WRIST to MIDDLE_MCP, MIDDLE_MCP to MIDDLE_PIP, MIDDLE_PIP to MIDDLE_DIP, MIDDLE_DIP to MIDDLE_TIP,
            WRIST to RING_MCP, RING_MCP to RING_PIP, RING_PIP to RING_DIP, RING_DIP to RING_TIP,
            WRIST to PINKY_MCP, PINKY_MCP to PINKY_PIP, PINKY_PIP to PINKY_DIP, PINKY_DIP to PINKY_TIP,
            INDEX_MCP to MIDDLE_MCP, MIDDLE_MCP to RING_MCP, RING_MCP to PINKY_MCP
        )

        private const val SWIPE_WINDOW_MS = 280L
        private const val DOMINANCE_RATIO = 1.55f
        private const val MOVING_THRESHOLD = 0.05f
        private const val CURSOR_MARGIN = 0.14f
        private const val CURSOR_SMOOTHING_ALPHA = 0.28f
        private const val PINCH_ENTER_RATIO = 0.42f
        private const val PINCH_EXIT_RATIO = 0.56f
        private const val PINCH_TAP_COOLDOWN_MS = 450L
    }

    private data class MotionSample(val x: Float, val y: Float, val timestampMs: Long)

    private val motionHistory = ArrayDeque<MotionSample>()
    private var lastTriggerMs = 0L
    private var activeCooldownMs = 850L

    private var candidatePose: GestureType? = null
    private var candidateStartMs = 0L
    private var firedPoseWhileHeld: GestureType? = null

    private var lastSwipe: GestureType? = null

    private var smoothedCursorX = 0.5f
    private var smoothedCursorY = 0.5f
    private var cursorInitialized = false
    private var wasPinching = false
    private var lastPinchTapMs = -1L

    fun reset() {
        motionHistory.clear()
        candidatePose = null
        candidateStartMs = 0L
        firedPoseWhileHeld = null
        lastSwipe = null
        wasPinching = false
        cursorInitialized = false
        lastPinchTapMs = -1L
    }

    fun processFrame(
        landmarks: List<HandPoint>,
        timestampMs: Long,
        sensitivity: Sensitivity = Sensitivity.MEDIUM,
        cooldownMs: Long = 850L,
        holdDurationMs: Long = 350L,
        airCursorMode: Boolean = false
    ): ClassificationResult {
        if (landmarks.size < 21) {
            // Keep motion history: fast swipes often drop a frame. Old samples expire below.
            candidatePose = null
            candidateStartMs = 0L
            firedPoseWhileHeld = null
            wasPinching = false
            return ClassificationResult(
                detectedPose = null,
                triggeredGesture = null,
                poseHoldProgress = 0f,
                cooldownProgress = computeCooldownProgress(timestampMs),
                cursorX = smoothedCursorX,
                cursorY = smoothedCursorY,
                isPinching = false,
                pinchTapTriggered = false,
                swipeTrail = emptyList()
            )
        }

        activeCooldownMs = cooldownMs.coerceAtLeast(100L)
        val cooldownRemaining = (lastTriggerMs + activeCooldownMs) - timestampMs
        val inCooldown = lastTriggerMs > 0L && cooldownRemaining > 0L
        val cooldownProgress = computeCooldownProgress(timestampMs)

        // Air cursor tracking with margin mapping + EMA smoothing
        val indexTip = landmarks[INDEX_TIP]
        val mappedX = mapWithMargin(indexTip.x, CURSOR_MARGIN)
        val mappedY = mapWithMargin(indexTip.y, CURSOR_MARGIN)
        if (!cursorInitialized) {
            smoothedCursorX = mappedX
            smoothedCursorY = mappedY
            cursorInitialized = true
        } else {
            smoothedCursorX += CURSOR_SMOOTHING_ALPHA * (mappedX - smoothedCursorX)
            smoothedCursorY += CURSOR_SMOOTHING_ALPHA * (mappedY - smoothedCursorY)
        }

        // Hysteresis-based pinch detection for Air Cursor tap
        val palmSize = palmScale(landmarks)
        val pinchDist = dist(landmarks[THUMB_TIP], landmarks[INDEX_TIP]) / palmSize
        val isPinching = if (wasPinching) {
            pinchDist < PINCH_EXIT_RATIO
        } else {
            pinchDist < PINCH_ENTER_RATIO
        }
        val pinchCooldownOk = lastPinchTapMs < 0L || (timestampMs - lastPinchTapMs >= PINCH_TAP_COOLDOWN_MS)
        val pinchTapTriggered = airCursorMode && isPinching && !wasPinching && pinchCooldownOk
        if (pinchTapTriggered) {
            lastPinchTapMs = timestampMs
        }
        wasPinching = isPinching

        // Update palm center motion history for dynamic swipe detection
        val palmCenter = HandPoint(
            x = (landmarks[WRIST].x + landmarks[INDEX_MCP].x + landmarks[PINKY_MCP].x) / 3f,
            y = (landmarks[WRIST].y + landmarks[INDEX_MCP].y + landmarks[PINKY_MCP].y) / 3f
        )
        motionHistory.addLast(MotionSample(palmCenter.x, palmCenter.y, timestampMs))
        while (motionHistory.isNotEmpty() && timestampMs - motionHistory.first().timestampMs > SWIPE_WINDOW_MS) {
            motionHistory.removeFirst()
        }

        val swipeTrail = motionHistory.map { HandPoint(it.x, it.y) }

        // In Air Cursor mode, suppress swipes & static poses so pointer navigation feels effortless
        if (airCursorMode) {
            candidatePose = null
            firedPoseWhileHeld = null
            return ClassificationResult(
                detectedPose = if (isPinching) GestureType.PINCH else GestureType.POINT_UP,
                triggeredGesture = null,
                poseHoldProgress = if (isPinching) 1f else 0f,
                cooldownProgress = 0f,
                cursorX = smoothedCursorX,
                cursorY = smoothedCursorY,
                isPinching = isPinching,
                pinchTapTriggered = pinchTapTriggered,
                swipeTrail = emptyList()
            )
        }

        // 1. Check dynamic swipe gesture first (fast, responsive)
        var triggeredGesture: GestureType? = null
        if (!inCooldown) {
            val swipe = detectSwipe(sensitivity)
            if (swipe != null) {
                triggeredGesture = swipe
                lastTriggerMs = timestampMs
                lastSwipe = swipe
                motionHistory.clear()
                candidatePose = null
                firedPoseWhileHeld = null
                return ClassificationResult(
                    detectedPose = swipe,
                    triggeredGesture = swipe,
                    poseHoldProgress = 1f,
                    cooldownProgress = 1f,
                    cursorX = smoothedCursorX,
                    cursorY = smoothedCursorY,
                    isPinching = isPinching,
                    pinchTapTriggered = false,
                    swipeTrail = swipeTrail
                )
            }
        }

        // 2. Check static hand pose with hold-to-confirm dwell timer
        val pose = classifyStaticPose(landmarks)
        var holdProgress = 0f

        // Only a still hand, outside the cooldown, can count toward holding a pose
        val oldest = motionHistory.first()
        val isMoving = hypot(palmCenter.x - oldest.x, palmCenter.y - oldest.y) > MOVING_THRESHOLD
        if (isMoving || inCooldown) {
            candidateStartMs = timestampMs
        }

        if (pose == null) {
            candidatePose = null
            candidateStartMs = 0L
            firedPoseWhileHeld = null
        } else if (pose != candidatePose) {
            candidatePose = pose
            candidateStartMs = timestampMs
            // Switching to a different pose clears previous hold-lock
            if (pose != firedPoseWhileHeld) {
                firedPoseWhileHeld = null
            }
        } else if (firedPoseWhileHeld == pose) {
            // Stay locked until hand relaxes or switches pose
            holdProgress = 1f
        } else if (!inCooldown) {
            val elapsed = (timestampMs - candidateStartMs).coerceAtLeast(0L)
            val required = holdDurationMs.coerceAtLeast(80L)
            holdProgress = (elapsed.toFloat() / required.toFloat()).coerceIn(0f, 1f)
            if (elapsed >= required) {
                triggeredGesture = pose
                lastTriggerMs = timestampMs
                firedPoseWhileHeld = pose
                lastSwipe = null
                motionHistory.clear()
                holdProgress = 1f
            }
        }

        return ClassificationResult(
            detectedPose = when {
                inCooldown && lastSwipe != null -> lastSwipe
                isMoving -> null
                else -> pose
            },
            triggeredGesture = triggeredGesture,
            poseHoldProgress = holdProgress,
            cooldownProgress = computeCooldownProgress(timestampMs),
            cursorX = smoothedCursorX,
            cursorY = smoothedCursorY,
            isPinching = isPinching,
            pinchTapTriggered = false,
            swipeTrail = swipeTrail
        )
    }

    /**
     * Pure static pose classifier exposed for direct unit testing.
     */
    fun classifyStaticPose(landmarks: List<HandPoint>): GestureType? {
        if (landmarks.size < 21) return null

        val wrist = landmarks[WRIST]
        val scale = palmScale(landmarks)
        if (scale < 1e-4f) return null

        val indexExt = isFingerExtended(wrist, landmarks[INDEX_PIP], landmarks[INDEX_TIP])
        val middleExt = isFingerExtended(wrist, landmarks[MIDDLE_PIP], landmarks[MIDDLE_TIP])
        val ringExt = isFingerExtended(wrist, landmarks[RING_PIP], landmarks[RING_TIP])
        val pinkyExt = isFingerExtended(wrist, landmarks[PINKY_PIP], landmarks[PINKY_TIP])

        // Thumb extension works reliably for both left & right hands by checking distance
        // from thumb tip to pinky MCP and index MCP normalized by palm size.
        val thumbTip = landmarks[THUMB_TIP]
        val thumbIp = landmarks[THUMB_IP]
        val thumbSpread = dist(thumbTip, landmarks[PINKY_MCP]) / scale
        val thumbFromIndexMcp = dist(thumbTip, landmarks[INDEX_MCP]) / scale
        val thumbExt = thumbSpread > 1.15f || thumbFromIndexMcp > 0.72f

        val pinchDist = dist(thumbTip, landmarks[INDEX_TIP]) / scale
        val fingersExtendedCount = listOf(indexExt, middleExt, ringExt, pinkyExt).count { it }

        // Pinch (thumb + index close together, others relaxed/open to avoid fist confusion)
        if (pinchDist < PINCH_ENTER_RATIO && (middleExt || ringExt || pinkyExt)) {
            return GestureType.PINCH
        }

        // Thumbs Up / Thumbs Down: 4 fingers curled, thumb clearly vertical
        if (!indexExt && !middleExt && !ringExt && !pinkyExt) {
            val thumbDy = thumbTip.y - thumbIp.y
            val thumbFromMcpY = thumbTip.y - landmarks[THUMB_MCP].y
            val thumbVertical = abs(thumbFromMcpY) > 0.35f * scale &&
                abs(thumbFromMcpY) > abs(thumbTip.x - landmarks[THUMB_MCP].x) * 0.9f
            if (thumbVertical && thumbFromIndexMcp > 0.35f) {
                return if (thumbDy < 0f && thumbFromMcpY < 0f) {
                    GestureType.THUMBS_UP
                } else if (thumbDy > 0f && thumbFromMcpY > 0f) {
                    GestureType.THUMBS_DOWN
                } else {
                    GestureType.CLOSED_FIST
                }
            }
            return GestureType.CLOSED_FIST
        }

        // Open Palm: all 4 fingers + thumb extended
        if (fingersExtendedCount == 4 && thumbExt) {
            return GestureType.OPEN_PALM
        }

        // Three Fingers: index + middle + ring up, pinky curled
        if (indexExt && middleExt && ringExt && !pinkyExt) {
            return GestureType.THREE_FINGERS
        }

        // Peace / Victory: index + middle up, ring + pinky curled
        if (indexExt && middleExt && !ringExt && !pinkyExt) {
            return GestureType.VICTORY
        }

        // Index Point: only index extended
        if (indexExt && !middleExt && !ringExt && !pinkyExt) {
            return GestureType.POINT_UP
        }

        return null
    }

    private fun detectSwipe(sensitivity: Sensitivity): GestureType? {
        if (motionHistory.size < 3) return null
        val first = motionHistory.first()
        val last = motionHistory.last()
        val dtSec = (last.timestampMs - first.timestampMs) / 1000f
        if (dtSec < 0.06f) return null

        val dx = last.x - first.x
        val dy = last.y - first.y
        val absX = abs(dx)
        val absY = abs(dy)
        val minDist = sensitivity.swipeMinDistance
        val minVel = sensitivity.swipeMinVelocity

        return when {
            absX >= minDist && absX / max(absY, 0.001f) >= DOMINANCE_RATIO && (absX / dtSec) >= minVel -> {
                if (dx > 0f) GestureType.SWIPE_RIGHT else GestureType.SWIPE_LEFT
            }
            absY >= minDist && absY / max(absX, 0.001f) >= DOMINANCE_RATIO && (absY / dtSec) >= minVel -> {
                // In image coordinates, smaller Y is upward on screen
                if (dy < 0f) GestureType.SWIPE_UP else GestureType.SWIPE_DOWN
            }
            else -> null
        }
    }

    private fun isFingerExtended(wrist: HandPoint, pip: HandPoint, tip: HandPoint): Boolean {
        val tipDist = dist(wrist, tip)
        val pipDist = dist(wrist, pip)
        return tipDist > pipDist * 1.14f
    }

    private fun palmScale(landmarks: List<HandPoint>): Float {
        return dist(landmarks[WRIST], landmarks[MIDDLE_MCP]).coerceAtLeast(0.05f)
    }

    private fun dist(a: HandPoint, b: HandPoint): Float {
        return hypot(a.x - b.x, a.y - b.y)
    }

    private fun mapWithMargin(value: Float, margin: Float): Float {
        return ((value - margin) / (1f - 2f * margin)).coerceIn(0f, 1f)
    }

    private fun computeCooldownProgress(timestampMs: Long): Float {
        if (lastTriggerMs <= 0L) return 0f
        val remaining = (lastTriggerMs + activeCooldownMs) - timestampMs
        if (remaining <= 0L) return 0f
        return (remaining.toFloat() / activeCooldownMs.toFloat()).coerceIn(0f, 1f)
    }
}
