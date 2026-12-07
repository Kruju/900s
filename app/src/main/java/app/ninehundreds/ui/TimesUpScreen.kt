package app.ninehundreds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.session.Session
import app.ninehundreds.ui.components.ConfirmDiscardDialog
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.TextAction
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.util.TimeFormat

@Composable
fun TimesUpScreen(
    session: Session,
    keepGoingMillis: Long,
    onLog: () -> Unit,
    onKeepGoing: () -> Unit,
    onSilence: () -> Unit,
    onDiscard: () -> Unit,
) {
    val c = Nine.colors
    val totalSeconds = session.targetMillis / 1000
    var confirmDiscard by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "${TimeFormat.clock(session.finishedAt)} · block ${session.blocks} done",
            color = c.inkSoft,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 12.dp),
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(148.dp).clip(CircleShape).background(c.surface.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(108.dp).clip(CircleShape).background(c.surface), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = c.ink, modifier = Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Time's up!", color = c.ink, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        Text(
            if (session.taskName.isBlank()) "${TimeFormat.duration(totalSeconds)} focused"
            else "${TimeFormat.duration(totalSeconds)} on ${session.taskName}",
            color = c.inkSoft,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (session.alerting) {
            Spacer(Modifier.height(16.dp))
            PillButton(
                "Silence",
                onSilence,
                container = c.surface,
                height = 48.dp,
                fontSize = 16.sp,
            )
        }
        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(c.surface.copy(alpha = 0.55f))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Session so far", color = c.inkSoft, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "${TimeFormat.duration(totalSeconds)} · ${TimeFormat.grouped(totalSeconds)} s",
                color = c.ink,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                "Log ${TimeFormat.duration(totalSeconds)}",
                onLog,
                container = c.lavenderStrong,
                icon = Icons.Filled.Check,
                height = 68.dp,
                fontSize = 22.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            PillButton(
                "Keep going · ${TimeFormat.duration(keepGoingMillis / 1000)}",
                onKeepGoing,
                container = c.mintStrong,
                icon = Icons.Filled.Add,
                height = 68.dp,
                fontSize = 22.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        TextAction("Discard session", { confirmDiscard = true }, Modifier.padding(top = 6.dp))
    }

    if (confirmDiscard) {
        ConfirmDiscardDialog(
            onConfirm = {
                confirmDiscard = false
                onDiscard()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}
