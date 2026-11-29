package com.momento.app.domain

import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** A completed occurrence as stored in a backup. */
data class CompletionRecord(val reminderId: Long, val epochDay: Long, val completedAt: Long)

/** An occurrence removed from a series as stored in a backup. */
data class ExclusionRecord(val reminderId: Long, val epochDay: Long)

/** Everything a backup contains, independent of how the database stores it. */
data class BackupData(
    val exportedAt: Long,
    val categories: List<Category>,
    val reminders: List<Reminder>,
    val completions: List<CompletionRecord>,
    val exclusions: List<ExclusionRecord>,
)

sealed interface BackupParseResult {
    data class Valid(val data: BackupData) : BackupParseResult

    /** Each problem names the location in the file, such as "reminders[2]: \"priority\" must be ...". */
    data class Invalid(val problems: List<String>) : BackupParseResult
}

/**
 * Reads and writes the MOMENTO backup file: one JSON document with a format
 * marker and a version. Dates use ISO text (2026-11-29) and times use HH:mm,
 * so the file stays readable outside the app.
 */
object BackupCodec {
    const val FORMAT = "momento-backup"
    const val VERSION = 1

    /** Files larger than this are refused before they are parsed. */
    const val MAX_BYTES = 20 * 1024 * 1024

    private const val BOM = "﻿"
    private const val MAX_REPORTED_PROBLEMS = 20

    fun encode(data: BackupData): String = Json.write(
        linkedMapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "exportedAt" to data.exportedAt,
            "categories" to data.categories.map { it.toJson() },
            "reminders" to data.reminders.map { it.toJson() },
            "completions" to data.completions.map {
                linkedMapOf(
                    "reminderId" to it.reminderId,
                    "epochDay" to it.epochDay,
                    "completedAt" to it.completedAt,
                )
            },
            "exclusions" to data.exclusions.map {
                linkedMapOf("reminderId" to it.reminderId, "epochDay" to it.epochDay)
            },
        ),
    )

    fun decode(text: String): BackupParseResult {
        val root = try {
            Json.parse(text.removePrefix(BOM))
        } catch (e: Json.ParseException) {
            return invalid("The file is not valid JSON. ${e.message}")
        }
        val header = root as? Map<*, *>
        if (header == null || header["format"] != FORMAT) {
            return invalid("This file is not a MOMENTO backup.")
        }
        if (header["version"] != VERSION.toLong()) {
            return invalid("Unsupported backup version ${header["version"]}. This app reads version $VERSION.")
        }
        return try {
            val top = Fields.of("backup", header)
            collect(top, exportedAt = top.long("exportedAt"))
        } catch (e: BackupFormatException) {
            invalid(e.problem)
        }
    }

    private fun collect(top: Fields, exportedAt: Long): BackupParseResult {
        val problems = mutableListOf<String>()
        val categories = parseAll(top, "categories", problems) { i, raw -> parseCategory(i, raw) }
        val reminders = parseAll(top, "reminders", problems) { i, raw -> parseReminder(i, raw) }
        val completions = parseAll(top, "completions", problems) { i, raw -> parseCompletion(i, raw) }
        val exclusions = parseAll(top, "exclusions", problems) { i, raw -> parseExclusion(i, raw) }
        if (problems.isNotEmpty()) return invalid(problems)

        // Cross-checks: references must resolve and ids must be unique, or a restore would break.
        if (categories.isEmpty()) problems.add("The backup has no categories.")
        reportDuplicates(categories.map { it.id }, "category id", problems)
        reportDuplicates(reminders.map { it.id }, "reminder id", problems)
        reportDuplicates(completions.map { it.reminderId to it.epochDay }, "completion", problems)
        reportDuplicates(exclusions.map { it.reminderId to it.epochDay }, "exclusion", problems)

        val categoryIds = categories.map { it.id }.toSet()
        reminders.filter { it.categoryId !in categoryIds }.forEach {
            problems.add("Reminder ${it.id} uses category ${it.categoryId}, which is not in the backup.")
        }
        val reminderIds = reminders.map { it.id }.toSet()
        completions.filter { it.reminderId !in reminderIds }.forEach {
            problems.add("A completion refers to reminder ${it.reminderId}, which is not in the backup.")
        }
        exclusions.filter { it.reminderId !in reminderIds }.forEach {
            problems.add("A skipped occurrence refers to reminder ${it.reminderId}, which is not in the backup.")
        }
        if (problems.isNotEmpty()) return invalid(problems)

        return BackupParseResult.Valid(
            BackupData(
                exportedAt = exportedAt,
                categories = categories,
                reminders = reminders,
                completions = completions,
                exclusions = exclusions,
            ),
        )
    }

    /** Parses one list section. A bad item is recorded and skipped so every problem is reported at once. */
    private fun <T> parseAll(
        top: Fields,
        key: String,
        problems: MutableList<String>,
        parseItem: (index: Int, raw: Any?) -> T,
    ): List<T> {
        val items = try {
            top.list(key)
        } catch (e: BackupFormatException) {
            problems.add(e.problem)
            return emptyList()
        }
        val result = ArrayList<T>(items.size)
        items.forEachIndexed { index, raw ->
            try {
                result.add(parseItem(index, raw))
            } catch (e: BackupFormatException) {
                problems.add(e.problem)
            }
        }
        return result
    }

    private fun <T> reportDuplicates(values: List<T>, label: String, problems: MutableList<String>) {
        values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            problems.add("The same $label appears more than once: $it.")
        }
    }

    private fun parseCategory(index: Int, raw: Any?): Category {
        val f = Fields.of("categories[$index]", raw)
        return Category(
            id = f.positiveLong("id"),
            name = f.text("name"),
            nameKey = f.optStr("nameKey"),
            colorArgb = f.int("colorArgb"),
            sortOrder = f.int("sortOrder"),
        )
    }

    private fun parseReminder(index: Int, raw: Any?): Reminder {
        val f = Fields.of("reminders[$index]", raw)
        val rec = f.obj("recurrence")
        val recurrence = Recurrence(
            type = rec.enumField("type", RepeatType.values()),
            interval = rec.int("interval", min = 1),
            weekdays = rec.dayOfWeekSet("weekdays"),
            untilDate = rec.optDate("untilDate"),
            count = rec.optInt("count", min = 1),
        )
        val alerts = f.list("alertOffsetsMinutes").map { raw ->
            val minutes = raw as? Long
                ?: f.fail("alertOffsetsMinutes", "a list of whole numbers")
            if (minutes !in 0L..Int.MAX_VALUE.toLong()) {
                f.fail("alertOffsetsMinutes", "a list of whole numbers from 0 upwards")
            }
            minutes.toInt()
        }
        if (alerts.size > MAX_ALERTS) f.fail("alertOffsetsMinutes", "at most $MAX_ALERTS items")
        return Reminder(
            id = f.positiveLong("id"),
            title = f.text("title"),
            description = f.str("description"),
            notes = f.str("notes"),
            categoryId = f.positiveLong("categoryId"),
            colorArgb = f.int("colorArgb"),
            priority = f.enumField("priority", Priority.values()),
            isFavorite = f.bool("isFavorite"),
            isAllDay = f.bool("isAllDay"),
            startDate = f.date("startDate"),
            time = f.time("time"),
            recurrence = recurrence,
            alertOffsetsMinutes = alerts,
            isPaused = f.bool("isPaused"),
            status = f.enumField("status", ReminderStatus.values()),
            createdAt = f.long("createdAt"),
            updatedAt = f.long("updatedAt"),
        )
    }

    private fun parseCompletion(index: Int, raw: Any?): CompletionRecord {
        val f = Fields.of("completions[$index]", raw)
        return CompletionRecord(
            reminderId = f.positiveLong("reminderId"),
            epochDay = f.epochDay("epochDay"),
            completedAt = f.long("completedAt"),
        )
    }

    private fun parseExclusion(index: Int, raw: Any?): ExclusionRecord {
        val f = Fields.of("exclusions[$index]", raw)
        return ExclusionRecord(
            reminderId = f.positiveLong("reminderId"),
            epochDay = f.epochDay("epochDay"),
        )
    }

    private fun invalid(problem: String): BackupParseResult.Invalid = invalid(listOf(problem))

    private fun invalid(problems: List<String>): BackupParseResult.Invalid {
        val shown = problems.take(MAX_REPORTED_PROBLEMS)
        val hidden = problems.size - shown.size
        return BackupParseResult.Invalid(
            if (hidden > 0) shown + "...and $hidden more problems." else shown,
        )
    }

    private fun Category.toJson(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "name" to name,
        "nameKey" to nameKey,
        "colorArgb" to colorArgb,
        "sortOrder" to sortOrder,
    )

    private fun Reminder.toJson(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "title" to title,
        "description" to description,
        "notes" to notes,
        "categoryId" to categoryId,
        "colorArgb" to colorArgb,
        "priority" to priority.name,
        "isFavorite" to isFavorite,
        "isAllDay" to isAllDay,
        "startDate" to startDate.toString(),
        "time" to "%02d:%02d".format(time.hour, time.minute),
        "recurrence" to linkedMapOf(
            "type" to recurrence.type.name,
            "interval" to recurrence.interval,
            "weekdays" to recurrence.weekdays.sortedBy { it.value }.map { it.name },
            "untilDate" to recurrence.untilDate?.toString(),
            "count" to recurrence.count,
        ),
        "alertOffsetsMinutes" to alertOffsetsMinutes,
        "isPaused" to isPaused,
        "status" to status.name,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
    )

    /** A recoverable problem with one part of the file; the message says where. */
    private class BackupFormatException(val problem: String) : Exception(problem)

    /** Typed access to one JSON object. Any mismatch throws with the field's location. */
    private class Fields private constructor(
        private val where: String,
        private val map: Map<*, *>,
    ) {
        companion object {
            fun of(where: String, raw: Any?): Fields {
                val map = raw as? Map<*, *>
                    ?: throw BackupFormatException("$where must be an object.")
                return Fields(where, map)
            }
        }

        fun fail(key: String, expected: String): Nothing =
            throw BackupFormatException("$where: \"$key\" must be $expected.")

        fun str(key: String): String = map[key] as? String ?: fail(key, "text")

        fun text(key: String): String = str(key).also { if (it.isBlank()) fail(key, "text that is not empty") }

        fun optStr(key: String): String? = when (val value = map[key]) {
            null -> null
            is String -> value
            else -> fail(key, "text or null")
        }

        fun bool(key: String): Boolean = map[key] as? Boolean ?: fail(key, "true or false")

        fun long(key: String): Long = map[key] as? Long ?: fail(key, "a whole number")

        fun positiveLong(key: String): Long = long(key).also {
            if (it <= 0) fail(key, "a positive whole number")
        }

        fun int(key: String, min: Int = Int.MIN_VALUE): Int {
            val value = long(key)
            if (value !in min.toLong()..Int.MAX_VALUE.toLong()) fail(key, "a whole number of at least $min")
            return value.toInt()
        }

        fun optInt(key: String, min: Int): Int? = when (map[key]) {
            null -> null
            else -> int(key, min)
        }

        fun epochDay(key: String): Long {
            val value = long(key)
            if (value !in LocalDate.MIN.toEpochDay()..LocalDate.MAX.toEpochDay()) fail(key, "a valid day")
            return value
        }

        fun list(key: String): List<*> = map[key] as? List<*> ?: fail(key, "a list")

        fun obj(key: String): Fields {
            val nested = map[key] as? Map<*, *> ?: fail(key, "an object")
            return Fields("$where.$key", nested)
        }

        fun <E : Enum<E>> enumField(key: String, values: Array<E>): E {
            val name = str(key)
            return values.firstOrNull { it.name == name }
                ?: fail(key, "one of ${values.joinToString { it.name }}")
        }

        fun dayOfWeekSet(key: String): Set<DayOfWeek> = list(key).map { raw ->
            val name = raw as? String ?: fail(key, "a list of day names")
            DayOfWeek.values().firstOrNull { it.name == name }
                ?: fail(key, "day names such as MONDAY")
        }.toSet()

        fun date(key: String): LocalDate = parseDate(key, str(key))

        fun optDate(key: String): LocalDate? = optStr(key)?.let { parseDate(key, it) }

        fun time(key: String): LocalTime = try {
            LocalTime.parse(str(key))
        } catch (e: DateTimeException) {
            fail(key, "a time in the form 09:30")
        }

        private fun parseDate(key: String, text: String): LocalDate = try {
            LocalDate.parse(text)
        } catch (e: DateTimeException) {
            fail(key, "a date in the form 2026-11-29")
        }
    }
}
