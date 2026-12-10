package vn.tnt.gym

import org.junit.Assert.*
import org.junit.Test
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.database.MovementDetail
import vn.tnt.gym.core.database.SessionDetail
import vn.tnt.gym.core.model.*

class ProgramAnalyticsTest {
    private fun detail(perSide: Boolean = false, seconds: Int? = null): SessionDetail {
        val session = Session(id = "session", title = "Buổi tập", started = 0, ended = 1000, zone = "UTC",
            status = Status.COMPLETED, activeSlot = null)
        val movement = SessionExercise(id = "movement", sessionId = session.id, exerciseId = "exercise", position = 0,
            name = "Bài tập", muscle = "Chân", equipment = "Tay không", measure = if (seconds == null) Measure.BODY else Measure.TIME,
            targetMin = if (seconds == null) 8 else null, targetMax = if (seconds == null) 12 else null,
            plannedSets = 1, perSide = perSide, targetSeconds = seconds)
        val set = WorkoutSet(sessionExerciseId = movement.id, position = 0, reps = if (seconds == null) 10 else null,
            seconds = seconds, completed = true)
        return SessionDetail(session, listOf(MovementDetail(movement, listOf(set))))
    }

    @Test fun perSideRepetitionsCountBothSidesWithoutChangingLegacyTotals() {
        assertEquals(10, Analytics.summarize(listOf(detail())).reps)
        assertEquals(20, Analytics.summarize(listOf(detail(perSide = true))).reps)
        val set = WorkoutSet(sessionExerciseId = "movement", position = 0, load = 10.0, reps = 10, completed = true)
        assertEquals(100.0, Analytics.volume(set, Measure.LOAD)!!, 0.001)
        assertEquals(200.0, Analytics.volume(set, Measure.LOAD, perSide = true)!!, 0.001)
    }

    @Test fun equivalentSessionsRespectMeasurementConventionAndTimedGoals() {
        assertFalse(Analytics.equivalent(detail(), detail(perSide = true)))
        assertFalse(Analytics.equivalent(detail(seconds = 20), detail(seconds = 60)))
        assertTrue(Analytics.equivalent(detail(seconds = 20), detail(seconds = 20)))
    }
}
