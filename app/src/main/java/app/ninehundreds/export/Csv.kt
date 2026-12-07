package app.ninehundreds.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import app.ninehundreds.data.EntryRow
import app.ninehundreds.settings.CsvSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/**
 * Pure CSV builder (tested in CsvTest).
 * UTF-8 with BOM so Excel shows accents, CRLF line ends, RFC 4180 quoting.
 * With the semicolon separator (European Excel) decimals use a comma.
 */
object Csv {
    val HEADER = listOf("date", "start", "end", "name", "project", "minutes", "seconds")
    private const val BOM = "﻿"

    fun build(rows: List<EntryRow>, separator: CsvSeparator): String {
        val sep = separator.char
        val decimal = if (separator == CsvSeparator.SEMICOLON) ',' else '.'
        val sb = StringBuilder(BOM)
        sb.append(HEADER.joinToString(sep.toString())).append("\r\n")
        rows.sortedBy { it.startedAt }.forEach { r ->
            val zone = runCatching { ZoneId.of(r.zoneId) }.getOrDefault(ZoneId.systemDefault())
            val start = Instant.ofEpochMilli(r.startedAt).atZone(zone)
            val end = Instant.ofEpochMilli(r.endedAt).atZone(zone)
            val cells = listOf(
                start.toLocalDate().toString(),
                String.format(Locale.ROOT, "%02d:%02d", start.hour, start.minute),
                String.format(Locale.ROOT, "%02d:%02d", end.hour, end.minute),
                r.name,
                r.projectName.orEmpty(),
                minutes(r.durationSeconds, decimal),
                r.durationSeconds.toString(),
            )
            sb.append(cells.joinToString(sep.toString()) { escape(it, sep) }).append("\r\n")
        }
        return sb.toString()
    }

    fun escape(value: String, sep: Char): String =
        if (value.any { it == sep || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    /** 1800 -> "30", 754 -> "12.57", 750 -> "12.5". */
    fun minutes(seconds: Long, decimal: Char): String =
        String.format(Locale.ROOT, "%.2f", seconds / 60.0)
            .trimEnd('0').trimEnd('.')
            .replace('.', decimal)
}

/** Writes the CSV to the cache and builds the "share" intent. */
class CsvExporter(private val context: Context) {

    suspend fun write(rows: List<EntryRow>, separator: CsvSeparator): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep only the latest export
        val file = File(dir, "900s_${LocalDate.now()}.csv")
        file.writeText(Csv.build(rows, separator), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    fun shareIntent(uri: Uri): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "900s export")
            clipData = ClipData.newRawUri("900s export", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Export 900s CSV")
    }
}
