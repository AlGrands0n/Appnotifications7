package com.momento.app.settings

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import com.momento.app.domain.DashboardLayout
import java.time.DayOfWeek
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppLanguage(val tag: String) { ARABIC("ar"), ENGLISH("en") }

/** Clock style: follow the device, or force 12-hour or 24-hour display. */
enum class TimeFormat { SYSTEM, H12, H24 }

/** Font scale applied on top of the system font size. */
enum class FontSize(val scale: Float) { SMALL(0.9f), NORMAL(1f), LARGE(1.15f), XLARGE(1.3f) }

/** Allowed fade-in durations for custom alarm sounds, in seconds. */
val FADE_IN_CHOICES = listOf(0, 3, 5, 10)

data class AppPrefs(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ARABIC,
    val snoozeMinutes: Int = 10,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.SATURDAY,
    val timeFormat: TimeFormat = TimeFormat.SYSTEM,
    val fontSize: FontSize = FontSize.NORMAL,
    val dashboard: DashboardLayout = DashboardLayout.DEFAULT,
    val onboardingDone: Boolean = false,
    /** Stored PIN hash (see PinHasher). Empty means the app lock is off. */
    val pinHash: String = "",
    val biometricUnlock: Boolean = false,
    val dailySummaryEnabled: Boolean = false,
    /** Minutes after midnight for the daily summary notification. */
    val dailySummaryMinutes: Int = 8 * 60,
    /** Volume of custom alarm sounds, as a percentage of the alarm stream. */
    val alarmVolumePercent: Int = 100,
    /** Loop a custom alarm sound until the alarm is dismissed. */
    val audioLoop: Boolean = true,
    val fadeInSeconds: Int = 0,
) {
    val isPinSet: Boolean get() = pinHash.isNotEmpty()
}

/**
 * The 12/24-hour choice is read by formatting code that is not tied to a
 * Context. It is set from [LocaleHelper.wrap], which runs whenever an activity
 * is created, so a change takes effect after the activity is recreated.
 */
object ClockStyle {
    @Volatile
    var mode: TimeFormat = TimeFormat.SYSTEM
}

/**
 * User preferences in SharedPreferences. Reads are synchronous so the locale,
 * font size and clock style can be applied before any UI is created (see [LocaleHelper]).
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
            .putString(KEY_FIRST_DAY, next.firstDayOfWeek.name)
            .putString(KEY_TIME_FORMAT, next.timeFormat.name)
            .putString(KEY_FONT_SIZE, next.fontSize.name)
            .putString(KEY_DASH_ORDER, next.dashboard.encodeOrder())
            .putString(KEY_DASH_HIDDEN, next.dashboard.encodeHidden())
            .putBoolean(KEY_ONBOARDING_DONE, next.onboardingDone)
            .putString(KEY_PIN_HASH, next.pinHash)
            .putBoolean(KEY_BIOMETRIC, next.biometricUnlock)
            .putBoolean(KEY_SUMMARY_ON, next.dailySummaryEnabled)
            .putInt(KEY_SUMMARY_MINUTES, next.dailySummaryMinutes)
            .putInt(KEY_ALARM_VOLUME, next.alarmVolumePercent)
            .putBoolean(KEY_AUDIO_LOOP, next.audioLoop)
            .putInt(KEY_FADE_IN, next.fadeInSeconds)
            .apply()
        ClockStyle.mode = next.timeFormat
        state.value = next
    }

    companion object {
        const val PREFS_FILE = "momento_prefs"
        private const val KEY_THEME = "theme"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_SNOOZE = "snooze_minutes"
        private const val KEY_FIRST_DAY = "first_day_of_week"
        private const val KEY_TIME_FORMAT = "time_format"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_DASH_ORDER = "dashboard_order"
        private const val KEY_DASH_HIDDEN = "dashboard_hidden"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_BIOMETRIC = "biometric_unlock"
        private const val KEY_SUMMARY_ON = "daily_summary_on"
        private const val KEY_SUMMARY_MINUTES = "daily_summary_minutes"
        private const val KEY_ALARM_VOLUME = "alarm_volume_percent"
        private const val KEY_AUDIO_LOOP = "audio_loop"
        private const val KEY_FADE_IN = "fade_in_seconds"

        fun read(prefs: SharedPreferences): AppPrefs {
            val snooze = prefs.getInt(KEY_SNOOZE, 10).takeIf { it in SNOOZE_CHOICES } ?: 10
            return AppPrefs(
                theme = enumOf(prefs.getString(KEY_THEME, null), ThemeMode.values(), ThemeMode.SYSTEM),
                language = enumOf(prefs.getString(KEY_LANGUAGE, null), AppLanguage.values(), AppLanguage.ARABIC),
                snoozeMinutes = snooze,
                firstDayOfWeek = dayOf(prefs.getString(KEY_FIRST_DAY, null)),
                timeFormat = enumOf(prefs.getString(KEY_TIME_FORMAT, null), TimeFormat.values(), TimeFormat.SYSTEM),
                fontSize = enumOf(prefs.getString(KEY_FONT_SIZE, null), FontSize.values(), FontSize.NORMAL),
                dashboard = DashboardLayout.decode(
                    prefs.getString(KEY_DASH_ORDER, null),
                    prefs.getString(KEY_DASH_HIDDEN, null),
                ),
                onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
                pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
                biometricUnlock = prefs.getBoolean(KEY_BIOMETRIC, false),
                dailySummaryEnabled = prefs.getBoolean(KEY_SUMMARY_ON, false),
                dailySummaryMinutes = prefs.getInt(KEY_SUMMARY_MINUTES, 8 * 60).coerceIn(0, 24 * 60 - 1),
                alarmVolumePercent = prefs.getInt(KEY_ALARM_VOLUME, 100).coerceIn(10, 100),
                audioLoop = prefs.getBoolean(KEY_AUDIO_LOOP, true),
                fadeInSeconds = prefs.getInt(KEY_FADE_IN, 0).takeIf { it in FADE_IN_CHOICES } ?: 0,
            )
        }

        /** Snooze lengths the settings screen offers. */
        val SNOOZE_CHOICES = listOf(5, 10, 15, 30)

        private fun dayOf(value: String?): DayOfWeek =
            DayOfWeek.values().firstOrNull { it.name == value } ?: DayOfWeek.SATURDAY

        private fun <T : Enum<T>> enumOf(value: String?, values: Array<T>, default: T): T =
            values.firstOrNull { it.name == value } ?: default
    }
}

/** Applies the chosen language, font size and clock style to a context. */
object LocaleHelper {

    fun wrap(base: Context): Context {
        val prefs = base.getSharedPreferences(AppSettings.PREFS_FILE, Context.MODE_PRIVATE)
        val app = AppSettings.read(prefs)
        ClockStyle.mode = app.timeFormat

        val locale = Locale.forLanguageTag(app.language.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        config.fontScale = base.resources.configuration.fontScale * app.fontSize.scale
        return base.createConfigurationContext(config)
    }
}
