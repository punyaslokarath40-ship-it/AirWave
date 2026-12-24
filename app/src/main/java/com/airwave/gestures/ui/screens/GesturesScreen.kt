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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.gestures.model.AppSettings
import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.PhoneAction
import com.airwave.gestures.ui.theme.AirWaveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GesturesScreen(
    settings: AppSettings,
    onUpdateMapping: (GestureType, PhoneAction) -> Unit,
    onResetMappings: () -> Unit
) {
    var editingGesture by remember { mutableStateOf<GestureType?>(null) }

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
                    Text(text = "Gestures", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Tap any gesture to remap its action",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = onResetMappings) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = AirWaveColors.Primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Reset",
                        color = AirWaveColors.Primary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }

        item {
            SectionLabel(title = "Air Swipes (Fast Motion)")
        }

        items(GestureType.dynamicGestures) { gesture ->
            GestureMappingCard(
                gesture = gesture,
                action = settings.gestureMappings[gesture] ?: PhoneAction.NONE,
                onClick = { editingGesture = gesture }
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            SectionLabel(title = "Hand Poses (Hold to Confirm)")
        }

        items(GestureType.staticGestures) { gesture ->
            GestureMappingCard(
                gesture = gesture,
                action = settings.gestureMappings[gesture] ?: PhoneAction.NONE,
                onClick = { editingGesture = gesture }
            )
        }

        item { Spacer(modifier = Modifier.height(10.dp)) }
    }

    editingGesture?.let { gesture ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val currentAction = settings.gestureMappings[gesture] ?: PhoneAction.NONE

        ModalBottomSheet(
            onDismissRequest = { editingGesture = null },
            sheetState = sheetState,
            containerColor = AirWaveColors.Surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Text(text = gesture.glyph, fontSize = 24.sp)
                    Column {
                        Text(
                            text = gesture.displayName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = gesture.shortHint,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(380.dp)
                ) {
                    items(PhoneAction.entries) { action ->
                        val selected = action == currentAction
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) AirWaveColors.PrimaryMuted
                                    else AirWaveColors.SurfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) AirWaveColors.Primary else AirWaveColors.SurfaceBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onUpdateMapping(gesture, action)
                                    editingGesture = null
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = action.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AirWaveColors.Primary else AirWaveColors.TextPrimary
                                )
                                Text(
                                    text = action.shortDescription,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = AirWaveColors.Primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = AirWaveColors.Accent,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun GestureMappingCard(
    gesture: GestureType,
    action: PhoneAction,
    onClick: () -> Unit
) {
    val active = action != PhoneAction.NONE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AirWaveColors.Surface)
            .border(1.dp, AirWaveColors.SurfaceBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) AirWaveColors.PrimaryMuted else AirWaveColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Text(text = gesture.glyph, fontSize = 20.sp)
            }
            Column {
                Text(text = gesture.displayName, style = MaterialTheme.typography.titleMedium)
                Text(text = gesture.shortHint, style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (active) AirWaveColors.AccentMuted else AirWaveColors.SurfaceElevated
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = action.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) AirWaveColors.Accent else AirWaveColors.TextTertiary
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = AirWaveColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
