package com.mooncyer.minielement.ui

import android.content.Context
import android.content.res.Configuration
import mini.ui.CrownMode

enum class ThemeMode(val key: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    fun isLight(context: Context): Boolean = when (this) {
        DARK -> false
        LIGHT -> true
        SYSTEM -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) !=
            Configuration.UI_MODE_NIGHT_YES
    }

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class AppLanguage(val key: String, val tag: String?) {
    SYSTEM("system", null),
    ZH("zh", "zh-CN"),
    EN("en", "en");

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(sp.getString("theme_mode", ThemeMode.DARK.key))
        set(value) = sp.edit().putString("theme_mode", value.key).apply()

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

    var crownEnabled: Boolean
        get() = sp.getBoolean("crown_enabled", true)
        set(value) = sp.edit().putBoolean("crown_enabled", value).apply()

    var crownMode: CrownMode
        get() = if (sp.getString("crown_mode", "oppo") == "standard") CrownMode.STANDARD else CrownMode.OPPO
        set(value) = sp.edit().putString("crown_mode", if (value == CrownMode.STANDARD) "standard" else "oppo").apply()

    var crownDpPerUnit: Int
        get() = sp.getInt("crown_dp", 2).coerceIn(1, 10)
        set(value) = sp.edit().putInt("crown_dp", value.coerceIn(1, 10)).apply()

    var defaultGrid: Boolean
        get() = sp.getBoolean("default_grid", true)
        set(value) = sp.edit().putBoolean("default_grid", value).apply()

    var muyuMerit: Int
        get() = sp.getInt("muyu_merit", 0)
        set(value) = sp.edit().putInt("muyu_merit", value).apply()

    fun resetDefaults() {
        sp.edit()
            .putString("theme_mode", ThemeMode.DARK.key)
            .putString("language", AppLanguage.SYSTEM.key)
            .putBoolean("gradient_primary", true)
            .putBoolean("fullscreen_dialogs", false)
            .putBoolean("motion_enabled", true)
            .putBoolean("crown_enabled", true)
            .putString("crown_mode", "oppo")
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
