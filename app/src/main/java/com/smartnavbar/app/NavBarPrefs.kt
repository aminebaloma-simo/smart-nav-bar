package com.smartnavbar.app

import android.content.Context
import android.content.SharedPreferences

/**
 * Strongly-typed wrapper around SharedPreferences for bottom navigation bar settings.
 */
class NavBarPrefs(context: Context) {

    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var isBarEnabled: Boolean
        get() = prefs.getBoolean(KEY_BAR_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_BAR_ENABLED, value).apply()

    var showLabels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_LABELS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_LABELS, value).apply()

    var showCollapseButton: Boolean
        get() = prefs.getBoolean(KEY_SHOW_COLLAPSE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_COLLAPSE, value).apply()

    var isHapticEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTIC, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTIC, value).apply()

    var isPillStyle: Boolean
        get() = prefs.getBoolean(KEY_PILL_STYLE, true)
        set(value) = prefs.edit().putBoolean(KEY_PILL_STYLE, value).apply()

    var themeMode: String
        get() = prefs.getString(KEY_THEME_MODE, THEME_DARK) ?: THEME_DARK
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value).apply()

    var buttonOrder: String
        get() = prefs.getString(KEY_BUTTON_ORDER, ORDER_REQUESTED) ?: ORDER_REQUESTED
        set(value) = prefs.edit().putString(KEY_BUTTON_ORDER, value).apply()

    var volumeStreamMode: String
        get() = prefs.getString(KEY_VOLUME_STREAM, STREAM_MEDIA) ?: STREAM_MEDIA
        set(value) = prefs.edit().putString(KEY_VOLUME_STREAM, value).apply()

    var barHeightDp: Int
        get() = prefs.getInt(KEY_HEIGHT_DP, DEFAULT_HEIGHT_DP)
        set(value) = prefs.edit().putInt(KEY_HEIGHT_DP, value.coerceIn(44, 84)).apply()

    var iconSizeDp: Int
        get() = prefs.getInt(KEY_ICON_SIZE_DP, DEFAULT_ICON_SIZE_DP)
        set(value) = prefs.edit().putInt(KEY_ICON_SIZE_DP, value.coerceIn(18, 32)).apply()

    var backgroundOpacityPercent: Int
        get() = prefs.getInt(KEY_OPACITY_PERCENT, DEFAULT_OPACITY_PERCENT)
        set(value) = prefs.edit().putInt(KEY_OPACITY_PERCENT, value.coerceIn(40, 100)).apply()

    var bottomMarginDp: Int
        get() = prefs.getInt(KEY_BOTTOM_MARGIN_DP, DEFAULT_BOTTOM_MARGIN_DP)
        set(value) = prefs.edit().putInt(KEY_BOTTOM_MARGIN_DP, value.coerceIn(0, 48)).apply()

    fun resetToDefaults() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "smart_navbar_prefs"

        const val KEY_BAR_ENABLED = "bar_enabled"
        const val KEY_SHOW_LABELS = "show_labels"
        const val KEY_SHOW_COLLAPSE = "show_collapse"
        const val KEY_HAPTIC = "haptic_enabled"
        const val KEY_PILL_STYLE = "pill_style"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_BUTTON_ORDER = "button_order"
        const val KEY_VOLUME_STREAM = "volume_stream"
        const val KEY_HEIGHT_DP = "height_dp"
        const val KEY_ICON_SIZE_DP = "icon_size_dp"
        const val KEY_OPACITY_PERCENT = "opacity_percent"
        const val KEY_BOTTOM_MARGIN_DP = "bottom_margin_dp"

        const val THEME_DARK = "dark"
        const val THEME_LIGHT = "light"
        const val THEME_AUTO = "auto"

        const val ORDER_REQUESTED = "requested" // Home | Back | Recents | Vol- | Vol+
        const val ORDER_CLASSIC = "classic"     // Back | Home | Recents | Vol- | Vol+

        const val STREAM_MEDIA = "media"
        const val STREAM_AUTO = "auto"
        const val STREAM_RING = "ring"

        const val DEFAULT_HEIGHT_DP = 58
        const val DEFAULT_ICON_SIZE_DP = 24
        const val DEFAULT_OPACITY_PERCENT = 90
        const val DEFAULT_BOTTOM_MARGIN_DP = 12
    }
}
