package app.ninehundreds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.data.ProjectEntity
import app.ninehundreds.settings.CounterUnit
import app.ninehundreds.ui.components.ChoiceChip
import app.ninehundreds.ui.components.NineCard
import app.ninehundreds.ui.components.NineIcons
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.RoundIconButton
import app.ninehundreds.ui.components.SectionLabel
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.ui.theme.NumberStyle
import app.ninehundreds.util.TimeFormat
import app.ninehundreds.util.Totals

private val PRESETS = listOf(10, 15, 20, 30, 45, 60)

@Composable
fun HomeScreen(
    totals: Totals,
    unit: CounterUnit,
    onUnit: (CounterUnit) -> Unit,
    projects: List<ProjectEntity>,
    counterProjectId: String?,
    onCounterProject: (String?) -> Unit,
    blockMinutes: Int,
    onBlockMinutes: (Int) -> Unit,
    notificationsOff: Boolean,
    onFixNotifications: () -> Unit,
    onStart: (String) -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val c = Nine.colors
    var task by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("900s", color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            RoundIconButton(Icons.AutoMirrored.Filled.List, "History", onHistory)
            Spacer(Modifier.width(8.dp))
            RoundIconButton(Icons.Filled.Settings, "Settings", onSettings)
        }
        Spacer(Modifier.height(14.dp))

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (notificationsOff) {
                NineCard(color = c.peach) {
                    Text(
                        "Notifications are off, so 900s can't ring when time is up.",
                        color = c.ink,
                        fontWeight = FontWeight.Bold,
                    )
                    PillButton(
                        "Turn on",
                        onFixNotifications,
                        container = c.surface,
                        height = 48.dp,
                        fontSize = 16.sp,
                    )
                }
            }
            CounterCard(totals, unit, onUnit, projects, counterProjectId, onCounterProject)
            NextBlockCard(blockMinutes, onBlockMinutes)
            OutlinedTextField(
                value = task,
                onValueChange = { task = it.take(80) },
                label = { Text("Working on (optional)") },
                placeholder = { Text("or name it when you log") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(12.dp))
        PillButton(
            text = "Start ${TimeFormat.countdown(blockMinutes * 60_000L)}",
            onClick = {
                onStart(task)
                task = ""
            },
            icon = Icons.Filled.PlayArrow,
            height = 76.dp,
            fontSize = 24.sp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CounterCard(
    totals: Totals,
    unit: CounterUnit,
    onUnit: (CounterUnit) -> Unit,
    projects: List<ProjectEntity>,
    counterProjectId: String?,
    onCounterProject: (String?) -> Unit,
) {
    val c = Nine.colors
    var menuOpen by remember { mutableStateOf(false) }
    val (value, unitLabel) = TimeFormat.counter(totals.allSeconds, unit)
    val (todayValue, _) = TimeFormat.counter(totals.todaySeconds, unit)
    val projectName = projects.firstOrNull { it.id == counterProjectId }?.name ?: "All projects"

    NineCard(color = c.lavender) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Time spent", Modifier.weight(1f))
            Box {
                ChoiceChip(projectName, selected = false, onClick = { menuOpen = true }, unselectedColor = c.surface)
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("All projects") },
                        onClick = {
                            onCounterProject(null)
                            menuOpen = false
                        },
                    )
                    projects.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.name) },
                            onClick = {
                                onCounterProject(p.id)
                                menuOpen = false
                            },
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = c.ink,
                style = NumberStyle,
                fontSize = if (value.length > 7) 46.sp else 62.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                unitLabel,
                color = c.ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CounterUnit.entries.forEach { u ->
                ChoiceChip(
                    u.label,
                    selected = u == unit,
                    onClick = { onUnit(u) },
                    modifier = Modifier.weight(1f),
                    unselectedColor = c.surface.copy(alpha = 0.6f),
                    horizontalPadding = 4.dp,
                )
            }
        }
        Text(
            "Today: $todayValue $unitLabel · ${totals.todayCount} logged",
            color = c.inkSoft,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun NextBlockCard(blockMinutes: Int, onBlockMinutes: (Int) -> Unit) {
    val c = Nine.colors
    NineCard {
        Row(Modifier.fillMaxWidth()) {
            SectionLabel("Next block", Modifier.weight(1f))
            SectionLabel("${TimeFormat.grouped(blockMinutes * 60L)} s")
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(NineIcons.Remove, "5 minutes less", { onBlockMinutes(blockMinutes - 5) }, container = c.chip, size = 52.dp)
            Text(
                TimeFormat.countdown(blockMinutes * 60_000L),
                color = c.ink,
                style = NumberStyle,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            RoundIconButton(Icons.Filled.Add, "5 minutes more", { onBlockMinutes(blockMinutes + 5) }, container = c.chip, size = 52.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PRESETS.forEach { m ->
                ChoiceChip(
                    "${m}m",
                    selected = m == blockMinutes,
                    onClick = { onBlockMinutes(m) },
                    modifier = Modifier.weight(1f),
                    horizontalPadding = 2.dp,
                )
            }
        }
    }
}
