package ua.loe.outages.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import ua.loe.outages.data.parse.GroupStatus
import ua.loe.outages.domain.KyivTime
import ua.loe.outages.domain.formatInterval
import ua.loe.outages.domain.minuteOfDay
import ua.loe.outages.domain.startMinutes
import java.time.LocalTime

object TimelineBitmap {

    fun render(
        status: GroupStatus?,
        width: Int = 720,
        height: Int = 56,
        now: LocalTime = KyivTime.now(),
        onColor: Int,
        offColor: Int,
        nowColor: Int,
        labelColor: Int,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val labelArea = height * 0.40f
        val barTop = 2f
        val barBottom = height - labelArea
        val radius = (barBottom - barTop) / 3f

        paint.color = onColor
        canvas.drawRoundRect(RectF(0f, barTop, width.toFloat(), barBottom), radius, radius, paint)

        val intervals = (status as? GroupStatus.Outages)?.intervals.orEmpty()
        paint.color = offColor
        for (iv in intervals) {
            val startX = (iv.startMinutes / 1440f) * width
            val endX = (iv.endMinutes.coerceAtMost(1440) / 1440f) * width
            canvas.drawRoundRect(
                RectF(startX, barTop, endX.coerceAtLeast(startX + 3f), barBottom),
                radius / 2, radius / 2, paint,
            )
        }

        paint.color = labelColor
        paint.textSize = height * 0.26f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        val textY = height - 6f
        var lastEnd = Float.NEGATIVE_INFINITY
        for (iv in intervals) {
            val startFrac = iv.startMinutes / 1440f
            val endFrac = iv.endMinutes.coerceAtMost(1440) / 1440f
            val midX = ((startFrac + endFrac) / 2f) * width
            val label = formatInterval(iv)
            val tw = paint.measureText(label)
            val cx = midX.coerceIn(tw / 2f, width - tw / 2f)
            if (cx - tw / 2f < lastEnd + 12f) continue
            canvas.drawText(label, cx, textY, paint)
            lastEnd = cx + tw / 2f
        }

        val nowX = (now.minuteOfDay / 1440f) * width
        paint.color = nowColor
        paint.strokeWidth = 4f
        paint.style = Paint.Style.STROKE
        canvas.drawLine(nowX, 0f, nowX, barBottom, paint)
        return bmp
    }
}
