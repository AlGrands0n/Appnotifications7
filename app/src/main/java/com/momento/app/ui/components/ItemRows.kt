package com.momento.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.momento.app.R
import com.momento.app.domain.DayEntry
import com.momento.app.domain.ItemState
import com.momento.app.domain.ReminderItem
import com.momento.app.ui.format.Fmt
import java.util.Locale

/**
 * A reminder row for list-style screens, derived from a [ReminderItem].
 * [onLongClick] and [selected] are used by the list screens for bulk selection; other callers leave them out.
 */
@Composable
fun ItemRow(
    item: ReminderItem,
    locale: Locale,
    onOpen: () -> Unit,
    onComplete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val active = item.active
    val base = when {
        active != null -> Fmt.occurrence(active, locale)
        item.state == ItemState.PAUSED -> stringResource(R.string.state_paused)
        else -> stringResource(R.string.state_done)
    }
    val suffix = if (item.state == ItemState.OVERDUE || item.state == ItemState.PAUSED) {
        stateLabelRes(item.state)?.let { " · " + stringResource(it) }.orEmpty()
    } else {
        ""
    }
    ReminderRow(
        reminder = item.reminder,
        whenText = base + suffix,
        state = item.state,
        done = item.state == ItemState.DONE,
        onClick = onOpen,
        onToggle = onComplete,
        trailing = trailing,
        selected = selected,
        onLongClick = onLongClick,
        countdownTo = active
            ?.takeIf { item.state == ItemState.PENDING && !item.reminder.isAllDay }
            ?.instant,
    )
}

/** A reminder row for a concrete day occurrence (dashboard "today" and calendar day lists). */
@Composable
fun EntryRow(
    entry: DayEntry,
    locale: Locale,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val time = if (entry.reminder.isAllDay) {
        stringResource(R.string.common_all_day)
    } else {
        Fmt.time(entry.occurrence.at.toLocalTime(), locale)
    }
    ReminderRow(
        reminder = entry.reminder,
        whenText = time,
        state = if (entry.done) ItemState.DONE else ItemState.PENDING,
        done = entry.done,
        onClick = onOpen,
        onToggle = onToggle,
        countdownTo = if (!entry.done && !entry.reminder.isAllDay) entry.occurrence.instant else null,
    )
}
