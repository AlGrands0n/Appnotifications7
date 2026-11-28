package com.momento.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momento.app.settings.LocaleHelper
import com.momento.app.settings.ThemeMode
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.navigation.AppRoot
import com.momento.app.ui.theme.MomentoTheme

class MainActivity : ComponentActivity() {

    /** A reminder id to open, set from a notification tap; -1 when there is none. */
    private var pendingReminderId by mutableStateOf(-1L)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingReminderId = readReminderId(intent)

        setContent {
            val vm: MomentoViewModel = viewModel()
            val prefs by vm.settings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefs.theme) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MomentoTheme(darkTheme = darkTheme) {
                AppRoot(
                    vm = vm,
                    openReminderId = pendingReminderId,
                    onOpenHandled = { pendingReminderId = -1L },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingReminderId = readReminderId(intent)
    }

    companion object {
        const val EXTRA_OPEN_REMINDER_ID = "com.momento.app.extra.OPEN_REMINDER_ID"

        private fun readReminderId(intent: Intent?): Long =
            intent?.getLongExtra(EXTRA_OPEN_REMINDER_ID, -1L) ?: -1L
    }
}
