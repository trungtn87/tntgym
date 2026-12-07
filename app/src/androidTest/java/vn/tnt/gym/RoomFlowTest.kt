package vn.tnt.gym

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import vn.tnt.gym.core.backup.BackupFormat
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.database.GymDatabase
import vn.tnt.gym.core.database.GymRepository
import vn.tnt.gym.core.database.scheduleRestDayMigration
import vn.tnt.gym.core.model.*
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomFlowTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), GymDatabase::class.java)

    @Test fun scheduleMigrationKeepsExistingRows() {
        val name = "tnt-migration-${newId()}.db"
        try {
            migrations.createDatabase(name, 1).use { old ->
                old.execSQL("""
                    INSERT INTO workout_schedule (id, day, minute, title, items, status, previousId, programId)
                    VALUES ('plan', 20000, 1020, 'Tập chân', '[]', 'PLANNED', NULL, NULL)
                """.trimIndent())
            }
            migrations.runMigrationsAndValidate(name, 2, true, scheduleRestDayMigration).use { db ->
                db.query("SELECT title, restDay FROM workout_schedule WHERE id = 'plan'").use { row ->
                    assertTrue(row.moveToFirst())
                    assertEquals("Tập chân", row.getString(0))
                    assertEquals(0, row.getInt(1))
                }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun cyclingMigrationPreservesJourneysThroughBackup() = runBlocking {
        val name = "tnt-cycling-${newId()}.db"
        try {
            migrations.createDatabase(name, 2).close()
            val db = Room.databaseBuilder(context, GymDatabase::class.java, name).build()
            try {
                val repository = GymRepository(db, context)
                val dao = db.gymDao()
                val ride = Ride(started = 1000)
                val first = RidePoint(ride.id, 3000, 10.0, 106.0, 5f, true)
                val next = first.copy(stamp = 13000, lat = 10.001, newSegment = false)
                dao.insertRides(listOf(ride))
                dao.recordPoint(first, 0.0, 1000)
                dao.recordPoint(next, 111.2, 11000)
                val backup = BackupFormat.read(BackupFormat.write(repository.snapshot(), "test")).second
                dao.clearRides()
                assertTrue(dao.route(ride.id).first().isEmpty())
                repository.restore(backup) {}
                assertEquals(listOf(first, next), dao.route(ride.id).first())
                assertEquals(111.2, dao.rides().first().single().metres, 0.01)
            } finally { db.close() }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun scheduledWorkoutSnapshotsAndRoundTrips() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val repo = GymRepository(db, context)
            repo.seed()
            assertTrue(repo.dao.allExercises().size >= 150)
            val bench = checkNotNull(repo.dao.exercise("v1-bench-press"))
            repo.dao.save(bench.copy(favorite = true, notes = "Cá nhân"))
            repo.seed()
            assertEquals("Cá nhân", repo.dao.exercise(bench.id)?.notes)
            val first = LocalDate.now().toEpochDay()
            val item = Prescription(bench.id, count = 1, load = 50.0)
            val template = Template(name = "Tập ngực", items = listOf(item))
            val program = Program(name = "Giáo án", templates = listOf(template), active = true)
            repo.program(program)
            val schedule = Schedule(day = first, title = "Tập ngực", items = listOf(item), programId = program.id)
            repo.dao.save(schedule)
            listOf(async { repo.move(schedule, first + 1, 600) }, async { repo.move(schedule, first + 1, 600) }).awaitAll()
            val moved = repo.dao.allSchedule().single { it.previousId == schedule.id }
            assertEquals(Status.RESCHEDULED, repo.dao.schedule(schedule.id)?.status)
            val ids = List(5) { async { repo.start("Tập", emptyList(), moved.id) } }.awaitAll()
            assertEquals(1, ids.distinct().size)
            repo.program(program.copy(templates = listOf(template.copy(items = listOf(item.copy(load = 100.0))))))
            val active = checkNotNull(repo.dao.active().first())
            assertEquals(50.0, active.movements.single().sets.single().load!!, 0.001)
            val set = active.movements.single().sets.single()
            repo.changeSet(set.id) { it.copy(reps = 8) }
            val timer = checkNotNull(repo.completeSet(set.id, autoRest = true)).second
            assertTrue(repo.remaining(timer) in 1..90000)
            repo.finish(active.session.id, "Kiểm tra", 7.0, partial = false)
            assertEquals(Status.COMPLETED, repo.dao.schedule(moved.id)?.status)
            val snapshot = repo.snapshot()
            val verified = BackupFormat.read(BackupFormat.write(snapshot, "test")).second
            repo.deleteSession(active.session.id)
            var preserved: Archive? = null
            repo.restore(verified) { preserved = it }
            assertEquals(0, preserved?.sessions?.size)
            assertEquals(snapshot, repo.snapshot())
            val dangling = snapshot.copy(sets = snapshot.sets + set.copy(id = "bad", sessionExerciseId = "missing"))
            assertTrue(runCatching { repo.restore(dangling) {} }.isFailure)
            assertEquals(snapshot, repo.snapshot())
        } finally { db.close() }
    }

    @Test fun summarizesThreeYearsOfSyntheticHistory() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val day = 86_400_000L
            val start = 1_600_000_000_000L
            val sessions = List(1095) { index ->
                val time = start + day * index
                Session(id = "qa-session-$index", title = "QA dữ liệu dài hạn", started = time, ended = time + 3_600_000,
                    zone = "UTC", status = Status.COMPLETED, activeSlot = null)
            }
            val movements = sessions.mapIndexed { index, session ->
                SessionExercise(id = "qa-exercise-$index", sessionId = session.id, exerciseId = "qa-bench",
                    position = 0, name = "QA bench", muscle = "Ngực", equipment = "Barbell", measure = Measure.LOAD)
            }
            val sets = movements.mapIndexed { index, movement ->
                WorkoutSet(id = "qa-set-$index", sessionExerciseId = movement.id, position = 0,
                    reps = 10, load = 20.0, completed = true)
            }
            dao.insertSessions(sessions)
            dao.insertMovements(movements)
            dao.insertSets(sets)
            val total = Analytics.summarize(dao.range(start, start + day * 1095).first())
            assertEquals(1095, total.sessions)
            assertEquals(10950, total.reps)
            assertEquals(219000.0, total.volume, 0.001)
            assertEquals(30, dao.range(start + day * 1065, start + day * 1095).first().size)
        } finally { db.close() }
    }

    @Test fun activeSessionSurvivesClosingAndReopeningRoomDatabase() = runBlocking {
        val name = "tnt-test-${newId()}.db"
        fun open() = Room.databaseBuilder(context, GymDatabase::class.java, name).build()
        try {
            val first = open()
            val id = try {
                val repo = GymRepository(first, context)
                repo.seed()
                val exercise = checkNotNull(repo.dao.exercise("v1-bench-press"))
                val session = repo.start("Tập", listOf(Prescription(exercise.id, count = 1)))
                val set = checkNotNull(repo.dao.detail(session)).movements.single().sets.single()
                repo.changeSet(set.id) { it.copy(load = 55.0, reps = 7) }
                session
            } finally { first.close() }
            val reopened = open()
            try {
                val active = checkNotNull(reopened.gymDao().active().first())
                assertEquals(id, active.session.id)
                assertEquals(55.0, active.movements.single().sets.single().load!!, 0.001)
                assertEquals(7, active.movements.single().sets.single().reps)
            } finally { reopened.close() }
        } finally { context.deleteDatabase(name) }
    }
}
