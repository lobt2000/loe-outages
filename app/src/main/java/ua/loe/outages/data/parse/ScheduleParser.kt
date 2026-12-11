package ua.loe.outages.data.parse

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object ScheduleParser {

    private val dateInTitle = Regex("""на\s+(\d{2}\.\d{2}\.\d{4})""", RegexOption.IGNORE_CASE)
    private val updatedAtRe = Regex(
        """станом\s+на\s+(\d{1,2}:\d{2})\s+(\d{2}\.\d{2}\.\d{4})""",
        RegexOption.IGNORE_CASE,
    )
    private val groupLine = Regex("""Група\s+(\d\.\d)\.?\s*(.+)""", RegexOption.IGNORE_CASE)
    private val intervalRe = Regex("""з\s*(\d{1,2}:\d{2})\s*до\s*(\d{1,2}:\d{2})""", RegexOption.IGNORE_CASE)
    private val dateFmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val timeFmt = DateTimeFormatter.ofPattern("H:mm")

    class ParseException(message: String) : Exception(message)

    fun parse(rawHtml: String): DaySchedule {
        if (rawHtml.isBlank()) throw ParseException("Порожній rawHtml")

        val text = stripHtml(rawHtml)
        val dateMatch = dateInTitle.find(text)
            ?: throw ParseException("Немає дати в заголовку")
        val date = LocalDate.parse(dateMatch.groupValues[1], dateFmt)

        val updatedAt = updatedAtRe.find(text)?.let { m ->
            val time = LocalTime.parse(m.groupValues[1], timeFmt)
            val d = LocalDate.parse(m.groupValues[2], dateFmt)
            LocalDateTime.of(d, time)
        }

        val groups = linkedMapOf<String, GroupStatus>()
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val gm = groupLine.find(trimmed) ?: continue
            val id = gm.groupValues[1]
            val body = gm.groupValues[2].trim()
            groups[id] = parseGroupBody(body)
        }

        return DaySchedule(date = date, updatedAt = updatedAt, groups = groups)
    }

    private fun parseGroupBody(body: String): GroupStatus {
        val lower = body.lowercase()
        val hasNema = lower.contains("немає") || lower.contains("немаe") // tolerate latin e
        val hasYe = Regex("""\bє\b|\bє\.""").containsMatchIn(lower) ||
            lower.contains("електроенергія є") ||
            (lower.contains(" є") && !hasNema)

        if (hasNema) {
            val intervals = intervalRe.findAll(body).map { m ->
                val start = LocalTime.parse(m.groupValues[1], timeFmt)
                val endMinutes = parseEndMinutes(m.groupValues[2])
                normalizeInterval(start, endMinutes)
            }.flatten().sortedBy { it.start.toSecondOfDay() }.toList()
                .let { mergeIntervals(it) }
            return if (intervals.isEmpty()) GroupStatus.Unknown(body) else GroupStatus.Outages(intervals)
        }

        if (hasYe || lower.contains("електроенергія є")) {
            return GroupStatus.PowerOn
        }
        return GroupStatus.Unknown(body)
    }

    private fun parseEndMinutes(raw: String): Int {
        if (raw.trim() == "24:00") return 1440
        val t = LocalTime.parse(raw, timeFmt)
        return t.hour * 60 + t.minute
    }

    private fun normalizeInterval(start: LocalTime, endMinutes: Int): List<Interval> {
        val startMin = start.hour * 60 + start.minute
        return if (endMinutes < startMin) {
            // crosses midnight → keep today portion only
            listOf(Interval(start, 1440))
        } else {
            listOf(Interval(start, endMinutes))
        }
    }

    private fun mergeIntervals(sorted: List<Interval>): List<Interval> {
        if (sorted.isEmpty()) return emptyList()
        val out = mutableListOf<Interval>()
        var cur = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            val curEnd = cur.endMinutes
            val nextStart = next.start.hour * 60 + next.start.minute
            if (nextStart <= curEnd) {
                cur = Interval(cur.start, maxOf(curEnd, next.endMinutes))
            } else {
                out += cur
                cur = next
            }
        }
        out += cur
        return out
    }

    private fun stripHtml(html: String): String {
        var s = html
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</div>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "\n")
        s = decodeEntities(s)
        s = s.replace(Regex("[ \\t\\xA0]+"), " ")
        s = s.replace(Regex("\\n{2,}"), "\n")
        return s.trim()
    }

    private fun decodeEntities(s: String): String =
        s.replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'")
}
