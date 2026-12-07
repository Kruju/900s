package app.ninehundreds.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionStatus
import app.ninehundreds.ui.components.ConfirmDiscardDialog
import app.ninehundreds.ui.components.NineIcons
import app.ninehundreds.ui.components.PillButton
import app.ninehundreds.ui.components.TextAction
import app.ninehundreds.ui.theme.Nine
import app.ninehundreds.ui.theme.NumberStyle
import app.ninehundreds.util.TimeFormat

@Composable
fun TimerScreen(
    session: Session,
    now: Long,
    alertLabel: String,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishNow: () -> Unit,
    onDiscard: () -> Unit,
    onCountdownDone: () -> Unit,
) {
    val c = Nine.colors
    val running = session.status == SessionStatus.RUNNING
    val remaining = session.remainingAt(now)
    val fraction = session.blockRemainingFraction(now)
    var confirmDiscard by remember { mutableStateOf(false) }

    // The alarm normally ends the block; this covers a late alarm while the app is open.
    val reachedZero = running && remaining == 0L
    LaunchedEffect(reachedZero) { if (reachedZero) onCountdownDone() }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Block ${session.blocks} · session ${TimeFormat.elapsed(session.elapsedAt(now))}",
            color = c.inkSoft,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 12.dp),
        )
        if (session.taskName.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Pill(session.taskName)
        }

        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(290.dp).semantics { contentDescription = "${TimeFormat.countdown(remaining)} left" },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 22.dp.toPx()
                val topLeft = Offset(stroke / 2, stroke / 2)
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(c.track, 0f, 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
                drawArc(
                    c.ring,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    TimeFormat.countdown(remaining),
                    color = c.ink,
                    style = NumberStyle,
                    fontSize = 66.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (running) "left of ${TimeFormat.countdown(session.blockMillis)}" else "Paused",
                    color = c.inkSoft,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (running) "Ends at ${TimeFormat.clock(session.endsAt)}" else "Paused")
            Pill(alertLabel)
        }
        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                text = if (running) "Pause" else "Resume",
                onClick = if (running) onPause else onResume,
                container = c.sky,
                icon = if (running) NineIcons.Pause else Icons.Filled.PlayArrow,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                text = "Finish now",
                onClick = onFinishNow,
                container = c.lavenderStrong,
                icon = Icons.Filled.Check,
                fontSize = 18.sp,
                modifier = Modifier.weight(1f),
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

@Composable
private fun Pill(text: String) {
    val c = Nine.colors
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.surface)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
