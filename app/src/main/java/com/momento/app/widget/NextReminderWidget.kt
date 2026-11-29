package com.momento.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.momento.app.MomentoApp
import com.momento.app.R
import com.momento.app.domain.Planner
import com.momento.app.ui.format.Fmt
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home-screen widget showing the next upcoming reminder. Tapping it opens that reminder. */
class NextReminderWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val container = (context.applicationContext as MomentoApp).container
        val result = goAsync()
        container.appScope.launch {
            try {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val items = Planner.items(
                    container.repository.reminders.first(),
                    container.repository.completions.first(),
                    container.repository.exclusions.first(),
                    now,
                    zone,
                )
                val next = Planner.dashboard(items, now, zone).nextUp
                val active = next?.active
                appWidgetIds.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_next)
                    if (next == null || active == null) {
                        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_next_none))
                        views.setTextViewText(R.id.widget_time, "")
                        views.setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openReminder(context, -1L))
                    } else {
                        views.setTextViewText(R.id.widget_title, next.reminder.title)
                        views.setTextViewText(R.id.widget_time, Fmt.occurrence(active, Locale.getDefault()))
                        views.setOnClickPendingIntent(R.id.widget_root, WidgetIntents.openReminder(context, next.reminder.id))
                    }
                    appWidgetManager.updateAppWidget(id, views)
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        /** Asks every placed copy of this widget to redraw. Called when reminder data changes. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, NextReminderWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, NextReminderWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
