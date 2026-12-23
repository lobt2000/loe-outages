package ua.loe.outages.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.first
import ua.loe.outages.MainActivity
import ua.loe.outages.R
import ua.loe.outages.data.model.AppCache
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.domain.formatTime

/** 1×1 widget: a coloured dot and the time of the next change for the first address. */
class StatusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = AppDataStore(context)
        val initial = store.cacheFlow.first()
        val repo = ScheduleRepository(store = store)
        provideContent {
            val cache by store.cacheFlow.collectAsState(initial)
            GlanceTheme(colors = WidgetTheme.colorProviders(cache.widgetTheme)) {
                StatusContent(context, cache, repo)
            }
        }
    }
}

@Composable
private fun StatusContent(context: Context, cache: AppCache, repo: ScheduleRepository) {
    val colors = GlanceTheme.colors
    val statusColors = WidgetTheme.statusProviders(cache.widgetTheme)
    val addr = cache.addresses.firstOrNull()
    val groupStatus = addr?.let { repo.scheduleForDate(cache, KyivTime.today())?.statusOf(it.group) }
    val power = PowerStatus.evaluate(groupStatus)

    val (dotColor: ColorProvider, time: String) = when {
        addr == null -> colors.onSurfaceVariant to "+"
        power is PowerNow.OffUntil -> statusColors.powerOff to (power.until?.let(::formatTime) ?: "24:00")
        power is PowerNow.OnUntil -> statusColors.powerOn to (power.until?.let(::formatTime) ?: "—")
        power is PowerNow.AllDayOn -> statusColors.powerOn to context.getString(R.string.status_widget_all_day)
        else -> colors.onSurfaceVariant to "—"
    }
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (addr != null) putExtra(MainActivity.EXTRA_ADDRESS_ID, addr.id)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.widgetBackground)
            .padding(4.dp)
            .clickable(actionStartActivity(intent)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("●", style = TextStyle(color = dotColor, fontSize = 22.sp, textAlign = TextAlign.Center))
        Text(
            time,
            style = TextStyle(color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            maxLines = 1,
        )
        if (addr?.group != null) {
            Text(
                addr.group,
                style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}

class StatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatusWidget()
}
