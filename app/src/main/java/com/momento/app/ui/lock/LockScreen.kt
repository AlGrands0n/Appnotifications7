package com.momento.app.ui.lock

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.momento.app.R
import com.momento.app.domain.PinHasher
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.theme.DeepBlue
import com.momento.app.ui.theme.MidnightNavy
import com.momento.app.ui.theme.Turquoise
import com.momento.app.ui.theme.TurquoiseSoft
import kotlinx.coroutines.launch

/**
 * Covers the app until the PIN (or the fingerprint or face, when enabled) is accepted.
 * Only shown when a PIN is set.
 */
@Composable
fun LockScreen(
    vm: MomentoViewModel,
    biometricEnabled: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findFragmentActivity() }
    val canUseBiometric = biometricEnabled && activity != null &&
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    val biometricTitle = stringResource(R.string.lock_biometric_title)
    val biometricCancel = stringResource(R.string.action_cancel)

    fun showBiometric() {
        val host = activity ?: return
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                vm.unlock()
            }
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(biometricTitle)
            .setNegativeButtonText(biometricCancel)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        BiometricPrompt(host, ContextCompat.getMainExecutor(context), callback).authenticate(info)
    }

    LaunchedEffect(canUseBiometric) {
        if (canUseBiometric) showBiometric()
    }

    fun submit() {
        scope.launch {
            if (vm.verifyPin(entered)) {
                vm.unlock()
            } else {
                wrong = true
                entered = ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, DeepBlue)))
            .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Turquoise, modifier = Modifier.size(56.dp))
            Text(
                text = stringResource(R.string.lock_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = stringResource(R.string.lock_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TurquoiseSoft,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(PinHasher.MAX_LENGTH) { index ->
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(
                                color = if (index < entered.length) Turquoise else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape,
                            ),
                    )
                }
            }
            if (wrong) {
                Text(
                    text = stringResource(R.string.pin_wrong),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFF6B6B),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
            rows.forEach { digits ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    digits.forEach { digit -> KeyDigit(digit) { if (entered.length < PinHasher.MAX_LENGTH) { entered += digit; wrong = false } } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canUseBiometric) {
                    IconButton(onClick = { showBiometric() }, modifier = Modifier.size(72.dp)) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = stringResource(R.string.lock_biometric_action), tint = TurquoiseSoft)
                    }
                } else {
                    Spacer(Modifier.size(72.dp))
                }
                KeyDigit("0") { if (entered.length < PinHasher.MAX_LENGTH) { entered += "0"; wrong = false } }
                IconButton(onClick = { entered = entered.dropLast(1) }, modifier = Modifier.size(72.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = stringResource(R.string.lock_delete), tint = TurquoiseSoft)
                }
            }
            IconButton(
                onClick = { submit() },
                enabled = entered.length >= PinHasher.MIN_LENGTH,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.lock_submit), tint = Turquoise)
            }
        }
    }
}

@Composable
private fun KeyDigit(digit: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .background(Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = digit, style = MaterialTheme.typography.headlineSmall, color = Color.White)
    }
}

/** The activity hosting this composition, needed by BiometricPrompt. Null when there is none. */
private fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}
