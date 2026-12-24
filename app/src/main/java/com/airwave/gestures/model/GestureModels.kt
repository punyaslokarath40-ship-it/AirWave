package com.airwave.gestures.model

/**
 * Pure Kotlin normalized 3D hand landmark so the classifier has zero Android/MediaPipe
 * dependencies and can be thoroughly unit tested on the JVM.
 */
data class HandPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f
)

enum class PhoneAction(
    val displayName: String,
    val shortDescription: String,
    val requiresAccessibility: Boolean
) {
    NONE("Disabled", "Do nothing", false),
    SCROLL_DOWN("Scroll Down", "Swipe up to read or scroll further", true),
    SCROLL_UP("Scroll Up", "Swipe down to scroll back up", true),
    SWIPE_LEFT("Swipe Left", "Next card, photo, or page", true),
    SWIPE_RIGHT("Swipe Right", "Previous card, photo, or page", true),
    BACK("Back", "Navigate back one screen", true),
    HOME("Home", "Go to the home screen", true),
    RECENTS("Recents", "Open recent apps switcher", true),
    NOTIFICATIONS("Notifications", "Pull down notification shade", true),
    QUICK_SETTINGS("Quick Settings", "Open quick settings toggles", true),
    MEDIA_PLAY_PAUSE("Play / Pause", "Toggle music or video playback", false),
    VOLUME_UP("Volume Up", "Increase media volume", false),
    VOLUME_DOWN("Volume Down", "Decrease media volume", false),
    TAKE_SCREENSHOT("Screenshot", "Capture the current screen", true),
    LOCK_SCREEN("Lock Screen", "Turn off and lock display", true)
}

enum class GestureType(
    val displayName: String,
    val glyph: String,
    val shortHint: String,
    val isDynamic: Boolean,
    val defaultAction: PhoneAction
) {
    // Dynamic motion gestures (instant)
    SWIPE_UP("Swipe Up", "↑", "Flick hand upward", true, PhoneAction.SCROLL_DOWN),
    SWIPE_DOWN("Swipe Down", "↓", "Flick hand downward", true, PhoneAction.SCROLL_UP),
    SWIPE_LEFT("Swipe Left", "←", "Wave hand left", true, PhoneAction.BACK),
    SWIPE_RIGHT("Swipe Right", "→", "Wave hand right", true, PhoneAction.SWIPE_RIGHT),

    // Static poses (hold to confirm)
    OPEN_PALM("Open Palm", "✋", "All 5 fingers spread open", false, PhoneAction.MEDIA_PLAY_PAUSE),
    CLOSED_FIST("Closed Fist", "✊", "Curl all fingers inward", false, PhoneAction.HOME),
    THUMBS_UP("Thumbs Up", "👍", "Thumb pointing straight up", false, PhoneAction.VOLUME_UP),
    THUMBS_DOWN("Thumbs Down", "👎", "Thumb pointing straight down", false, PhoneAction.VOLUME_DOWN),
    VICTORY("Peace Sign", "✌️", "Index & middle fingers up", false, PhoneAction.RECENTS),
    THREE_FINGERS("Three Fingers", "🤟", "Index, middle & ring up", false, PhoneAction.NOTIFICATIONS),
    POINT_UP("Index Point", "☝️", "Only index finger extended", false, PhoneAction.TAKE_SCREENSHOT),
    PINCH("Pinch", "🤏", "Touch thumb & index tips", false, PhoneAction.NONE);

    companion object {
        val dynamicGestures: List<GestureType> = entries.filter { it.isDynamic }
        val staticGestures: List<GestureType> = entries.filter { !it.isDynamic }
        fun defaultMappings(): Map<GestureType, PhoneAction> =
            entries.associateWith { it.defaultAction }
    }
}

enum class Sensitivity(
    val displayName: String,
    val swipeMinDistance: Float,
    val swipeMinVelocity: Float
) {
    LOW("Low", swipeMinDistance = 0.23f, swipeMinVelocity = 0.72f),
    MEDIUM("Medium", swipeMinDistance = 0.16f, swipeMinVelocity = 0.48f),
    HIGH("High", swipeMinDistance = 0.11f, swipeMinVelocity = 0.32f)
}

data class AppSettings(
    val sensitivity: Sensitivity = Sensitivity.MEDIUM,
    val cooldownMs: Long = 850L,
    val holdDurationMs: Long = 350L,
    val mirrorFrontCamera: Boolean = true,
    val showSkeletonOverlay: Boolean = true,
    val showFloatingHud: Boolean = true,
    val airCursorEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val gestureMappings: Map<GestureType, PhoneAction> = GestureType.defaultMappings()
)

data class GestureEvent(
    val id: Long,
    val gesture: GestureType,
    val action: PhoneAction,
    val timestampMs: Long,
    val status: ExecutionStatus,
    val note: String = ""
)

enum class ExecutionStatus {
    EXECUTED,
    PREVIEW_ONLY,
    FAILED
}

data class HandFrameState(
    val landmarks: List<HandPoint> = emptyList(),
    val handedness: String = "",
    val handCount: Int = 0,
    val detectedPose: GestureType? = null,
    val poseHoldProgress: Float = 0f,
    val swipeTrail: List<HandPoint> = emptyList(),
    val cursorX: Float = 0.5f,
    val cursorY: Float = 0.5f,
    val isPinching: Boolean = false,
    val pinchTapPulse: Boolean = false,
    val fps: Float = 0f,
    val inferenceMs: Long = 0L,
    val lastGesture: GestureType? = null,
    val lastAction: PhoneAction? = null,
    val lastTriggeredMs: Long = 0L,
    val cooldownProgress: Float = 0f,
    val timestampMs: Long = 0L
)
