package app.ninehundreds

import app.ninehundreds.data.EntryRow
import app.ninehundreds.export.Csv
import app.ninehundreds.settings.CsvSeparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class CsvTest {

    private fun row(name: String, project: String?, seconds: Long) = EntryRow(
        id = "1",
        name = name,
        projectId = project,
        projectName = project,
        projectColor = 0,
        startedAt = ZonedDateTime.of(2026, 12, 7, 13, 50, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli(),
        endedAt = ZonedDateTime.of(2026, 12, 7, 14, 20, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli(),
        durationSeconds = seconds,
        blocks = 2,
        zoneId = "UTC",
    )

    @Test
    fun buildsHeaderAndRows() {
        val csv = Csv.build(listOf(row("Writing report", "Work", 1800)), CsvSeparator.COMMA)
        assertTrue(csv.startsWith("﻿"))
        val lines = csv.removePrefix("﻿").split("\r\n")
        assertEquals("date,start,end,name,project,minutes,seconds", lines[0])
        assertEquals("2026-12-07,13:50,14:20,Writing report,Work,30,1800", lines[1])
    }

    @Test
    fun emptyProjectStaysEmpty() {
        val csv = Csv.build(listOf(row("Email", null, 900)), CsvSeparator.COMMA)
        assertEquals("2026-12-07,13:50,14:20,Email,,15,900", csv.removePrefix("﻿").split("\r\n")[1])
    }

    @Test
    fun semicolonUsesDecimalComma() {
        val csv = Csv.build(listOf(row("A, B", "Work", 750)), CsvSeparator.SEMICOLON)
        assertEquals("2026-12-07;13:50;14:20;A, B;Work;12,5;750", csv.removePrefix("﻿").split("\r\n")[1])
    }

    @Test
    fun escapesQuotesAndSeparators() {
        assertEquals("plain", Csv.escape("plain", ','))
        assertEquals("\"a,b\"", Csv.escape("a,b", ','))
        assertEquals("\"say \"\"hi\"\"\"", Csv.escape("say \"hi\"", ','))
        assertEquals("a,b", Csv.escape("a,b", ';'))
    }

    @Test
    fun minutesFormatting() {
        assertEquals("30", Csv.minutes(1800, '.'))
        assertEquals("12.57", Csv.minutes(754, '.'))
        assertEquals("12,5", Csv.minutes(750, ','))
    }
}
