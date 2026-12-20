package com.example.unility

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

// Helper penyimpanan pengaturan aplikasi KampuSpot menggunakan SharedPreferences
object AppPreferences {
    private const val PREF_NAME = "kampuspot_prefs"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_FONT_SCALE = "font_scale"
    private const val KEY_BASEMAP_URL = "basemap_url"
    private const val KEY_BASEMAP_LABEL = "basemap_label"

    fun saveDarkMode(context: Context, isDark: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, isDark)
            .apply()
    }

    fun isDarkMode(context: Context): Boolean {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DARK_MODE, false)
    }

    fun applyTheme(context: Context) {
        val mode = if (isDarkMode(context)) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun saveFontScale(context: Context, scale: Float) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_FONT_SCALE, scale)
            .apply()
    }

    fun getFontScale(context: Context): Float {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_FONT_SCALE, 1.0f)
    }

    fun saveBasemap(context: Context, option: BasemapOption) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BASEMAP_URL, option.styleUrl)
            .putString(KEY_BASEMAP_LABEL, option.label)
            .apply()
    }

    fun getBasemap(context: Context): BasemapOption {
        val defaultOption = DummySarprasData.getBasemapOptions().first()
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val label = prefs.getString(KEY_BASEMAP_LABEL, defaultOption.label) ?: defaultOption.label
        val styleUrl = prefs.getString(KEY_BASEMAP_URL, defaultOption.styleUrl) ?: defaultOption.styleUrl
        return BasemapOption(label = label, styleUrl = styleUrl)
    }
}