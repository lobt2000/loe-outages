package ua.loe.outages.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ua.loe.outages.R
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.formatInterval
import ua.loe.outages.domain.minuteOfDay
import ua.loe.outages.domain.startMinutes
import ua.loe.outages.ui.theme.LoeColors
import java.time.LocalTime

/**
 * 24-hour bar: green-tinted track = power, red blocks = outages, marker = now (null hides it).
 * Interval labels are measured and drawn on the canvas; a label that would overlap its
 * neighbour is skipped (the caption / interval list below still lists every interval).
 */
@Composable
fun DayTimeline(
    status: GroupStatus?,
    now: LocalTime? = KyivTime.now(),
    modifier: Modifier = Modifier,
    showIntervalCaption: Boolean = false,
) {
    val c = LoeColors.status
    val intervals: List<Interval> = (status as? GroupStatus.Outages)?.intervals.orEmpty()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = c.powerOff, fontWeight = FontWeight.Medium)
    val tickStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val description = stringResource(R.string.timeline_description)
    val barHeight = 20.dp
    val hasLabels = intervals.isNotEmpty()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (hasLabels) barHeight + 18.dp else barHeight + 16.dp)
                .semantics { contentDescription = description },
        ) {
            val barH = barHeight.toPx()
            val radius = 6.dp.toPx()
            drawRoundRect(c.timelineOn, size = Size(size.width, barH), cornerRadius = CornerRadius(radius))
            for (iv in intervals) {
                val startX = (iv.startMinutes / 1440f) * size.width
                val endX = (iv.endMinutes.coerceAtMost(1440) / 1440f) * size.width
                drawRoundRect(
                    color = c.timelineOff,
                    topLeft = Offset(startX, 0f),
                    size = Size((endX - startX).coerceAtLeast(3f), barH),
                    cornerRadius = CornerRadius(radius / 2),
                )
            }
            if (now != null) {
                val nowX = (now.minuteOfDay / 1440f) * size.width
                val w = 3.dp.toPx()
                drawLine(c.nowMarker, Offset(nowX, -3.dp.toPx()), Offset(nowX, barH + 3.dp.toPx()), strokeWidth = w)
                drawCircle(c.nowMarker, radius = 4.dp.toPx(), center = Offset(nowX, -3.dp.toPx()))
            }

            val textTop = barH + 3.dp.toPx()
            if (hasLabels) {
                var lastEnd = Float.NEGATIVE_INFINITY
                val gap = 6.dp.toPx()
                for (iv in intervals) {
                    val layout = measurer.measure(formatInterval(iv), labelStyle)
                    val mid = ((iv.startMinutes + iv.endMinutes.coerceAtMost(1440)) / 2f / 1440f) * size.width
                    val x = (mid - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                    if (x < lastEnd + gap) continue
                    drawText(layout, topLeft = Offset(x, textTop))
                    lastEnd = x + layout.size.width
                }
            } else {
                // No outages: hour ticks so the bar still reads as a day.
                for (h in listOf(0, 6, 12, 18, 24)) {
                    val layout = measurer.measure("%02d".format(h), tickStyle)
                    val x = (h / 24f * size.width - layout.size.width / 2f)
                        .coerceIn(0f, size.width - layout.size.width)
                    drawText(layout, topLeft = Offset(x, textTop))
                }
            }
        }

        if (showIntervalCaption && intervals.isNotEmpty()) {
            Text(
                text = stringResource(R.string.outages_caption, intervals.joinToString(" · ") { formatInterval(it) }),
                style = MaterialTheme.typography.bodySmall,
                color = c.powerOff,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
