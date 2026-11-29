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
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.domain.Statistics
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.MomentoTopBar
import java.time.LocalDate
import java.time.ZoneId

private enum class StatsRange { LAST_7, LAST_30, THIS_MONTH }

/** Inclusive bounds for each range. Every range ends today, so future days never affect the percentage. */
private fun StatsRange.bounds(today: LocalDate): Pair<LocalDate, LocalDate> = when (this) {
    StatsRange.LAST_7 -> today.minusDays(6) to today
    StatsRange.LAST_30 -> today.minusDays(29) to today
    StatsRange.THIS_MONTH -> today.withDayOfMonth(1) to today
}

@Composable
fun StatisticsScreen(vm: MomentoViewModel, onMenu: () -> Unit) {
    val snapshot by vm.snapshot.collectAsState()
    var range by remember { mutableStateOf(StatsRange.LAST_7) }
    val today = LocalDate.now()
    val (from, to) = range.bounds(today)

    val stats = remember(snapshot, range, today) {
        Statistics.compute(
            reminders = snapshot.reminders,
            completions = snapshot.completions,
            exclusions = snapshot.exclusions,
            from = from,
            to = to,
            today = today,
            zone = ZoneId.systemDefault(),
        )
    }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.nav_statistics),
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = range == StatsRange.LAST_7,
                        onClick = { range = StatsRange.LAST_7 },
                        label = { Text(stringResource(R.string.stats_range_7)) },
                    )
                    FilterChip(
                        selected = range == StatsRange.LAST_30,
                        onClick = { range = StatsRange.LAST_30 },
                        label = { Text(stringResource(R.string.stats_range_30)) },
                    )
                    FilterChip(
                        selected = range == StatsRange.THIS_MONTH,
                        onClick = { range = StatsRange.THIS_MONTH },
                        label = { Text(stringResource(R.string.stats_range_month)) },
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_completion),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.stats_percent_value, stats.completionPercent),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { stats.completionPercent / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatTile(
                        label = stringResource(R.string.stats_scheduled),
                        value = stats.scheduled,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.stats_completed),
                        value = stats.completed,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = stringResource(R.string.stats_missed),
                        value = stats.missed,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.stats_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
