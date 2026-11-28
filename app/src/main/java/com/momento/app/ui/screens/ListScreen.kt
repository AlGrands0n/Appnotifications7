@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.domain.ItemState
import com.momento.app.domain.Priority
import com.momento.app.domain.ReminderItem
import com.momento.app.domain.ReminderStatus
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.EmptyState
import com.momento.app.ui.components.ItemRow
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.categoryName
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.navigation.ListKind
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun ListScreen(
    vm: MomentoViewModel,
    kind: ListKind,
    categoryId: Long,
    onMenu: () -> Unit,
    onOpenReminder: (Long) -> Unit,
    onCreate: () -> Unit,
) {
    val snapshot by vm.snapshot.collectAsState()
    val categories by vm.categories.collectAsState()
    val locale = currentLocale()
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Long?>(null) }
    val snackbar = remember { SnackbarHostState() }

    val today: LocalDate = snapshot.now.atZone(ZoneId.systemDefault()).toLocalDate()
    val visible = filterItems(snapshot.items, kind, categoryId, query, today)
    val recycle = kind == ListKind.TRASH || kind == ListKind.ARCHIVE
    val title = if (kind == ListKind.CATEGORY) {
        categories.firstOrNull { it.id == categoryId }?.let { categoryName(it) }
            ?: stringResource(kind.titleRes)
    } else {
        stringResource(kind.titleRes)
    }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = title,
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
            )
        },
        floatingActionButton = {
            if (!recycle) {
                FloatingActionButton(onClick = onCreate) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_quick_add))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text(stringResource(R.string.list_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            )

            if (visible.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.list_empty_title),
                    body = stringResource(R.string.list_empty_body),
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = { it.reminder.id }) { item ->
                        val id = item.reminder.id
                        if (recycle) {
                            ItemRow(
                                item = item,
                                locale = locale,
                                onOpen = { onOpenReminder(id) },
                                onComplete = null,
                                trailing = {
                                    RecycleActions(
                                        canRestore = true,
                                        onRestore = {
                                            vm.setStatus(id, ReminderStatus.ACTIVE)
                                        },
                                        onDeleteForever = if (kind == ListKind.TRASH) {
                                            { pendingDelete = id }
                                        } else {
                                            null
                                        },
                                    )
                                },
                            )
                        } else {
                            val completeAction: (() -> Unit)? = item.active?.let { active ->
                                { vm.complete(id, active.epochDay) }
                            }
                            ItemRow(
                                item = item,
                                locale = locale,
                                onOpen = { onOpenReminder(id) },
                                onComplete = completeAction,
                            )
                        }
                    }
                }
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.confirm_forever_title)) },
            text = { Text(stringResource(R.string.confirm_forever_body)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteForever(toDelete)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.action_delete_forever))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun RecycleActions(
    canRestore: Boolean,
    onRestore: () -> Unit,
    onDeleteForever: (() -> Unit)?,
) {
    Row {
        if (canRestore) {
            IconButton(onClick = onRestore) {
                Icon(Icons.Filled.Restore, contentDescription = stringResource(R.string.action_restore))
            }
        }
        if (onDeleteForever != null) {
            IconButton(onClick = onDeleteForever) {
                Icon(Icons.Filled.DeleteForever, contentDescription = stringResource(R.string.action_delete_forever))
            }
        }
    }
}

/** Pure filter used by the list screens; kept free of Compose so it can be reasoned about and tested. */
fun filterItems(
    items: List<ReminderItem>,
    kind: ListKind,
    categoryId: Long,
    query: String,
    today: LocalDate,
): List<ReminderItem> {
    val active = items.filter { it.reminder.status == ReminderStatus.ACTIVE }
    val base = when (kind) {
        ListKind.ALL -> active
        ListKind.TODAY -> active.filter { it.active?.day == today }
        ListKind.UPCOMING -> active.filter { it.state == ItemState.PENDING }
        ListKind.OVERDUE -> active.filter { it.state == ItemState.OVERDUE }
        ListKind.COMPLETED -> active.filter { it.completedDays.isNotEmpty() }
        ListKind.FAVORITES -> active.filter { it.reminder.isFavorite }
        ListKind.IMPORTANT -> active.filter { it.reminder.priority >= Priority.HIGH }
        ListKind.RECURRING -> active.filter { it.reminder.recurrence.isRepeating }
        ListKind.ARCHIVE -> items.filter { it.reminder.status == ReminderStatus.ARCHIVED }
        ListKind.TRASH -> items.filter { it.reminder.status == ReminderStatus.DELETED }
        ListKind.CATEGORY -> active.filter { it.reminder.categoryId == categoryId }
    }
    val needle = query.trim().lowercase()
    val searched = if (needle.isEmpty()) {
        base
    } else {
        base.filter {
            it.reminder.title.lowercase().contains(needle) ||
                it.reminder.description.lowercase().contains(needle) ||
                it.reminder.notes.lowercase().contains(needle)
        }
    }
    return searched.sortedWith(
        compareBy<ReminderItem>(
            { it.active == null },
            { it.active?.instant },
            { it.reminder.title },
        ),
    )
}
