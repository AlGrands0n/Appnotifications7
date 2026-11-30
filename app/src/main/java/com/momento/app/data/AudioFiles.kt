package com.momento.app.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.AudioCategory

/**
 * Reads what the library needs to know about a sound the user picked: its name,
 * type and length. The file itself is never copied; the app keeps the content URI.
 */
object AudioFiles {

    /** Describes [uri], or returns null when the file is not an audio file. */
    fun describe(context: Context, uri: Uri): AudioAsset? {
        val resolver = context.contentResolver
        // Some providers refuse to answer these calls; treat that as "not readable" instead of crashing.
        val mime = try {
            resolver.getType(uri).orEmpty()
        } catch (e: RuntimeException) {
            ""
        }
        if (!mime.startsWith("audio/") && mime != "application/ogg") return null

        val queriedName = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: RuntimeException) {
            null
        }
        val fileName = queriedName ?: uri.lastPathSegment.orEmpty()
        val displayName = fileName.substringBeforeLast('.', fileName).ifBlank { "Audio" }

        return AudioAsset(
            displayName = displayName,
            uri = uri.toString(),
            mimeType = mime,
            durationMs = durationOf(context, uri),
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
}
