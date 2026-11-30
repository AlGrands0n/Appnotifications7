@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.audio.AudioPlayback
import com.momento.app.data.AudioFiles
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.AudioCategory
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.EmptyState
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Imported alarm sounds. Files are referenced by content URI and never copied.
 * Each sound can be previewed, renamed, moved to a category, or removed. Removing a
 * sound also clears it from any reminder that used it.
 */
@Composable
fun AudioLibraryScreen(
    vm: MomentoViewModel,
    onMenu: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val assets by vm.audio.collectAsState()
    val settings by vm.settings.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val playback = remember { AudioPlayback(context) }
    var previewing by remember { mutableStateOf<Long?>(null) }
    var filter by remember { mutableStateOf<AudioCategory?>(null) }
    var renaming by remember { mutableStateOf<AudioAsset?>(null) }
    var categorizing by remember { mutableStateOf<AudioAsset?>(null) }
    var deleting by remember { mutableStateOf<AudioAsset?>(null) }

    val unsupportedMessage = stringResource(R.string.audio_unsupported)
    val duplicateMessage = stringResource(R.string.audio_duplicate)
    val importedMessage = stringResource(R.string.audio_imported)
    val missingMessage = stringResource(R.string.audio_missing)

    playback.onFinished = { previewing = null }
    DisposableEffect(Unit) {
        onDispose { playback.stop() }
    }

    // Adds one picked sound to the library. Used by both pickers below.
    fun importPicked(uri: Uri) {
        scope.launch {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // A provider can refuse to describe a file; that shows a message instead of closing the app.
            val asset = runCatching { withContext(Dispatchers.IO) { AudioFiles.describe(context, uri) } }.getOrNull()
            when {
                asset == null -> snackbar.showSnackbar(unsupportedMessage)
                vm.audio.value.any { it.uri == asset.uri } -> snackbar.showSnackbar(duplicateMessage)
                else -> {
                    vm.importAudio(asset)
                    snackbar.showSnackbar(importedMessage)
                }
            }
        }
    }

    // The document picker is tried first. Some phones cannot open it, so the generic picker is the fallback.
    val openPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importPicked(uri)
    }
    val fallbackPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) importPicked(uri)
    }
    val audioMimeTypes = arrayOf("audio/*", "application/ogg")

    fun togglePreview(asset: AudioAsset) {
        if (previewing == asset.id) {
            playback.stop()
            previewing = null
            return
        }
        val started = playback.play(
            uri = Uri.parse(asset.uri),
            volumePercent = settings.alarmVolumePercent,
            loop = false,
            fadeInSeconds = 0,
        )
        previewing = if (started) asset.id else null
        if (!started) scope.launch { snackbar.showSnackbar(missingMessage) }
    }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.nav_audio),
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                val openFailure = runCatching { openPicker.launch(audioMimeTypes) }.exceptionOrNull()
                if (openFailure != null) {
                    // Only a failure of both pickers is reported, with its name so it can be traced.
                    val fallbackFailure = runCatching { fallbackPicker.launch("audio/*") }.exceptionOrNull()
                    if (fallbackFailure != null) {
                        val reason = fallbackFailure.javaClass.simpleName
                        scope.launch { snackbar.showSnackbar(context.getString(R.string.audio_picker_failed, reason)) }
                    }
                }
            }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.audio_import))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text(stringResource(R.string.audio_all)) },
                )
                AudioCategory.values().forEach { category ->
                    FilterChip(
                        selected = filter == category,
                        onClick = { filter = category },
                        label = { Text(stringResource(audioCategoryRes(category))) },
                    )
                }
            }

            val visible = assets.filter { filter == null || it.category == filter }
            if (visible.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.MusicNote,
                    title = stringResource(R.string.audio_empty_title),
                    body = stringResource(R.string.audio_empty_body),
                    modifier = Modifier.weight(1f),
                )
            } else {
                val groups = visible.groupBy { it.category }.toSortedMap(compareBy<AudioCategory> { it.ordinal })
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    groups.forEach { (category, list) ->
                        item(key = "cat-${category.name}") {
                            SectionTitle(stringResource(audioCategoryRes(category)))
                        }
                        items(list, key = { it.id }) { asset ->
                            AudioRow(
                                asset = asset,
                                playing = previewing == asset.id,
                                onPreview = { togglePreview(asset) },
                                onRename = { renaming = asset },
                                onCategory = { categorizing = asset },
                                onDelete = { deleting = asset },
                            )
                        }
                    }
                }
            }
        }
    }

    renaming?.let { asset ->
        RenameDialog(
            current = asset.displayName,
            onConfirm = { name ->
                if (name.isNotBlank()) vm.renameAudio(asset.id, name)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }

    categorizing?.let { asset ->
        AlertDialog(
            onDismissRequest = { categorizing = null },
            title = { Text(stringResource(R.string.audio_category_title)) },
            text = {
                Column {
                    AudioCategory.values().forEach { category ->
                        TextButton(
                            onClick = {
                                vm.setAudioCategory(asset.id, category)
                                categorizing = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(audioCategoryRes(category)),
                                fontWeight = if (category == asset.category) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { categorizing = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    deleting?.let { asset ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.audio_delete_title)) },
            text = { Text(stringResource(R.string.audio_delete_body, asset.displayName)) },
            confirmButton = {
                TextButton(onClick = {
                    if (previewing == asset.id) {
                        playback.stop()
                        previewing = null
                    }
                    vm.deleteAudio(asset.id)
                    deleting = null
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun AudioRow(
    asset: AudioAsset,
    playing: Boolean,
    onPreview: () -> Unit,
    onRename: () -> Unit,
    onCategory: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreview) {
                Icon(
                    imageVector = if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (playing) R.string.audio_stop else R.string.audio_preview),
                    tint = scheme.primary,
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = asset.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = formatDuration(asset.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onCategory) {
                Text(stringResource(audioCategoryRes(asset.category)), style = MaterialTheme.typography.labelMedium)
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.audio_rename))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = scheme.error)
            }
        }
    }
}

@Composable
private fun RenameDialog(
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.audio_rename)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.audio_name_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Label for an audio category, shared with the sound picker in the editor. */
fun audioCategoryRes(category: AudioCategory): Int = when (category) {
    AudioCategory.CLASSICAL -> R.string.audio_cat_classical
    AudioCategory.RELAXING -> R.string.audio_cat_relaxing
    AudioCategory.NATURE -> R.string.audio_cat_nature
    AudioCategory.ELECTRONIC -> R.string.audio_cat_electronic
    AudioCategory.MOTIVATIONAL -> R.string.audio_cat_motivational
    AudioCategory.TRADITIONAL -> R.string.audio_cat_traditional
    AudioCategory.GENTLE -> R.string.audio_cat_gentle
    AudioCategory.CUSTOM -> R.string.audio_cat_custom
}

/** Minutes and seconds, such as 2:05. Digits are ASCII on purpose: this is a length, not a clock. */
fun formatDuration(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
