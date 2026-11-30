package vn.tnt.gym

import org.junit.Assert.*
import org.junit.Test
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.analytics.Reports
import vn.tnt.gym.core.analytics.TrainingRules
import vn.tnt.gym.core.database.MovementDetail
import vn.tnt.gym.core.database.SessionDetail
import vn.tnt.gym.core.model.*
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsTest {
    private val set = WorkoutSet(sessionExerciseId = "exercise", position = 0, load = 20.0, reps = 10, completed = true)

    @Test fun normalizesDumbbellsAndExcludesNonWorkingOrUnfinishedVolume() {
        assertEquals(200.0, Analytics.volume(set, Measure.LOAD)!!, 0.001)
        assertEquals(400.0, Analytics.volume(set.copy(perHand = true), Measure.LOAD)!!, 0.001)
        assertNull(Analytics.volume(set.copy(completed = false), Measure.LOAD))
        assertNull(Analytics.volume(set.copy(kind = SetKind.WARMUP), Measure.LOAD))
        assertEquals(200.0, Analytics.volume(set.copy(kind = SetKind.WARMUP), Measure.LOAD, warmup = true)!!, 0.001)
        listOf(Measure.BODY, Measure.ASSISTED, Measure.LOADED_BODY, Measure.TIME, Measure.CARDIO).forEach {
            assertNull(Analytics.volume(set, it))
        }
    }

    @Test fun epleyUsesOneRepDirectlyAndRejectsOutOfRangeRepCounts() {
        assertEquals(100.0, Analytics.epley(100.0, 1)!!, 0.001)
        assertEquals(120.0, Analytics.epley(100.0, 6)!!, 0.001)
        assertNull(Analytics.epley(100.0, 0))
        assertNull(Analytics.epley(100.0, 11))
        assertNull(Analytics.epley(0.0, 5))
    }

    @Test fun prIsRebuiltFromEditedOrDeletedHistory() {
        val session = Session(title = "Kiểm thử", started = 0, ended = 1000, zone = "UTC", status = Status.COMPLETED, activeSlot = null)
        val movement = SessionExercise(id = "exercise", sessionId = session.id, exerciseId = "bench", position = 0,
            name = "Bench Press", muscle = "Ngực", equipment = "Barbell", measure = Measure.LOAD)
        fun best(vararg sets: WorkoutSet) = Analytics.records(listOf(SessionDetail(session,
            listOf(MovementDetail(movement, sets.toList()))))).single { it.label == "Tạ (kg)" }.value
        val heavy = set.copy(id = "heavy", load = 40.0, position = 1)
        assertEquals(40.0, best(set, heavy), 0.001)
        assertEquals(25.0, best(set, heavy.copy(load = 25.0)), 0.001)
        assertEquals(20.0, best(set), 0.001)
    }

    @Test fun weightAverageUsesDaysWithMeasurementsOnly() {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val day = LocalDate.parse("2026-01-10")
        fun row(date: LocalDate, weight: Double) = Journal(type = "body", recorded = date.atStartOfDay(zone).toInstant().toEpochMilli(),
            metrics = mapOf("weight" to weight))
        val all = listOf(row(day, 72.0), row(day, 74.0), row(day.minusDays(2), 71.0), row(day.minusDays(7), 90.0))
        assertEquals(72.0, Analytics.dailyAverage(all, "weight", day, zone, 7)!!, 0.001)
        assertNull(Analytics.dailyAverage(emptyList(), "weight", day, zone, 7))
    }

    @Test fun progressionRequiresEquivalentDataAndDoesNotChangePrescription() {
        val target = Prescription("bench", count = 2, minReps = 8, maxReps = 12, load = 20.0)
        val enough = set.copy(reps = 12, rir = 2.0)
        val observation = TrainingRules.Observation(listOf(enough, enough), true, false, false)
        val config = TrainingRules.Config(step = 1.25)
        assertEquals(21.25, TrainingRules.progression(target, listOf(observation), config)?.load ?: -1.0, 0.001)
        assertEquals(20.0, target.load!!, 0.001)
        assertEquals("Xem lại bài tập", TrainingRules.progression(target, listOf(observation.copy(pain = true)), config)?.action)
        assertEquals("Giữ mức tạ", TrainingRules.progression(target, listOf(observation.copy(goodTechnique = null)), config)?.action)
        val below = observation.copy(sets = listOf(enough, enough.copy(reps = 7)))
        assertEquals(18.75, TrainingRules.progression(target, listOf(below, below), config)?.load ?: -1.0, 0.001)
        assertNull(TrainingRules.progression(target, listOf(observation.copy(sets = listOf(enough))), config))
    }

    @Test fun exportOmitsUnselectedSectionsAndRescheduledOriginals() {
        val original = Schedule(id = "original", day = 1, title = "Cũ", status = Status.RESCHEDULED)
        val moved = original.copy(id = "new", previousId = original.id, status = Status.COMPLETED)
        val report = Reports.build("2026-01-01", "2026-01-07", ZoneId.of("UTC"), emptyList(), listOf(original, moved),
            body = null, nutrition = null, recovery = null)
        assertEquals(1, report.workout?.planned)
        assertEquals(100.0, report.workout!!.completionPercent!!, 0.001)
        val export = Reports.export(report, "AI_EXPORT")
        assertTrue(export.contains("AI_EXPORT"))
        assertFalse(export.contains("bodyChange"))
        assertFalse(export.contains("nutritionDailyAverage"))
        assertFalse(export.contains("sleepHours"))
        assertFalse(export.contains("\"health\""))
    }
    @Test fun healthReportKeepsSourcesAndEnergyTypesSeparate() {
        val watch = Journal(type = "health", recorded = 0, source = "Health Connect · watch",
            metrics = mapOf("activeKcal" to 110.0, "totalKcal" to 230.0))
        val phone = watch.copy(source = "Health Connect · phone")
        fun report(entries: List<Journal>) = Reports.build("2026-01-01", "2026-01-10", ZoneId.of("UTC"),
            sessions = null, plans = emptyList(), body = null, nutrition = null, recovery = null, health = entries)
        assertNull(report(listOf(watch, phone)).health)
        val result = checkNotNull(report(listOf(watch)).health)
        assertEquals(110.0, result.meanPerRecord["activeKcal"]!!, 0.001)
        assertEquals(230.0, result.meanPerRecord["totalKcal"]!!, 0.001)
        assertEquals("Health Connect · watch", result.source)
    }
}
