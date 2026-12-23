package com.tfassbender.checklist.data

import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit

enum class AppTheme(val nightMode: Int) {
    /** For a single app, "auto" means like the device. */
    DEVICE(UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(UiModeManager.MODE_NIGHT_NO),
    DARK(UiModeManager.MODE_NIGHT_YES),
}

/** [tag] is empty for the language of the device. */
enum class AppLanguage(val tag: String) { DEVICE(""), ENGLISH("en"), GERMAN("de") }

/**
 * Theme and language of the app. Android stores and applies them itself (and recreates the activity after a change),
 * so they are already right when the app starts.
 */
class AppSettings(private val context: Context) {
    // only to show the choice, Android can't be asked for it
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var theme: AppTheme
        get() = AppTheme.entries.find { it.name == preferences.getString(THEME, null) } ?: AppTheme.DEVICE
        set(value) {
            preferences.edit { putString(THEME, value.name) }
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(value.nightMode)
        }

    /** Null before Android 13, which has no language per app. */
    var language: AppLanguage?
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            return if (locales.isEmpty) AppLanguage.DEVICE else AppLanguage.entries.find { it.tag == locales[0].language }
                ?: AppLanguage.DEVICE
        }
        set(value) {
            if (value == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(value.tag)
        }

    private companion object {
        const val THEME = "theme"
    }
}
