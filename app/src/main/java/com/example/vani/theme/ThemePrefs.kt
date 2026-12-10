package com.example.vani.theme

import android.content.Context

/**
 * Remembers the theme the user picked with the moon/sun button,
 * so the app and the listening overlay always use the same theme.
 */
object ThemePrefs {
    private const val PREFS = "vani_prefs"
    private const val KEY = "dark_theme"

    /** Saved choice, or null if the user never toggled (then follow the phone). */
    fun load(context: Context): Boolean? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY)) prefs.getBoolean(KEY, true) else null
    }

    fun save(context: Context, dark: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY, dark)
            .apply()
    }
}