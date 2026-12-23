package ua.loe.outages.ui.text

import android.content.Context
import ua.loe.outages.R
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.formatTime

/** Localized one-line status, shared by the app screens and both widgets. */
fun powerHeadline(context: Context, now: PowerNow): String = when (now) {
    is PowerNow.AllDayOn -> context.getString(R.string.status_all_day_on)
    is PowerNow.OnUntil -> now.until?.let { context.getString(R.string.status_on_until, formatTime(it)) }
        ?: context.getString(R.string.status_on)
    is PowerNow.OffUntil -> context.getString(R.string.status_off_until, now.until?.let(::formatTime) ?: "24:00")
    is PowerNow.Unknown -> context.getString(R.string.status_unknown)
    PowerNow.NotInSchedule -> context.getString(R.string.status_not_in_schedule)
}
