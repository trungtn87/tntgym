package vn.tnt.gym

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import vn.tnt.gym.core.database.GymDatabase
import vn.tnt.gym.core.database.GymRepository
import vn.tnt.gym.core.model.*
import vn.tnt.gym.core.program.ProgramContent
import vn.tnt.gym.core.program.ProgramFile
import vn.tnt.gym.core.program.ProgramFormat
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ProgramImportFlowTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), GymDatabase::class.java)

    private fun file(): ProgramFile {
        val squat = Exercise(id = "import-squat", name = "Squat", muscle = "Chân", equipment = "Tay không",
            measure = Measure.BODY, instructions = "Hạ chậm", breathing = "Thở ra khi đứng lên")
        val rope = Exercise(id = "import-rope", name = "Nhảy dây", muscle = "Tim mạch", equipment = "Dây nhảy", measure = Measure.TIME)
        return ProgramFile(id = "two-week-test", program = ProgramContent(name = "Chu kỳ kiểm thử", weeks = 2,
            notes = "Tăng dần theo hồi phục", templates = listOf(
                Template(id = "easy", name = "Tuần đầu", notes = "Làm quen", estimatedMinutes = 15,
                    items = listOf(Prescription(squat.id, count = 1, minReps = 8, maxReps = 10, kind = SetKind.BODY))),
                Template(id = "next", name = "Tuần sau", estimatedMinutes = 25,
                    items = listOf(Prescription(squat.id, count = 2, minReps = 10, maxReps = 12, kind = SetKind.BODY))),
                Template(id = "rope", name = "Nhảy ngắn", items = listOf(Prescription(rope.id, count = 1,
                    seconds = 20, restSeconds = 40, kind = SetKind.TIMED)))
            ), cycle = listOf(CycleDay(1, 1, "easy"), CycleDay(1, 2, restDay = true),
                CycleDay(1, 3, "rope"), CycleDay(2, 1, "next"))), exercises = listOf(squat, rope))
    }

    @Test fun importIsAdditiveAndDuplicateOrCollidingFilesAreAtomic() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val repo = GymRepository(db, context)
            val profile = Profile(name = "Giữ hồ sơ", initialWeight = 70.0)
            val journal = Journal(type = "body", recorded = 100, metrics = mapOf("weight" to 70.0))
            val history = Session(title = "Buổi cũ", started = 100, ended = 200, zone = "UTC",
                status = Status.COMPLETED, activeSlot = null)
            val old = Program(name = "Giáo án cũ", active = true)
            repo.dao.save(profile)
            repo.dao.save(journal)
            repo.dao.save(old)
            repo.dao.insert(history)
            val source = ProgramFormat.read(ProgramFormat.write(file()))
            repo.dao.save(source.exercises.first().copy(instructions = "Hướng dẫn cũ", notes = "Ghi chú riêng",
                favorite = true, archived = true))
            val first = LocalDate.of(2027, 1, 4).toEpochDay()
            val imported = repo.importProgram(source, first, 420, activate = true)
            assertEquals(profile, repo.dao.profileNow())
            assertEquals(listOf(journal), repo.dao.allJournal())
            assertEquals(listOf(history), repo.dao.allSessions())
            assertEquals(imported.id, repo.dao.allPrograms().single { it.active }.id)
            assertEquals(2, repo.dao.allPrograms().size)
            val refreshed = checkNotNull(repo.dao.exercise("import-squat"))
            assertEquals("Hạ chậm", refreshed.instructions)
            assertEquals("Ghi chú riêng", refreshed.notes)
            assertTrue(refreshed.favorite)
            assertTrue(refreshed.archived)
            assertEquals(4, repo.dao.allSchedule().size)
            assertEquals(1, repo.dao.allSchedule().count { it.restDay })
            assertEquals(1, repo.dao.allSchedule().single { it.day == first }.items.single().count)
            assertEquals(2, repo.dao.allSchedule().single { it.day == first + 7 }.items.single().count)
            val before = repo.snapshot()
            assertTrue(runCatching { repo.importProgram(source, first, activate = true) }.isFailure)
            assertEquals(before, repo.snapshot())
            val collision = source.copy(id = "different-plan", exercises = source.exercises.map {
                if (it.id == "import-squat") it.copy(name = "Tên khác") else it
            })
            assertTrue(runCatching { repo.importProgram(collision, first + 14, activate = true) }.isFailure)
            assertEquals(before, repo.snapshot())
        } finally { db.close() }
    }

    @Test fun changingAnExistingCycleAnchorCannotPartiallyGenerateOrReactivateAStaleProgram() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val repo = GymRepository(db, context)
            val first = LocalDate.of(2027, 1, 4).toEpochDay()
            val program = repo.importProgram(file(), first, activate = true)
            val before = repo.snapshot()
            assertTrue(runCatching {
                repo.generateSchedule(program.copy(startDay = first + 7), emptySet(), null)
            }.isFailure)
            assertEquals(before, repo.snapshot())
            assertTrue(runCatching { repo.program(program.copy(startDay = first + 7)) }.isFailure)
            assertEquals(before, repo.snapshot())
            val other = Program(name = "Giáo án hiện tại mới", active = true)
            repo.program(other)
            repo.generateSchedule(program, emptySet(), null, activate = false)
            assertEquals(other.id, repo.dao.allPrograms().single { it.active }.id)
            assertEquals(before.schedule, repo.dao.allSchedule())
        } finally { db.close() }
    }

    @Test fun replacingPerSideExerciseDoesNotDoubleCountABilateralMovement() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val repo = GymRepository(db, context)
            repo.importProgram(file())
            val side = Exercise(id = "side-exercise", name = "Nâng chân mỗi bên", muscle = "Mông",
                equipment = "Tay không", measure = Measure.BODY)
            repo.dao.save(side)
            val id = repo.start("Tập từng bên", listOf(Prescription(side.id, count = 1, perSide = true, kind = SetKind.BODY)))
            val old = checkNotNull(repo.dao.detail(id)).movements.single().movement
            assertTrue(old.perSide)
            repo.replace(old.id, checkNotNull(repo.dao.exercise("import-squat")))
            val replaced = checkNotNull(repo.dao.detail(id)).movements.single().movement
            assertEquals("import-squat", replaced.exerciseId)
            assertFalse(replaced.perSide)
        } finally { db.close() }
    }

    @Test fun exactCyclePreservesMovedDaysAndSnapshotsPrescribedTime() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val repo = GymRepository(db, context)
            val first = LocalDate.of(2027, 1, 4).toEpochDay()
            val program = repo.importProgram(file(), first)
            val firstDay = repo.dao.allSchedule().single { it.day == first }
            repo.move(firstDay, first + 4, 600)
            repo.generateSchedule(program, emptySet(), null)
            assertEquals(5, repo.dao.allSchedule().size)
            assertEquals(Status.RESCHEDULED, repo.dao.schedule(firstDay.id)?.status)
            assertEquals(1, repo.dao.allSchedule().count { it.previousId == firstDay.id })
            val rest = repo.dao.allSchedule().single { it.restDay }
            assertTrue(runCatching { repo.start(rest.title, emptyList(), rest.id) }.isFailure)

            val earlier = repo.start("Lần trước", listOf(Prescription("import-rope", count = 1, seconds = 90, kind = SetKind.TIMED)))
            val oldSet = checkNotNull(repo.dao.detail(earlier)).movements.single().sets.single()
            repo.completeSet(oldSet.id, false)
            repo.finish(earlier, "", null, partial = false)
            val timed = repo.dao.allSchedule().single { it.day == first + 2 }
            val id = repo.start(timed.title, timed.items, timed.id)
            val active = checkNotNull(repo.dao.detail(id))
            assertEquals(20, active.movements.single().sets.single().seconds)
            assertEquals(20, active.movements.single().movement.targetSeconds)
            assertNull(active.movements.single().movement.targetMin)
            assertTrue(active.session.planNotes.contains("Tăng dần"))
            repo.finish(id, "", null, partial = true)

            val moved = repo.dao.allSchedule().single { it.previousId == firstDay.id }
            val body = repo.start(moved.title, moved.items, moved.id)
            val movement = checkNotNull(repo.dao.detail(body)).movements.single().movement
            assertTrue(movement.instructions.contains("Hạ chậm"))
            assertTrue(movement.instructions.contains("Thở ra"))
            val exercise = checkNotNull(repo.dao.exercise("import-squat"))
            repo.dao.save(exercise.copy(instructions = "Nội dung đã thay đổi"))
            assertEquals(movement, checkNotNull(repo.dao.detail(body)).movements.single().movement)
            val snapshot = repo.snapshot()
            val archive = vn.tnt.gym.core.backup.BackupFormat.read(
                vn.tnt.gym.core.backup.BackupFormat.write(snapshot, "test")).second
            assertEquals(snapshot, archive)
        } finally { db.close() }
    }

    @Test fun migrationFromSchemaThreePreservesExistingProgramAndSchedule() = runBlocking {
        val name = "program-migration-${newId()}.db"
        try {
            migrations.createDatabase(name, 3).use { old ->
                old.execSQL("""INSERT INTO training_programs (id,name,goal,startDay,weeks,templates,active,archived)
                    VALUES ('old-program','Giữ giáo án','Mục tiêu',20000,4,'[]',1,0)""")
                old.execSQL("""INSERT INTO workout_schedule (id,day,minute,title,items,status,previousId,programId,restDay)
                    VALUES ('old-day',20000,420,'Giữ lịch','[]','PLANNED',NULL,'old-program',0)""")
                old.execSQL("""INSERT INTO workout_sessions (id,title,started,zone,scheduleId,programId,ended,status,activeSlot,notes,rpe,timer)
                    VALUES ('old-session','Giữ lịch sử',100,'UTC',NULL,'old-program',200,'COMPLETED',NULL,'Ghi chú cũ',NULL,NULL)""")
            }
            val db = Room.databaseBuilder(context, GymDatabase::class.java, name).build()
            try {
                val dao = db.gymDao()
                val program = dao.allPrograms().single()
                assertEquals("Giữ giáo án", program.name)
                assertTrue(program.active)
                assertEquals(emptyList<CycleDay>(), program.cycle)
                assertEquals("", program.notes)
                assertNull(program.sourceId)
                val day = dao.allSchedule().single()
                assertEquals("Giữ lịch", day.title)
                assertEquals(420, day.minute)
                assertNull(day.estimatedMinutes)
                assertEquals("Ghi chú cũ", dao.allSessions().single().notes)
                assertEquals("", dao.allSessions().single().planNotes)
            } finally { db.close() }
        } finally { context.deleteDatabase(name) }
    }
}
