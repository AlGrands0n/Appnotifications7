package com.momento.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.momento.app.R
import com.momento.app.domain.PinHasher
import com.momento.app.ui.MomentoViewModel
import kotlinx.coroutines.launch

/** Sets a new PIN. When [changing] is true the current PIN must be entered first. */
@Composable
fun PinSetupDialog(
    vm: MomentoViewModel,
    changing: Boolean,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (changing) R.string.pin_change_title else R.string.pin_set_title)) },
        text = {
            Column {
                if (changing) {
                    PinField(current, stringResource(R.string.pin_current_label)) {
                        current = it
                        error = null
                    }
                }
                PinField(newPin, stringResource(R.string.pin_new_label)) {
                    newPin = it
                    error = null
                }
                PinField(confirm, stringResource(R.string.pin_confirm_label)) {
                    confirm = it
                    error = null
                }
                error?.let {
                    Text(
                        text = stringResource(it),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        val problem: Int? = when {
                            changing && !vm.verifyPin(current) -> R.string.pin_wrong
                            !PinHasher.isValidPin(newPin) -> R.string.pin_invalid
                            newPin != confirm -> R.string.pin_mismatch
                            else -> null
                        }
                        busy = false
                        if (problem == null) {
                            vm.setPin(newPin)
                            onDone()
                        } else {
                            error = problem
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Removes the PIN after the current one is entered. Biometric unlock is switched off too. */
@Composable
fun PinRemoveDialog(
    vm: MomentoViewModel,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_remove_title)) },
        text = {
            Column {
                Text(stringResource(R.string.pin_remove_body), style = MaterialTheme.typography.bodyMedium)
                PinField(current, stringResource(R.string.pin_current_label)) {
                    current = it
                    error = false
                }
                if (error) {
                    Text(
                        text = stringResource(R.string.pin_wrong),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    if (vm.verifyPin(current)) {
                        vm.clearPin()
                        onDone()
                    } else {
                        error = true
                    }
                }
            }) {
                Text(stringResource(R.string.pin_remove_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun PinField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.length <= PinHasher.MAX_LENGTH && next.all { it in '0'..'9' }) onChange(next)
        },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}
