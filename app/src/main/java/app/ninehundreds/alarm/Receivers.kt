package app.ninehundreds.alarm

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.ninehundreds.container
import kotlinx.coroutines.launch

/** Handles the time-up alarm, auto-silence, and the buttons of the "time's up" notification. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val c = context.container
        val pending = goAsync()
        c.appScope.launch {
            try {
                when (intent.action) {
                    ACTION_TIME_UP -> c.sessions.timeUp(ring = true)
                    ACTION_SILENCE -> c.sessions.silence()
                    ACTION_DISMISSED -> c.sessions.dismissed()
                    ACTION_KEEP_GOING -> c.sessions.keepGoing()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_TIME_UP = "app.ninehundreds.action.TIME_UP"
        const val ACTION_SILENCE = "app.ninehundreds.action.SILENCE"
        const val ACTION_DISMISSED = "app.ninehundreds.action.DISMISSED"
        const val ACTION_KEEP_GOING = "app.ninehundreds.action.KEEP_GOING"

        private val requestCodes = mapOf(
            ACTION_TIME_UP to 1,
            ACTION_SILENCE to 2,
            ACTION_DISMISSED to 3,
            ACTION_KEEP_GOING to 4,
        )

        /** The same action always gives the same PendingIntent, so it can be cancelled. */
        fun pendingIntent(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodes[action] ?: 0,
            Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Alarms are wiped on reboot and on app update: put them back. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val c = context.container
        val pending = goAsync()
        c.appScope.launch {
            try {
                c.sessions.reconcile()
            } finally {
                pending.finish()
            }
        }
    }
}
