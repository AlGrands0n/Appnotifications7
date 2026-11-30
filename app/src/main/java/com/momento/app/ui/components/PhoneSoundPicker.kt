package com.momento.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Carries the result of the phone's file picker back to the screen that opened it.
 * MainActivity forwards every activity result with [REQUEST_CODE] to [deliver].
 */
object PhoneSoundPicker {
    /** The platform only accepts request codes that fit in 16 bits. This one does. */
    const val REQUEST_CODE = 23063

    /** The screen waiting for a picked file. It is replaced each time the picker opens. */
    private var waiting: ((resultCode: Int, data: Intent?) -> Unit)? = null

    fun waitFor(handler: (resultCode: Int, data: Intent?) -> Unit) {
        waiting = handler
    }

    fun deliver(resultCode: Int, data: Intent?) {
        val handler = waiting ?: return
        waiting = null
        handler(resultCode, data)
    }
}

/**
 * Returns a function that opens the phone's file picker for one sound.
 * [onPicked] receives the address of the chosen file. [onFailed] receives the reason
 * when the picker cannot open at all, such as on a phone with no file app.
 */
@Composable
fun rememberPhoneSoundPicker(onPicked: (Uri) -> Unit, onFailed: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnFailed by rememberUpdatedState(onFailed)
    return remember(context) {
        {
            PhoneSoundPicker.waitFor { resultCode, data ->
                val uri = data?.data
                if (resultCode == Activity.RESULT_OK && uri != null) currentOnPicked(uri)
            }
            startPicker(context, currentOnFailed)
        }
    }
}

@Suppress("DEPRECATION")
private fun startPicker(context: Context, onFailed: (String) -> Unit) {
    val activity = context.findActivity()
    if (activity == null) {
        onFailed("no screen to open the picker from")
        return
    }
    val documents = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("audio/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        activity.startActivityForResult(documents, PhoneSoundPicker.REQUEST_CODE)
    } catch (primary: RuntimeException) {
        // Some phones have no document app. The plain "choose a file" picker is tried before giving up.
        val plain = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("audio/*")
        try {
            activity.startActivityForResult(plain, PhoneSoundPicker.REQUEST_CODE)
        } catch (fallback: RuntimeException) {
            onFailed(describe(primary))
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun describe(error: Throwable): String =
    error.javaClass.simpleName + (error.message?.let { ": $it" } ?: "")
