package com.momento.app

import android.content.Context
import android.os.Build
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * Keeps the stack trace of the last crash on the phone, so it can be read and copied
 * after the app has closed. Nothing is uploaded anywhere.
 */
object CrashReport {

    private const val FILE_NAME = "last-crash.txt"
    private const val MAX_CHARS = 20_000

    /** Saves the next uncaught crash, then lets the system handle it as usual. */
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                File(appContext.filesDir, FILE_NAME).writeText(describe(error).take(MAX_CHARS))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The report from the last crash, or null when there is none. */
    fun read(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        return if (file.exists()) runCatching { file.readText() }.getOrNull() else null
    }

    fun clear(context: Context) {
        File(context.filesDir, FILE_NAME).delete()
    }

    private fun describe(error: Throwable): String = buildString {
        append(DateFormat.getDateTimeInstance().format(Date())).append('\n')
        append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
        append(", Android ").append(Build.VERSION.RELEASE)
        append(" (API ").append(Build.VERSION.SDK_INT).append(")\n\n")
        append(error.stackTraceToString())
    }
}
