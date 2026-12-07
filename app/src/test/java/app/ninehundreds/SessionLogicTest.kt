package app.ninehundreds

import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionLogic
import app.ninehundreds.session.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLogicTest {
    private val min = 60_000L
    private val t0 = 1_000_000_000L

    @Test
    fun startRunsTheFirstBlock() {
        val s = SessionLogic.start(t0, 15 * min, "Report")
        assertEquals(SessionStatus.RUNNING, s.status)
        assertEquals(t0 + 15 * min, s.endsAt)
        assertEquals(15 * min, s.remainingAt(t0))
        assertEquals(1, s.blocks)
        assertEquals("Report", s.taskName)
    }

    @Test
    fun pauseFreezesAndResumeMovesTheEnd() {
        val started = SessionLogic.start(t0, 15 * min, "")
        val paused = SessionLogic.pause(started, t0 + 3 * min)
        assertEquals(SessionStatus.PAUSED, paused.status)
        assertEquals(3 * min, paused.elapsedAt(t0 + 100 * min))
        val resumed = SessionLogic.resume(paused, t0 + 10 * min)
        assertEquals(t0 + 10 * min + 12 * min, resumed.endsAt)
    }

    @Test
    fun timeUpOnlyWhenDue() {
        val s = SessionLogic.start(t0, 15 * min, "")
        assertEquals(s, SessionLogic.timeUp(s, t0 + 10 * min))
        val done = SessionLogic.timeUp(s, t0 + 15 * min)
        assertEquals(SessionStatus.FINISHED, done.status)
        assertEquals(t0 + 15 * min, done.finishedAt)
        assertTrue(done.alerting)
    }

    @Test
    fun keepGoingAddsABlockStartingNow() {
        val done = SessionLogic.timeUp(SessionLogic.start(t0, 20 * min, ""), t0 + 20 * min)
        val later = t0 + 25 * min // answered 5 minutes late
        val next = SessionLogic.keepGoing(done, later, 20 * min)
        assertEquals(SessionStatus.RUNNING, next.status)
        assertEquals(2, next.blocks)
        assertEquals(40 * min, next.targetMillis)
        assertEquals(later + 20 * min, next.endsAt)
        assertFalse(next.alerting)
        assertEquals(1f, next.blockRemainingFraction(later), 0.001f)
    }

    @Test
    fun lateAnswerLogsPlannedTime() {
        val done = SessionLogic.timeUp(SessionLogic.start(t0, 15 * min, ""), t0 + 15 * min)
        val muchLater = t0 + 90 * min
        assertEquals(900L, SessionLogic.loggedSeconds(done, muchLater))
        assertEquals(t0 + 15 * min, SessionLogic.loggedEndAt(done, muchLater))
    }

    @Test
    fun finishNowLogsRealElapsedTime() {
        val paused = SessionLogic.pause(SessionLogic.start(t0, 15 * min, ""), t0 + 12 * min + 34_000)
        assertEquals(754L, SessionLogic.loggedSeconds(paused, t0 + 50 * min))
        assertEquals(t0 + 12 * min + 34_000, SessionLogic.loggedEndAt(paused, t0 + 50 * min))
    }

    @Test
    fun actionsInTheWrongStateDoNothing() {
        val idle = Session()
        assertEquals(idle, SessionLogic.pause(idle, t0))
        assertEquals(idle, SessionLogic.resume(idle, t0))
        assertEquals(idle, SessionLogic.keepGoing(idle, t0, 15 * min))
        val running = SessionLogic.start(t0, 15 * min, "")
        assertEquals(running, SessionLogic.keepGoing(running, t0, 15 * min))
    }
}
