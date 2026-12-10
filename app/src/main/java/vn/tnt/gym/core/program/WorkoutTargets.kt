package vn.tnt.gym.core.program

import vn.tnt.gym.core.model.*

/** Refresh file-authored guidance while retaining the user's private catalog choices. */
fun mergeExerciseGuidance(existing: Exercise, incoming: Exercise): Exercise {
    require(existing.id == incoming.id && existing.name == incoming.name && existing.measure == incoming.measure &&
        existing.equipment == incoming.equipment && existing.muscle == incoming.muscle) {
        "Mã bài tập ${incoming.id} đang được dùng cho nội dung khác."
    }
    fun updated(value: String, old: String) = value.takeIf { it.isNotBlank() } ?: old
    return existing.copy(
        instructions = updated(incoming.instructions, existing.instructions),
        breathing = updated(incoming.breathing, existing.breathing),
        mistakes = updated(incoming.mistakes, existing.mistakes),
        safety = updated(incoming.safety, existing.safety),
        video = updated(incoming.video, existing.video),
        source = updated(incoming.source, existing.source),
        english = updated(incoming.english, existing.english),
        aliases = updated(incoming.aliases, existing.aliases),
        secondary = updated(incoming.secondary, existing.secondary),
        pattern = updated(incoming.pattern, existing.pattern),
        difficulty = updated(incoming.difficulty, existing.difficulty)
    )
}

/** A prescription wins over remembered performance; previous values are only fallbacks. */
fun plannedSet(item: Prescription, movement: SessionExercise, position: Int, previous: WorkoutSet?): WorkoutSet {
    val timed = movement.measure in setOf(Measure.TIME, Measure.CARDIO)
    val explicitCardio = item.seconds != null || item.distanceKm != null
    val perHand = item.perHand && movement.equipment == "Dumbbell"
    return WorkoutSet(
        sessionExerciseId = movement.id,
        position = position,
        kind = item.kind,
        load = (item.load ?: previous?.load).takeIf { movement.measure in setOf(Measure.LOAD, Measure.LOADED_BODY, Measure.ASSISTED) },
        reps = if (timed) null else previous?.reps?.coerceIn(item.minReps, item.maxReps) ?: item.minReps,
        rir = item.rir,
        rpe = item.rpe,
        bodyKg = previous?.bodyKg,
        seconds = if (timed) item.seconds ?: previous?.seconds.takeUnless { explicitCardio } else null,
        distanceKm = if (movement.measure == Measure.CARDIO) item.distanceKm ?: previous?.distanceKm.takeUnless { explicitCardio } else null,
        // A previous speed/incline is not a target for a newly imported timed workout.
        speedKmh = previous?.speedKmh.takeUnless { explicitCardio },
        incline = previous?.incline.takeUnless { explicitCardio },
        perHand = perHand
    )
}
