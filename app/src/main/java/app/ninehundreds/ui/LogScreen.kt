package app.ninehundreds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.data.EntryRow
import app.ninehundreds.data.ProjectEntity
import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionLogic
import app.ninehundreds.ui.components.ChoiceChip
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.SectionLabel
import app.ninehundreds.ui.components.TextAction
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.ui.theme.projectColor
import app.ninehundreds.util.TimeFormat

/** "Log it": name is required, project is optional. Recent names/projects are one tap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogScreen(
    session: Session,
    now: Long,
    entries: List<EntryRow>,
    projects: List<ProjectEntity>,
    onSave: (String, String?) -> Unit,
    onBack: () -> Unit,
) {
    val c = Nine.colors
    var name by rememberSaveable { mutableStateOf(session.taskName) }
    var project by rememberSaveable { mutableStateOf<String?>(null) }
    val newProjects = remember { mutableStateListOf<String>() }
    var askNewProject by remember { mutableStateOf(false) }

    val seconds = SessionLogic.loggedSeconds(session, now)
    val endAt = SessionLogic.loggedEndAt(session, now)
    val valid = name.isNotBlank()
    val recentNames = remember(entries) { entries.map { it.name }.distinct().take(6) }
    // Most recently used projects first, then the rest.
    val projectChoices = remember(entries, projects) {
        val recentIds = entries.mapNotNull { it.projectId }.distinct()
        val byId = projects.associateBy { it.id }
        (recentIds.mapNotNull { byId[it] } + projects).distinctBy { it.id }
    }
    val blocksText = if (session.blocks == 1) "1 block" else "${session.blocks} blocks"

    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(c.surface)
                .padding(20.dp),
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Log ${TimeFormat.duration(seconds)}", color = c.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${TimeFormat.clock(session.startedAt)} – ${TimeFormat.clock(endAt)} · $blocksText · " +
                        "${TimeFormat.grouped(seconds)} s",
                    color = c.inkSoft,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Name *") },
                    isError = !valid,
                    supportingText = {
                        Text(if (valid) "Required" else "Required: type a name or tap a recent one")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (recentNames.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recentNames.forEach { n -> ChoiceChip(n, selected = n == name, onClick = { name = n }) }
                    }
                }
                SectionLabel("Project (optional)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    projectChoices.forEach { p ->
                        ChoiceChip(
                            p.name,
                            selected = p.name == project,
                            onClick = { project = if (project == p.name) null else p.name },
                            dot = projectColor(p.colorIndex),
                        )
                    }
                    newProjects.forEach { p ->
                        ChoiceChip(
                            p,
                            selected = p == project,
                            onClick = { project = if (project == p) null else p },
                            dot = projectColor(projects.size),
                        )
                    }
                    ChoiceChip("+ New", selected = false, onClick = { askNewProject = true })
                }
            }
            Spacer(Modifier.height(12.dp))
            PillButton(
                text = if (valid) "Save ${TimeFormat.duration(seconds)}" else "Add a name to save",
                onClick = { onSave(name.trim(), project) },
                enabled = valid,
                container = c.ink,
                contentColor = c.onInk,
                icon = if (valid) Icons.Filled.Check else null,
                modifier = Modifier.fillMaxWidth(),
            )
            TextAction("Back", onBack, Modifier.align(Alignment.CenterHorizontally))
        }
    }

    if (askNewProject) {
        NewProjectDialog(
            onDismiss = { askNewProject = false },
            onCreate = { newName ->
                askNewProject = false
                val existing = projects.firstOrNull { it.name.equals(newName, ignoreCase = true) }?.name
                val chosen = existing ?: newName
                if (existing == null && newProjects.none { it.equals(newName, ignoreCase = true) }) {
                    newProjects.add(newName)
                }
                project = chosen
            },
        )
    }
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New project") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                label = { Text("Project name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(text.trim()) }, enabled = text.isNotBlank()) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
