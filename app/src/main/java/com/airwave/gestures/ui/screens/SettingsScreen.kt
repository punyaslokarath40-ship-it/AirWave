package com.airwave.gestures.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.airwave.gestures.model.AppSettings
import com.airwave.gestures.model.Sensitivity
import com.airwave.gestures.ui.theme.AirWaveColors
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isAccessibilityEnabled: Boolean,
    canDrawOverlays: Boolean,
    onSensitivityChange: (Sensitivity) -> Unit,
    onCooldownChange: (Long) -> Unit,
    onHoldDurationChange: (Long) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
    onSkeletonChange: (Boolean) -> Unit,
    onFloatingHudChange: (Boolean) -> Unit,
    onAirCursorChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AirWaveColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(text = "Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Tune tracking feel, cursor mode & permissions",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Sensitivity segmented control
        item {
            SettingsCard(title = "Swipe Sensitivity") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AirWaveColors.Background)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Sensitivity.entries.forEach { level ->
                        val selected = level == settings.sensitivity
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (selected) AirWaveColors.Primary else Color.Transparent
                                )
                                .clickable { onSensitivityChange(level) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color(0xFF031A12) else AirWaveColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Timing sliders
        item {
            SettingsCard(title = "Gesture Timing") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Pose Hold Confirmation", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "${settings.holdDurationMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = AirWaveColors.Primary
                        )
                    }
                    Slider(
                        value = settings.holdDurationMs.toFloat(),
                        onValueChange = { onHoldDurationChange((it / 25f).roundToLong() * 25L) },
                        valueRange = 150f..800f,
                        colors = SliderDefaults.colors(
                            thumbColor = AirWaveColors.Primary,
                            activeTrackColor = AirWaveColors.Primary,
                            inactiveTrackColor = AirWaveColors.SurfaceElevated
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Action Cooldown", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "${settings.cooldownMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = AirWaveColors.Accent
                        )
                    }
                    Slider(
                        value = settings.cooldownMs.toFloat(),
                        onValueChange = { onCooldownChange((it / 50f).roundToLong() * 50L) },
                        valueRange = 400f..2000f,
                        colors = SliderDefaults.colors(
                            thumbColor = AirWaveColors.Accent,
                            activeTrackColor = AirWaveColors.Accent,
                            inactiveTrackColor = AirWaveColors.SurfaceElevated
                        )
                    )
                }
            }
        }

        // Mode toggles
        item {
            SettingsCard(title = "Tracking & Display") {
                ToggleRow(
                    title = "Air Cursor (Pinch to Tap)",
                    subtitle = "Point index finger to steer cursor & pinch to tap",
                    checked = settings.airCursorEnabled,
                    onCheckedChange = onAirCursorChange
                )
                ToggleRow(
                    title = "Floating Mini HUD",
                    subtitle = "Show draggable status pill while in other apps",
                    checked = settings.showFloatingHud,
                    onCheckedChange = onFloatingHudChange
                )
                ToggleRow(
                    title = "Hand Skeleton Overlay",
                    subtitle = "Draw 21 landmarks & swipe trail on preview",
                    checked = settings.showSkeletonOverlay,
                    onCheckedChange = onSkeletonChange
                )
                ToggleRow(
                    title = "Mirror Front Camera",
                    subtitle = "Match left/right swipes to your natural view",
                    checked = settings.mirrorFrontCamera,
                    onCheckedChange = onMirrorChange
                )
                ToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle vibration when a gesture triggers",
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = onHapticsChange
                )
            }
        }

        // System Permissions
        item {
            SettingsCard(title = "System Permissions") {
                LinkRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Accessibility Service",
                    badge = if (isAccessibilityEnabled) "Enabled" else "Off",
                    badgeColor = if (isAccessibilityEnabled) AirWaveColors.Primary else AirWaveColors.Warning,
                    onClick = onOpenAccessibilitySettings
                )
                LinkRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps",
                    badge = if (canDrawOverlays) "Allowed" else "Off",
                    badgeColor = if (canDrawOverlays) AirWaveColors.Primary else AirWaveColors.Warning,
                    onClick = onOpenOverlaySettings
                )
                LinkRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notification Controls",
                    badge = "Open",
                    badgeColor = AirWaveColors.Accent,
                    onClick = onOpenAppNotificationSettings
                )
            }
        }

        // Privacy pledge
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AirWaveColors.PrimaryMuted)
                    .border(1.dp, AirWaveColors.Primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = AirWaveColors.Primary
                )
                Column {
                    Text(
                        text = "100% On-Device & Private",
                        style = MaterialTheme.typography.labelMedium,
                        color = AirWaveColors.Primary
                    )
                    Text(
                        text = "MediaPipe hand tracking runs completely offline on your phone. No video frames are stored or uploaded, and Accessibility never reads your screen.",
                        style = MaterialTheme.typography.labelSmall,
                        color = AirWaveColors.TextSecondary
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = AirWaveColors.Accent
        )
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelMedium)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF031A12),
                checkedTrackColor = AirWaveColors.Primary,
                uncheckedThumbColor = AirWaveColors.TextSecondary,
                uncheckedTrackColor = AirWaveColors.SurfaceElevated
            )
        )
    }
}

@Composable
private fun LinkRow(
    icon: ImageVector,
    title: String,
    badge: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AirWaveColors.SurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(20.dp)
            )
            Text(text = title, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = AirWaveColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
