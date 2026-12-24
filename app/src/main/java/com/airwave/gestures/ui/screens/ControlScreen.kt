package com.airwave.gestures.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.airwave.gestures.data.TrackingStateBus
import com.airwave.gestures.model.AppSettings
import com.airwave.gestures.model.GestureEvent
import com.airwave.gestures.model.HandFrameState
import com.airwave.gestures.model.PhoneAction
import com.airwave.gestures.ui.components.HandOverlayCanvas
import com.airwave.gestures.ui.theme.AirWaveColors

@Composable
fun ControlScreen(
    isTracking: Boolean,
    isPaused: Boolean,
    hasCameraPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    canDrawOverlays: Boolean,
    settings: AppSettings,
    frameState: HandFrameState,
    triggeredCount: Int,
    recentEvents: List<GestureEvent>,
    modelError: String?,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onTogglePause: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenGesturesTab: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AirWaveColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeaderBar(isTracking = isTracking, isPaused = isPaused)
        }

        if (!modelError.isNullOrBlank()) {
            item {
                ErrorBanner(message = modelError)
            }
        }

        // Hero Live Camera Preview & Hand Skeleton
        item {
            LivePreviewCard(
                isTracking = isTracking,
                isPaused = isPaused,
                settings = settings,
                frameState = frameState,
                hasCameraPermission = hasCameraPermission,
                onStartTracking = onStartTracking,
                onRequestCameraPermission = onRequestCameraPermission
            )
        }

        // Primary Start / Pause / Stop controls
        item {
            ControlActionRow(
                isTracking = isTracking,
                isPaused = isPaused,
                hasCameraPermission = hasCameraPermission,
                onStartTracking = onStartTracking,
                onStopTracking = onStopTracking,
                onTogglePause = onTogglePause,
                onRequestCameraPermission = onRequestCameraPermission
            )
        }

        // Live Detected Pose & Hold Confirmation Bar
        item {
            DetectedGestureCard(
                isTracking = isTracking,
                isPaused = isPaused,
                settings = settings,
                frameState = frameState,
                onOpenGesturesTab = onOpenGesturesTab
            )
        }

        // Compact Telemetry Row
        item {
            StatsRow(
                fps = frameState.fps,
                inferenceMs = frameState.inferenceMs,
                triggeredCount = triggeredCount,
                isAccessibilityEnabled = isAccessibilityEnabled
            )
        }

        // Permission Setup Checklist (shown when anything is missing)
        if (!hasCameraPermission || !isAccessibilityEnabled || !canDrawOverlays) {
            item {
                SetupChecklistCard(
                    hasCameraPermission = hasCameraPermission,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    canDrawOverlays = canDrawOverlays,
                    onRequestCameraPermission = onRequestCameraPermission,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onOpenOverlaySettings = onOpenOverlaySettings
                )
            }
        }

        // Latest event preview
        recentEvents.firstOrNull()?.let { latest ->
            item {
                LatestActionCard(event = latest)
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun HeaderBar(isTracking: Boolean, isPaused: Boolean) {
    val statusColor by animateColorAsState(
        targetValue = when {
            isTracking && !isPaused -> AirWaveColors.Primary
            isTracking && isPaused -> AirWaveColors.Warning
            else -> AirWaveColors.TextTertiary
        },
        label = "statusColor"
    )
    val statusText = when {
        isTracking && !isPaused -> "Active"
        isTracking && isPaused -> "Paused"
        else -> "Standby"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "AirWave",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "On-device hand gesture control",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(AirWaveColors.SurfaceElevated)
                .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor
            )
        }
    }
}

@Composable
private fun LivePreviewCard(
    isTracking: Boolean,
    isPaused: Boolean,
    settings: AppSettings,
    frameState: HandFrameState,
    hasCameraPermission: Boolean,
    onStartTracking: () -> Unit,
    onRequestCameraPermission: () -> Unit
) {
    val context = LocalContext.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(isTracking, hasCameraPermission) {
        if (isTracking && hasCameraPermission) {
            TrackingStateBus.setPreviewSurfaceProvider(previewView.surfaceProvider)
        }
        onDispose {
            TrackingStateBus.setPreviewSurfaceProvider(null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3.3f)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1722), Color(0xFF0A1017))
                )
            )
            .border(
                width = 1.dp,
                color = if (isTracking && !isPaused) AirWaveColors.Primary.copy(alpha = 0.45f)
                else AirWaveColors.SurfaceBorder,
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        if (isTracking && hasCameraPermission) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            HandOverlayCanvas(
                frameState = frameState,
                airCursorMode = settings.airCursorEnabled,
                showSkeleton = settings.showSkeletonOverlay,
                modifier = Modifier.fillMaxSize()
            )

            // Top overlay badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xB30B0F14))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = when {
                            isPaused -> "CAMERA PAUSED"
                            frameState.handCount > 0 -> "HAND LOCKED • ${frameState.handedness.ifBlank { "OK" }.uppercase()}"
                            else -> "SHOW HAND"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (frameState.handCount > 0 && !isPaused) AirWaveColors.Primary else AirWaveColors.TextPrimary
                    )
                }

                if (settings.airCursorEnabled) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xB3042030))
                            .border(1.dp, AirWaveColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "AIR CURSOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = AirWaveColors.Accent
                        )
                    }
                }
            }

            if (isPaused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x990B0F14)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Paused — tap Resume to track",
                        style = MaterialTheme.typography.titleMedium,
                        color = AirWaveColors.Warning
                    )
                }
            }
        } else {
            // Standby hero placeholder
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        if (hasCameraPermission) onStartTracking() else onRequestCameraPermission()
                    }
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(AirWaveColors.PrimaryMuted)
                        .border(1.dp, AirWaveColors.Primary.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = AirWaveColors.Primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (hasCameraPermission) "Ready to track your hand" else "Camera permission needed",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (hasCameraPermission) {
                        "Tap Start to see live 21-point hand tracking and control any app."
                    } else {
                        "Allow front camera access so AirWave can track hand gestures offline."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ControlActionRow(
    isTracking: Boolean,
    isPaused: Boolean,
    hasCameraPermission: Boolean,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onTogglePause: () -> Unit,
    onRequestCameraPermission: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isTracking) {
            Button(
                onClick = { if (hasCameraPermission) onStartTracking() else onRequestCameraPermission() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AirWaveColors.Primary,
                    contentColor = Color(0xFF031A12)
                )
            ) {
                Icon(
                    imageVector = if (hasCameraPermission) Icons.Rounded.PlayArrow else Icons.Rounded.CameraAlt,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasCameraPermission) "Start Gesture Control" else "Grant Camera Access",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        } else {
            Button(
                onClick = onTogglePause,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPaused) AirWaveColors.Primary else AirWaveColors.SurfaceElevated,
                    contentColor = if (isPaused) Color(0xFF031A12) else AirWaveColors.TextPrimary
                )
            ) {
                Icon(
                    imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPaused) "Resume" else "Pause",
                    fontWeight = FontWeight.SemiBold
                )
            }
            OutlinedButton(
                onClick = onStopTracking,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AirWaveColors.Danger.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AirWaveColors.Danger)
            ) {
                Icon(imageVector = Icons.Rounded.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Stop", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun DetectedGestureCard(
    isTracking: Boolean,
    isPaused: Boolean,
    settings: AppSettings,
    frameState: HandFrameState,
    onOpenGesturesTab: () -> Unit
) {
    val pose = frameState.detectedPose
    val mappedAction = pose?.let { settings.gestureMappings[it] ?: PhoneAction.NONE }
    val animatedHold by animateFloatAsState(
        targetValue = if (isTracking && !isPaused) frameState.poseHoldProgress else 0f,
        label = "holdProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(18.dp))
            .clickable { onOpenGesturesTab() }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (pose != null) AirWaveColors.PrimaryMuted else AirWaveColors.SurfaceElevated
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pose?.glyph ?: "✋",
                        fontSize = 22.sp
                    )
                }
                Column {
                    Text(
                        text = when {
                            !isTracking -> "Swipe or pose to trigger actions"
                            isPaused -> "Tracking paused"
                            pose != null -> pose.displayName
                            else -> "Waiting for gesture…"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            pose != null && mappedAction != null && mappedAction != PhoneAction.NONE ->
                                "Triggers: ${mappedAction.displayName}"
                            pose != null -> "Unassigned (tap to map)"
                            else -> "Tap to customize gesture mappings"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pose != null && mappedAction != PhoneAction.NONE) {
                            AirWaveColors.Primary
                        } else {
                            AirWaveColors.TextSecondary
                        }
                    )
                }
            }
            if (isTracking && !isPaused && pose != null && !pose.isDynamic) {
                Text(
                    text = "${(animatedHold * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AirWaveColors.Primary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { animatedHold },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = AirWaveColors.Primary,
            trackColor = AirWaveColors.SurfaceElevated,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
private fun StatsRow(
    fps: Float,
    inferenceMs: Long,
    triggeredCount: Int,
    isAccessibilityEnabled: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatPill(
            label = "FPS",
            value = if (fps > 0f) "%.0f".format(fps) else "--",
            valueColor = AirWaveColors.Accent,
            modifier = Modifier.weight(1f)
        )
        StatPill(
            label = "Latency",
            value = if (inferenceMs > 0L) "${inferenceMs}ms" else "--",
            valueColor = AirWaveColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        StatPill(
            label = "Actions",
            value = triggeredCount.toString(),
            valueColor = AirWaveColors.Primary,
            modifier = Modifier.weight(1f)
        )
        StatPill(
            label = "Control",
            value = if (isAccessibilityEnabled) "Ready" else "Setup",
            valueColor = if (isAccessibilityEnabled) AirWaveColors.Primary else AirWaveColors.Warning,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
private fun SetupChecklistCard(
    hasCameraPermission: Boolean,
    isAccessibilityEnabled: Boolean,
    canDrawOverlays: Boolean,
    onRequestCameraPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.Warning.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = AirWaveColors.Warning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Finish setup to control all apps",
                style = MaterialTheme.typography.titleMedium
            )
        }

        PermissionRow(
            icon = Icons.Rounded.CameraAlt,
            title = "Front Camera",
            subtitle = "Track hand landmarks on-device",
            granted = hasCameraPermission,
            onClick = onRequestCameraPermission
        )
        PermissionRow(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Accessibility Service",
            subtitle = "Scroll, swipe, Back, Home & taps across apps",
            granted = isAccessibilityEnabled,
            onClick = onOpenAccessibilitySettings
        )
        PermissionRow(
            icon = Icons.Rounded.Layers,
            title = "Display Over Other Apps",
            subtitle = "Optional floating HUD & Air Cursor dot",
            granted = canDrawOverlays,
            onClick = onOpenOverlaySettings
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AirWaveColors.SurfaceElevated)
            .clickable(enabled = !granted) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) AirWaveColors.Primary else AirWaveColors.Warning,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(text = title, style = MaterialTheme.typography.labelMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Enabled",
                tint = AirWaveColors.Primary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = "Enable",
                style = MaterialTheme.typography.labelMedium,
                color = AirWaveColors.Primary
            )
        }
    }
}

@Composable
private fun LatestActionCard(event: GestureEvent) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = event.gesture.glyph, fontSize = 18.sp)
            Column {
                Text(
                    text = "Last: ${event.gesture.displayName}",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = if (event.note.isNotBlank()) event.note else event.action.displayName,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Text(
            text = event.action.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = AirWaveColors.Accent
        )
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x26F43F5E))
            .border(1.dp, AirWaveColors.Danger.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = AirWaveColors.Danger
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = AirWaveColors.TextPrimary
        )
    }
}
