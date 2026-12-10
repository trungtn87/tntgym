package vn.tnt.gym.core.database

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import vn.tnt.gym.core.model.*
import vn.tnt.gym.core.program.ProgramFile
import vn.tnt.gym.core.program.ProgramFormat
import vn.tnt.gym.core.program.plannedSet
import vn.tnt.gym.core.program.mergeExerciseGuidance
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GymRepository @Inject constructor(
    private val db: GymDatabase,
    @ApplicationContext private val context: Context
) {
    val dao = db.gymDao()

    suspend fun seed() = withContext(Dispatchers.IO) {
        val list = context.assets.open("exercises-v1.json").bufferedReader().use {
            Json.decodeFromString<List<Exercise>>(it.readText())
        }
        dao.seed(list)
    }

    suspend fun profile(value: Profile) = dao.save(value)

    suspend fun program(value: Program) = db.withTransaction {
        ProgramFormat.validateCycle(value.weeks, value.templates, value.cycle)
        ProgramFormat.validateCycleAnchor(value, value.startDay, dao.allSchedule())
        if (value.active) dao.deactivatePrograms()
        dao.save(value)
    }

    suspend fun generateSchedule(program: Program, days: Set<Int>, minute: Int?, activate: Boolean = false) = db.withTransaction {
        require(program.templates.isNotEmpty() && (program.cycle.isNotEmpty() || days.isNotEmpty()) && program.weeks in 1..52) {
            "Giáo án cần có mẫu buổi và ngày tập hợp lệ."
        }
        require(minute == null || minute in 0..1439) { "Giờ tập không hợp lệ." }
        require(days.all { it in 1..7 }) { "Ngày trong tuần phải từ 1 đến 7." }
        ProgramFormat.validateCycle(program.weeks, program.templates, program.cycle)
        val current = dao.allPrograms().firstOrNull { it.id == program.id }
        val start = LocalDate.ofEpochDay(program.startDay
            ?: current?.startDay
            ?: LocalDate.now().toEpochDay())
        val scheduledProgram = program.copy(startDay = start.toEpochDay(), active = if (activate) true else current?.active ?: false)
        val existingSchedule = dao.allSchedule()
        ProgramFormat.validateCycleAnchor(scheduledProgram, start.toEpochDay(), existingSchedule)
        if (activate) {
            dao.deactivatePrograms()
        }
        // Calendar generation preserves the persisted active flag unless activation was requested.
        dao.save(scheduledProgram)
        if (program.cycle.isNotEmpty()) {
            val additions = ProgramFormat.pendingCycleSchedule(scheduledProgram, start.toEpochDay(), minute, existingSchedule)
            if (additions.isNotEmpty()) dao.insertSchedule(additions)
            return@withTransaction
        }
        val existing = existingSchedule.filter {
            it.programId == program.id || (it.restDay && it.status == Status.PLANNED)
        }.map { it.day }.toSet()
        var index = 0
        repeat(program.weeks * 7) { offset ->
            val day = start.plusDays(offset.toLong())
            if (day.dayOfWeek.value in days) {
                val template = program.templates[index++ % program.templates.size]
                if (day.toEpochDay() !in existing) {
                    dao.save(Schedule(day = day.toEpochDay(), minute = minute, title = template.name, items = template.items,
                        programId = program.id, notes = listOf(template.notes, program.notes).filter { it.isNotBlank() }.joinToString("\n\n"),
                        estimatedMinutes = template.estimatedMinutes))
                }
            }
        }
    }

    /** Import is additive: exercise/catalog checks and all inserts share one transaction. */
    suspend fun importProgram(file: ProgramFile, startDay: Long? = null, minute: Int? = null, activate: Boolean = false): Program =
        db.withTransaction {
            ProgramFormat.validate(file)
            require(minute == null || minute in 0..1439) { "Giờ tập không hợp lệ." }
            require(startDay == null || file.program.cycle.isNotEmpty()) {
                "Tệp này chỉ có mẫu buổi. Hãy nhập giáo án trước rồi chọn ngày tập để tạo lịch."
            }
            require(dao.allPrograms().none {
                it.sourceId == file.id && it.sourceRevision == file.revision && it.startDay == startDay
            }) { "Giáo án phiên bản này đã được nhập với ngày bắt đầu đã chọn. Hãy dùng bản đã có hoặc Sao chép để tạo chu kỳ mới." }
            val existing = dao.allExercises().associateBy { it.id }
            file.exercises.forEach { incoming ->
                val old = existing[incoming.id]
                require(old == null || (old.name == incoming.name && old.measure == incoming.measure &&
                    old.equipment == incoming.equipment && old.muscle == incoming.muscle)) {
                    "Mã bài tập ${incoming.id} đang được dùng cho nội dung khác. Đổi mã bài trong tệp rồi nhập lại."
                }
            }
            val content = file.program
            val imported = Program(name = content.name, goal = content.goal, startDay = startDay,
                weeks = content.weeks, templates = content.templates, active = activate, notes = content.notes,
                sourceId = file.id, sourceRevision = file.revision, cycle = content.cycle)
            // Validate dates before any writes, even though the transaction would also roll back.
            val schedule = startDay?.let { ProgramFormat.schedule(imported, it, minute) }.orEmpty()
            dao.seed(file.exercises.filter { it.id !in existing }.map { it.copy(favorite = false, archived = false, seedVersion = null) })
            file.exercises.forEach { incoming ->
                existing[incoming.id]?.let { dao.save(mergeExerciseGuidance(it, incoming)) }
            }
            if (activate) dao.deactivatePrograms()
            dao.save(imported)
            if (schedule.isNotEmpty()) dao.insertSchedule(schedule)
            imported
        }

    suspend fun move(value: Schedule, day: Long, minute: Int?) = db.withTransaction {
        val current = dao.schedule(value.id) ?: return@withTransaction
        movePlanned(current, day, minute)
    }

    suspend fun moveMany(ids: Set<String>, days: Long): Int = db.withTransaction {
        require(days in -365..365 && days != 0L)
        ids.count { id ->
            val current = dao.schedule(id)
            current != null && movePlanned(current, current.day + days, current.minute)
        }
    }

    private suspend fun movePlanned(current: Schedule, day: Long, minute: Int?): Boolean {
        if (current.status != Status.PLANNED || (current.day == day && current.minute == minute)) return false
        dao.save(current.copy(status = Status.RESCHEDULED))
        dao.save(current.copy(id = newId(), day = day, minute = minute, previousId = current.id))
        return true
    }

    suspend fun skip(id: String) = db.withTransaction {
        val value = dao.schedule(id) ?: return@withTransaction
        if (value.status == Status.PLANNED) dao.save(value.copy(status = Status.SKIPPED))
    }

    suspend fun start(title: String, items: List<Prescription>, scheduleId: String? = null, programId: String? = null,
                      planNotes: String = ""): String =
        db.withTransaction {
            dao.activeNow()?.let { return@withTransaction it.id }
            val planned = scheduleId?.let { dao.schedule(it) }
            check(scheduleId == null || (planned?.status == Status.PLANNED && !planned.restDay)) { "Buổi này đã được xử lý." }
            val session = Session(
                title = planned?.title ?: title,
                started = System.currentTimeMillis(),
                zone = ZoneId.systemDefault().id,
                scheduleId = scheduleId,
                programId = planned?.programId ?: programId,
                planNotes = planned?.notes ?: planNotes
            )
            dao.insert(session)
            (planned?.items ?: items).forEachIndexed { index, prescription ->
                val exercise = checkNotNull(dao.exercise(prescription.exerciseId)) { "Không tìm thấy bài tập." }
                insertMovement(session.id, index, exercise, prescription)
            }
            planned?.let { dao.save(it.copy(status = Status.IN_PROGRESS)) }
            session.id
        }

    suspend fun repeat(detail: SessionDetail): String = db.withTransaction {
        dao.activeNow()?.let { return@withTransaction it.id }
        val new = Session(title = detail.session.title, started = System.currentTimeMillis(), zone = ZoneId.systemDefault().id,
            programId = detail.session.programId, planNotes = detail.session.planNotes)
        dao.insert(new)
        detail.movements.forEach { entry ->
            val movement = entry.movement.copy(id = newId(), sessionId = new.id, skipped = false)
            dao.insert(movement)
            entry.sets.forEach { dao.insert(it.copy(id = newId(), sessionExerciseId = movement.id, completed = false)) }
        }
        new.id
    }

    private suspend fun insertMovement(sessionId: String, position: Int, exercise: Exercise, item: Prescription) {
        val movement = SessionExercise(
            sessionId = sessionId, exerciseId = exercise.id, position = position, name = exercise.name,
            muscle = exercise.muscle, equipment = exercise.equipment, measure = exercise.measure, video = exercise.video,
            restSeconds = item.restSeconds,
            targetMin = item.minReps.takeUnless { exercise.measure in setOf(Measure.TIME, Measure.CARDIO) },
            targetMax = item.maxReps.takeUnless { exercise.measure in setOf(Measure.TIME, Measure.CARDIO) },
            plannedSets = item.count, notes = item.notes, group = item.group,
            targetSeconds = item.seconds, targetDistanceKm = item.distanceKm, perSide = item.perSide,
            instructions = exerciseInstructions(exercise)
        )
        dao.insert(movement)
        populate(movement, item)
    }

    private suspend fun populate(movement: SessionExercise, item: Prescription) {
        val perHand = item.perHand && movement.equipment == "Dumbbell"
        val previous = dao.lastSet(movement.exerciseId, movement.measure, movement.equipment, perHand, perSide = movement.perSide)
        repeat(item.count) { position ->
            dao.insert(plannedSet(item, movement, position, previous))
        }
    }

    suspend fun addExercise(sessionId: String, exercise: Exercise) = db.withTransaction {
        if (dao.session(sessionId)?.activeSlot != 1) return@withTransaction
        val next = (dao.movements(sessionId).maxOfOrNull { it.position } ?: -1) + 1
        insertMovement(sessionId, next, exercise, Prescription(exerciseId = exercise.id, kind = when (exercise.measure) {
            Measure.BODY -> SetKind.BODY
            Measure.TIME, Measure.CARDIO -> SetKind.TIMED
            else -> SetKind.WORK
        }))
    }

    suspend fun replace(movementId: String, exercise: Exercise) = db.withTransaction {
        val old = dao.movement(movementId) ?: return@withTransaction
        if (dao.session(old.sessionId)?.activeSlot != 1) return@withTransaction
        check(dao.sets(old.id).none { it.completed }) { "Hãy bỏ đánh dấu các set đã tập trước khi đổi bài." }
        val compatible = old.measure == exercise.measure
        val sameExercise = old.exerciseId == exercise.id
        val timed = exercise.measure in setOf(Measure.TIME, Measure.CARDIO)
        val new = old.copy(exerciseId = exercise.id, name = exercise.name, muscle = exercise.muscle,
            equipment = exercise.equipment, measure = exercise.measure, video = exercise.video, skipped = false,
            targetMin = old.targetMin.takeIf { compatible && !timed }, targetMax = old.targetMax.takeIf { compatible && !timed },
            targetSeconds = old.targetSeconds.takeIf { compatible && timed },
            targetDistanceKm = old.targetDistanceKm.takeIf { compatible && exercise.measure == Measure.CARDIO },
            notes = old.notes.takeIf { sameExercise }.orEmpty(),
            instructions = exerciseInstructions(exercise), perSide = old.perSide.takeIf { compatible && sameExercise } ?: false)
        dao.deleteSets(old.id)
        dao.update(new)
        populate(new, Prescription(exerciseId = exercise.id, count = old.plannedSets ?: 3,
            minReps = new.targetMin ?: 8, maxReps = new.targetMax ?: 12, restSeconds = old.restSeconds,
            seconds = new.targetSeconds, distanceKm = new.targetDistanceKm, perSide = new.perSide,
            kind = when (exercise.measure) { Measure.TIME, Measure.CARDIO -> SetKind.TIMED; Measure.BODY -> SetKind.BODY; else -> SetKind.WORK }))
    }

    suspend fun reorder(movementId: String, direction: Int) = db.withTransaction {
        val value = dao.movement(movementId) ?: return@withTransaction
        val all = dao.movements(value.sessionId)
        val other = all.getOrNull(all.indexOf(value) + direction) ?: return@withTransaction
        dao.update(value.copy(position = other.position))
        dao.update(other.copy(position = value.position))
    }

    suspend fun movementNotes(id: String, value: String) = db.withTransaction {
        dao.movement(id)?.let { dao.update(it.copy(notes = value)) }
    }

    suspend fun toggleSkipped(id: String) = db.withTransaction {
        val value = dao.movement(id) ?: return@withTransaction
        check(dao.sets(id).none { it.completed }) { "Bài này đã có set hoàn thành." }
        dao.update(value.copy(skipped = !value.skipped))
    }

    suspend fun addSet(movementId: String) = db.withTransaction {
        val movement = dao.movement(movementId) ?: return@withTransaction
        val last = dao.sets(movement.id).lastOrNull()
        val value = last?.copy(id = newId(), position = last.position + 1, completed = false)
            ?: WorkoutSet(sessionExerciseId = movement.id, position = 0)
        dao.insert(value)
    }

    suspend fun deleteSet(value: WorkoutSet) = dao.delete(value)

    suspend fun changeSet(id: String, transform: (WorkoutSet) -> WorkoutSet) = db.withTransaction {
        val current = dao.set(id) ?: return@withTransaction
        val movement = dao.movement(current.sessionExerciseId) ?: return@withTransaction
        val next = transform(current)
        require(!next.completed || next.validFor(movement.measure)) { "Nhập kết quả hợp lệ trước khi đánh dấu hoàn thành." }
        dao.update(next)
    }

    fun boot(): Int? = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }

    suspend fun completeSet(id: String, autoRest: Boolean): Pair<String, RestTimer>? = db.withTransaction {
        val current = dao.set(id) ?: return@withTransaction null
        val movement = dao.movement(current.sessionExerciseId) ?: return@withTransaction null
        val session = dao.session(movement.sessionId) ?: return@withTransaction null
        require(current.completed || (!movement.skipped && current.validFor(movement.measure))) {
            "Nhập kết quả hợp lệ trước khi đánh dấu hoàn thành."
        }
        dao.update(current.copy(completed = !current.completed))
        if (session.activeSlot != 1 || current.completed || !autoRest || movement.restSeconds <= 0) return@withTransaction null
        val timer = RestTimer(SystemClock.elapsedRealtime() + movement.restSeconds * 1000L, boot())
        dao.update(session.copy(timer = timer))
        session.id to timer
    }

    suspend fun timer(sessionId: String, change: (RestTimer?) -> RestTimer?): RestTimer? = db.withTransaction {
        val value = dao.session(sessionId) ?: return@withTransaction null
        if (value.activeSlot != 1) return@withTransaction null
        val next = change(value.timer)
        dao.update(value.copy(timer = next))
        next
    }

    fun remaining(timer: RestTimer): Long = timer.remainingPaused
        ?: if (timer.bootCount != null && timer.bootCount == boot()) {
            (timer.deadlineElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        } else 0

    suspend fun finish(id: String, notes: String, rpe: Double?, partial: Boolean) = db.withTransaction {
        val value = dao.session(id) ?: return@withTransaction
        if (value.activeSlot != 1) return@withTransaction
        val detail = checkNotNull(dao.detail(id))
        val performed = detail.movements.any { !it.movement.skipped && it.sets.any(WorkoutSet::completed) }
        require(performed || partial) { "Buổi tập chưa có set hoàn thành. Hãy chọn lưu buổi tập dở." }
        val status = if (partial) Status.PARTIAL else Status.COMPLETED
        dao.update(value.copy(ended = System.currentTimeMillis().coerceAtLeast(value.started), status = status,
            activeSlot = null, notes = notes, rpe = rpe, timer = null))
        value.scheduleId?.let { dao.schedule(it) }?.let { dao.save(it.copy(status = status)) }
    }

    suspend fun changeSession(id: String, notes: String, rpe: Double?) = db.withTransaction {
        dao.session(id)?.let { dao.update(it.copy(notes = notes, rpe = rpe)) }
    }

    suspend fun deleteSession(id: String) = db.withTransaction {
        val value = dao.session(id) ?: return@withTransaction
        value.scheduleId?.let { dao.schedule(it) }?.let { dao.save(it.copy(status = Status.PLANNED)) }
        dao.delete(value)
    }

    suspend fun snapshot(includePhotos: Boolean = true): Archive = db.withTransaction { readArchive(includePhotos) }

    private fun exerciseInstructions(exercise: Exercise): String = listOf(
        exercise.instructions,
        exercise.breathing.takeIf { it.isNotBlank() }?.let { "Nhịp thở: $it" }.orEmpty(),
        exercise.mistakes.takeIf { it.isNotBlank() }?.let { "Lỗi thường gặp: $it" }.orEmpty(),
        exercise.safety.takeIf { it.isNotBlank() }?.let { "Lưu ý: $it" }.orEmpty()
    ).filter { it.isNotBlank() }.joinToString("\n\n")

    private suspend fun readArchive(includePhotos: Boolean) = Archive(dao.allExercises(), dao.allPrograms(), dao.allSchedule(), dao.allSessions(),
        dao.allMovements(), dao.allSets(), dao.profileNow(), dao.allGoals(), dao.allJournal(), if (includePhotos) dao.allPhotos() else emptyList(),
        rides = dao.allRides(), ridePoints = dao.allRidePoints())

    suspend fun restore(archive: Archive, safetyCopy: suspend (Archive) -> Unit) = db.withTransaction {
        safetyCopy(readArchive(true))
        dao.clearSessions()
        dao.clearSchedule()
        dao.clearPrograms()
        dao.clearExercises()
        dao.clearProfile()
        dao.clearGoals()
        dao.clearJournal()
        dao.clearPhotos()
        dao.clearRides()
        dao.seed(archive.exercises)
        dao.insertPrograms(archive.programs)
        dao.insertSchedule(archive.schedule)
        dao.insertSessions(archive.sessions.map { it.copy(timer = null) })
        dao.insertMovements(archive.movements)
        dao.insertSets(archive.sets)
        archive.profile?.let { dao.save(it) }
        dao.insertGoals(archive.goals)
        dao.insertJournal(archive.journal)
        dao.insertPhotos(archive.photos)
        dao.insertRides(archive.rides)
        dao.insertRidePoints(archive.ridePoints)
        check(readArchive(true).counts() == archive.counts()) { "Số bản ghi sau khôi phục không khớp." }
    }
}
