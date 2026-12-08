package fr.marcnunes.andronomicisland.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

class SettingsRepository private constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val changes = MutableStateFlow(0)

    private fun touch() {
        changes.value = changes.value + 1
    }

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()
            touch()
        }

    var verticalOffsetDp: Int
        get() = prefs.getInt(KEY_VERTICAL_OFFSET, DEFAULT_VERTICAL_OFFSET_DP)
        set(value) {
            prefs.edit().putInt(KEY_VERTICAL_OFFSET, value).apply()
            touch()
        }

    var horizontalOffsetPx: Int
        get() = prefs.getInt(KEY_HORIZONTAL_OFFSET, 0)
        set(value) {
            prefs.edit().putInt(KEY_HORIZONTAL_OFFSET, value).apply()
            touch()
        }

    var sizeScale: Float
        get() = prefs.getFloat(KEY_SIZE_SCALE, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SIZE_SCALE, value).apply()
            touch()
        }

    var alwaysShowPill: Boolean
        get() = prefs.getBoolean(KEY_ALWAYS_VISIBLE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ALWAYS_VISIBLE, value).apply()
            touch()
        }

    var moduleNotifications: Boolean
        get() = prefs.getBoolean(KEY_MODULE_NOTIFICATIONS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_NOTIFICATIONS, value).apply()
            touch()
        }

    var moduleMusic: Boolean
        get() = prefs.getBoolean(KEY_MODULE_MUSIC, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_MUSIC, value).apply()
            touch()
        }

    var moduleTimer: Boolean
        get() = prefs.getBoolean(KEY_MODULE_TIMER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_TIMER, value).apply()
            touch()
        }

    var moduleBattery: Boolean
        get() = prefs.getBoolean(KEY_MODULE_BATTERY, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_BATTERY, value).apply()
            touch()
        }

    var moduleClock: Boolean
        get() = prefs.getBoolean(KEY_MODULE_CLOCK, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_CLOCK, value).apply()
            touch()
        }

    var moduleSystemModes: Boolean
        get() = prefs.getBoolean(KEY_MODULE_SYSTEM, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_SYSTEM, value).apply()
            touch()
        }

    var moduleTorch: Boolean
        get() = prefs.getBoolean(KEY_MODULE_TORCH, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MODULE_TORCH, value).apply()
            touch()
        }

    var miniIslandEnabled: Boolean
        get() = prefs.getBoolean(KEY_MINI_ISLAND, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MINI_ISLAND, value).apply()
            touch()
        }

    var miniIslandBlur: Float
        get() = prefs.getFloat(KEY_MINI_ISLAND_BLUR, DEFAULT_MINI_ISLAND_BLUR)
        set(value) {
            prefs.edit().putFloat(KEY_MINI_ISLAND_BLUR, value).apply()
            touch()
        }

    var miniIslandBlurEnabled: Boolean
        get() = prefs.getBoolean(KEY_MINI_ISLAND_BLUR_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MINI_ISLAND_BLUR_ENABLED, value).apply()
            touch()
        }

    var scaleNotification: Float
        get() = prefs.getFloat(KEY_SCALE_NOTIFICATION, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_NOTIFICATION, value).apply()
            touch()
        }

    var scaleMusic: Float
        get() = prefs.getFloat(KEY_SCALE_MUSIC, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_MUSIC, value).apply()
            touch()
        }

    var scaleTimer: Float
        get() = prefs.getFloat(KEY_SCALE_TIMER, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_TIMER, value).apply()
            touch()
        }

    var scaleBattery: Float
        get() = prefs.getFloat(KEY_SCALE_BATTERY, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_BATTERY, value).apply()
            touch()
        }

    var scaleClock: Float
        get() = prefs.getFloat(KEY_SCALE_CLOCK, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_CLOCK, value).apply()
            touch()
        }

    var scaleDot: Float
        get() = prefs.getFloat(KEY_SCALE_DOT, 1f)
        set(value) {
            prefs.edit().putFloat(KEY_SCALE_DOT, value).apply()
            touch()
        }

    var autoStart: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_START, value).apply()
            touch()
        }

    companion object {
        private const val PREFS_NAME = "andronomic_settings"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_VERTICAL_OFFSET = "vertical_offset_dp"
        private const val KEY_HORIZONTAL_OFFSET = "horizontal_offset_px"
        private const val KEY_SIZE_SCALE = "size_scale"
        private const val KEY_ALWAYS_VISIBLE = "always_visible"
        private const val KEY_MODULE_NOTIFICATIONS = "module_notifications"
        private const val KEY_MODULE_MUSIC = "module_music"
        private const val KEY_MODULE_TIMER = "module_timer"
        private const val KEY_MODULE_BATTERY = "module_battery"
        private const val KEY_MODULE_CLOCK = "module_clock"
        private const val KEY_MODULE_SYSTEM = "module_system"
        private const val KEY_MODULE_TORCH = "module_torch"
        private const val KEY_MINI_ISLAND = "mini_island"
        private const val KEY_MINI_ISLAND_BLUR = "mini_island_blur"
        private const val KEY_MINI_ISLAND_BLUR_ENABLED = "mini_island_blur_enabled"
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_SCALE_NOTIFICATION = "scale_notification"
        private const val KEY_SCALE_MUSIC = "scale_music"
        private const val KEY_SCALE_TIMER = "scale_timer"
        private const val KEY_SCALE_BATTERY = "scale_battery"
        private const val KEY_SCALE_CLOCK = "scale_clock"
        private const val KEY_SCALE_DOT = "scale_dot"
        private const val DEFAULT_VERTICAL_OFFSET_DP = 6
        private const val DEFAULT_MINI_ISLAND_BLUR = 3f

        @Volatile
        private var instance: SettingsRepository? = null

        fun get(context: Context): SettingsRepository =
            instance ?: synchronized(this) {
                instance ?: SettingsRepository(context).also { instance = it }
            }
    }
}
