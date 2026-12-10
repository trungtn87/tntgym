package vn.tnt.gym.core.analytics

import vn.tnt.gym.core.database.SessionDetail
import vn.tnt.gym.core.model.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object Analytics {
    fun externalLoad(set: WorkoutSet, measure: Measure): Double? {
        if (!set.completed || !set.validFor(measure) || measure != Measure.LOAD) return null
        return set.load?.times(if (set.perHand) 2 else 1)
    }

    fun volume(set: WorkoutSet, measure: Measure, warmup: Boolean = false, perSide: Boolean = false): Double? {
        if ((set.kind == SetKind.WARMUP) != warmup) return null
        return externalLoad(set, measure)?.times(set.reps ?: return null)?.times(if (perSide) 2 else 1)
    }

    fun epley(load: Double, reps: Int): Double? = when {
        !load.isFinite() || load <= 0 -> null
        reps == 1 -> load
        reps in 2..10 -> load * (1 + reps / 30.0)
        else -> null
    }

    fun performed(detail: SessionDetail) = detail.movements.filterNot { it.movement.skipped }.flatMap { entry ->
        entry.sets.filter { it.completed && it.validFor(entry.movement.measure) }.map { entry.movement to it }
    }

    fun summarize(sessions: List<SessionDetail>): Summary {
        val sets = sessions.flatMap(::performed)
        return Summary(
            sessions.size, sessions.count { it.session.status == Status.COMPLETED }, sets.size,
            sets.sumOf { (movement, set) -> (set.reps ?: 0) * if (movement.perSide) 2 else 1 },
            sets.mapNotNull { (exercise, set) -> volume(set, exercise.measure, perSide = exercise.perSide) }.sum(),
            sessions.sumOf { (it.session.ended ?: it.session.started) - it.session.started }.coerceAtLeast(0),
            sets.filter { it.second.kind != SetKind.WARMUP }.groupingBy { it.first.muscle }.eachCount()
        )
    }

    fun equivalent(first: SessionDetail, second: SessionDetail): Boolean {
        fun layout(detail: SessionDetail) = detail.movements.sortedBy { it.movement.position }.map {
            with(it.movement) { listOf(exerciseId, measure, equipment, targetMin, targetMax, plannedSets,
                targetSeconds, targetDistanceKm, perSide) }
        }
        val expected = layout(first)
        return expected.isNotEmpty() && expected == layout(second)
    }

    fun records(sessions: List<SessionDetail>): List<Record> {
        val entries = sessions.flatMap { session ->
            performed(session).filter { it.second.kind != SetKind.WARMUP }.map { (movement, set) ->
                Result(movement, set, session.session.ended ?: session.session.started, session.session.id)
            }
        }
        return entries.groupBy { listOf(it.movement.exerciseId, it.movement.measure, it.movement.equipment,
            it.set.perHand, it.movement.perSide) }
            .values.flatMap { group ->
                val first = group.first().movement
                val comparisonId = listOf(first.exerciseId, first.measure.name, first.equipment,
                    group.first().set.perHand, first.perSide).joinToString("|")
                fun record(label: String, score: (Result) -> Double?): Record? =
                    group.mapNotNull { result -> score(result)?.let { Record(first.name, label, it, result.at, comparisonId) } }
                        .maxWithOrNull(compareBy<Record> { it.value }.thenBy { -it.at })
                val repsAtLoad = group.filter { externalLoad(it.set, it.movement.measure) != null && it.set.reps != null }
                    .groupBy { externalLoad(it.set, it.movement.measure) }
                    .mapNotNull { (load, entries) ->
                        val best = entries.maxWithOrNull(compareBy<Result> { it.set.reps }.thenBy { -it.at })
                        best?.let { Record(first.name, (if (first.perSide) "Lần mỗi bên" else "Rep") + " tại $load kg",
                            checkNotNull(it.set.reps).toDouble(), it.at, comparisonId) }
                    }
                val sessionVolume = group.groupBy(Result::sessionId).values.mapNotNull { entries ->
                    val volumes = entries.mapNotNull { volume(it.set, it.movement.measure, perSide = it.movement.perSide) }
                    if (volumes.isEmpty()) null else Record(first.name, "Volume buổi (kg·rep)", volumes.sum(), entries.first().at, comparisonId)
                }.maxWithOrNull(compareBy<Record> { it.value }.thenBy { -it.at })
                listOfNotNull(
                    record("Tạ (kg)") { externalLoad(it.set, it.movement.measure) },
                    record("1RM ước tính (kg)") { externalLoad(it.set, it.movement.measure)?.let { load -> epley(load, it.set.reps ?: 0) } },
                    record("Volume set (kg·rep)") { volume(it.set, it.movement.measure, perSide = it.movement.perSide) },
                    record(if (first.perSide) "Quãng đường mỗi bên (km)" else "Quãng đường (km)") {
                        it.set.distanceKm?.takeIf { _ -> it.movement.measure == Measure.CARDIO }
                    },
                    record(if (first.perSide) "Thời gian mỗi bên (giây)" else "Thời gian (giây)") {
                        it.set.seconds?.toDouble()?.takeIf { _ -> it.movement.measure == Measure.TIME }
                    },
                    sessionVolume
                ) + repsAtLoad
            }.sortedByDescending { it.at }
    }

    fun bmi(weightKg: Double?, heightCm: Double?): Double? =
        if (weightKg != null && heightCm != null && weightKg > 0 && heightCm > 0) weightKg / (heightCm / 100 * (heightCm / 100)) else null

    fun bmr(weightKg: Double, heightCm: Double, age: Int, male: Boolean): Double? {
        if (weightKg <= 0 || heightCm <= 0 || age !in 18..100) return null
        val result = 10 * weightKg + 6.25 * heightCm - 5 * age + if (male) 5 else -161
        return result.takeIf { it > 0 }
    }

    fun dailyAverage(values: List<Journal>, key: String, end: LocalDate, zone: ZoneId, days: Long): Double? {
        val start = end.minusDays(days - 1)
        val daily = values.mapNotNull { row -> row.metrics[key]?.let {
            Instant.ofEpochMilli(row.recorded).atZone(zone).toLocalDate() to it
        } }.filter { (date, _) -> date in start..end }.groupBy({ it.first }, { it.second })
        return daily.values.takeIf { it.isNotEmpty() }?.map { it.average() }?.average()
    }

    data class Summary(val sessions: Int, val complete: Int, val sets: Int, val reps: Int,
        val volume: Double, val millis: Long, val muscles: Map<String, Int>)
    data class Record(val exercise: String, val label: String, val value: Double, val at: Long, val comparisonId: String)
    private data class Result(val movement: SessionExercise, val set: WorkoutSet, val at: Long, val sessionId: String)
}
