package com.libertymp3.player.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val key: String) {
    DEVICE("device"),
    LIGHT("light"),
    DARK("dark"),
    CREAM("cream"),
    AZURE("azure"),
    SPACE("space");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: DEVICE
    }
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    RUSSIAN("ru"),
    PORTUGUESE("pt"),
    CHINESE("zh-CN");

    companion object {
        fun fromTags(tags: String): AppLanguage = when {
            tags.isBlank() -> SYSTEM
            tags.startsWith("ru", ignoreCase = true) -> RUSSIAN
            tags.startsWith("pt", ignoreCase = true) -> PORTUGUESE
            tags.startsWith("zh", ignoreCase = true) -> CHINESE
            else -> ENGLISH
        }
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("libertymp3_settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(ThemeMode.fromKey(prefs.getString(KEY_THEME, null)))
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    private val _externalDisclaimerAccepted =
        MutableStateFlow(prefs.getBoolean(KEY_EXTERNAL_DISCLAIMER, false))
    val externalDisclaimerAccepted: StateFlow<Boolean> = _externalDisclaimerAccepted.asStateFlow()

    private val _dismissedUpdateVersion =
        MutableStateFlow(prefs.getString(KEY_DISMISSED_UPDATE_VERSION, null))
    val dismissedUpdateVersion: StateFlow<String?> = _dismissedUpdateVersion.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
        _theme.value = mode
    }

    fun setExternalDisclaimerAccepted(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_EXTERNAL_DISCLAIMER, accepted).apply()
        _externalDisclaimerAccepted.value = accepted
    }

    fun setDismissedUpdateVersion(version: String?) {
        prefs.edit().putString(KEY_DISMISSED_UPDATE_VERSION, version).apply()
        _dismissedUpdateVersion.value = version
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_EXTERNAL_DISCLAIMER = "external_disclaimer_accepted"
        const val KEY_DISMISSED_UPDATE_VERSION = "dismissed_update_version"
    }
}

/**
 * Per-app language switching via AppCompatDelegate. The selection is persisted by
 * AppCompat (AppLocalesMetadataHolderService with autoStoreLocales=true) and stays in
 * sync with the Android 13+ system per-app language screen through localeConfig.
 */
object LanguageManager {
    fun current(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        return AppLanguage.fromTags(locales.toLanguageTags())
    }

    fun set(language: AppLanguage) {
        val locales = if (language.tag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
