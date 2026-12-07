package app.ninehundreds.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.ninehundreds.MainActivity

/**
 * Wraps AlarmManager. setAlarmClock is the most reliable alarm (survives Doze and Samsung's
 * battery savers) and shows a small alarm icon in the status bar while a block runs.
 * USE_EXACT_ALARM (manifest) grants the permission; the fallback is only a safety net.
 */
class AlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun scheduleTimeUp(atMillis: Long) {
        val operation = AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_TIME_UP)
        val show = PendingIntent.getActivity(
            context,
            REQUEST_SHOW,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), operation)
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    fun cancelTimeUp() {
        alarmManager.cancel(AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_TIME_UP))
    }

    /** Stops the ringing after a while (see SessionRepository.RING_MILLIS). */
    fun scheduleSilence(atMillis: Long) {
        val operation = AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_SILENCE)
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    fun cancelSilence() {
        alarmManager.cancel(AlarmReceiver.pendingIntent(context, AlarmReceiver.ACTION_SILENCE))
    }

    fun cancelAll() {
        cancelTimeUp()
        cancelSilence()
    }

    private companion object {
        const val REQUEST_SHOW = 100
    }
}
