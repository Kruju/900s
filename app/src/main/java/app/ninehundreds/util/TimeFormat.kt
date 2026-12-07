package app.ninehundreds.util

import app.ninehundreds.data.EntryRow
import app.ninehundreds.settings.CounterUnit
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** All time/number formatting in one place (tested in TimeFormatTest). */
object TimeFormat {

    /** Countdown display, rounded UP so it shows 15:00 at the start and 00:01 just before the end. */
    fun countdown(millis: Long): String = clockStyle((millis.coerceAtLeast(0L) + 999L) / 1000L)

    /** Elapsed display, rounded DOWN. */
    fun elapsed(millis: Long): String = clockStyle(millis.coerceAtLeast(0L) / 1000L)

    private fun clockStyle(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.ROOT, "%02d:%02d", m, s)
    }

    /** "45 s", "30 min", "12 min 34 s", "1 h", "1 h 30 min". */
    fun duration(seconds: Long): String {
        val total = seconds.coerceAtLeast(0L)
        if (total < 60) return "$total s"
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return when {
            h > 0 && m > 0 -> "$h h $m min"
            h > 0 -> "$h h"
            s > 0 -> "$m min $s s"
            else -> "$m min"
        }
    }

    /** "14:05" in the phone's time zone. */
    fun clock(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(epochMillis).atZone(zone)
        return String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute)
    }

    fun grouped(value: Long): String = NumberFormat.getIntegerInstance().format(value)

    /** The big counter: value and unit label for the chosen unit. */
    fun counter(seconds: Long, unit: CounterUnit): Pair<String, String> = when (unit) {
        CounterUnit.SECONDS -> grouped(seconds) to "s"
        CounterUnit.MINUTES -> grouped(seconds / 60) to "min"
        CounterUnit.HOURS -> oneDecimal(seconds / 3600.0) to "h"
        CounterUnit.BLOCKS -> oneDecimal(seconds / 900.0) to "× 900s"
    }

    private fun oneDecimal(value: Double): String = NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = 1
        minimumFractionDigits = 0
    }.format(value)
}

data class Totals(val allSeconds: Long, val todaySeconds: Long, val todayCount: Int)

/** Totals for the counter; [projectId] null = all projects. */
fun totalsOf(
    entries: List<EntryRow>,
    projectId: String?,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): Totals {
    val selected = if (projectId == null) entries else entries.filter { it.projectId == projectId }
    val startOfToday = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
        .atStartOfDay(zone).toInstant().toEpochMilli()
    val today = selected.filter { it.startedAt >= startOfToday }
    return Totals(
        allSeconds = selected.sumOf { it.durationSeconds },
        todaySeconds = today.sumOf { it.durationSeconds },
        todayCount = today.size,
    )
}
