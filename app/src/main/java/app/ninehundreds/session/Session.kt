package app.ninehundreds.session

/**
 * The timer, as pure data. No Android code here, so it is fully unit-tested (SessionLogicTest).
 *
 * We store wall-clock timestamps, never a ticking counter: the app can be killed at any time and
 * the session is rebuilt from these numbers.
 *
 * IDLE -> RUNNING <-> PAUSED
 * RUNNING -> FINISHED (time ran out) -> keepGoing -> RUNNING
 * any state -> IDLE (logged or discarded)
 */
enum class SessionStatus { IDLE, RUNNING, PAUSED, FINISHED }

data class Session(
    val status: SessionStatus = SessionStatus.IDLE,
    /** When the first block started (epoch ms). */
    val startedAt: Long = 0L,
    /** Planned focus time: the sum of all blocks so far. */
    val targetMillis: Long = 0L,
    /** Focus time banked before the current running stretch. */
    val elapsedBeforeRun: Long = 0L,
    /** When the current running stretch started (RUNNING only). */
    val runningSince: Long = 0L,
    /** When the session was paused (PAUSED only). */
    val pausedAt: Long = 0L,
    /** When time ran out (FINISHED only). */
    val finishedAt: Long = 0L,
    /** Length of the block currently running, for the progress ring. */
    val blockMillis: Long = 0L,
    /** Length of the first block; "Keep going" adds this much by default. */
    val firstBlockMillis: Long = 0L,
    val blocks: Int = 0,
    /** Optional name typed before starting; pre-fills the log form. */
    val taskName: String = "",
    /** True while the time's-up alert is ringing or vibrating. */
    val alerting: Boolean = false,
) {
    val isActive: Boolean get() = status != SessionStatus.IDLE

    /** When the running block ends (meaningful while RUNNING). */
    val endsAt: Long get() = runningSince + (targetMillis - elapsedBeforeRun)

    fun elapsedAt(now: Long): Long = when (status) {
        SessionStatus.IDLE -> 0L
        SessionStatus.RUNNING -> (elapsedBeforeRun + (now - runningSince)).coerceIn(0L, targetMillis)
        SessionStatus.PAUSED -> elapsedBeforeRun
        SessionStatus.FINISHED -> targetMillis
    }

    fun remainingAt(now: Long): Long = (targetMillis - elapsedAt(now)).coerceAtLeast(0L)

    /** 1.0 = the current block just started, 0.0 = it is over. */
    fun blockRemainingFraction(now: Long): Float =
        if (blockMillis <= 0L) 0f else (remainingAt(now).toFloat() / blockMillis).coerceIn(0f, 1f)
}

object SessionLogic {
    const val FIFTEEN_MINUTES = 15 * 60_000L

    /** Alarms never fire early, but allow a little slack for clock reads. */
    private const val DUE_TOLERANCE = 1_000L

    fun start(now: Long, blockMillis: Long, taskName: String): Session = Session(
        status = SessionStatus.RUNNING,
        startedAt = now,
        targetMillis = blockMillis,
        elapsedBeforeRun = 0L,
        runningSince = now,
        blockMillis = blockMillis,
        firstBlockMillis = blockMillis,
        blocks = 1,
        taskName = taskName,
    )

    fun pause(s: Session, now: Long): Session =
        if (s.status != SessionStatus.RUNNING) s
        else s.copy(
            status = SessionStatus.PAUSED,
            elapsedBeforeRun = s.elapsedAt(now),
            runningSince = 0L,
            pausedAt = now,
        )

    fun resume(s: Session, now: Long): Session =
        if (s.status != SessionStatus.PAUSED) s
        else s.copy(status = SessionStatus.RUNNING, runningSince = now, pausedAt = 0L)

    fun isDue(s: Session, now: Long): Boolean =
        s.status == SessionStatus.RUNNING && now >= s.endsAt - DUE_TOLERANCE

    fun timeUp(s: Session, now: Long): Session =
        if (!isDue(s, now)) s
        else s.copy(
            status = SessionStatus.FINISHED,
            finishedAt = s.endsAt,
            elapsedBeforeRun = s.targetMillis,
            runningSince = 0L,
            alerting = true,
        )

    /** The next block starts now: time between the alarm and the tap is not counted. */
    fun keepGoing(s: Session, now: Long, addMillis: Long): Session =
        if (s.status != SessionStatus.FINISHED || addMillis <= 0L) s
        else s.copy(
            status = SessionStatus.RUNNING,
            elapsedBeforeRun = s.targetMillis,
            targetMillis = s.targetMillis + addMillis,
            runningSince = now,
            finishedAt = 0L,
            blockMillis = addMillis,
            blocks = s.blocks + 1,
            alerting = false,
        )

    fun silence(s: Session): Session = if (s.status == SessionStatus.FINISHED) s.copy(alerting = false) else s

    /**
     * Seconds to log. Answering the alarm late still logs the planned time (FINISHED -> target);
     * "Finish now" pauses first, so the real elapsed time is logged.
     */
    fun loggedSeconds(s: Session, now: Long): Long = s.elapsedAt(now) / 1000L

    fun loggedEndAt(s: Session, now: Long): Long = when (s.status) {
        SessionStatus.FINISHED -> s.finishedAt
        SessionStatus.PAUSED -> s.pausedAt
        else -> now
    }
}
