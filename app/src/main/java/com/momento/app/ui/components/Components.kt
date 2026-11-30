@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.momento.app.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.momento.app.R
import com.momento.app.alarm.Permissions
import com.momento.app.domain.Category
import com.momento.app.domain.Palette
import com.momento.app.domain.Priority
import com.momento.app.domain.Reminder
import com.momento.app.domain.ItemState
import com.momento.app.ui.format.Fmt
import java.time.Instant
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()

@Composable
fun MomentoTopBar(
    title: String,
    navIcon: ImageVector,
    navDescription: String,
    onNav: () -> Unit,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
            IconButton(onClick = onNav) {
                Icon(navIcon, contentDescription = navDescription)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            actionIconContentColor = MaterialTheme.colorScheme.onBackground,
        ),
    )
}

@Composable
fun LiveClock(style: TextStyle, color: Color) {
    val locale = currentLocale()
    val now by produceState(initialValue = LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1_000L)
        }
    }
    Text(text = Fmt.clock(now, locale), style = style, color = color)
}

@Composable
fun ReminderRow(
    reminder: Reminder,
    whenText: String,
    state: ItemState,
    done: Boolean,
    onClick: () -> Unit,
    onToggle: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    countdownTo: Instant? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val statusColor = when (state) {
        ItemState.OVERDUE -> scheme.error
        ItemState.DONE -> scheme.secondary
        else -> scheme.onSurfaceVariant
    }
    // A long press is only attached when the caller supports selection, so plain lists keep their old behaviour.
    val gesture = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Card(
        modifier = Modifier.fillMaxWidth().then(gesture),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) scheme.secondaryContainer else scheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = if (selected) BorderStroke(2.dp, scheme.primary) else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(Color(reminder.colorArgb)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (done) scheme.onSurfaceVariant else scheme.onSurface,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (reminder.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(R.string.favorite_label),
                            tint = com.momento.app.ui.theme.Amber,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (reminder.priority >= Priority.HIGH) {
                        Spacer(Modifier.width(6.dp))
                        PriorityBadge(reminder.priority)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = whenText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (countdownTo != null) {
                    CountdownText(
                        target = countdownTo,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (trailing != null) {
                trailing()
            } else if (onToggle != null) {
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = stringResource(if (done) R.string.action_undo else R.string.action_complete),
                        tint = if (done) scheme.secondary else scheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
fun PriorityBadge(priority: Priority) {
    val color = priorityColor(priority)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = stringResource(priorityLabelRes(priority)),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 8.dp),
    )
}

@Composable
fun ColorPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Palette.colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(
                        width = if (color == selected) 3.dp else 0.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                    )
                    .clickable { onSelect(color) },
            )
        }
    }
}

/** Display label for a category, using the localized string for default categories. */
@Composable
fun categoryName(category: Category): String {
    val res = category.nameKey?.let { categoryKeyRes(it) }
    return if (res != null) stringResource(res) else category.name
}

fun categoryKeyRes(key: String): Int? = when (key) {
    "personal" -> R.string.cat_personal
    "work" -> R.string.cat_work
    "study" -> R.string.cat_study
    "important_events" -> R.string.cat_important_events
    "meetings" -> R.string.cat_meetings
    "health" -> R.string.cat_health
    "family" -> R.string.cat_family
    "shopping" -> R.string.cat_shopping
    "bills" -> R.string.cat_bills
    "travel" -> R.string.cat_travel
    else -> null
}

fun priorityLabelRes(priority: Priority): Int = when (priority) {
    Priority.LOW -> R.string.priority_low
    Priority.NORMAL -> R.string.priority_normal
    Priority.HIGH -> R.string.priority_high
    Priority.URGENT -> R.string.priority_urgent
}

fun priorityColor(priority: Priority): Color = when (priority) {
    Priority.LOW -> Color(0xFF8D99AE)
    Priority.NORMAL -> Color(0xFF1F6FEB)
    Priority.HIGH -> com.momento.app.ui.theme.Amber
    Priority.URGENT -> com.momento.app.ui.theme.Coral
}

fun stateLabelRes(state: ItemState): Int? = when (state) {
    ItemState.PENDING -> R.string.state_pending
    ItemState.OVERDUE -> R.string.state_overdue
    ItemState.DONE -> R.string.state_done
    ItemState.PAUSED -> R.string.state_paused
    ItemState.INACTIVE -> null
}

data class PermissionSnapshot(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val battery: Boolean,
    val fullScreen: Boolean,
) {
    val essentialsGranted: Boolean get() = notifications && exactAlarms
}

/** Re-reads permission state whenever the screen resumes (e.g. after returning from system settings). */
@Composable
fun rememberPermissionSnapshot(): PermissionSnapshot {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf(readPermissions(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = readPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return snapshot
}

private fun readPermissions(context: Context): PermissionSnapshot = PermissionSnapshot(
    notifications = Permissions.notificationsGranted(context),
    exactAlarms = Permissions.exactAlarmsAllowed(context),
    battery = Permissions.batteryUnrestricted(context),
    fullScreen = Permissions.fullScreenAllowed(context),
)
