package ua.loe.outages.work

import android.content.Context
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.widget.AppShortcuts
import ua.loe.outages.widget.Widgets

/** Everything derived from the cache that must follow it: widgets, their redraw tick, shortcuts, alarms. */
object LocalChanges {
    suspend fun apply(context: Context) {
        val app = context.applicationContext
        val store = AppDataStore(app)
        Widgets.updateAll(app)
        WidgetTickScheduler.scheduleNext(app, store)
        AppShortcuts.update(app, store.readOnce().addresses)
        OutageReminderScheduler.rescheduleAll(app)
    }
}
