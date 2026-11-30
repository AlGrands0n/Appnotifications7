@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.domain.Category
import com.momento.app.domain.NaturalLanguage
import com.momento.app.domain.ParsedReminder
import com.momento.app.domain.Palette
import com.momento.app.domain.Reminder
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.ClockPickerDialog
import com.momento.app.ui.components.DayPickerDialog
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.components.uses24Hour
import com.momento.app.ui.format.Fmt
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

/**
 * Creates a reminder from one sentence, typed or spoken. The reading is shown
 * for confirmation and every field can be corrected before anything is saved.
 */
@Composable
fun QuickAddScreen(
    vm: MomentoViewModel,
    onBack: () -> Unit,
) {
    val categories by vm.categories.collectAsState()
    val locale = currentLocale()
    val context = LocalContext.current
    val is24 = uses24Hour(context)
    val speechPrompt = stringResource(R.string.quick_add_speech_prompt)
    val canListen = remember { speechAvailable(context) }

    var input by rememberSaveable { mutableStateOf("") }
    var reading by remember { mutableStateOf<ParsedReminder?>(null) }
    var unreadable by remember { mutableStateOf(false) }
    var speechFailed by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            input = spoken
            reading = null
            unreadable = false
        }
    }

    fun readInput() {
        val parsed = NaturalLanguage.parse(input.trim(), LocalDateTime.now())
        reading = parsed
        unreadable = parsed == null
    }

    fun startListening(language: Locale) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PROMPT, speechPrompt)
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            speechFailed = true
        }
    }

    val defaultCategoryId = categories.firstOrNull { it.nameKey == "personal" }?.id
        ?: categories.firstOrNull()?.id

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.quick_add_title),
                navIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navDescription = stringResource(R.string.action_back),
                onNav = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_add_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    reading = null
                    unreadable = false
                },
                label = { Text(stringResource(R.string.quick_add_hint)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { readInput() }),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canListen) {
                    OutlinedButton(
                        onClick = { startListening(Locale.forLanguageTag(locale.language)) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.quick_add_speak))
                    }
                }
                Button(
                    onClick = { readInput() },
                    enabled = input.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.quick_add_read))
                }
            }

            Text(
                text = stringResource(R.string.quick_add_examples),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (unreadable) {
                Text(
                    text = stringResource(R.string.quick_add_unreadable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (speechFailed) {
                Text(
                    text = stringResource(R.string.quick_add_speech_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            reading?.let { parsed ->
                key(parsed) {
                    ReadingCard(
                        parsed = parsed,
                        locale = locale,
                        is24Hour = is24,
                        categoryId = defaultCategoryId,
                        onEditText = { reading = null },
                        onSave = { reminder -> vm.saveReminder(reminder, onBack) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingCard(
    parsed: ParsedReminder,
    locale: Locale,
    is24Hour: Boolean,
    categoryId: Long?,
    onEditText: () -> Unit,
    onSave: (Reminder) -> Unit,
) {
    var title by remember { mutableStateOf(parsed.title) }
    var date by remember { mutableStateOf(parsed.startDate) }
    var time by remember { mutableStateOf(parsed.time) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.secondaryContainer),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.quick_add_confirm_title),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSecondaryContainer,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.editor_title_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.weight(1f)) {
                    Text(Fmt.dayLong(date, locale))
                }
                OutlinedButton(onClick = { showTime = true }, modifier = Modifier.weight(1f)) {
                    Text(Fmt.time(time, locale))
                }
            }

            Text(
                text = stringResource(R.string.quick_add_repeat, repeatLabel(parsed.recurrence)),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSecondaryContainer,
            )
            if (!parsed.hasExplicitDate) {
                Text(
                    text = stringResource(R.string.quick_add_default_date),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSecondaryContainer,
                )
            }
            if (!parsed.hasExplicitTime) {
                Text(
                    text = stringResource(
                        R.string.quick_add_default_time,
                        Fmt.time(LocalTime.of(NaturalLanguage.DEFAULT_HOUR, 0), locale),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSecondaryContainer,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                TextButton(onClick = onEditText) { Text(stringResource(R.string.quick_add_edit_text)) }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        val id = categoryId ?: return@Button
                        onSave(
                            Reminder(
                                title = title.trim(),
                                categoryId = id,
                                colorArgb = Palette.colors[0],
                                startDate = date,
                                time = time,
                                recurrence = parsed.recurrence,
                                alertOffsetsMinutes = listOf(0),
                            ),
                        )
                    },
                    enabled = title.isNotBlank() && categoryId != null,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDate) {
        DayPickerDialog(
            initial = date,
            onConfirm = {
                date = it
                showDate = false
            },
            onDismiss = { showDate = false },
        )
    }
    if (showTime) {
        ClockPickerDialog(
            initial = time,
            is24Hour = is24Hour,
            onConfirm = {
                time = it
                showTime = false
            },
            onDismiss = { showTime = false },
        )
    }
}

/** Whether the device has a speech recognizer activity that can answer the intent. */
private fun speechAvailable(context: Context): Boolean =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
