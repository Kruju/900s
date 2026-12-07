package app.ninehundreds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.data.EntryRow
import app.ninehundreds.data.ProjectEntity
import app.ninehundreds.ui.components.ChoiceChip
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.RoundIconButton
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.ui.theme.projectColor
import app.ninehundreds.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private sealed interface HistoryItem {
    data class Header(val label: String, val total: String) : HistoryItem
    data class Item(val entry: EntryRow) : HistoryItem
}

/** What the editor dialog is doing: adding a new entry, or editing one. */
private sealed interface Editing {
    data object New : Editing
    data class Existing(val entry: EntryRow) : Editing
}

@Composable
fun HistoryScreen(
    entries: List<EntryRow>,
    projects: List<ProjectEntity>,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onAdd: (String, String?, Int) -> Unit,
    onUpdate: (String, String, String?, Int) -> Unit,
    onDelete: (String) -> Unit,
) {
    val c = Nine.colors
    var filter by rememberSaveable { mutableStateOf<String?>(null) } // project id; null = all
    var editing by remember { mutableStateOf<Editing?>(null) }

    val usedProjects = remember(entries, projects) {
        val used = entries.mapNotNull { it.projectId }.toSet()
        projects.filter { it.id in used }
    }
    val items = remember(entries, filter) { buildItems(entries.filter { filter == null || it.projectId == filter }) }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Spacer(Modifier.width(12.dp))
            Text("History", color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            RoundIconButton(Icons.Filled.Add, "Add time by hand", { editing = Editing.New })
            Spacer(Modifier.width(8.dp))
            PillButton(
                "CSV",
                onExport,
                container = c.butter,
                icon = Icons.Filled.Share,
                height = 48.dp,
                fontSize = 16.sp,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (usedProjects.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceChip("All", selected = filter == null, onClick = { filter = null }, unselectedColor = c.surface)
                usedProjects.forEach { p ->
                    ChoiceChip(
                        p.name,
                        selected = filter == p.id,
                        onClick = { filter = p.id },
                        dot = projectColor(p.colorIndex),
                        unselectedColor = c.surface,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "Nothing logged yet.\nStart a block on the home screen.",
                    color = c.inkSoft,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 80.dp),
            ) {
                items.forEach { row ->
                    when (row) {
                        is HistoryItem.Header -> item(key = "h-${row.label}") {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                Text(row.label, color = c.inkSoft, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                Text(row.total, color = c.inkSoft, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        is HistoryItem.Item -> item(key = row.entry.id) {
                            EntryCard(row.entry) { editing = Editing.Existing(row.entry) }
                        }
                    }
                }
                item(key = "hint") {
                    Text(
                        "Tap an entry to edit or delete it",
                        color = c.inkSoft,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        }
    }

    when (val e = editing) {
        null -> Unit
        Editing.New -> EntryEditorDialog(
            title = "Add time by hand",
            initial = null,
            projects = projects,
            onDismiss = { editing = null },
            onSave = { name, project, minutes ->
                editing = null
                onAdd(name, project, minutes)
            },
            onDelete = null,
        )
        is Editing.Existing -> EntryEditorDialog(
            title = "Edit entry",
            initial = e.entry,
            projects = projects,
            onDismiss = { editing = null },
            onSave = { name, project, minutes ->
                editing = null
                onUpdate(e.entry.id, name, project, minutes)
            },
            onDelete = {
                editing = null
                onDelete(e.entry.id)
            },
        )
    }
}

@Composable
private fun EntryCard(entry: EntryRow, onClick: () -> Unit) {
    val c = Nine.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(projectColor(entry.projectColor)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "${entry.projectName ?: "No project"} · ${TimeFormat.clock(entry.startedAt)}–${TimeFormat.clock(entry.endedAt)}",
                color = c.inkSoft,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(TimeFormat.duration(entry.durationSeconds), color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryEditorDialog(
    title: String,
    initial: EntryRow?,
    projects: List<ProjectEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String?, Int) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var project by remember { mutableStateOf(initial?.projectName.orEmpty()) }
    var minutesText by remember {
        mutableStateOf(if (initial == null) "15" else ((initial.durationSeconds + 30) / 60).toString())
    }
    val minutes = minutesText.toIntOrNull()
    val valid = name.isNotBlank() && minutes != null && minutes in 1..1440

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Name *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = project,
                    onValueChange = { project = it.take(40) },
                    label = { Text("Project (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                if (projects.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        projects.take(8).forEach { p ->
                            ChoiceChip(
                                p.name,
                                selected = p.name.equals(project, ignoreCase = true),
                                onClick = { project = if (p.name.equals(project, ignoreCase = true)) "" else p.name },
                                dot = projectColor(p.colorIndex),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), project.trim().ifBlank { null }, minutes ?: 0) },
                enabled = valid,
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

private fun buildItems(entries: List<EntryRow>): List<HistoryItem> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM")
    return entries
        .groupBy { LocalDate.ofInstant(Instant.ofEpochMilli(it.startedAt), zone) }
        .toSortedMap(compareByDescending<LocalDate> { it })
        .flatMap { (day, dayEntries) ->
            val label = when (day) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> day.format(dayFormat)
            }
            val total = TimeFormat.duration(dayEntries.sumOf { it.durationSeconds })
            listOf<HistoryItem>(HistoryItem.Header(label, total)) +
                dayEntries.sortedByDescending { it.startedAt }.map { HistoryItem.Item(it) }
        }
}
