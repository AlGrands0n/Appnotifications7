package com.momento.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.momento.app.MomentoApp
import com.momento.app.domain.DailySummaries
import com.momento.app.domain.Planner
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Posts the daily summary, then schedules the next one. Does nothing when the summary is off. */
class DailySummaryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DailySummaryScheduler.ACTION) return
        val container = (context.applicationContext as MomentoApp).container
        val result = goAsync()
        container.appScope.launch {
            try {
                val prefs = container.settings.current()
                if (prefs.dailySummaryEnabled) {
                    val zone = ZoneId.systemDefault()
                    val now = Instant.now()
                    val items = Planner.items(
                        container.repository.reminders.first(),
                        container.repository.completions.first(),
                        container.repository.exclusions.first(),
                        now,
                        zone,
                    )
                    val summary = DailySummaries.forDay(items, now.atZone(zone).toLocalDate(), now, zone)
                    Notifier(context).showDailySummary(summary)
                }
                container.dailySummary.sync(prefs)
            } finally {
                result.finish()
            }
        }
    }
}
