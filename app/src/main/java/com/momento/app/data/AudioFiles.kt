package com.momento.app.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.AudioCategory

/**
 * Reads what the library needs to know about a sound the user picked: its name,
 * type and length. The file itself is never copied; the app keeps the content URI.
 */
object AudioFiles {

    /** Extensions that are audio even when the provider reports a generic or missing type. */
    private val audioExtensions = setOf(
        "mp3", "m4a", "aac", "wav", "ogg", "oga", "opus", "flac", "amr", "3gp", "mka", "mid", "midi", "wma",
    )

    /** Describes [uri], or returns null when the file is not an audio file. */
    fun describe(context: Context, uri: Uri): AudioAsset? {
        val resolver = context.contentResolver
        // Some providers refuse to answer these calls; treat that as "unknown" instead of crashing.
        val mime = quietly { resolver.getType(uri) }.orEmpty()
        val fileName = quietly {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } ?: uri.lastPathSegment.orEmpty()
        val extension = fileName.substringAfterLast('.', "").lowercase()

        val knownAsAudio = mime.startsWith("audio/") || mime == "application/ogg" || extension in audioExtensions
        val durationMs = durationOf(context, uri)
        // A file the metadata reader can time is audio too, even when its name and type say nothing.
        if (!knownAsAudio && durationMs <= 0L) return null

        val displayName = fileName.substringBeforeLast('.', fileName).ifBlank { "Audio" }
        val type = mime.ifBlank {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension).orEmpty()
        }
        return AudioAsset(
            displayName = displayName,
            uri = uri.toString(),
            mimeType = type,
            durationMs = durationMs,
            category = AudioCategory.CUSTOM,
        )
    }

    private fun durationOf(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: RuntimeException) {
            0L
        } finally {
            retriever.release()
        }
    }

    /** Runs [block] and gives null instead of throwing when the provider refuses. */
    private inline fun <T> quietly(block: () -> T): T? = try {
        block()
    } catch (e: RuntimeException) {
        null
    }
}
