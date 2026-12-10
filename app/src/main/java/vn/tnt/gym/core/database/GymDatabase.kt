package vn.tnt.gym.core.database

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vn.tnt.gym.core.model.*
import javax.inject.Singleton

class Columns {
    @TypeConverter fun encodeItems(value: List<Prescription>): String = Json.encodeToString(value)
    @TypeConverter fun decodeItems(value: String): List<Prescription> = Json.decodeFromString(value)
    @TypeConverter fun encodeTemplates(value: List<Template>): String = Json.encodeToString(value)
    @TypeConverter fun decodeTemplates(value: String): List<Template> = Json.decodeFromString(value)
    @TypeConverter fun encodeCycle(value: List<CycleDay>): String = Json.encodeToString(value)
    @TypeConverter fun decodeCycle(value: String): List<CycleDay> = Json.decodeFromString(value)
    @TypeConverter fun encodeTimer(value: RestTimer?): String? = value?.let { Json.encodeToString(it) }
    @TypeConverter fun decodeTimer(value: String?): RestTimer? = value?.let { Json.decodeFromString(it) }
    @TypeConverter fun encodeMetrics(value: Map<String, Double>): String = Json.encodeToString(value)
    @TypeConverter fun decodeMetrics(value: String): Map<String, Double> = Json.decodeFromString(value)
}

data class MovementDetail(
    @Embedded val movement: SessionExercise,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId") val sets: List<WorkoutSet>
)

data class SessionDetail(
    @Embedded val session: Session,
    @Relation(entity = SessionExercise::class, parentColumn = "id", entityColumn = "sessionId")
    val movements: List<MovementDetail>
)

@Dao
interface GymDao {
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE") fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM exercises WHERE id = :id") suspend fun exercise(id: String): Exercise?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun seed(exercises: List<Exercise>)
    @Upsert suspend fun save(value: Exercise)

    @Query("SELECT * FROM training_programs ORDER BY active DESC, name") fun programs(): Flow<List<Program>>
    @Query("UPDATE training_programs SET active = 0 WHERE active = 1") suspend fun deactivatePrograms()
    @Upsert suspend fun save(value: Program)

    @Query("SELECT * FROM workout_schedule ORDER BY day, minute") fun schedule(): Flow<List<Schedule>>
    @Query("SELECT * FROM workout_schedule WHERE day BETWEEN :from AND :to ORDER BY day, minute")
    fun scheduleBetween(from: Long, to: Long): Flow<List<Schedule>>
    @Query("SELECT * FROM workout_schedule WHERE status = 'PLANNED' AND restDay = 0 AND day >= :from AND minute IS NOT NULL ORDER BY day, minute")
    suspend fun upcomingSchedule(from: Long): List<Schedule>
    @Query("SELECT * FROM workout_schedule WHERE id = :id") suspend fun schedule(id: String): Schedule?
    @Upsert suspend fun save(value: Schedule)

    @Transaction @Query("SELECT * FROM workout_sessions WHERE activeSlot = 1 LIMIT 1") fun active(): Flow<SessionDetail?>
    @Query("SELECT * FROM workout_sessions WHERE activeSlot = 1 LIMIT 1") suspend fun activeNow(): Session?
    @Query("SELECT * FROM workout_sessions WHERE id = :id") suspend fun session(id: String): Session?
    @Transaction @Query("SELECT * FROM workout_sessions WHERE id = :id") fun observeDetail(id: String): Flow<SessionDetail?>
    @Transaction @Query("SELECT * FROM workout_sessions WHERE id = :id") suspend fun detail(id: String): SessionDetail?
    @Transaction @Query("SELECT * FROM workout_sessions WHERE ended IS NOT NULL ORDER BY started DESC LIMIT :limit OFFSET :offset")
    fun history(limit: Int, offset: Int): Flow<List<SessionDetail>>
    @Transaction @Query("SELECT * FROM workout_sessions WHERE ended IS NOT NULL AND started >= :start AND started < :end ORDER BY started DESC")
    fun range(start: Long, end: Long): Flow<List<SessionDetail>>
    @Query("""
        SELECT s.* FROM workout_sets s
        JOIN session_exercises e ON e.id = s.sessionExerciseId
        JOIN workout_sessions w ON w.id = e.sessionId
        WHERE e.exerciseId = :exerciseId AND e.measure = :measure AND e.equipment = :equipment
          AND w.ended IS NOT NULL AND e.skipped = 0 AND s.completed = 1 AND s.kind != 'WARMUP'
          AND s.perHand = :perHand AND e.perSide = :perSide AND (:exclude IS NULL OR w.id != :exclude)
        ORDER BY w.ended DESC, s.position LIMIT 1
    """)
    suspend fun lastSet(exerciseId: String, measure: Measure, equipment: String, perHand: Boolean,
                        exclude: String? = null, perSide: Boolean = false): WorkoutSet?
    @Insert suspend fun insert(value: Session)
    @Update suspend fun update(value: Session)
    @Delete suspend fun delete(value: Session)

    @Query("SELECT * FROM session_exercises WHERE id = :id") suspend fun movement(id: String): SessionExercise?
    @Query("SELECT * FROM session_exercises WHERE sessionId = :sessionId ORDER BY position")
    suspend fun movements(sessionId: String): List<SessionExercise>
    @Insert suspend fun insert(value: SessionExercise)
    @Update suspend fun update(value: SessionExercise)
    @Delete suspend fun delete(value: SessionExercise)

    @Query("SELECT * FROM workout_sets WHERE id = :id") suspend fun set(id: String): WorkoutSet?
    @Query("SELECT * FROM workout_sets WHERE sessionExerciseId = :id ORDER BY position") suspend fun sets(id: String): List<WorkoutSet>
    @Insert suspend fun insert(value: WorkoutSet)
    @Update suspend fun update(value: WorkoutSet)
    @Delete suspend fun delete(value: WorkoutSet)
    @Query("DELETE FROM workout_sets WHERE sessionExerciseId = :id") suspend fun deleteSets(id: String)

    @Query("SELECT * FROM user_profile WHERE id = 1") fun profile(): Flow<Profile?>
    @Query("SELECT * FROM user_profile WHERE id = 1") suspend fun profileNow(): Profile?
    @Upsert suspend fun save(value: Profile)

    @Query("SELECT * FROM journal WHERE type = :type ORDER BY recorded DESC LIMIT :limit")
    fun journal(type: String, limit: Int): Flow<List<Journal>>
    @Query("SELECT * FROM journal WHERE type = :type AND recorded >= :start AND recorded < :end ORDER BY recorded")
    fun journalRange(type: String, start: Long, end: Long): Flow<List<Journal>>
    @Upsert suspend fun save(value: Journal)
    @Delete suspend fun delete(value: Journal)

    @Query("SELECT id, recorded, angle, measurementId FROM progress_photos ORDER BY recorded DESC") fun photos(): Flow<List<PhotoInfo>>
    @Query("SELECT jpegBase64 FROM progress_photos WHERE id = :id") suspend fun photo(id: String): String?
    @Upsert suspend fun save(value: ProgressPhoto)
    @Query("DELETE FROM progress_photos WHERE id = :id") suspend fun deletePhoto(id: String)
    @Query("DELETE FROM progress_photos") suspend fun clearPhotos()
    @Query("SELECT * FROM progress_photos") suspend fun allPhotos(): List<ProgressPhoto>
    @Insert suspend fun insertPhotos(values: List<ProgressPhoto>)

    @Query("SELECT * FROM rides WHERE started >= :start AND started < :end ORDER BY started")
    fun calendarRides(start: Long, end: Long): Flow<List<Ride>>
    @Query("SELECT * FROM workout_sessions WHERE started >= :start AND started < :end ORDER BY started")
    fun calendarSessions(start: Long, end: Long): Flow<List<Session>>
    @Query("SELECT * FROM rides ORDER BY started DESC") fun rides(): Flow<List<Ride>>
    @Query("SELECT * FROM ride_points WHERE rideId = :id ORDER BY stamp") fun route(id: String): Flow<List<RidePoint>>
    @Query("SELECT * FROM rides") suspend fun allRides(): List<Ride>
    @Query("SELECT * FROM ride_points") suspend fun allRidePoints(): List<RidePoint>
    @Query("DELETE FROM rides") suspend fun clearRides()
    @Insert suspend fun insertRides(values: List<Ride>)
    @Insert suspend fun insertRidePoints(values: List<RidePoint>)
    @Query("UPDATE rides SET metres = :metres, updated = :updated WHERE id = :id")
    suspend fun updateRide(id: String, metres: Double, updated: Long)
    @Transaction suspend fun recordPoint(point: RidePoint, metres: Double, updated: Long) {
        insertRidePoints(listOf(point))
        updateRide(point.rideId, metres, updated)
    }

    @Query("SELECT * FROM exercises") suspend fun allExercises(): List<Exercise>
    @Query("SELECT * FROM training_programs") suspend fun allPrograms(): List<Program>
    @Query("SELECT * FROM workout_schedule") suspend fun allSchedule(): List<Schedule>
    @Query("SELECT * FROM workout_sessions") suspend fun allSessions(): List<Session>
    @Query("SELECT * FROM session_exercises") suspend fun allMovements(): List<SessionExercise>
    @Query("SELECT * FROM workout_sets") suspend fun allSets(): List<WorkoutSet>
    @Query("SELECT * FROM user_goals") suspend fun allGoals(): List<Goal>
    @Query("SELECT * FROM journal") suspend fun allJournal(): List<Journal>

    @Query("DELETE FROM workout_sessions") suspend fun clearSessions()
    @Query("DELETE FROM workout_schedule") suspend fun clearSchedule()
    @Query("DELETE FROM training_programs") suspend fun clearPrograms()
    @Query("DELETE FROM exercises") suspend fun clearExercises()
    @Query("DELETE FROM user_profile") suspend fun clearProfile()
    @Query("DELETE FROM user_goals") suspend fun clearGoals()
    @Query("DELETE FROM journal") suspend fun clearJournal()
    @Insert suspend fun insertPrograms(values: List<Program>)
    @Insert suspend fun insertSchedule(values: List<Schedule>)
    @Insert suspend fun insertSessions(values: List<Session>)
    @Insert suspend fun insertMovements(values: List<SessionExercise>)
    @Insert suspend fun insertSets(values: List<WorkoutSet>)
    @Insert suspend fun insertGoals(values: List<Goal>)
    @Insert suspend fun insertJournal(values: List<Journal>)
}

@Database(
    entities = [Exercise::class, Program::class, Schedule::class, Session::class, SessionExercise::class,
        WorkoutSet::class, Profile::class, Goal::class, Journal::class, ProgressPhoto::class, Ride::class, RidePoint::class],
    autoMigrations = [AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
    version = 4
)
@TypeConverters(Columns::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun gymDao(): GymDao
}

val scheduleRestDayMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workout_schedule ADD COLUMN restDay INTEGER NOT NULL DEFAULT 0")
    }
}

@Module @InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): GymDatabase =
        Room.databaseBuilder(context, GymDatabase::class.java, "tnt-gym.db")
            .addMigrations(scheduleRestDayMigration)
            .build()
}
