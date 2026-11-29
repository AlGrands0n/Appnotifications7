package com.momento.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class BackupTest {

    private val categories = listOf(
        Category(id = 1, name = "personal", nameKey = "personal", colorArgb = -1, sortOrder = 0),
        Category(id = 7, name = "حفلات عائلية", nameKey = null, colorArgb = -16711936, sortOrder = 1),
    )

    private val reminders = listOf(
        Reminder(
            id = 3,
            title = "دواء \"الصباح\"\nمع الماء",
            description = "backslash \\ and tab \t and emoji 😀",
            notes = "",
            categoryId = 7,
            colorArgb = -65536,
            priority = Priority.URGENT,
            isFavorite = true,
            isAllDay = false,
            startDate = LocalDate.of(2026, 11, 29),
            time = LocalTime.of(9, 30),
            recurrence = Recurrence(
                type = RepeatType.SELECTED_WEEKDAYS,
                interval = 1,
                weekdays = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY),
                untilDate = LocalDate.of(2027, 3, 1),
                count = null,
            ),
            alertOffsetsMinutes = listOf(0, 10),
            isPaused = false,
            status = ReminderStatus.ACTIVE,
            createdAt = 1_764_000_000_000L,
            updatedAt = 1_764_100_000_000L,
        ),
        Reminder(
            id = 4,
            title = "Once",
            categoryId = 1,
            colorArgb = -1,
            startDate = LocalDate.of(2026, 12, 2),
            time = LocalTime.of(18, 0),
            recurrence = Recurrence(type = RepeatType.EVERY_N_DAYS, interval = 3, count = 5),
            alertOffsetsMinutes = emptyList(),
            isPaused = true,
            status = ReminderStatus.ARCHIVED,
            createdAt = 1L,
            updatedAt = 2L,
        ),
    )

    private val backup = BackupData(
        exportedAt = 1_764_200_000_000L,
        categories = categories,
        reminders = reminders,
        completions = listOf(
            CompletionRecord(
                reminderId = 3,
                epochDay = LocalDate.of(2026, 11, 29).toEpochDay(),
                completedAt = 1_764_050_000_000L,
            ),
        ),
        exclusions = listOf(
            ExclusionRecord(reminderId = 3, epochDay = LocalDate.of(2026, 12, 6).toEpochDay()),
        ),
    )

    private fun decodeValid(text: String): BackupData {
        val result = BackupCodec.decode(text)
        assertTrue("expected a valid backup but got $result", result is BackupParseResult.Valid)
        return (result as BackupParseResult.Valid).data
    }

    private fun problemsOf(text: String): List<String> {
        val result = BackupCodec.decode(text)
        assertTrue("expected problems but got $result", result is BackupParseResult.Invalid)
        return (result as BackupParseResult.Invalid).problems
    }

    private fun List<String>.anyContaining(vararg parts: String): Boolean =
        any { problem -> parts.all { problem.contains(it) } }

    @Test
    fun jsonStringsRoundTripWithEscapesAndUnicode() {
        val value = "quote \" slash \\ newline \n control \u0001 عربي 😀"
        val parsed = Json.parse(Json.write(listOf(value, null, true, 42L)))
        assertEquals(listOf(value, null, true, 42L), parsed)
    }

    @Test
    fun malformedJsonIsRejected() {
        val inputs = listOf(
            "", "{", "[1,]", "{\"a\" 1}", "01", "\"unterminated", "tru", "{} extra", "\"\\x\"", "\u0661",
        )
        for (input in inputs) {
            try {
                Json.parse(input)
                fail("expected a parse error for: $input")
            } catch (expected: Json.ParseException) {
                // expected
            }
        }
    }

    @Test
    fun backupRoundTripKeepsEveryField() {
        val text = BackupCodec.encode(backup)
        assertEquals(backup, decodeValid(text))
    }

    @Test
    fun backupFileUsesReadableDatesAndTimes() {
        val text = BackupCodec.encode(backup)
        assertTrue(text.contains("\"startDate\":\"2026-11-29\""))
        assertTrue(text.contains("\"time\":\"09:30\""))
        assertTrue(text.startsWith("{\"format\":\"momento-backup\",\"version\":1"))
    }

    @Test
    fun byteOrderMarkAndUnknownFieldsAreAccepted() {
        val text = BackupCodec.encode(backup)
        val withBom = "\uFEFF" + text.replaceFirst("{", "{\"futureField\":[1,2],")
        assertEquals(backup, decodeValid(withBom))
    }

    @Test
    fun foreignFileIsRejected() {
        val problems = problemsOf("{\"format\":\"something-else\",\"version\":1}")
        assertTrue(problems.anyContaining("not a MOMENTO backup"))
    }

    @Test
    fun newerVersionIsRejected() {
        val text = BackupCodec.encode(backup).replaceFirst("\"version\":1", "\"version\":2")
        assertTrue(problemsOf(text).anyContaining("Unsupported backup version"))
    }

    @Test
    fun invalidJsonIsReportedNotThrown() {
        assertTrue(problemsOf("{").anyContaining("not valid JSON"))
    }

    @Test
    fun badEnumNamesTheReminderAndField() {
        val text = BackupCodec.encode(backup).replace("\"priority\":\"URGENT\"", "\"priority\":\"CRITICAL\"")
        assertTrue(problemsOf(text).anyContaining("reminders[0]", "priority"))
    }

    @Test
    fun missingFieldNamesTheReminderAndField() {
        val text = BackupCodec.encode(backup).replaceFirst("\"notes\":\"\",", "")
        assertTrue(problemsOf(text).anyContaining("reminders[0]", "notes"))
    }

    @Test
    fun reminderUsingMissingCategoryIsRejected() {
        val text = BackupCodec.encode(backup).replace("\"categoryId\":7", "\"categoryId\":99")
        assertTrue(problemsOf(text).anyContaining("uses category 99"))
    }

    @Test
    fun completionForMissingReminderIsRejected() {
        val text = BackupCodec.encode(
            backup.copy(completions = listOf(CompletionRecord(reminderId = 999, epochDay = 1L, completedAt = 1L))),
        )
        assertTrue(problemsOf(text).anyContaining("completion", "reminder 999"))
    }

    @Test
    fun duplicateReminderIdsAreRejected() {
        val text = BackupCodec.encode(backup.copy(reminders = reminders + reminders[0]))
        assertTrue(problemsOf(text).anyContaining("appears more than once"))
    }

    @Test
    fun zeroIdsAreRejected() {
        val text = BackupCodec.encode(backup.copy(categories = listOf(categories[0].copy(id = 0))))
        assertTrue(problemsOf(text).anyContaining("categories[0]", "id", "positive"))
    }

    @Test
    fun backupWithoutCategoriesIsRejected() {
        val text = BackupCodec.encode(
            BackupData(exportedAt = 1L, categories = emptyList(), reminders = emptyList(), completions = emptyList(), exclusions = emptyList()),
        )
        assertTrue(problemsOf(text).anyContaining("no categories"))
    }

    @Test
    fun tooManyAlertsAreRejected() {
        val crowded = reminders[0].copy(alertOffsetsMinutes = listOf(0, 1, 2, 3, 4, 5))
        val text = BackupCodec.encode(backup.copy(reminders = listOf(crowded)))
        assertTrue(problemsOf(text).anyContaining("reminders[0]", "alertOffsetsMinutes"))
    }

    private val audio = AudioAsset(
        id = 5,
        displayName = "صوت الصباح",
        uri = "content://com.android.providers.media.documents/document/audio%3A42",
        mimeType = "audio/mpeg",
        durationMs = 12_500L,
        category = AudioCategory.GENTLE,
        createdAt = 1_764_000_000_000L,
    )

    @Test
    fun audioAssetsAndReminderReferencesRoundTrip() {
        val withAudio = backup.copy(
            reminders = listOf(reminders[0].copy(audioId = 5L), reminders[1]),
            audioAssets = listOf(audio),
        )
        assertEquals(withAudio, decodeValid(BackupCodec.encode(withAudio)))
    }

    @Test
    fun reminderPointingAtMissingAudioIsRejected() {
        val text = BackupCodec.encode(
            backup.copy(reminders = listOf(reminders[0].copy(audioId = 99L)), audioAssets = listOf(audio)),
        )
        assertTrue(problemsOf(text).anyContaining("uses audio 99"))
    }

    @Test
    fun backupsWithoutAudioSectionStillRestore() {
        val legacy = BackupCodec.encode(backup).replace("\"audio\":[],", "")
        assertTrue(!legacy.contains("\"audio\""))
        assertEquals(backup, decodeValid(legacy))
    }
}
