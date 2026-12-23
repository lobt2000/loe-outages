package ua.loe.outages.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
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
import ua.loe.outages.data.model.SavedAddress
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.repo.ScheduleRepository
import ua.loe.outages.data.store.AppDataStore
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.PowerNow
import ua.loe.outages.domain.PowerStatus
import ua.loe.outages.domain.formatInterval
import ua.loe.outages.domain.formatTime
import ua.loe.outages.ui.text.powerHeadline
import kotlin.math.min
import kotlin.math.roundToInt

class OutageWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = AppDataStore(context)
        val initial = store.cacheFlow.first()
        val repo = ScheduleRepository(store = store)
        provideContent {
            // Observe DataStore so updateAll() recomposes with fresh cache while a
            // Glance session is still alive (provideGlance itself is not restarted).
            val cache by store.cacheFlow.collectAsState(initial)
            val themeKey = cache.widgetTheme
            GlanceTheme(colors = WidgetTheme.colorProviders(themeKey)) {
                WidgetContent(context, cache, repo, themeKey)
            }
        }
    }
}

@Composable
private fun WidgetContent(
    context: Context,
    cache: AppCache,
    repo: ScheduleRepository,
    themeKey: String,
) {
    val size = LocalSize.current
    val dark = WidgetTheme.isDark(context, themeKey)
    val timeline = WidgetTheme.timelineColors(dark)

    // Size-only bump — system font scale already applies via sp.
    val sizeScale = min(size.width.value / 200f, size.height.value / 120f)
        .coerceIn(1f, 1.35f)

    val today = KyivTime.today()
    val days = repo.schedulesByDate(cache)
    val schedule = days[today]
    // Tomorrow's schedule is usually published in the evening; show it from 20:00.
    val tomorrow = if (KyivTime.now().hour >= TOMORROW_FROM_HOUR) days[today.plusDays(1)] else null
    val tall = size.height >= 140.dp
    val addresses = cache.addresses.take(if (tall) 4 else 1)
    val updated = schedule?.updatedAt?.toLocalTime()?.let(::formatTime)

    val stale = schedule == null || schedule.date != today
    val padH = 12.dp
    val padV = 14.dp

    val colors = GlanceTheme.colors
    val statusColors = WidgetTheme.statusProviders(themeKey)
    val green = statusColors.powerOn
    val red = statusColors.powerOff
    val on = colors.onSurface
    val muted = colors.onSurfaceVariant
    val bg = colors.widgetBackground

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bg)
            .padding(horizontal = padH, vertical = padV)
            .clickable(actionStartActivity(openAppIntent(context, addresses.firstOrNull()?.id))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            addresses.isEmpty() -> CenteredText(
                context.getString(R.string.widget_add_address),
                muted,
                scaled(13f, sizeScale),
            )
            stale && schedule == null -> CenteredText(
                context.getString(R.string.widget_no_data),
                statusColors.warning,
                scaled(13f, sizeScale),
            )
            else -> {
                if (stale) {
                    CenteredText(
                        context.getString(R.string.widget_stale, schedule?.date.toString()),
                        muted,
                        scaled(11f, sizeScale),
                    )
                    Spacer(GlanceModifier.height(4.dp))
                }
                addresses.forEachIndexed { index, addr ->
                    if (index > 0) Spacer(GlanceModifier.height(10.dp))
                    AddressBlock(
                        context = context,
                        addr = addr,
                        status = schedule?.statusOf(addr.group),
                        tomorrow = tomorrow?.let { tomorrowCaption(context, it.statusOf(addr.group)) },
                        updated = updated,
                        green = green,
                        red = red,
                        on = on,
                        muted = muted,
                        scale = sizeScale,
                        timeline = timeline,
                        showTimeline = size.width >= 150.dp && size.height >= 90.dp,
                        compact = size.height < 100.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddressBlock(
    context: Context,
    addr: SavedAddress,
    status: GroupStatus?,
    tomorrow: String?,
    updated: String?,
    green: ColorProvider,
    red: ColorProvider,
    on: ColorProvider,
    muted: ColorProvider,
    scale: Float,
    timeline: WidgetTheme.TimelinePalette,
    showTimeline: Boolean,
    compact: Boolean,
) {
    val evaluated = PowerStatus.evaluate(status)
    val color = if (evaluated is PowerNow.OffUntil) red else green
    val titleSize = if (compact) 12f else 13f
    val statusSize = if (compact) 16f else 15f
    val metaSize = 11f

    Column(
        // Each block opens its own address rather than always the first one.
        modifier = GlanceModifier
            .fillMaxWidth()
            .clickable(actionStartActivity(openAppIntent(context, addr.id))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CenteredText(
            "${addr.label} · ${addr.group ?: "—"}",
            if (compact) muted else on,
            scaled(titleSize, scale),
            if (compact) FontWeight.Normal else FontWeight.Medium,
        )
        if (!compact && updated != null) {
            Spacer(GlanceModifier.height(2.dp))
            CenteredText(context.getString(R.string.as_of, updated), muted, scaled(metaSize, scale))
        }
        if (showTimeline && addr.group != null && status !is GroupStatus.Unknown) {
            val bmpH = (52 * scale).roundToInt().coerceIn(48, 72)
            val bmp = TimelineBitmap.render(
                status = status,
                height = bmpH,
                onColor = timeline.on,
                offColor = timeline.off,
                nowColor = timeline.now,
                labelColor = timeline.label,
            )
            Image(
                provider = ImageProvider(bmp),
                contentDescription = context.getString(R.string.timeline_description),
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height((36f * scale).dp)
                    .padding(top = 6.dp, bottom = 4.dp),
            )
        }
        CenteredText(
            powerHeadline(context, evaluated),
            color,
            scaled(statusSize, scale),
            FontWeight.Bold,
        )
        intervalCaption(status)?.let {
            Spacer(GlanceModifier.height(2.dp))
            CenteredText(it, red, scaled(metaSize, scale))
        }
        if (!compact && tomorrow != null) {
            Spacer(GlanceModifier.height(2.dp))
            CenteredText(tomorrow, muted, scaled(metaSize, scale))
        }
        if (compact && updated != null) {
            Spacer(GlanceModifier.height(2.dp))
            CenteredText(context.getString(R.string.as_of, updated), muted, scaled(metaSize, scale))
        }
    }
}

@Composable
private fun CenteredText(
    text: String,
    color: ColorProvider,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(
        text = text,
        modifier = GlanceModifier.fillMaxWidth(),
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            textAlign = TextAlign.Center,
        ),
        maxLines = 1,
    )
}

private fun openAppIntent(context: Context, addressId: String?): Intent =
    Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (addressId != null) putExtra(MainActivity.EXTRA_ADDRESS_ID, addressId)
    }

private fun scaled(baseSp: Float, scale: Float): TextUnit =
    (baseSp * scale).coerceIn(10f, 20f).sp

private const val TOMORROW_FROM_HOUR = 20

private fun tomorrowCaption(context: Context, status: GroupStatus?): String? = when (status) {
    is GroupStatus.Outages -> context.getString(R.string.widget_tomorrow, intervalCaption(status))
    GroupStatus.PowerOn -> context.getString(R.string.widget_tomorrow_no_outages)
    else -> null
}

private fun intervalCaption(status: GroupStatus?): String? {
    val out = status as? GroupStatus.Outages ?: return null
    if (out.intervals.isEmpty()) return null
    return out.intervals.joinToString(" · ") { formatInterval(it) }
}

class OutageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OutageWidget()
}
