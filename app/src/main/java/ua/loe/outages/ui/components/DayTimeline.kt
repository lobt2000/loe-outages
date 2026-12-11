package ua.loe.outages.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.data.parse.Interval
import ua.loe.outages.ui.theme.OutageRed
import ua.loe.outages.ui.theme.SecondaryBlue
import ua.loe.outages.ui.theme.TimelineOn
import java.time.LocalTime

@Composable
fun DayTimeline(
    status: GroupStatus?,
    now: LocalTime = LocalTime.now(),
    modifier: Modifier = Modifier,
    showIntervalCaption: Boolean = false,
) {
    val density = LocalDensity.current
    val intervals: List<Interval> = when (status) {
        is GroupStatus.Outages -> status.intervals
        else -> emptyList()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
        ) {
            val radius = with(density) { 4.dp.toPx() }
            drawRoundRect(
                color = TimelineOn,
                size = size,
                cornerRadius = CornerRadius(radius, radius),
            )
            for (iv in intervals) {
                val startX = (minutes(iv.start) / 1440f) * size.width
                val endX = (iv.endMinutes.coerceAtMost(1440) / 1440f) * size.width
                drawRoundRect(
                    color = OutageRed.copy(alpha = 0.92f),
                    topLeft = Offset(startX, 0f),
                    size = Size((endX - startX).coerceAtLeast(3f), size.height),
                    cornerRadius = CornerRadius(radius / 2, radius / 2),
                )
            }
            val nowX = (minutes(now) / 1440f) * size.width
            drawLine(
                color = SecondaryBlue,
                start = Offset(nowX, -2f),
                end = Offset(nowX, size.height + 2f),
                strokeWidth = with(density) { 2.5.dp.toPx() },
            )
        }

        if (intervals.isNotEmpty()) {
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .padding(top = 2.dp),
            ) {
                val w = maxWidth
                intervals.forEach { iv ->
                    val startFrac = minutes(iv.start) / 1440f
                    val endFrac = iv.endMinutes.coerceAtMost(1440) / 1440f
                    val midFrac = (startFrac + endFrac) / 2f
                    val label = formatInterval(iv)
                    val approxLabelWidth = (label.length * 6.5f).dp
                    val x = (w * midFrac) - approxLabelWidth / 2
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        color = OutageRed,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(x = x.coerceIn(0.dp, (w - approxLabelWidth).coerceAtLeast(0.dp)))
                            .width(approxLabelWidth.coerceAtLeast(36.dp)),
                    )
                }
            }
        }

        if (showIntervalCaption && intervals.isNotEmpty()) {
            Text(
                text = "Відключення: " + intervals.joinToString(" · ") { formatInterval(it) },
                style = MaterialTheme.typography.bodySmall,
                color = OutageRed,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

fun formatInterval(iv: Interval): String {
    val end = if (iv.endMinutes >= 1440) "24:00"
    else "%02d:%02d".format(iv.endMinutes / 60, iv.endMinutes % 60)
    return "%02d:%02d–%s".format(iv.start.hour, iv.start.minute, end)
}

private fun minutes(t: LocalTime): Int = t.hour * 60 + t.minute
