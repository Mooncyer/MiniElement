package com.mooncyer.minielement.ui

import android.content.Context
import mini.ui.CrownMode
import mini.ui.MiniThemeMode

enum class AppLanguage(val key: String, val tag: String?) {
    SYSTEM("system", null),
    ZH("zh", "zh-CN"),
    EN("en", "en");

    companion object {
        fun fromKey(key: String?): AppLanguage = when (key) {
            "zh" -> ZH
            "en" -> EN
            else -> SYSTEM
        }
    }
}

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode: MiniThemeMode
        get() = MiniThemeMode.fromPref(sp.getString("theme_mode", MiniThemeMode.DARK.prefValue), MiniThemeMode.DARK)
        set(value) = sp.edit().putString("theme_mode", value.prefValue).apply()

    var language: AppLanguage
        get() = AppLanguage.fromKey(sp.getString("language", AppLanguage.SYSTEM.key))
        set(value) = sp.edit().putString("language", value.key).apply()

    var gradientPrimary: Boolean
        get() = sp.getBoolean("gradient_primary", true)
        set(value) = sp.edit().putBoolean("gradient_primary", value).apply()

    var fullscreenDialogs: Boolean
        get() = sp.getBoolean("fullscreen_dialogs", false)
        set(value) = sp.edit().putBoolean("fullscreen_dialogs", value).apply()

    var motionEnabled: Boolean
        get() = sp.getBoolean("motion_enabled", true)
        set(value) = sp.edit().putBoolean("motion_enabled", value).apply()

    var homeSwipePreview: Boolean
        get() = sp.getBoolean("home_swipe_preview", true)
        set(value) = sp.edit().putBoolean("home_swipe_preview", value).apply()

    var crownEnabled: Boolean
        get() = sp.getBoolean("crown_enabled", true)
        set(value) = sp.edit().putBoolean("crown_enabled", value).apply()

    var crownMode: CrownMode
        get() = when (sp.getString("crown_mode", "standard")?.lowercase()) {
            "vertical_wheel", "oppo" -> CrownMode.VERTICAL_WHEEL
            "rotary_encoder" -> CrownMode.ROTARY_ENCODER
            else -> CrownMode.STANDARD
        }
        set(value) = sp.edit().putString("crown_mode", value.name.lowercase()).apply()

    var crownDpPerUnit: Int
        get() = sp.getInt("crown_dp", 2).coerceIn(1, 10)
        set(value) = sp.edit().putInt("crown_dp", value.coerceIn(1, 10)).apply()

    var defaultGrid: Boolean
        get() = sp.getBoolean("default_grid", true)
        set(value) = sp.edit().putBoolean("default_grid", value).apply()

    fun resetDefaults() {
        sp.edit()
            .putString("theme_mode", MiniThemeMode.DARK.prefValue)
            .putString("language", AppLanguage.SYSTEM.key)
            .putBoolean("gradient_primary", true)
            .putBoolean("fullscreen_dialogs", false)
            .putBoolean("motion_enabled", true)
            .putBoolean("home_swipe_preview", true)
            .putBoolean("crown_enabled", true)
            .putString("crown_mode", CrownMode.STANDARD.name.lowercase())
            .putInt("crown_dp", 2)
            .putBoolean("default_grid", true)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "minielement_prefs"

        fun readLanguage(context: Context): AppLanguage {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return AppLanguage.fromKey(sp.getString("language", AppLanguage.SYSTEM.key))
        }
    }
}
