package app.ninehundreds.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.ninehundreds.alarm.AlarmScheduler
import app.ninehundreds.alarm.Notifier
import app.ninehundreds.settings.KeepGoingMode
import app.ninehundreds.settings.Settings
import app.ninehundreds.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.sessionStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/**
 * Stores the active session and keeps alarms + notifications in line with it.
 * Every change goes through [mutate] (atomic) and then [sync] (side effects).
 */
class SessionRepository(
    private val store: DataStore<Preferences>,
    private val settings: SettingsRepository,
    private val alarms: AlarmScheduler,
    private val notifier: Notifier,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val session: Flow<Session> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSession() }

    suspend fun current(): Session = session.first()

    suspend fun start(blockMinutes: Int, taskName: String) {
        val now = clock()
        change { if (it.isActive) it else SessionLogic.start(now, blockMinutes * 60_000L, taskName.trim()) }
    }

    suspend fun pause() = change { SessionLogic.pause(it, clock()) }

    suspend fun resume() = change { SessionLogic.resume(it, clock()) }

    suspend fun keepGoing() {
        val st = settings.current()
        change { SessionLogic.keepGoing(it, clock(), keepGoingMillis(it, st)) }
    }

    /** Called by the alarm, and by the UI when its countdown reaches zero. Safe to call twice. */
    suspend fun timeUp(ring: Boolean = true) {
        val (before, after) = mutate { SessionLogic.timeUp(it, clock()) }
        if (before.status == SessionStatus.RUNNING && after.status == SessionStatus.FINISHED) {
            sync(after, ring = ring)
        }
    }

    /** If the alarm was missed (app killed, phone off), finish the block now. */
    suspend fun catchUp() {
        val s = current()
        val now = clock()
        if (SessionLogic.isDue(s, now)) timeUp(ring = now - s.endsAt < RING_MILLIS)
    }

    /** Stops the ringing but keeps the "time's up" notification. */
    suspend fun silence() {
        val (before, after) = mutate { SessionLogic.silence(it) }
        if (before.alerting && after.status == SessionStatus.FINISHED) sync(after, ring = false)
    }

    /** The user swiped the notification away: stop alerting, don't re-post it. */
    suspend fun dismissed() {
        mutate { SessionLogic.silence(it) }
        alarms.cancelSilence()
    }

    /** Back to IDLE (after logging, or "Discard session"). */
    suspend fun clear() {
        mutate { Session() }
        sync(Session())
    }

    /** After reboot or app update: alarms are gone, re-arm them. */
    suspend fun reconcile() {
        val s = current()
        val now = clock()
        if (SessionLogic.isDue(s, now)) timeUp(ring = now - s.endsAt < RING_MILLIS)
        else sync(s, ring = false)
    }

    /** E.g. right after the notification permission was granted. */
    suspend fun refreshNotifications() {
        val s = current()
        if (s.status == SessionStatus.RUNNING || s.status == SessionStatus.PAUSED) sync(s)
    }

    private suspend fun change(transform: (Session) -> Session) {
        val (before, after) = mutate(transform)
        if (before != after) sync(after)
    }

    private suspend fun mutate(transform: (Session) -> Session): Pair<Session, Session> {
        var before = Session()
        var after = Session()
        store.edit { prefs ->
            before = prefs.toSession()
            after = transform(before)
            prefs.clear()
            after.writeTo(prefs)
        }
        return before to after
    }

    /** Makes alarms and notifications match the session state. */
    private suspend fun sync(s: Session, ring: Boolean = false) {
        when (s.status) {
            SessionStatus.IDLE -> {
                alarms.cancelAll()
                notifier.cancelAll()
            }
            SessionStatus.RUNNING -> {
                alarms.cancelSilence()
                alarms.scheduleTimeUp(s.endsAt)
                notifier.cancelTimesUp()
                notifier.showProgress(s, clock())
            }
            SessionStatus.PAUSED -> {
                alarms.cancelAll()
                notifier.cancelTimesUp()
                notifier.showProgress(s, clock())
            }
            SessionStatus.FINISHED -> {
                alarms.cancelTimeUp()
                notifier.cancelProgress()
                val st = settings.current()
                notifier.showTimesUp(s, st, ringing = ring, keepGoingMillis = keepGoingMillis(s, st))
                if (ring) alarms.scheduleSilence(clock() + RING_MILLIS) else alarms.cancelSilence()
            }
        }
    }

    companion object {
        /** How long the alert rings before it silences itself (the notification stays). */
        const val RING_MILLIS = 60_000L

        fun keepGoingMillis(s: Session, st: Settings): Long =
            if (st.keepGoing == KeepGoingMode.FIFTEEN_MIN || s.firstBlockMillis <= 0L) SessionLogic.FIFTEEN_MINUTES
            else s.firstBlockMillis
    }
}

private object Keys {
    val status = stringPreferencesKey("status")
    val startedAt = longPreferencesKey("started_at")
    val targetMillis = longPreferencesKey("target_millis")
    val elapsedBeforeRun = longPreferencesKey("elapsed_before_run")
    val runningSince = longPreferencesKey("running_since")
    val pausedAt = longPreferencesKey("paused_at")
    val finishedAt = longPreferencesKey("finished_at")
    val blockMillis = longPreferencesKey("block_millis")
    val firstBlockMillis = longPreferencesKey("first_block_millis")
    val blocks = intPreferencesKey("blocks")
    val taskName = stringPreferencesKey("task_name")
    val alerting = booleanPreferencesKey("alerting")
}

private fun Preferences.toSession(): Session = Session(
    status = SessionStatus.entries.firstOrNull { it.name == this[Keys.status] } ?: SessionStatus.IDLE,
    startedAt = this[Keys.startedAt] ?: 0L,
    targetMillis = this[Keys.targetMillis] ?: 0L,
    elapsedBeforeRun = this[Keys.elapsedBeforeRun] ?: 0L,
    runningSince = this[Keys.runningSince] ?: 0L,
    pausedAt = this[Keys.pausedAt] ?: 0L,
    finishedAt = this[Keys.finishedAt] ?: 0L,
    blockMillis = this[Keys.blockMillis] ?: 0L,
    firstBlockMillis = this[Keys.firstBlockMillis] ?: 0L,
    blocks = this[Keys.blocks] ?: 0,
    taskName = this[Keys.taskName] ?: "",
    alerting = this[Keys.alerting] ?: false,
)

private fun Session.writeTo(prefs: MutablePreferences) {
    prefs[Keys.status] = status.name
    prefs[Keys.startedAt] = startedAt
    prefs[Keys.targetMillis] = targetMillis
    prefs[Keys.elapsedBeforeRun] = elapsedBeforeRun
    prefs[Keys.runningSince] = runningSince
    prefs[Keys.pausedAt] = pausedAt
    prefs[Keys.finishedAt] = finishedAt
    prefs[Keys.blockMillis] = blockMillis
    prefs[Keys.firstBlockMillis] = firstBlockMillis
    prefs[Keys.blocks] = blocks
    prefs[Keys.taskName] = taskName
    prefs[Keys.alerting] = alerting
}
