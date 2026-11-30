package com.momento.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momento.app.settings.LocaleHelper
import com.momento.app.settings.ThemeMode
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.PhoneSoundPicker
import com.momento.app.ui.navigation.AppRoot
import com.momento.app.ui.theme.MomentoTheme

/** FragmentActivity so that BiometricPrompt can attach to it. */
class MainActivity : FragmentActivity() {

    /** A reminder id to open, set from a notification tap; -1 when there is none. */
    private var pendingReminderId by mutableStateOf(-1L)

    /** True when a home-screen widget asked for the quick-add screen. */
    private var pendingQuickAdd by mutableStateOf(false)

    /** The same instance that `viewModel()` returns inside the composition. */
    private val appViewModel: MomentoViewModel
        get() = ViewModelProvider(this)[MomentoViewModel::class.java]

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Read the launch intent only on a fresh start, so a rotation does not reopen the same reminder.
        if (savedInstanceState == null) readIntent(intent)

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
                    openQuickAdd = pendingQuickAdd,
                    onQuickAddHandled = { pendingQuickAdd = false },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app locks it when a PIN is set. A rotation also stops the activity, so skip that case.
        if (!isChangingConfigurations) appViewModel.lockIfPinSet()
    }

    /** Passes the sound file picked from the phone back to the editor that asked for it. */
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PhoneSoundPicker.REQUEST_CODE) PhoneSoundPicker.deliver(resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        pendingReminderId = readReminderId(intent)
        pendingQuickAdd = intent?.getBooleanExtra(EXTRA_OPEN_QUICK_ADD, false) == true
    }

    companion object {
        const val EXTRA_OPEN_REMINDER_ID = "com.momento.app.extra.OPEN_REMINDER_ID"
        const val EXTRA_OPEN_QUICK_ADD = "com.momento.app.extra.OPEN_QUICK_ADD"

        private fun readReminderId(intent: Intent?): Long =
            intent?.getLongExtra(EXTRA_OPEN_REMINDER_ID, -1L) ?: -1L
    }
}
