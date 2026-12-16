package com.minimalist.launcher

import android.content.Context
import android.content.SharedPreferences

/** All launcher preferences live in one small SharedPreferences file. */
object Prefs {

    private const val FILE = "minimalist_launcher"

    private const val KEY_CLOCK_24 = "clock_24"
    private const val KEY_CLOCK_FONT = "clock_font"
    private const val KEY_UI_FONT = "ui_font"
    private const val KEY_SEARCH_ENGINE = "search_engine"
    private const val KEY_AI_ONE = "ai_one"
    private const val KEY_AI_TWO = "ai_two"
    private const val KEY_WALLPAPER = "wallpaper"
    private const val KEY_WALLPAPER_INTENSITY = "wallpaper_intensity"
    private const val KEY_ROLE_ASKED = "role_asked"
    private const val KEY_ROLE_COMPLETED = "role_completed"
    private const val KEY_USAGE_ASKED = "usage_asked"
    private const val KEY_SHORTCUT_PREFIX = "shortcut_"
    private const val KEY_HOME_DOUBLE_TAP = "home_double_tap"
    private const val KEY_ADAN_LOCATION = "adan_location"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun clock24(context: Context): Boolean = prefs(context).getBoolean(KEY_CLOCK_24, true)

    fun setClock24(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CLOCK_24, value).apply()
    }

    fun clockFontId(context: Context): String = prefs(context).getString(KEY_CLOCK_FONT, "outfit") ?: "outfit"

    fun setClockFontId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_CLOCK_FONT, id).apply()
    }

    fun uiFontId(context: Context): String = prefs(context).getString(KEY_UI_FONT, "inter") ?: "inter"

    fun setUiFontId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_UI_FONT, id).apply()
    }

    fun searchEngineId(context: Context): String =
        prefs(context).getString(KEY_SEARCH_ENGINE, "google") ?: "google"

    fun setSearchEngineId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_SEARCH_ENGINE, id).apply()
    }

    fun aiOneId(context: Context): String = prefs(context).getString(KEY_AI_ONE, "claude") ?: "claude"

    fun setAiOneId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_AI_ONE, id).apply()
    }

    fun aiTwoId(context: Context): String = prefs(context).getString(KEY_AI_TWO, "chatgpt") ?: "chatgpt"

    fun setAiTwoId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_AI_TWO, id).apply()
    }

    fun wallpaperUri(context: Context): String? = prefs(context).getString(KEY_WALLPAPER, null)

    fun setWallpaperUri(context: Context, uri: String?) {
        val editor = prefs(context).edit()
        if (uri == null) editor.remove(KEY_WALLPAPER) else editor.putString(KEY_WALLPAPER, uri)
        editor.apply()
    }

    fun wallpaperIntensity(context: Context): Int = prefs(context).getInt(KEY_WALLPAPER_INTENSITY, 50)

    fun setWallpaperIntensity(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_WALLPAPER_INTENSITY, value).apply()
    }

    fun shortcut(context: Context, index: Int): String? =
        prefs(context).getString(KEY_SHORTCUT_PREFIX + index, null)

    fun setShortcut(context: Context, index: Int, component: String?) {
        val editor = prefs(context).edit()
        if (component == null) editor.remove(KEY_SHORTCUT_PREFIX + index)
        else editor.putString(KEY_SHORTCUT_PREFIX + index, component)
        editor.apply()
    }

    fun homeDoubleTapApp(context: Context): String? =
        prefs(context).getString(KEY_HOME_DOUBLE_TAP, null)

    fun setHomeDoubleTapApp(context: Context, component: String?) {
        val editor = prefs(context).edit()
        if (component == null) editor.remove(KEY_HOME_DOUBLE_TAP)
        else editor.putString(KEY_HOME_DOUBLE_TAP, component)
        editor.apply()
    }

    fun adanLocation(context: Context): String? =
        prefs(context).getString(KEY_ADAN_LOCATION, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun setAdanLocation(context: Context, location: String?) {
        val normalized = location?.trim()?.takeIf { it.isNotEmpty() }
        val editor = prefs(context).edit()
        if (normalized == null) editor.remove(KEY_ADAN_LOCATION)
        else editor.putString(KEY_ADAN_LOCATION, normalized)
        editor.apply()
    }

    fun roleAsked(context: Context): Boolean = prefs(context).getBoolean(KEY_ROLE_ASKED, false)

    // One-time prompts use commit() so they survive the process being killed
    // while the system role or settings screen is in front.
    fun setRoleAsked(context: Context, value: Boolean) {
        val sp = prefs(context)
        if (sp.getBoolean(KEY_ROLE_ASKED, false) != value) {
            sp.edit().putBoolean(KEY_ROLE_ASKED, value).commit()
        }
    }

    fun roleCompleted(context: Context): Boolean = prefs(context).getBoolean(KEY_ROLE_COMPLETED, false)

    fun setRoleCompleted(context: Context, value: Boolean) {
        val sp = prefs(context)
        if (sp.getBoolean(KEY_ROLE_COMPLETED, false) != value) {
            sp.edit().putBoolean(KEY_ROLE_COMPLETED, value).commit()
        }
    }

    fun usageAsked(context: Context): Boolean = prefs(context).getBoolean(KEY_USAGE_ASKED, false)

    fun setUsageAsked(context: Context, value: Boolean) {
        val sp = prefs(context)
        if (sp.getBoolean(KEY_USAGE_ASKED, false) != value) {
            sp.edit().putBoolean(KEY_USAGE_ASKED, value).commit()
        }
    }
}
