package com.momento.app.domain

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What the parser understood. The user confirms it before anything is saved. */
data class ParsedReminder(
    val title: String,
    val startDate: LocalDate,
    val time: LocalTime,
    val recurrence: Recurrence,
    val hasExplicitDate: Boolean,
    val hasExplicitTime: Boolean,
)

/**
 * Offline parser for short English and Arabic reminder sentences, such as
 * "remind me tomorrow at 8 AM to attend my lecture" or
 * "ذكرني كل خميس الساعة 7 مساء بالمذاكرة". It reads the date, time and repeat
 * phrases, and what remains is the title.
 *
 * It is deliberately narrow. Matching runs on a normalized copy of the text
 * (lowercase, no diacritics, Arabic-Indic digits as ASCII, unified alef and
 * taa marbuta), but the title is cut from the original, so Arabic spelling and
 * English capitalization are kept. Anything it cannot read stays in the title,
 * and the confirmation sheet lets the user correct it before saving.
 *
 * It never picks a date in the past: without an explicit date, a time that has
 * already passed today moves the reminder to tomorrow.
 */
object NaturalLanguage {

    /** Hour used when a sentence gives a date but no time. */
    const val DEFAULT_HOUR = 9
    private const val MAX_WEEKS_TO_SEARCH = 14

    private const val WS = "(?<![\\p{L}\\p{N}])" // start of a word
    private const val WE = "(?![\\p{L}\\p{N}])" // end of a word

    private const val EN_DAY = "(monday|tuesday|wednesday|thursday|friday|saturday|sunday)"
    private const val AR_DAY = "(?:ال)?(?:اثنين|ثلاثاء|اربعاء|خميس|جمعه|سبت|احد)"
    private const val EN_MONTH =
        "(january|february|march|april|may|june|july|august|september|october|november|december" +
            "|jan|feb|mar|apr|jun|jul|aug|sept|sep|oct|nov|dec)"
    private const val AR_MONTH = "(يناير|فبراير|مارس|ابريل|مايو|يونيو|يوليو|اغسطس|سبتمبر|اكتوبر|نوفمبر|ديسمبر)"

    private val EN_DAYS = mapOf(
        "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
    )

    /** Normalized Arabic weekday stems (the leading "ال" is optional in the text). */
    private val AR_DAYS = mapOf(
        "اثنين" to DayOfWeek.MONDAY,
        "ثلاثاء" to DayOfWeek.TUESDAY,
        "اربعاء" to DayOfWeek.WEDNESDAY,
        "خميس" to DayOfWeek.THURSDAY,
        "جمعه" to DayOfWeek.FRIDAY,
        "سبت" to DayOfWeek.SATURDAY,
        "احد" to DayOfWeek.SUNDAY,
    )

    private val EN_MONTHS = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    private val AR_MONTHS = listOf(
        "يناير", "فبراير", "مارس", "ابريل", "مايو", "يونيو",
        "يوليو", "اغسطس", "سبتمبر", "اكتوبر", "نوفمبر", "ديسمبر",
    )

    private val PREFIX_EN = Regex("^(?:remind me|remember|reminder|set a reminder)\\s*(?:to\\s+)?")
    private val PREFIX_AR = Regex("^(?:ذكرني|تذكير)\\s*(?:ان\\s+)?")

    /** Filler words left in front of the title after the date and time are removed. */
    private val FILLER = Regex("^\\s*(?:(?:to|that|about|on|at|for|في|ان)\\s+)+")

    /** Pairs a pattern with the repeat it means. The typed parameter lets the lambdas infer their argument. */
    private infix fun Regex.then(build: (MatchResult) -> Recurrence): Pair<Regex, (MatchResult) -> Recurrence> =
        this to build

    private val RECURRENCE_RULES: List<Pair<Regex, (MatchResult) -> Recurrence>> = listOf(
        // English
        Regex(WS + "(?:every|each)\\s+" + EN_DAY + "(?:(?:\\s*,\\s*|\\s+and\\s+)" + EN_DAY + ")*" + WE) then {m ->
            Recurrence(RepeatType.SELECTED_WEEKDAYS, weekdays = weekdaysIn(m.value))
        },
        Regex(WS + "(?:every|each)\\s+weekdays?" + WE) then {_ -> Recurrence(RepeatType.WEEKDAYS) },
        Regex(WS + "every\\s+weekends?" + WE) then {_ -> Recurrence(RepeatType.WEEKENDS) },
        Regex(WS + "(?:every\\s+(?:two|2)\\s+weeks|every\\s+other\\s+week|biweekly|fortnightly)" + WE) then {_ ->
            Recurrence(RepeatType.BIWEEKLY)
        },
        Regex(WS + "every\\s+(\\d{1,3})\\s+(days?|weeks?|months?)" + WE) then {m ->
            val n = m.groupValues[1].toInt().coerceAtLeast(1)
            val type = when {
                m.groupValues[2].startsWith("day") -> RepeatType.EVERY_N_DAYS
                m.groupValues[2].startsWith("week") -> RepeatType.EVERY_N_WEEKS
                else -> RepeatType.EVERY_N_MONTHS
            }
            Recurrence(type, interval = n)
        },
        Regex(WS + "(?:every\\s+day|daily)" + WE) then {_ -> Recurrence(RepeatType.DAILY) },
        Regex(WS + "(?:every\\s+week|weekly)" + WE) then {_ -> Recurrence(RepeatType.WEEKLY) },
        Regex(WS + "(?:every\\s+month|monthly)" + WE) then {_ -> Recurrence(RepeatType.MONTHLY) },
        Regex(WS + "(?:every\\s+year|yearly|annually)" + WE) then {_ -> Recurrence(RepeatType.YEARLY) },
        // Arabic
        Regex(WS + "كل\\s+" + AR_DAY + "(?:(?:\\s*,\\s*|\\s+و)" + AR_DAY + ")*" + WE) then {m ->
            Recurrence(RepeatType.SELECTED_WEEKDAYS, weekdays = weekdaysIn(m.value))
        },
        Regex(WS + "كل\\s+يومين" + WE) then {_ -> Recurrence(RepeatType.EVERY_N_DAYS, interval = 2) },
        Regex(WS + "كل\\s+يوم" + WE) then {_ -> Recurrence(RepeatType.DAILY) },
        Regex(WS + "كل\\s+اسبوعين" + WE) then {_ -> Recurrence(RepeatType.BIWEEKLY) },
        Regex(WS + "كل\\s+اسبوع" + WE) then {_ -> Recurrence(RepeatType.WEEKLY) },
        Regex(WS + "كل\\s+شهر" + WE) then {_ -> Recurrence(RepeatType.MONTHLY) },
        Regex(WS + "كل\\s+(?:سنه|عام)" + WE) then {_ -> Recurrence(RepeatType.YEARLY) },
        Regex(WS + "كل\\s+(\\d{1,3})\\s+(ايام|يوم|اسابيع|اسبوع|اشهر|شهر)" + WE) then {m ->
            val n = m.groupValues[1].toInt().coerceAtLeast(1)
            val type = when {
                m.groupValues[2].startsWith("ي") || m.groupValues[2] == "ايام" -> RepeatType.EVERY_N_DAYS
                m.groupValues[2].startsWith("اس") -> RepeatType.EVERY_N_WEEKS
                else -> RepeatType.EVERY_N_MONTHS
            }
            Recurrence(type, interval = n)
        },
    )

    private val ISO_DATE = Regex(WS + "(\\d{4})-(\\d{2})-(\\d{2})" + WE)
    private val EN_MONTH_DAY = Regex(WS + EN_MONTH + "\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?" + WE)
    private val EN_DAY_MONTH = Regex(WS + "(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?" + EN_MONTH + "(?:,?\\s*(\\d{4}))?" + WE)
    private val AR_DAY_MONTH = Regex(WS + "(\\d{1,2})\\s+" + AR_MONTH + "(?:\\s+(\\d{4}))?" + WE)
    private val AR_MONTH_DAY = Regex(WS + AR_MONTH + "\\s+(\\d{1,2})(?:\\s+(\\d{4}))?" + WE)
    private val EN_DAY_AFTER_TOMORROW = Regex(WS + "day after tomorrow" + WE)
    private val EN_TOMORROW = Regex(WS + "tomorrow" + WE)
    private val EN_TODAY = Regex(WS + "today" + WE)
    private val EN_IN_DAYS = Regex(WS + "in\\s+(\\d{1,3})\\s+days?" + WE)
    private val AR_DAY_AFTER_TOMORROW = Regex(WS + "بعد غد" + WE)
    private val AR_TOMORROW = Regex(WS + "غدا" + WE)
    private val AR_TODAY = Regex(WS + "اليوم" + WE)
    private val AR_IN_DAYS = Regex(WS + "بعد\\s+(\\d{1,3})\\s+(?:يوم|ايام)" + WE)
    private val EN_WEEKDAY = Regex(WS + "(?:next\\s+|this\\s+|on\\s+)?" + EN_DAY + WE)
    private val AR_WEEKDAY = Regex(WS + "(?:يوم\\s+)?" + AR_DAY + WE)

    private val EN_TIME_AM_PM = Regex(WS + "(?:at\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)" + WE)
    private val EN_TIME_AT = Regex(WS + "at\\s+(\\d{1,2})(?::(\\d{2}))?" + WE)
    private val EN_NOON_MIDNIGHT = Regex(WS + "(?:at\\s+)?(noon|midnight)" + WE)
    private val AR_TIME_WORD = Regex(WS + "الساعه\\s*(\\d{1,2})(?::(\\d{2}))?(?:\\s*(صباحا|مساء|ظهرا|ليلا))?" + WE)
    private val AR_TIME_PERIOD = Regex(WS + "(\\d{1,2})(?::(\\d{2}))?\\s*(صباحا|مساء|ظهرا|ليلا)" + WE)
    private val AR_NOON_MIDNIGHT = Regex(WS + "(الظهر|منتصف الليل)" + WE)

    /** Thrown for a date or time that looks like one but is not valid, such as the 31st of February. */
    private class Unreadable : Exception()

    private class DateHit(val date: LocalDate?, val weekday: DayOfWeek?)

    /**
     * Reads one sentence. Returns null when no title remains or a date or time is invalid.
     * [now] supplies today's date and the current time.
     */
    fun parse(input: String, now: LocalDateTime): ParsedReminder? {
        return try {
            parseOrThrow(input, now)
        } catch (e: Unreadable) {
            null
        } catch (e: DateTimeException) {
            null
        }
    }

    private fun parseOrThrow(input: String, now: LocalDateTime): ParsedReminder? {
        val text = Text(input.trim())
        text.take(PREFIX_EN)
        text.take(PREFIX_AR)

        var recurrence = Recurrence()
        for ((regex, build) in RECURRENCE_RULES) {
            val match = text.take(regex) ?: continue
            recurrence = build(match)
            break
        }

        val today = now.toLocalDate()
        val hit = takeDate(text, today)
        val explicitTime = takeTime(text)
        val time = explicitTime ?: LocalTime.of(DEFAULT_HOUR, 0)

        var start = hit?.date ?: today
        if (hit?.date == null && !time.isAfter(now.toLocalTime())) {
            start = today.plusDays(1)
        }
        if (hit?.date == null) {
            var steps = 0
            while (!matchesRule(start, recurrence, hit?.weekday) && steps < MAX_WEEKS_TO_SEARCH) {
                start = start.plusDays(1)
                steps++
            }
        }

        val rest = Text(text.remaining())
        rest.take(FILLER)
        val title = tidy(rest.remaining())
        if (title.isEmpty()) return null

        return ParsedReminder(
            title = title,
            startDate = start,
            time = time,
            recurrence = recurrence,
            hasExplicitDate = hit != null,
            hasExplicitTime = explicitTime != null,
        )
    }

    private fun takeDate(text: Text, today: LocalDate): DateHit? {
        text.take(ISO_DATE)?.let { m ->
            return DateHit(LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()), null)
        }
        text.take(EN_MONTH_DAY)?.let { m ->
            return DateHit(monthDay(enMonth(m.groupValues[1]), m.groupValues[2], m.groupValues[3], today), null)
        }
        text.take(EN_DAY_MONTH)?.let { m ->
            return DateHit(monthDay(enMonth(m.groupValues[2]), m.groupValues[1], m.groupValues[3], today), null)
        }
        text.take(AR_DAY_MONTH)?.let { m ->
            return DateHit(monthDay(arMonth(m.groupValues[2]), m.groupValues[1], m.groupValues[3], today), null)
        }
        text.take(AR_MONTH_DAY)?.let { m ->
            return DateHit(monthDay(arMonth(m.groupValues[1]), m.groupValues[2], m.groupValues[3], today), null)
        }
        text.take(EN_DAY_AFTER_TOMORROW)?.let { return DateHit(today.plusDays(2), null) }
        text.take(AR_DAY_AFTER_TOMORROW)?.let { return DateHit(today.plusDays(2), null) }
        text.take(EN_TOMORROW)?.let { return DateHit(today.plusDays(1), null) }
        text.take(AR_TOMORROW)?.let { return DateHit(today.plusDays(1), null) }
        text.take(EN_TODAY)?.let { return DateHit(today, null) }
        text.take(AR_TODAY)?.let { return DateHit(today, null) }
        text.take(EN_IN_DAYS)?.let { m -> return DateHit(today.plusDays(m.groupValues[1].toLong()), null) }
        text.take(AR_IN_DAYS)?.let { m -> return DateHit(today.plusDays(m.groupValues[1].toLong()), null) }
        text.take(EN_WEEKDAY)?.let { m ->
            return DateHit(null, EN_DAYS[m.groupValues[1]] ?: throw Unreadable())
        }
        text.take(AR_WEEKDAY)?.let { m ->
            return DateHit(null, weekdaysIn(m.value).firstOrNull() ?: throw Unreadable())
        }
        return null
    }

    private fun takeTime(text: Text): LocalTime? {
        text.take(EN_TIME_AM_PM)?.let { m ->
            return toTime(m.groupValues[1].toInt(), minutes(m.groupValues[2]), m.groupValues[3])
        }
        text.take(EN_TIME_AT)?.let { m ->
            return toTime(m.groupValues[1].toInt(), minutes(m.groupValues[2]), null)
        }
        text.take(EN_NOON_MIDNIGHT)?.let { m ->
            return if (m.groupValues[1] == "noon") LocalTime.NOON else LocalTime.MIDNIGHT
        }
        text.take(AR_TIME_WORD)?.let { m ->
            return toTime(m.groupValues[1].toInt(), minutes(m.groupValues[2]), m.groupValues[3].ifEmpty { null })
        }
        text.take(AR_TIME_PERIOD)?.let { m ->
            return toTime(m.groupValues[1].toInt(), minutes(m.groupValues[2]), m.groupValues[3])
        }
        text.take(AR_NOON_MIDNIGHT)?.let { m ->
            return if (m.groupValues[1] == "الظهر") LocalTime.NOON else LocalTime.MIDNIGHT
        }
        return null
    }

    private fun minutes(raw: String): Int = if (raw.isEmpty()) 0 else raw.toInt()

    /** Converts "8 pm" and similar. Returns null for out-of-range values. */
    private fun toTime(hour: Int, minute: Int, period: String?): LocalTime {
        if (minute !in 0..59) throw Unreadable()
        return when (period) {
            null, "" -> if (hour in 0..23) LocalTime.of(hour, minute) else throw Unreadable()
            "am", "a.m.", "صباحا" -> if (hour in 1..12) LocalTime.of(hour % 12, minute) else throw Unreadable()
            "pm", "p.m.", "مساء", "ليلا" -> if (hour in 1..12) LocalTime.of(hour % 12 + 12, minute) else throw Unreadable()
            "ظهرا" -> if (hour in 1..12) LocalTime.of(if (hour == 12) 12 else hour + 12, minute) else throw Unreadable()
            else -> throw Unreadable()
        }
    }

    private fun monthDay(month: Int, day: String, year: String, today: LocalDate): LocalDate {
        val explicitYear = year.ifEmpty { null }?.toInt()
        val date = LocalDate.of(explicitYear ?: today.year, month, day.toInt())
        return if (explicitYear == null && date.isBefore(today)) date.plusYears(1) else date
    }

    private fun enMonth(name: String): Int {
        if (name == "sept") return 9
        return EN_MONTHS.indexOfFirst { it == name || it.take(3) == name }.let { if (it < 0) throw Unreadable() else it + 1 }
    }

    private fun arMonth(name: String): Int {
        val index = AR_MONTHS.indexOf(name)
        if (index < 0) throw Unreadable()
        return index + 1
    }

    private fun weekdaysIn(segment: String): Set<DayOfWeek> {
        val days = mutableSetOf<DayOfWeek>()
        EN_DAYS.forEach { (name, day) -> if (segment.contains(name)) days.add(day) }
        AR_DAYS.forEach { (stem, day) -> if (segment.contains(stem)) days.add(day) }
        return days
    }

    private fun matchesRule(day: LocalDate, recurrence: Recurrence, weekday: DayOfWeek?): Boolean {
        val dow = day.dayOfWeek
        if (weekday != null && dow != weekday) return false
        return when (recurrence.type) {
            RepeatType.WEEKDAYS -> dow.value <= 5
            RepeatType.WEEKENDS -> dow.value >= 6
            RepeatType.SELECTED_WEEKDAYS -> dow in recurrence.weekdays
            else -> true
        }
    }

    private fun tidy(raw: String): String {
        val collapsed = raw.replace(Regex("\\s+"), " ").trim().trim { it in " .,;:!?-،؛" }.trim()
        return if (collapsed.isEmpty()) collapsed else collapsed[0].uppercaseChar() + collapsed.substring(1)
    }

    /**
     * Text with a normalized copy for matching. Each match is removed from the
     * original text too, so the title keeps the user's own spelling.
     */
    private class Text(private val original: String) {
        private val chars = ArrayList<Char>(original.length)
        private val originIndex = ArrayList<Int>(original.length)
        private val removed = BooleanArray(original.length)

        init {
            original.forEachIndexed { index, ch ->
                normalizeChar(ch)?.let {
                    chars.add(it)
                    originIndex.add(index)
                }
            }
        }

        fun take(regex: Regex): MatchResult? {
            val match = regex.find(chars.joinToString("")) ?: return null
            val range = match.range
            if (range.isEmpty()) return null
            for (i in range) chars[i] = ' '
            for (o in originIndex[range.first]..originIndex[range.last]) removed[o] = true
            return match
        }

        fun remaining(): String = buildString {
            original.forEachIndexed { index, ch -> if (!removed[index]) append(ch) }
        }

        private fun normalizeChar(ch: Char): Char? = when {
            ch in 'ً'..'ْ' || ch == 'ـ' -> null // tashkeel and tatweel
            ch in '٠'..'٩' -> '0' + (ch - '٠')
            ch in '۰'..'۹' -> '0' + (ch - '۰')
            ch == 'أ' || ch == 'إ' || ch == 'آ' -> 'ا'
            ch == 'ة' -> 'ه'
            ch == 'ى' -> 'ي'
            else -> ch.lowercaseChar()
        }
    }
}
