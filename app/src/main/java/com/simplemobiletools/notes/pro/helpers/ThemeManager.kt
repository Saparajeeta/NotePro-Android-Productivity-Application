package com.simplemobiletools.notes.pro.helpers

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate

class ThemeManager(context: Context) {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences("theme_pref", Context.MODE_PRIVATE)

    companion object {
        private const val THEME_KEY = "selected_theme"
        const val LIGHT_MODE = 0
        const val DARK_MODE = 1
        const val SYSTEM_MODE = 2
    }

    /**
     * Get current theme mode
     */
    fun getThemeMode(): Int {
        return sharedPreferences.getInt(THEME_KEY, SYSTEM_MODE)
    }

    /**
     * Set theme mode and apply it
     */
    fun setThemeMode(mode: Int) {
        sharedPreferences.edit().putInt(THEME_KEY, mode).apply()
        applyTheme(mode)
    }

    /**
     * Apply theme to the app
     */
    fun applyTheme(mode: Int) {
        when (mode) {
            LIGHT_MODE -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            DARK_MODE -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            SYSTEM_MODE -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }
}
