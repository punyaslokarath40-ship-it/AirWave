package com.airwave.gestures.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.airwave.gestures.model.HandPoint
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult

data class HandDetectionOutput(
    val landmarks: List<HandPoint>,
    val handedness: String,
    val handCount: Int,
    val inferenceMs: Long,
    val timestampMs: Long
)

/**
 * Wraps MediaPipe [HandLandmarker] in LIVE_STREAM mode using the bundled
 * `assets/hand_landmarker.task` model so inference runs 100% on-device and offline.
 */
class HandLandmarkerHelper(
    private val context: Context,
    private val onResult: (HandDetectionOutput) -> Unit,
    private val onError: (String) -> Unit
) {

    @Volatile
    private var handLandmarker: HandLandmarker? = null

    @Volatile
    private var lastFrameTimestampMs = 0L

    private var reusableBitmap: Bitmap? = null

    fun setup(preferGpu: Boolean = true): Boolean {
        close()
        val delegates = if (preferGpu) listOf(Delegate.GPU, Delegate.CPU) else listOf(Delegate.CPU)
        var lastError: Throwable? = null

        for (delegate in delegates) {
            try {
                val baseOptions = BaseOptions.builder()
                    .setModelAssetPath(MODEL_ASSET_PATH)
                    .setDelegate(delegate)
                    .build()

                val options = HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setNumHands(1)
                    .setMinHandDetectionConfidence(0.55f)
                    .setMinHandPresenceConfidence(0.5f)
                    .setMinTrackingConfidence(0.5f)
                    .setResultListener { result, _ -> handleResult(result) }
                    .setErrorListener { error ->
                        Log.e(TAG, "MediaPipe runtime error", error)
                        onError(error.message ?: "Hand tracking error")
                    }
                    .build()

                handLandmarker = HandLandmarker.createFromOptions(context, options)
                Log.i(TAG, "HandLandmarker initialized with $delegate delegate")
                return true
            } catch (t: Throwable) {
                lastError = t
                Log.w(TAG, "Failed to initialize HandLandmarker with $delegate", t)
            }
        }

        val message = lastError?.message ?: "Could not load hand_landmarker.task model"
        onError(message)
        return false
    }

    /**
     * Converts a CameraX RGBA_8888 [ImageProxy] to a properly rotated (and optionally mirrored)
     * bitmap and runs async MediaPipe detection. Always closes [imageProxy].
     */
    fun detectAsync(imageProxy: ImageProxy, mirrorHorizontal: Boolean) {
        val landmarker = handLandmarker
        if (landmarker == null) {
            imageProxy.close()
            return
        }

        try {
            val width = imageProxy.width
            val height = imageProxy.height
            val plane = imageProxy.planes[0]
            val buffer = plane.buffer
            buffer.rewind()
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * width
            val bitmapWidth = width + if (pixelStride > 0 && rowPadding > 0) rowPadding / pixelStride else 0

            val rawBitmap = if (reusableBitmap != null &&
                reusableBitmap!!.width == bitmapWidth &&
                reusableBitmap!!.height == height
            ) {
                reusableBitmap!!
            } else {
                reusableBitmap?.recycle()
                Bitmap.createBitmap(bitmapWidth, height, Bitmap.Config.ARGB_8888).also {
                    reusableBitmap = it
                }
            }
            rawBitmap.copyPixelsFromBuffer(buffer)

            val rotationDegrees = imageProxy.imageInfo.rotationDegrees.toFloat()
            val matrix = Matrix().apply {
                if (rotationDegrees != 0f) {
                    postRotate(rotationDegrees)
                }
                if (mirrorHorizontal) {
                    postScale(-1f, 1f)
                }
            }

            val orientedBitmap = Bitmap.createBitmap(
                rawBitmap, 0, 0, width, height, matrix, false
            )

            // Guarantee strictly monotonic timestamps for MediaPipe LIVE_STREAM
            val now = SystemClock.uptimeMillis()
            val timestampMs = if (now <= lastFrameTimestampMs) lastFrameTimestampMs + 1L else now
            lastFrameTimestampMs = timestampMs

            val mpImage = BitmapImageBuilder(orientedBitmap).build()
            landmarker.detectAsync(mpImage, timestampMs)
        } catch (t: Throwable) {
            Log.e(TAG, "Frame analysis failed", t)
        } finally {
            imageProxy.close()
        }
    }

    private fun handleResult(result: HandLandmarkerResult) {
        val finishTime = SystemClock.uptimeMillis()
        val inferenceMs = (finishTime - result.timestampMs()).coerceAtLeast(0L)
        val firstHand = result.landmarks().firstOrNull()
        val points = firstHand?.map { lm ->
            HandPoint(x = lm.x(), y = lm.y(), z = lm.z())
        } ?: emptyList()

        val handednessLabel = result.handedness().firstOrNull()?.firstOrNull()?.categoryName() ?: ""

        onResult(
            HandDetectionOutput(
                landmarks = points,
                handedness = handednessLabel,
                handCount = result.landmarks().size,
                inferenceMs = inferenceMs,
                timestampMs = result.timestampMs()
            )
        )
    }

    fun close() {
        runCatching { handLandmarker?.close() }
        handLandmarker = null
        reusableBitmap?.recycle()
        reusableBitmap = null
    }

    companion object {
        private const val TAG = "HandLandmarkerHelper"
        private const val MODEL_ASSET_PATH = "hand_landmarker.task"
    }
}
