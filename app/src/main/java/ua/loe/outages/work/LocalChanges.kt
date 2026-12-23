package ua.loe.outages.work

import android.content.Context
import androidx.glance.appwidget.updateAll
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.widget.OutageWidget

/** Everything derived from the cache that must follow it: widget, its next redraw tick, and reminders. */
object LocalChanges {
    suspend fun apply(context: Context) {
        val app = context.applicationContext
        OutageWidget().updateAll(app)
        WidgetTickScheduler.scheduleNext(app, AppDataStore(app))
        OutageReminderScheduler.rescheduleAll(app)
    }
}
