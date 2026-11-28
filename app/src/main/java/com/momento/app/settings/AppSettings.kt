package com.momento.app.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppLanguage(val tag: String) { ARABIC("ar"), ENGLISH("en") }

data class AppPrefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ARABIC,
    val snoozeMinutes: Int = 10,
)

/**
 * User preferences in SharedPreferences. Reads are synchronous so the locale can be
 * applied before any UI is created (see [LocaleHelper]).
 */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read(prefs))

    val flow: StateFlow<AppPrefs> = state.asStateFlow()

    fun current(): AppPrefs = state.value

    fun update(transform: (AppPrefs) -> AppPrefs) {
        val next = transform(state.value)
        prefs.edit()
            .putString(KEY_THEME, next.theme.name)
            .putString(KEY_LANGUAGE, next.language.name)
            .putInt(KEY_SNOOZE, next.snoozeMinutes)
            .apply()
        state.value = next
    }

    companion object {
        const val PREFS_FILE = "momento_prefs"
        private const val KEY_THEME = "theme"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_SNOOZE = "snooze_minutes"

        fun read(prefs: SharedPreferences): AppPrefs = AppPrefs(
            theme = enumOf(prefs.getString(KEY_THEME, null), ThemeMode.values(), ThemeMode.SYSTEM),
            language = enumOf(prefs.getString(KEY_LANGUAGE, null), AppLanguage.values(), AppLanguage.ARABIC),
            snoozeMinutes = prefs.getInt(KEY_SNOOZE, 10),
        )

        private fun <T : Enum<T>> enumOf(value: String?, values: Array<T>, default: T): T =
            values.firstOrNull { it.name == value } ?: default
    }
}

/** Applies the chosen language to a context, which also sets RTL or LTR layout. */
object LocaleHelper {

    fun wrap(base: Context): Context {
        val prefs = base.getSharedPreferences(AppSettings.PREFS_FILE, Context.MODE_PRIVATE)
        val locale = Locale.forLanguageTag(AppSettings.read(prefs).language.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
