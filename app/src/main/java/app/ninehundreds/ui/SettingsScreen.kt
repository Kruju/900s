package app.ninehundreds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.SystemStatus
import app.ninehundreds.settings.AlertMode
import app.ninehundreds.settings.CsvSeparator
import app.ninehundreds.settings.KeepGoingMode
import app.ninehundreds.settings.Settings
import app.ninehundreds.ui.components.NineCard
import app.ninehundreds.ui.components.NineIcons
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.RoundIconButton
import app.ninehundreds.ui.components.SectionLabel
import app.ninehundreds.ui.components.Segmented
import app.ninehundreds.ui.theme.Nine

@Composable
fun SettingsScreen(
    settings: Settings,
    system: SystemStatus,
    versionName: String,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onFixNotifications: () -> Unit,
    onFixBattery: () -> Unit,
    onChangeSound: () -> Unit,
    onExport: () -> Unit,
    onBack: () -> Unit,
) {
    val c = Nine.colors
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
            Spacer(Modifier.width(12.dp))
            Text("Settings", color = c.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NineCard {
                SectionLabel("TIMER")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default block", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    RoundIconButton(NineIcons.Remove, "5 minutes less", {
                        onUpdate { it.copy(blockMinutes = (it.blockMinutes - 5).coerceAtLeast(Settings.MIN_BLOCK_MINUTES)) }
                    }, container = c.chip)
                    Text(
                        "${settings.blockMinutes} min",
                        color = c.ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    RoundIconButton(Icons.Filled.Add, "5 minutes more", {
                        onUpdate { it.copy(blockMinutes = (it.blockMinutes + 5).coerceAtMost(Settings.MAX_BLOCK_MINUTES)) }
                    }, container = c.chip)
                }
                Text("Keep going adds", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Segmented(
                    options = KeepGoingMode.entries,
                    selected = settings.keepGoing,
                    label = { it.label },
                    onSelect = { mode -> onUpdate { it.copy(keepGoing = mode) } },
                )
            }

            NineCard {
                SectionLabel("WHEN TIME'S UP")
                Segmented(
                    options = AlertMode.entries,
                    selected = settings.alert,
                    label = { it.label },
                    onSelect = { mode -> onUpdate { it.copy(alert = mode) } },
                )
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ring even on silent", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Uses the alarm volume", color = c.inkSoft, fontSize = 13.sp)
                    }
                    Switch(
                        checked = settings.ringOnSilent,
                        onCheckedChange = { on -> onUpdate { it.copy(ringOnSilent = on) } },
                    )
                }
                SettingRow("Sound", "Change in phone settings", onChangeSound)
            }

            NineCard {
                SectionLabel("RELIABILITY")
                SettingRow(
                    "Notifications",
                    if (system.notificationsOn) "On" else "Off: 900s can't ring. Tap to fix",
                    onFixNotifications,
                )
                SettingRow(
                    "Battery",
                    if (system.batteryUnrestricted) "Unrestricted" else "Restricted: timers may be late. Tap to fix",
                    onFixBattery,
                )
            }

            NineCard {
                SectionLabel("DATA")
                Text("CSV separator", color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Segmented(
                    options = CsvSeparator.entries,
                    selected = settings.csvSeparator,
                    label = { it.label },
                    onSelect = { sep -> onUpdate { it.copy(csvSeparator = sep) } },
                )
                PillButton(
                    "Export all to CSV",
                    onExport,
                    container = c.butter,
                    height = 52.dp,
                    fontSize = 17.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Everything stays on this phone (and in Android's backup). Version $versionName.",
                    color = c.inkSoft,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    val c = Nine.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(value, color = c.inkSoft, fontSize = 13.sp)
        }
        Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = c.inkSoft)
    }
}
