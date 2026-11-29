package com.momento.app.data

import android.content.Context
import android.net.Uri
import com.momento.app.domain.BackupCodec
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Reads and writes backup files through the system document picker. No storage permission is needed. */
object BackupFiles {

    private const val BUFFER_SIZE = 8 * 1024

    /** Reads the whole file as UTF-8. Files larger than [BackupCodec.MAX_BYTES] are refused while reading. */
    fun read(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("The file could not be opened.")
        input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (out.size() + read > BackupCodec.MAX_BYTES) {
                    throw IOException("The file is larger than the backup size limit.")
                }
                out.write(buffer, 0, read)
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }
    }

    /** Writes the text as UTF-8, replacing whatever the chosen file held before. */
    fun write(context: Context, uri: Uri, text: String) {
        val output = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("The file could not be created.")
        output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
