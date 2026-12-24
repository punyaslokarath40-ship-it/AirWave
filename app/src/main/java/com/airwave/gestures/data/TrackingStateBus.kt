package com.airwave.gestures.data

import androidx.camera.core.Preview
import com.airwave.gestures.model.ExecutionStatus
import com.airwave.gestures.model.GestureEvent
import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.HandFrameState
import com.airwave.gestures.model.PhoneAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicLong

/**
 * In-process reactive state bus shared between HandTrackingService, GestureAccessibilityService,
 * GestureTileService, FloatingHudController, and the Compose UI.
 */
object TrackingStateBus {

    private const val MAX_EVENTS = 40
    private val eventIdCounter = AtomicLong(1L)

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _frameState = MutableStateFlow(HandFrameState())
    val frameState: StateFlow<HandFrameState> = _frameState.asStateFlow()

    private val _recentEvents = MutableStateFlow<List<GestureEvent>>(emptyList())
    val recentEvents: StateFlow<List<GestureEvent>> = _recentEvents.asStateFlow()

    private val _modelError = MutableStateFlow<String?>(null)
    val modelError: StateFlow<String?> = _modelError.asStateFlow()

    private val _triggeredCount = MutableStateFlow(0)
    val triggeredCount: StateFlow<Int> = _triggeredCount.asStateFlow()

    @Volatile
    private var previewSurfaceRef: WeakReference<Preview.SurfaceProvider>? = null

    @Volatile
    var onPreviewProviderChanged: ((Preview.SurfaceProvider?) -> Unit)? = null

    fun setPreviewSurfaceProvider(provider: Preview.SurfaceProvider?) {
        previewSurfaceRef = provider?.let { WeakReference(it) }
        onPreviewProviderChanged?.invoke(provider)
    }

    fun getPreviewSurfaceProvider(): Preview.SurfaceProvider? = previewSurfaceRef?.get()

    fun setTracking(active: Boolean) {
        _isTracking.value = active
        if (!active) {
            _isPaused.value = false
            _frameState.value = HandFrameState()
        }
    }

    fun setPaused(paused: Boolean) {
        _isPaused.value = paused
        if (paused) {
            _frameState.update {
                it.copy(
                    landmarks = emptyList(),
                    handCount = 0,
                    detectedPose = null,
                    poseHoldProgress = 0f,
                    swipeTrail = emptyList(),
                    isPinching = false,
                    fps = 0f
                )
            }
        }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _isAccessibilityConnected.value = connected
    }

    fun updateFrameState(state: HandFrameState) {
        _frameState.value = state
    }

    fun setModelError(message: String?) {
        _modelError.value = message
    }

    fun recordEvent(
        gesture: GestureType,
        action: PhoneAction,
        status: ExecutionStatus,
        note: String = ""
    ) {
        val event = GestureEvent(
            id = eventIdCounter.getAndIncrement(),
            gesture = gesture,
            action = action,
            timestampMs = System.currentTimeMillis(),
            status = status,
            note = note
        )
        _recentEvents.update { current ->
            (listOf(event) + current).take(MAX_EVENTS)
        }
        if (status == ExecutionStatus.EXECUTED) {
            _triggeredCount.update { it + 1 }
        }
    }

    fun clearEvents() {
        _recentEvents.value = emptyList()
        _triggeredCount.value = 0
    }
}
