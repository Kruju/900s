package app.ninehundreds.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import app.ninehundreds.MainActivity
import app.ninehundreds.R
import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionStatus
import app.ninehundreds.settings.AlertMode
import app.ninehundreds.settings.Settings
import app.ninehundreds.util.TimeFormat

/**
 * A channel's sound and vibration can't be changed by the app once created, so there is one
 * channel per alert setting and the setting picks the channel. "Ring even on silent" channels
 * play on the alarm stream, which ignores the ringer switch.
 */
enum class AlertChannel(
    val id: String,
    val title: String,
    val sound: Boolean,
    val vibrate: Boolean,
    val alarmStream: Boolean,
) {
    RING_VIBRATE_ALARM("times_up_ring_vibrate_alarm", "Time's up: ring + vibrate (even on silent)", true, true, true),
    RING_ALARM("times_up_ring_alarm", "Time's up: ring (even on silent)", true, false, true),
    RING_VIBRATE("times_up_ring_vibrate", "Time's up: ring + vibrate", true, true, false),
    RING("times_up_ring", "Time's up: ring", true, false, false),
    VIBRATE("times_up_vibrate", "Time's up: vibrate", false, true, false),
    SILENT("times_up_silent", "Time's up: silent", false, false, false);

    fun build(): NotificationChannel {
        // Plain locals: inside channel.apply {} the names `sound`/`id` would mean the channel's own properties.
        val playsSound = sound
        val vibrates = vibrate
        val onAlarmStream = alarmStream
        val channel = NotificationChannel(id, title, NotificationManager.IMPORTANCE_HIGH)
        channel.setShowBadge(false)
        if (playsSound) {
            val uri = RingtoneManager.getDefaultUri(
                if (onAlarmStream) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION,
            )
            val attributes = AudioAttributes.Builder()
                .setUsage(if (onAlarmStream) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            channel.setSound(uri, attributes)
        } else {
            channel.setSound(null, null)
        }
        channel.enableVibration(vibrates)
        if (vibrates) channel.vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
        return channel
    }

    companion object {
        fun forSettings(s: Settings): AlertChannel = when (s.alert) {
            AlertMode.BOTH -> if (s.ringOnSilent) RING_VIBRATE_ALARM else RING_VIBRATE
            AlertMode.RING -> if (s.ringOnSilent) RING_ALARM else RING
            AlertMode.VIBRATE -> VIBRATE
            AlertMode.SILENT -> SILENT
        }
    }
}

class Notifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        val progress = NotificationChannel(CH_PROGRESS, "Timer running", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows the countdown while a block is running"
            setShowBadge(false)
        }
        manager.createNotificationChannels(listOf(progress) + AlertChannel.entries.map { it.build() })
    }

    fun canPost(): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            manager.areNotificationsEnabled()

    /** Ongoing notification; Android itself draws the countdown, so the app needn't run. */
    @SuppressLint("MissingPermission")
    fun showProgress(s: Session, now: Long) {
        if (!canPost()) return
        val title = s.taskName.ifBlank { "Focus block" }
        val builder = Notification.Builder(context, CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_900s)
            .setColor(ACCENT)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(REQUEST_OPEN, openLog = false))
        if (s.status == SessionStatus.RUNNING) {
            builder.setContentTitle(title)
                .setContentText("Block ${s.blocks} · ends at ${TimeFormat.clock(s.endsAt)}")
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(s.endsAt)
        } else {
            builder.setContentTitle("Paused · ${TimeFormat.countdown(s.remainingAt(now))} left")
                .setContentText(title)
                .setShowWhen(false)
        }
        manager.notify(ID_PROGRESS, builder.build())
    }

    /**
     * "Time's up" with Keep going / Log / Silence. When [ringing], the channel's sound and
     * vibration repeat (FLAG_INSISTENT) until silenced; silencing re-posts it on the silent channel.
     */
    @SuppressLint("MissingPermission")
    fun showTimesUp(s: Session, settings: Settings, ringing: Boolean, keepGoingMillis: Long) {
        if (!canPost()) return
        val channel = if (ringing) AlertChannel.forSettings(settings) else AlertChannel.SILENT
        val what = s.taskName.ifBlank { "your block" }
        val icon = Icon.createWithResource(context, R.drawable.ic_stat_900s)
        val builder = Notification.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_stat_900s)
            .setColor(ACCENT)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentTitle("Time's up!")
            .setContentText("${TimeFormat.duration(s.targetMillis / 1000)} on $what. Log it or keep going?")
            .setContentIntent(openApp(REQUEST_OPEN, openLog = false))
            .setDeleteIntent(AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_DISMISSED))
            .setAutoCancel(false)
            .addAction(
                Notification.Action.Builder(
                    icon,
                    "Keep going +${TimeFormat.duration(keepGoingMillis / 1000)}",
                    AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_KEEP_GOING),
                ).build(),
            )
            .addAction(Notification.Action.Builder(icon, "Log", openApp(REQUEST_LOG, openLog = true)).build())
        if (ringing && channel != AlertChannel.SILENT) {
            builder.addAction(
                Notification.Action.Builder(
                    icon,
                    "Silence",
                    AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_SILENCE),
                ).build(),
            )
        }
        val notification = builder.build()
        if (ringing) notification.flags = notification.flags or Notification.FLAG_INSISTENT
        manager.cancel(ID_TIMES_UP) // cancelling stops any sound still playing
        manager.notify(ID_TIMES_UP, notification)
    }

    fun cancelProgress() = manager.cancel(ID_PROGRESS)
    fun cancelTimesUp() = manager.cancel(ID_TIMES_UP)
    fun cancelAll() {
        cancelProgress()
        cancelTimesUp()
    }

    private fun openApp(requestCode: Int, openLog: Boolean): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_LOG, openLog)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CH_PROGRESS = "timer_running"
        private const val ID_PROGRESS = 1
        private const val ID_TIMES_UP = 2
        private const val REQUEST_OPEN = 10
        private const val REQUEST_LOG = 11
        private const val ACCENT = 0xFF7FD3AE.toInt()
    }
}
