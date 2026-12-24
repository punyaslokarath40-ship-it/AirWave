package com.airwave.gestures.data

import android.content.Context
import android.content.SharedPreferences
import com.airwave.gestures.model.AppSettings
import com.airwave.gestures.model.GestureType
import com.airwave.gestures.model.PhoneAction
import com.airwave.gestures.model.Sensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

class SettingsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings get() = _settings.value

    fun updateSensitivity(value: Sensitivity) {
        update { it.copy(sensitivity = value) }
    }

    fun updateCooldownMs(value: Long) {
        update { it.copy(cooldownMs = value.coerceIn(300L, 2500L)) }
    }

    fun updateHoldDurationMs(value: Long) {
        update { it.copy(holdDurationMs = value.coerceIn(120L, 1000L)) }
    }

    fun updateMirrorFrontCamera(enabled: Boolean) {
        update { it.copy(mirrorFrontCamera = enabled) }
    }

    fun updateShowSkeletonOverlay(enabled: Boolean) {
        update { it.copy(showSkeletonOverlay = enabled) }
    }

    fun updateShowFloatingHud(enabled: Boolean) {
        update { it.copy(showFloatingHud = enabled) }
    }

    fun updateAirCursorEnabled(enabled: Boolean) {
        update { it.copy(airCursorEnabled = enabled) }
    }

    fun updateHapticFeedbackEnabled(enabled: Boolean) {
        update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun updateMapping(gesture: GestureType, action: PhoneAction) {
        update {
            val next = it.gestureMappings.toMutableMap()
            next[gesture] = action
            it.copy(gestureMappings = next)
        }
    }

    fun resetMappings() {
        update { it.copy(gestureMappings = GestureType.defaultMappings()) }
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        persist(next)
    }

    private fun loadSettings(): AppSettings {
        val sensitivity = runCatching {
            Sensitivity.valueOf(prefs.getString(KEY_SENSITIVITY, Sensitivity.MEDIUM.name)!!)
        }.getOrDefault(Sensitivity.MEDIUM)

        val mappings = GestureType.defaultMappings().toMutableMap()
        val rawJson = prefs.getString(KEY_MAPPINGS, null)
        if (!rawJson.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rawJson)
                for (gesture in GestureType.entries) {
                    if (obj.has(gesture.name)) {
                        val actionName = obj.getString(gesture.name)
                        runCatching { PhoneAction.valueOf(actionName) }
                            .onSuccess { mappings[gesture] = it }
                    }
                }
            }
        }

        return AppSettings(
            sensitivity = sensitivity,
            cooldownMs = prefs.getLong(KEY_COOLDOWN_MS, 850L),
            holdDurationMs = prefs.getLong(KEY_HOLD_MS, 350L),
            mirrorFrontCamera = prefs.getBoolean(KEY_MIRROR, true),
            showSkeletonOverlay = prefs.getBoolean(KEY_SKELETON, true),
            showFloatingHud = prefs.getBoolean(KEY_HUD, true),
            airCursorEnabled = prefs.getBoolean(KEY_AIR_CURSOR, false),
            hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            gestureMappings = mappings
        )
    }

    private fun persist(settings: AppSettings) {
        val json = JSONObject()
        settings.gestureMappings.forEach { (gesture, action) ->
            json.put(gesture.name, action.name)
        }
        prefs.edit()
            .putString(KEY_SENSITIVITY, settings.sensitivity.name)
            .putLong(KEY_COOLDOWN_MS, settings.cooldownMs)
            .putLong(KEY_HOLD_MS, settings.holdDurationMs)
            .putBoolean(KEY_MIRROR, settings.mirrorFrontCamera)
            .putBoolean(KEY_SKELETON, settings.showSkeletonOverlay)
            .putBoolean(KEY_HUD, settings.showFloatingHud)
            .putBoolean(KEY_AIR_CURSOR, settings.airCursorEnabled)
            .putBoolean(KEY_HAPTICS, settings.hapticFeedbackEnabled)
            .putString(KEY_MAPPINGS, json.toString())
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "airwave_settings"
        private const val KEY_SENSITIVITY = "sensitivity"
        private const val KEY_COOLDOWN_MS = "cooldown_ms"
        private const val KEY_HOLD_MS = "hold_ms"
        private const val KEY_MIRROR = "mirror_front_camera"
        private const val KEY_SKELETON = "show_skeleton"
        private const val KEY_HUD = "show_floating_hud"
        private const val KEY_AIR_CURSOR = "air_cursor_enabled"
        private const val KEY_HAPTICS = "haptic_feedback"
        private const val KEY_MAPPINGS = "gesture_mappings_json"

        @Volatile
        private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: SettingsRepository(context).also { instance = it }
            }
        }
    }
}
