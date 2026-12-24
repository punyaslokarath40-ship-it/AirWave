package com.airwave.gestures.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.airwave.gestures.MainActivity
import com.airwave.gestures.R
import com.airwave.gestures.data.SettingsRepository
import com.airwave.gestures.data.TrackingStateBus
import com.airwave.gestures.gesture.GestureClassifier
import com.airwave.gestures.model.ExecutionStatus
import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.HandFrameState
import com.airwave.gestures.model.PhoneAction
import com.airwave.gestures.vision.HandDetectionOutput
import com.airwave.gestures.vision.HandLandmarkerHelper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Foreground camera service running MediaPipe hand tracking + gesture classification
 * continuously so users can control any app on their phone.
 *
 * When [MainActivity] is visible, it attaches a [Preview.SurfaceProvider] via [TrackingStateBus]
 * so CameraX shares a single front-camera session cleanly without contention.
 */
class HandTrackingService : LifecycleService() {

    private lateinit var settingsRepo: SettingsRepository
    private lateinit var hudController: FloatingHudController
    private lateinit var handLandmarkerHelper: HandLandmarkerHelper
    private val classifier = GestureClassifier()
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var cameraProvider: ProcessCameraProvider? = null
    private var previewUseCase: Preview? = null
    private var imageAnalysisUseCase: ImageAnalysis? = null

    private var fpsFrameCount = 0
    private var fpsWindowStartMs = 0L
    private var currentFps = 0f

    private var lastGesture: GestureType? = null
    private var lastAction: PhoneAction? = null
    private var lastTriggeredWallMs = 0L

    override fun onCreate() {
        super.onCreate()
        settingsRepo = SettingsRepository.get(this)
        hudController = FloatingHudController(
            context = this,
            onTogglePause = { togglePause() },
            onStop = { stopSelf() }
        )

        createNotificationChannel()

        handLandmarkerHelper = HandLandmarkerHelper(
            context = this,
            onResult = { output -> onHandResult(output) },
            onError = { message -> TrackingStateBus.setModelError(message) }
        )

        TrackingStateBus.onPreviewProviderChanged = { provider ->
            mainHandler.post { bindCameraUseCases(provider) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                togglePause()
                return START_STICKY
            }
            ACTION_START, null -> {
                startForegroundCompat()
                if (!TrackingStateBus.isTracking.value) {
                    TrackingStateBus.setModelError(null)
                    TrackingStateBus.setTracking(true)
                    TrackingStateBus.setPaused(false)
                    classifier.reset()
                    cameraExecutor.execute {
                        val ok = handLandmarkerHelper.setup(preferGpu = true)
                        if (ok) {
                            mainHandler.post {
                                startCamera()
                                if (settingsRepo.current.showFloatingHud) {
                                    hudController.showHud()
                                }
                                updateNotification()
                            }
                        } else {
                            mainHandler.post {
                                stopSelf()
                            }
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun togglePause() {
        val nextPaused = !TrackingStateBus.isPaused.value
        TrackingStateBus.setPaused(nextPaused)
        if (nextPaused) {
            classifier.reset()
        }
        hudController.update(
            state = TrackingStateBus.frameState.value,
            isPaused = nextPaused,
            airCursorMode = settingsRepo.current.airCursorEnabled,
            showHudEnabled = settingsRepo.current.showFloatingHud
        )
        updateNotification()
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            runCatching {
                cameraProvider = providerFuture.get()
                bindCameraUseCases(TrackingStateBus.getPreviewSurfaceProvider())
            }.onFailure { err ->
                Log.e(TAG, "Failed to obtain CameraX provider", err)
                TrackingStateBus.setModelError("Camera error: ${err.message}")
                stopSelf()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCameraUseCases(surfaceProvider: Preview.SurfaceProvider?) {
        val provider = cameraProvider ?: return
        if (!TrackingStateBus.isTracking.value) return

        val cameraSelector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val resolutionSelector = ResolutionSelector.Builder()
            .setResolutionStrategy(
                ResolutionStrategy(
                    Size(480, 640),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                )
            )
            .build()

        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(resolutionSelector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { analyzer ->
                analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                    if (TrackingStateBus.isPaused.value) {
                        imageProxy.close()
                    } else {
                        handLandmarkerHelper.detectAsync(
                            imageProxy = imageProxy,
                            mirrorHorizontal = settingsRepo.current.mirrorFrontCamera
                        )
                    }
                }
            }

        imageAnalysisUseCase = analysis
        provider.unbindAll()

        runCatching {
            if (surfaceProvider != null) {
                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                preview.surfaceProvider = surfaceProvider
                previewUseCase = preview
                provider.bindToLifecycle(this, cameraSelector, preview, analysis)
            } else {
                previewUseCase = null
                provider.bindToLifecycle(this, cameraSelector, analysis)
            }
        }.onFailure { err ->
            Log.e(TAG, "CameraX bindToLifecycle failed", err)
            TrackingStateBus.setModelError("Could not start front camera: ${err.message}")
        }
    }

    private fun onHandResult(output: HandDetectionOutput) {
        if (TrackingStateBus.isPaused.value || !TrackingStateBus.isTracking.value) return

        // Update FPS estimate once every ~500ms
        val nowWall = System.currentTimeMillis()
        if (fpsWindowStartMs == 0L) fpsWindowStartMs = nowWall
        fpsFrameCount++
        val elapsed = nowWall - fpsWindowStartMs
        if (elapsed >= 500L) {
            currentFps = (fpsFrameCount * 1000f) / elapsed.toFloat()
            fpsFrameCount = 0
            fpsWindowStartMs = nowWall
        }

        val settings = settingsRepo.current
        val result = classifier.processFrame(
            landmarks = output.landmarks,
            timestampMs = output.timestampMs,
            sensitivity = settings.sensitivity,
            cooldownMs = settings.cooldownMs,
            holdDurationMs = settings.holdDurationMs,
            airCursorMode = settings.airCursorEnabled
        )

        // Dispatch Air Cursor tap on pinch rising edge
        if (result.pinchTapTriggered) {
            val a11y = GestureAccessibilityService.instance
            val tapped = a11y?.performTap(result.cursorX, result.cursorY) == true
            if (settings.hapticFeedbackEnabled) vibratePulse(short = true)
            lastGesture = GestureType.PINCH
            lastAction = PhoneAction.NONE
            lastTriggeredWallMs = nowWall
            TrackingStateBus.recordEvent(
                gesture = GestureType.PINCH,
                action = PhoneAction.NONE,
                status = if (tapped) ExecutionStatus.EXECUTED else ExecutionStatus.PREVIEW_ONLY,
                note = "Air Cursor Tap (${(result.cursorX * 100).toInt()}%, ${(result.cursorY * 100).toInt()}%)"
            )
        }

        // Dispatch mapped gesture action
        val triggered = result.triggeredGesture
        if (triggered != null) {
            val mappedAction = settings.gestureMappings[triggered] ?: PhoneAction.NONE
            lastGesture = triggered
            lastAction = mappedAction
            lastTriggeredWallMs = nowWall

            if (mappedAction != PhoneAction.NONE) {
                executeMappedAction(triggered, mappedAction, settings.hapticFeedbackEnabled)
            }
        }

        val frameState = HandFrameState(
            landmarks = output.landmarks,
            handedness = output.handedness,
            handCount = output.handCount,
            detectedPose = result.detectedPose,
            poseHoldProgress = result.poseHoldProgress,
            swipeTrail = result.swipeTrail,
            cursorX = result.cursorX,
            cursorY = result.cursorY,
            isPinching = result.isPinching,
            pinchTapPulse = result.pinchTapTriggered,
            fps = currentFps,
            inferenceMs = output.inferenceMs,
            lastGesture = lastGesture,
            lastAction = lastAction,
            lastTriggeredMs = lastTriggeredWallMs,
            cooldownProgress = result.cooldownProgress,
            timestampMs = output.timestampMs
        )

        TrackingStateBus.updateFrameState(frameState)
        hudController.update(
            state = frameState,
            isPaused = TrackingStateBus.isPaused.value,
            airCursorMode = settings.airCursorEnabled,
            showHudEnabled = settings.showFloatingHud
        )
    }

    private fun executeMappedAction(
        gesture: GestureType,
        action: PhoneAction,
        hapticsEnabled: Boolean
    ) {
        val a11y = GestureAccessibilityService.instance
        val status: ExecutionStatus
        val note: String

        if (a11y != null) {
            val ok = a11y.executeAction(action)
            status = if (ok) ExecutionStatus.EXECUTED else ExecutionStatus.FAILED
            note = if (ok) "Sent to Android" else "Action unavailable on this device"
        } else if (!action.requiresAccessibility) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val ok = when (action) {
                PhoneAction.MEDIA_PLAY_PAUSE -> GestureAccessibilityService.dispatchPlayPause(audioManager)
                PhoneAction.VOLUME_UP -> GestureAccessibilityService.adjustVolume(audioManager, AudioManager.ADJUST_RAISE)
                PhoneAction.VOLUME_DOWN -> GestureAccessibilityService.adjustVolume(audioManager, AudioManager.ADJUST_LOWER)
                else -> false
            }
            status = if (ok) ExecutionStatus.EXECUTED else ExecutionStatus.FAILED
            note = if (ok) "Direct media control" else "Media action failed"
        } else {
            status = ExecutionStatus.PREVIEW_ONLY
            note = "Enable Accessibility to control other apps"
        }

        if (hapticsEnabled && status != ExecutionStatus.FAILED) {
            vibratePulse(short = false)
        }

        TrackingStateBus.recordEvent(
            gesture = gesture,
            action = action,
            status = status,
            note = note
        )
    }

    private fun vibratePulse(short: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val duration = if (short) 22L else 36L
            val amplitude = if (short) 90 else 150
            vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val paused = TrackingStateBus.isPaused.value
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, HandTrackingService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, HandTrackingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_gesture)
            .setContentTitle(if (paused) "AirWave Paused" else "AirWave Tracking Active")
            .setContentText(
                if (paused) "Camera paused — tap Resume to continue."
                else "On-device hand gestures ready. Tap to configure."
            )
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, if (paused) "Resume" else "Pause", pauseIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        super.onDestroy()
        TrackingStateBus.onPreviewProviderChanged = null
        TrackingStateBus.setTracking(false)
        hudController.release()
        runCatching { cameraProvider?.unbindAll() }
        cameraExecutor.execute { handLandmarkerHelper.close() }
        cameraExecutor.shutdown()
    }

    companion object {
        private const val TAG = "HandTrackingService"
        private const val CHANNEL_ID = "airwave_tracking_channel"
        private const val NOTIFICATION_ID = 4201

        const val ACTION_START = "com.airwave.gestures.ACTION_START"
        const val ACTION_STOP = "com.airwave.gestures.ACTION_STOP"
        const val ACTION_TOGGLE_PAUSE = "com.airwave.gestures.ACTION_TOGGLE_PAUSE"

        fun start(context: Context) {
            val intent = Intent(context, HandTrackingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, HandTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun togglePause(context: Context) {
            val intent = Intent(context, HandTrackingService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            context.startService(intent)
        }
    }
}
