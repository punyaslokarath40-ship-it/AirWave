package com.airwave.gestures.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.gestures.model.ExecutionStatus
import com.airwave.gestures.model.GestureEvent
import com.airwave.gestures.ui.theme.AirWaveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActivityScreen(
    events: List<GestureEvent>,
    onClearEvents: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AirWaveColors.Background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Activity", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Live log of detected gestures & actions",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (events.isNotEmpty()) {
                    TextButton(onClick = onClearEvents) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = AirWaveColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Clear",
                            color = AirWaveColors.TextSecondary,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            TipsCard()
        }

        if (events.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AirWaveColors.Surface)
                        .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(18.dp))
                        .padding(vertical = 36.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = "👋", fontSize = 32.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No gestures logged yet",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Start tracking on the Track tab and swipe or hold a pose in front of the camera.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(events, key = { it.id }) { event ->
                val statusColor = when (event.status) {
                    ExecutionStatus.EXECUTED -> AirWaveColors.Primary
                    ExecutionStatus.PREVIEW_ONLY -> AirWaveColors.Warning
                    ExecutionStatus.FAILED -> AirWaveColors.Danger
                }
                val statusLabel = when (event.status) {
                    ExecutionStatus.EXECUTED -> "Executed"
                    ExecutionStatus.PREVIEW_ONLY -> "Preview"
                    ExecutionStatus.FAILED -> "Failed"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AirWaveColors.Surface)
                        .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = event.gesture.glyph, fontSize = 22.sp)
                        Column {
                            Text(
                                text = "${event.gesture.displayName} → ${event.action.displayName}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = buildString {
                                    append(timeFormatter.format(Date(event.timestampMs)))
                                    if (event.note.isNotBlank()) {
                                        append(" • ")
                                        append(event.note)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(statusColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(10.dp)) }
    }
}

@Composable
private fun TipsCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AirWaveColors.SurfaceElevated)
            .border(1.dp, AirWaveColors.Accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = AirWaveColors.Accent,
                modifier = Modifier.size(18.dp)
            )
            Text(text = "Best Tracking Tips", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = "• Keep your hand 25–60 cm from the front camera with soft front lighting.",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "• Flick quickly for Air Swipes; hold steady for poses like Fist, Peace, or Thumbs Up.",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = "• Add the AirWave Quick Settings tile to pause/resume effortlessly from any app.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
