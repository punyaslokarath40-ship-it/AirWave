package com.airwave.gestures

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airwave.gestures.data.SettingsRepository
import com.airwave.gestures.data.TrackingStateBus
import com.airwave.gestures.service.HandTrackingService
import com.airwave.gestures.ui.screens.ActivityScreen
import com.airwave.gestures.ui.screens.ControlScreen
import com.airwave.gestures.ui.screens.GesturesScreen
import com.airwave.gestures.ui.screens.SettingsScreen
import com.airwave.gestures.ui.theme.AirWaveColors
import com.airwave.gestures.ui.theme.AirWaveTheme

private enum class AppTab(val label: String, val icon: ImageVector) {
    TRACK("Track", Icons.Rounded.PanTool),
    GESTURES("Gestures", Icons.Rounded.Tune),
    ACTIVITY("Activity", Icons.Rounded.History),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AirWaveTheme {
                AirWaveApp()
            }
        }
    }
}

@Composable
private fun AirWaveApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settingsRepo = remember { SettingsRepository.get(context) }

    val settings by settingsRepo.settings.collectAsStateWithLifecycle()
    val isTracking by TrackingStateBus.isTracking.collectAsStateWithLifecycle()
    val isPaused by TrackingStateBus.isPaused.collectAsStateWithLifecycle()
    val isAccessibilityConnected by TrackingStateBus.isAccessibilityConnected.collectAsStateWithLifecycle()
    val frameState by TrackingStateBus.frameState.collectAsStateWithLifecycle()
    val recentEvents by TrackingStateBus.recentEvents.collectAsStateWithLifecycle()
    val triggeredCount by TrackingStateBus.triggeredCount.collectAsStateWithLifecycle()
    val modelError by TrackingStateBus.modelError.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.TRACK) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    // Refresh permission statuses whenever user returns from system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                canDrawOverlays = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* optional permission */ }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            HandTrackingService.start(context)
        }
    }

    val openAccessibilitySettings = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openOverlaySettings = {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val openNotificationSettings = {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    val startTracking = {
        if (hasCameraPermission) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            HandTrackingService.start(context)
        } else {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        containerColor = AirWaveColors.Background,
        bottomBar = {
            NavigationBar(
                containerColor = AirWaveColors.Surface,
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(text = tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AirWaveColors.Primary,
                            selectedTextColor = AirWaveColors.Primary,
                            indicatorColor = AirWaveColors.PrimaryMuted,
                            unselectedIconColor = AirWaveColors.TextTertiary,
                            unselectedTextColor = AirWaveColors.TextTertiary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.TRACK -> ControlScreen(
                    isTracking = isTracking,
                    isPaused = isPaused,
                    hasCameraPermission = hasCameraPermission,
                    isAccessibilityEnabled = isAccessibilityConnected,
                    canDrawOverlays = canDrawOverlays,
                    settings = settings,
                    frameState = frameState,
                    triggeredCount = triggeredCount,
                    recentEvents = recentEvents,
                    modelError = modelError,
                    onStartTracking = startTracking,
                    onStopTracking = { HandTrackingService.stop(context) },
                    onTogglePause = { HandTrackingService.togglePause(context) },
                    onRequestCameraPermission = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenAccessibilitySettings = openAccessibilitySettings,
                    onOpenOverlaySettings = openOverlaySettings,
                    onOpenGesturesTab = { currentTab = AppTab.GESTURES }
                )

                AppTab.GESTURES -> GesturesScreen(
                    settings = settings,
                    onUpdateMapping = { gesture, action -> settingsRepo.updateMapping(gesture, action) },
                    onResetMappings = { settingsRepo.resetMappings() }
                )

                AppTab.ACTIVITY -> ActivityScreen(
                    events = recentEvents,
                    onClearEvents = { TrackingStateBus.clearEvents() }
                )

                AppTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    isAccessibilityEnabled = isAccessibilityConnected,
                    canDrawOverlays = canDrawOverlays,
                    onSensitivityChange = settingsRepo::updateSensitivity,
                    onCooldownChange = settingsRepo::updateCooldownMs,
                    onHoldDurationChange = settingsRepo::updateHoldDurationMs,
                    onMirrorChange = settingsRepo::updateMirrorFrontCamera,
                    onSkeletonChange = settingsRepo::updateShowSkeletonOverlay,
                    onFloatingHudChange = settingsRepo::updateShowFloatingHud,
                    onAirCursorChange = settingsRepo::updateAirCursorEnabled,
                    onHapticsChange = settingsRepo::updateHapticFeedbackEnabled,
                    onOpenAccessibilitySettings = openAccessibilitySettings,
                    onOpenOverlaySettings = openOverlaySettings,
                    onOpenAppNotificationSettings = openNotificationSettings
                )
            }
        }
    }
}
