package ua.loe.outages.widget

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.glance.appwidget.updateAll
import ua.loe.outages.MainActivity
import ua.loe.outages.R
import ua.loe.outages.data.model.SavedAddress

object Widgets {
    /** Redraws every home-screen widget kind. */
    suspend fun updateAll(context: Context) {
        OutageWidget().updateAll(context)
        StatusWidget().updateAll(context)
    }
}

/** Long-press launcher shortcuts: one per saved address (in list order). */
object AppShortcuts {
    private const val MAX = 4

    fun update(context: Context, addresses: List<SavedAddress>) {
        val limit = minOf(MAX, ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
        val shortcuts = addresses.take(limit).mapIndexed { rank, a ->
            ShortcutInfoCompat.Builder(context, "address_${a.id}")
                .setShortLabel(a.label.take(25))
                .setLongLabel(a.label)
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_address))
                .setIntent(
                    Intent(context, MainActivity::class.java)
                        .setAction(Intent.ACTION_VIEW)
                        .putExtra(MainActivity.EXTRA_ADDRESS_ID, a.id),
                )
                .setRank(rank)
                .build()
        }
        // Launchers may rate-limit shortcut updates; a missed update is harmless.
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}
