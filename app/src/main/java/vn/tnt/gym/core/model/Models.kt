package vn.tnt.gym.core.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

@Serializable enum class Measure(val label: String) {
    LOAD("Tạ và rep"), BODY("Trọng lượng cơ thể"), LOADED_BODY("Cơ thể cộng tạ"),
    ASSISTED("Có trợ lực"), TIME("Thời gian"), CARDIO("Cardio")
}

@Serializable enum class SetKind(val label: String) {
    WARMUP("Khởi động"), WORK("Chính"), DROP("Giảm tạ"), FAILURE("Đến ngưỡng"),
    BACKOFF("Hạ tải"), SUPERSET("Superset"), BODY("Trọng lượng cơ thể"), TIMED("Theo thời gian")
}

@Serializable enum class Status {
    PLANNED, IN_PROGRESS, COMPLETED, PARTIAL, MISSED, SKIPPED, RESCHEDULED
}

@Serializable
@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val english: String = "",
    val muscle: String,
    val equipment: String,
    val measure: Measure = Measure.LOAD,
    val instructions: String = "",
    val video: String = "",
    val notes: String = "",
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val seedVersion: Int? = null,
    val aliases: String = "",
    val secondary: String = "",
    val pattern: String = "",
    val difficulty: String = "",
    val breathing: String = "",
    val mistakes: String = "",
    val safety: String = "",
    val source: String = ""
)

@Serializable
data class Prescription(
    val exerciseId: String,
    val count: Int = 3,
    val minReps: Int = 8,
    val maxReps: Int = 12,
    val load: Double? = null,
    val restSeconds: Int = 90,
    val kind: SetKind = SetKind.WORK,
    val rir: Double? = null,
    val notes: String = "",
    val group: String? = null,
    val perHand: Boolean = false,
    val rpe: Double? = null,
    val seconds: Int? = null,
    val distanceKm: Double? = null,
    val perSide: Boolean = false
)

@Serializable data class Template(
    val id: String = newId(),
    val name: String,
    val items: List<Prescription>,
    val notes: String = "",
    val estimatedMinutes: Int? = null
)

/** Day 1 is the selected cycle start day, not a hard-coded weekday. */
@Serializable data class CycleDay(
    val week: Int,
    val day: Int,
    val templateId: String? = null,
    val restDay: Boolean = false,
    val title: String = ""
)

@Serializable
@Entity(tableName = "training_programs")
data class Program(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val goal: String = "",
    val startDay: Long? = null,
    val weeks: Int = 4,
    val templates: List<Template> = emptyList(),
    val active: Boolean = false,
    val archived: Boolean = false,
    @ColumnInfo(defaultValue = "''") val notes: String = "",
    val sourceId: String? = null,
    val sourceRevision: Int? = null,
    @ColumnInfo(defaultValue = "'[]'") val cycle: List<CycleDay> = emptyList()
)

@Serializable
@Entity(tableName = "workout_schedule", indices = [Index("day"), Index(value = ["previousId"], unique = true)])
data class Schedule(
    @PrimaryKey val id: String = newId(),
    val day: Long,
    val minute: Int? = null,
    val title: String,
    val items: List<Prescription> = emptyList(),
    val status: Status = Status.PLANNED,
    val previousId: String? = null,
    val programId: String? = null,
    @ColumnInfo(defaultValue = "0") val restDay: Boolean = false,
    @ColumnInfo(defaultValue = "''") val notes: String = "",
    val estimatedMinutes: Int? = null
)

@Serializable
@Entity(tableName = "workout_sessions", indices = [Index("started"), Index(value = ["activeSlot"], unique = true), Index(value = ["scheduleId"], unique = true)])
data class Session(
    @PrimaryKey val id: String = newId(),
    val title: String,
    val started: Long,
    val zone: String,
    val scheduleId: String? = null,
    val programId: String? = null,
    val ended: Long? = null,
    val status: Status = Status.IN_PROGRESS,
    val activeSlot: Int? = 1,
    val notes: String = "",
    val rpe: Double? = null,
    val timer: RestTimer? = null,
    @ColumnInfo(defaultValue = "''") val planNotes: String = ""
)

@Serializable data class RestTimer(
    val deadlineElapsed: Long,
    val bootCount: Int?,
    val remainingPaused: Long? = null,
    val token: String = newId()
)

@Serializable
@Entity(
    tableName = "session_exercises",
    foreignKeys = [ForeignKey(entity = Session::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId"), Index("exerciseId")]
)
data class SessionExercise(
    @PrimaryKey val id: String = newId(),
    val sessionId: String,
    val exerciseId: String,
    val position: Int,
    val name: String,
    val muscle: String,
    val equipment: String,
    val measure: Measure,
    val video: String = "",
    val restSeconds: Int = 90,
    val targetMin: Int? = null,
    val targetMax: Int? = null,
    val plannedSets: Int? = null,
    val notes: String = "",
    val group: String? = null,
    val skipped: Boolean = false,
    val targetSeconds: Int? = null,
    val targetDistanceKm: Double? = null,
    @ColumnInfo(defaultValue = "0") val perSide: Boolean = false,
    @ColumnInfo(defaultValue = "''") val instructions: String = ""
)

@Serializable
@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(entity = SessionExercise::class, parentColumns = ["id"], childColumns = ["sessionExerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionExerciseId")]
)
data class WorkoutSet(
    @PrimaryKey val id: String = newId(),
    val sessionExerciseId: String,
    val position: Int,
    val kind: SetKind = SetKind.WORK,
    val load: Double? = null,
    val reps: Int? = null,
    val rir: Double? = null,
    val rpe: Double? = null,
    val bodyKg: Double? = null,
    val seconds: Int? = null,
    val distanceKm: Double? = null,
    val speedKmh: Double? = null,
    val incline: Double? = null,
    val heartRate: Int? = null,
    val perHand: Boolean = false,
    val completed: Boolean = false
) {
    fun validFor(measure: Measure): Boolean = when (measure) {
        Measure.LOAD, Measure.LOADED_BODY, Measure.ASSISTED -> (reps ?: 0) > 0 && load != null && load >= 0
        Measure.BODY -> (reps ?: 0) > 0
        Measure.TIME -> (seconds ?: 0) > 0
        Measure.CARDIO -> (seconds ?: 0) > 0 || (distanceKm ?: 0.0) > 0
    }
}

@Serializable
@Entity(tableName = "user_profile")
data class Profile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val birth: String = "",
    val gender: String = "",
    val height: Double? = null,
    val initialWeight: Double? = null,
    val targetWeight: Double? = null,
    val experience: String = "",
    val goal: String = "",
    val weekly: Int? = null,
    val duration: Int? = null,
    val equipment: String = "",
    val muscles: String = "",
    val condition: String = "",
    val avoid: String = ""
)

@Serializable
@Entity(tableName = "user_goals", indices = [Index("recorded")])
data class Goal(@PrimaryKey val id: String = newId(), val recorded: Long, val name: String, val weight: Double?)

@Serializable
@Entity(tableName = "journal", indices = [Index(value = ["type", "recorded"])])
data class Journal(
    @PrimaryKey val id: String = newId(),
    val type: String,
    val recorded: Long,
    val label: String = "",
    val source: String = "Thủ công",
    val metrics: Map<String, Double> = emptyMap(),
    val notes: String = ""
)

@Serializable
@Entity(tableName = "progress_photos", indices = [Index("recorded")])
data class ProgressPhoto(
    @PrimaryKey val id: String = newId(),
    val recorded: Long,
    val angle: String,
    val measurementId: String? = null,
    val jpegBase64: String
)

data class PhotoInfo(val id: String, val recorded: Long, val angle: String, val measurementId: String?)

val defaultTrackedMetrics = setOf("weight", "height")

@Serializable
data class PortablePreferences(
    val theme: String,
    val autoRest: Boolean,
    val restAlerts: Boolean,
    val reminders: Set<String>,
    val trackedMetrics: Set<String> = defaultTrackedMetrics
)

@Serializable
@Entity(tableName = "rides")
data class Ride(@PrimaryKey val id: String = newId(), val started: Long,
    val updated: Long = started, val metres: Double = 0.0)

@Serializable
@Entity(tableName = "ride_points", primaryKeys = ["rideId", "stamp"],
    foreignKeys = [ForeignKey(entity = Ride::class, parentColumns = ["id"],
        childColumns = ["rideId"], onDelete = ForeignKey.CASCADE)])
data class RidePoint(val rideId: String, val stamp: Long, val lat: Double, val lon: Double,
    val accuracy: Float, val newSegment: Boolean)

@Serializable
data class Archive(
    val exercises: List<Exercise>,
    val programs: List<Program>,
    val schedule: List<Schedule>,
    val sessions: List<Session>,
    val movements: List<SessionExercise>,
    val sets: List<WorkoutSet>,
    val profile: Profile?,
    val goals: List<Goal>,
    val journal: List<Journal>,
    val photos: List<ProgressPhoto> = emptyList(),
    val preferences: PortablePreferences? = null,
    val rides: List<Ride> = emptyList(),
    val ridePoints: List<RidePoint> = emptyList()
) {
    fun counts() = mapOf(
        "exercises" to exercises.size, "programs" to programs.size, "schedule" to schedule.size,
        "sessions" to sessions.size, "movements" to movements.size, "sets" to sets.size,
        "profile" to if (profile == null) 0 else 1, "goals" to goals.size, "journal" to journal.size, "photos" to photos.size
    ) + (if (rides.isEmpty() && ridePoints.isEmpty()) emptyMap() else mapOf("rides" to rides.size, "ridePoints" to ridePoints.size))
}
