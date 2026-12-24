package com.airwave.gestures.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.airwave.gestures.gesture.GestureClassifier
import com.airwave.gestures.model.HandFrameState
import com.airwave.gestures.ui.theme.AirWaveColors

private val FINGERTIP_INDICES = setOf(
    GestureClassifier.THUMB_TIP,
    GestureClassifier.INDEX_TIP,
    GestureClassifier.MIDDLE_TIP,
    GestureClassifier.RING_TIP,
    GestureClassifier.PINKY_TIP
)

@Composable
fun HandOverlayCanvas(
    frameState: HandFrameState,
    airCursorMode: Boolean,
    showSkeleton: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Draw recent palm swipe trail
        if (frameState.swipeTrail.size >= 2) {
            val trailPath = Path().apply {
                val first = frameState.swipeTrail.first()
                moveTo(first.x * w, first.y * h)
                for (i in 1 until frameState.swipeTrail.size) {
                    val p = frameState.swipeTrail[i]
                    lineTo(p.x * w, p.y * h)
                }
            }
            drawPath(
                path = trailPath,
                color = AirWaveColors.Accent.copy(alpha = 0.55f),
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
        }

        // Draw 21-point hand skeleton
        val landmarks = frameState.landmarks
        if (showSkeleton && landmarks.size >= 21) {
            val boneColor = if (frameState.isPinching) {
                AirWaveColors.Primary
            } else {
                AirWaveColors.Accent.copy(alpha = 0.85f)
            }

            for ((startIdx, endIdx) in GestureClassifier.HAND_CONNECTIONS) {
                val a = landmarks[startIdx]
                val b = landmarks[endIdx]
                drawLine(
                    color = boneColor,
                    start = Offset(a.x * w, a.y * h),
                    end = Offset(b.x * w, b.y * h),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }

            // Pinch connection indicator line
            val thumbTip = landmarks[GestureClassifier.THUMB_TIP]
            val indexTip = landmarks[GestureClassifier.INDEX_TIP]
            if (frameState.isPinching) {
                drawLine(
                    color = Color.White,
                    start = Offset(thumbTip.x * w, thumbTip.y * h),
                    end = Offset(indexTip.x * w, indexTip.y * h),
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }

            // Joint dots & glowing fingertips
            landmarks.forEachIndexed { index, point ->
                val center = Offset(point.x * w, point.y * h)
                val isTip = index in FINGERTIP_INDICES
                if (isTip) {
                    drawCircle(
                        color = AirWaveColors.Primary.copy(alpha = 0.30f),
                        radius = 18f,
                        center = center
                    )
                    drawCircle(
                        color = AirWaveColors.Primary,
                        radius = 9f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 5.5f,
                        center = center
                    )
                }
            }
        }

        // Draw Air Cursor preview target dot
        if (airCursorMode && frameState.handCount > 0) {
            val cursor = Offset(frameState.cursorX * w, frameState.cursorY * h)
            val color = if (frameState.isPinching) AirWaveColors.Primary else AirWaveColors.Accent
            drawCircle(
                color = color.copy(alpha = 0.25f),
                radius = 30f,
                center = cursor
            )
            drawCircle(
                color = color,
                radius = 16f,
                center = cursor,
                style = Stroke(width = 4f)
            )
        }
    }
}
