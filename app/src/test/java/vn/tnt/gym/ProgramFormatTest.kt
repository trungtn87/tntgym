package vn.tnt.gym

import org.junit.Assert.*
import org.junit.Test
import vn.tnt.gym.core.model.*
import vn.tnt.gym.core.program.*
import java.io.ByteArrayInputStream
import java.time.LocalDate

class ProgramFormatTest {
    private val squat = Exercise(id = "home-squat", name = "Squat chạm ghế", muscle = "Mông và chân", equipment = "Bodyweight", measure = Measure.BODY,
        instructions = "Hạ chậm, đứng lên có kiểm soát.")
    private val bike = Exercise(id = "home-bike", name = "Đạp xe", muscle = "Toàn thân", equipment = "Xe đạp", measure = Measure.CARDIO)
    private val main1 = Template(id = "main-w1", name = "Làm quen", items = listOf(Prescription(squat.id, count = 1, minReps = 8, maxReps = 10,
        kind = SetKind.BODY, rir = 3.0, notes = "Giữ kỹ thuật")), notes = "Khởi động 4 phút", estimatedMinutes = 20)
    private val main2 = main1.copy(id = "main-w2", name = "Tăng dần", items = listOf(main1.items.single().copy(count = 2)))
    private val ride = Template(id = "ride", name = "Đạp xe vừa sức", items = listOf(Prescription(bike.id, count = 1,
        restSeconds = 0, seconds = 3600, kind = SetKind.TIMED)), estimatedMinutes = 60)
    private fun file() = ProgramFile(id = "test-home-cycle", revision = 2,
        program = ProgramContent(name = "Chu kỳ tại nhà", goal = "Tăng sức bền", weeks = 2, notes = "Tăng khi hồi phục tốt",
            templates = listOf(main1, main2, ride), cycle = listOf(
                CycleDay(1, 1, main1.id), CycleDay(1, 2, ride.id), CycleDay(1, 3, restDay = true, title = "Nghỉ"),
                CycleDay(2, 1, main2.id), CycleDay(2, 2, ride.id)
            )), exercises = listOf(squat, bike))
    private fun rejected(message: String, operation: () -> Unit) {
        try { operation(); fail("Expected rejection: $message") }
        catch (error: IllegalArgumentException) { assertTrue(error.message.orEmpty(), error.message.orEmpty().contains(message)) }
    }

    @Test fun portablePlanRoundTripsWithoutCalendarOrPersonalHistory() {
        val original = file()
        assertEquals(original, ProgramFormat.read(ProgramFormat.write(original)))
        val program = Program(name = original.program.name, goal = original.program.goal, weeks = 2,
            templates = original.program.templates, sourceId = original.id, sourceRevision = original.revision,
            cycle = original.program.cycle, notes = original.program.notes, startDay = 20000, active = true)
        val exported = ProgramFormat.toFile(program, listOf(squat.copy(favorite = true), bike))
        assertEquals(original, exported)
        val raw = ProgramFormat.write(exported).decodeToString()
        assertFalse(raw.contains("startDay"))
        assertFalse(raw.contains("sessions"))
        assertFalse(raw.contains("profile"))
        assertFalse(exported.exercises.any { it.favorite || it.archived })
    }

    @Test fun wrongVersionAndBackupFilesHaveClearErrors() {
        val raw = ProgramFormat.write(file()).decodeToString()
        rejected("Phiên bản") { ProgramFormat.read(raw.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2").encodeToByteArray()) }
        rejected("không phải tệp giáo án") { ProgramFormat.read("{\"schema\":1,\"data\":\"backup\"}".encodeToByteArray()) }
        rejected("JSON hợp lệ") { ProgramFormat.read("broken".encodeToByteArray()) }
        rejected("Cấu trúc giáo án") { ProgramFormat.read(raw.replace("\"revision\": 2", "\"revision\": \"wrong\"").encodeToByteArray()) }
    }

    @Test fun explicitStableIdsAreRequiredEvenThoughDatabaseModelsHaveDefaults() {
        val raw = ProgramFormat.write(file()).decodeToString()
        rejected("mã id") { ProgramFormat.read(raw.replace("\"id\": \"home-squat\",", "").encodeToByteArray()) }
        rejected("mã id") { ProgramFormat.read(raw.replace("\"id\": \"main-w1\",", "").encodeToByteArray()) }
        rejected("Mã giáo án") { ProgramFormat.validate(file().copy(id = "../bad")) }
    }

    @Test fun duplicateAndMissingReferencesAreRejected() {
        val source = file()
        rejected("Mã bài tập bị trùng") { ProgramFormat.validate(source.copy(exercises = source.exercises + squat)) }
        rejected("Mã mẫu buổi bị trùng") { ProgramFormat.validate(source.copy(program = source.program.copy(templates = source.program.templates + main1))) }
        rejected("Không tìm thấy bài tập") { ProgramFormat.validate(source.copy(exercises = listOf(bike))) }
        rejected("mẫu buổi không tồn tại") {
            ProgramFormat.validate(source.copy(program = source.program.copy(cycle = listOf(CycleDay(1, 1, "missing")))))
        }
        rejected("ngày bị trùng") {
            ProgramFormat.validate(source.copy(program = source.program.copy(cycle = source.program.cycle + source.program.cycle.first())))
        }
        rejected("Ngày nghỉ") {
            ProgramFormat.validate(source.copy(program = source.program.copy(cycle = listOf(CycleDay(1, 1, main1.id, restDay = true)))))
        }
    }

    @Test fun targetUnitsAndRangesAreChecked() {
        fun target(item: Prescription, exercise: Exercise) = ProgramFile(id = "valid-id",
            program = ProgramContent(name = "Bài thử", templates = listOf(Template(id = "t", name = "Tập", items = listOf(item)))), exercises = listOf(exercise))
        val timed = bike.copy(id = "timer", measure = Measure.TIME)
        rejected("cần seconds") { ProgramFormat.validate(target(Prescription(timed.id), timed)) }
        rejected("cần thời gian") { ProgramFormat.validate(target(Prescription(bike.id), bike)) }
        rejected("đo theo số lần") { ProgramFormat.validate(target(Prescription(squat.id, seconds = 30), squat)) }
        rejected("không dùng tải tạ") { ProgramFormat.validate(target(Prescription(squat.id, load = 5.0), squat)) }
        rejected("không dùng distanceKm") { ProgramFormat.validate(target(Prescription(timed.id, seconds = 30, distanceKm = 2.0), timed)) }
        rejected("Số hiệp") { ProgramFormat.validate(target(Prescription(squat.id, count = 0), squat)) }
        rejected("Thời gian nghỉ") { ProgramFormat.validate(target(Prescription(squat.id, restSeconds = -1), squat)) }
        rejected("Khoảng số lần") { ProgramFormat.validate(target(Prescription(squat.id, minReps = 12, maxReps = 8), squat)) }
        rejected("RIR/RPE") { ProgramFormat.validate(target(Prescription(squat.id, rir = Double.NaN), squat)) }
        rejected("Quãng đường") { ProgramFormat.validate(target(Prescription(bike.id, distanceKm = Double.POSITIVE_INFINITY), bike)) }
        ProgramFormat.validate(target(Prescription(timed.id, seconds = 20, perSide = true), timed))
        ProgramFormat.validate(target(Prescription(bike.id, distanceKm = 12.5), bike))
    }

    @Test fun exactWeeksRestDaysAndRelativeStartArePreserved() {
        val source = file().program
        val program = Program(id = "local-cycle", name = source.name, weeks = source.weeks, notes = source.notes,
            templates = source.templates, cycle = source.cycle)
        val start = LocalDate.of(2026, 12, 14).toEpochDay()
        val schedule = ProgramFormat.schedule(program, start, 420)
        assertEquals(listOf(start, start + 1, start + 2, start + 7, start + 8), schedule.map { it.day })
        assertEquals(1, schedule[0].items.single().count)
        assertEquals(2, schedule[3].items.single().count)
        assertTrue(schedule[2].restDay)
        assertTrue(schedule[2].items.isEmpty())
        assertNull(schedule[2].minute)
        assertEquals(420, schedule[0].minute)
        assertEquals(3600, schedule[1].items.single().seconds)
        assertEquals(60, schedule[1].estimatedMinutes)
        assertTrue(schedule[0].notes.contains("Khởi động 4 phút"))
        assertTrue(schedule[0].notes.contains(source.notes))
        assertEquals(schedule, ProgramFormat.schedule(program, start, 420))
        assertNotEquals(schedule.map { it.id }, ProgramFormat.schedule(program, start + 28, 420).map { it.id })
        rejected("phạm vi") { ProgramFormat.schedule(program.copy(cycle = listOf(CycleDay(3, 1, main1.id))), start, null) }
    }

    @Test fun prescribedDurationWinsOverPreviousWorkoutAndDoesNotInventDistance() {
        val movement = SessionExercise(id = "mv", sessionId = "session", exerciseId = bike.id, position = 0,
            name = bike.name, muscle = bike.muscle, equipment = bike.equipment, measure = Measure.CARDIO)
        val previous = WorkoutSet(sessionExerciseId = "old", position = 0, seconds = 7200, distanceKm = 30.0, reps = 99, speedKmh = 15.0)
        val set = plannedSet(ride.items.single(), movement, 0, previous)
        assertEquals(3600, set.seconds)
        assertNull(set.distanceKm)
        assertNull(set.reps)
        assertNull(set.speedKmh)
        assertFalse(set.completed)
        val distance = plannedSet(Prescription(bike.id, distanceKm = 10.0), movement, 0, previous)
        assertNull(distance.seconds)
        assertEquals(10.0, distance.distanceKm!!, 0.0)
        val bodyMovement = movement.copy(exerciseId = squat.id, measure = Measure.BODY)
        val body = plannedSet(main1.items.single(), bodyMovement, 0, previous)
        assertEquals(10, body.reps)
        assertNull(body.seconds)
        assertNull(body.distanceKm)
    }

    @Test fun generatedCycleCannotBeReanchoredEvenWhenDatesOverlapOrProgramMetadataWasEdited() {
        val content = file().program
        val start = LocalDate.of(2026, 12, 14).toEpochDay()
        val program = Program(id = "anchored", name = content.name, weeks = 4, startDay = start,
            templates = content.templates,
            cycle = (1..4).flatMap { week -> (1..7).map { day -> CycleDay(week, day, main1.id) } })
        val generated = ProgramFormat.schedule(program, start, null)
        assertEquals(28, generated.size)
        rejected("Sao chép") { ProgramFormat.pendingCycleSchedule(program.copy(startDay = start + 7), start + 7, null, generated) }
        rejected("Sao chép") { ProgramFormat.validateCycleAnchor(program.copy(startDay = start + 7), start + 7, generated) }
        rejected("Sao chép") { ProgramFormat.validateCycleAnchor(program.copy(startDay = null), null, generated) }
        // A fresh copy/new import has a different local program id and may choose any anchor.
        val copy = program.copy(id = "fresh-copy", startDay = start + 7)
        assertEquals(28, ProgramFormat.pendingCycleSchedule(copy, start + 7, null, generated).size)
    }

    @Test fun sameStartIsIdempotentAfterMovesCompletionAndChangedDisplayedDates() {
        val content = file().program
        val start = LocalDate.of(2026, 12, 14).toEpochDay()
        val program = Program(id = "idempotent", name = content.name, weeks = content.weeks, startDay = start,
            templates = content.templates, cycle = content.cycle)
        val generated = ProgramFormat.schedule(program, start, null)
        val moved = generated.first().copy(id = "moved-copy", previousId = generated.first().id, day = start + 20)
        val existing = generated.mapIndexed { index, row -> when (index) {
            0 -> row.copy(status = Status.RESCHEDULED)
            1 -> row.copy(status = Status.COMPLETED)
            else -> row
        } } + moved
        assertTrue(ProgramFormat.pendingCycleSchedule(program, start, 500, existing).isEmpty())
        rejected("Sao chép") { ProgramFormat.pendingCycleSchedule(program, start + 7, null, existing) }
        // Guard relies on identity, so even an edited row date cannot disguise a changed anchor.
        val shiftedRows = existing.map { it.copy(day = it.day + 7) }
        rejected("Sao chép") { ProgramFormat.pendingCycleSchedule(program.copy(startDay = start + 7), start + 7, null, shiftedRows) }
    }

    @Test fun sizeDepthUnknownFieldsAndUnsafeVideoLinksAreRejected() {
        rejected("2 MiB") { ProgramFormat.read(ByteArray(ProgramFormat.maximum + 1)) }
        rejected("2 MiB") { ProgramFormat.bounded(ByteArrayInputStream(ByteArray(ProgramFormat.maximum + 1))) }
        rejected("lồng nhau") { ProgramFormat.read(("[".repeat(40) + "]".repeat(40)).encodeToByteArray()) }
        val raw = ProgramFormat.write(file()).decodeToString()
        rejected("Cấu trúc giáo án") { ProgramFormat.read(raw.replace("\"revision\": 2", "\"unknownField\": true, \"revision\": 2").encodeToByteArray()) }
        rejected("Liên kết video") { ProgramFormat.validate(file().copy(exercises = listOf(squat.copy(video = "javascript:alert(1)"), bike))) }
    }

    @Test fun timeAndPerSideLabelsDoNotUseRepetitions() {
        assertEquals("1 hiệp × 60 phút", ride.items.single().targetLabel(Measure.CARDIO))
        assertEquals("1 hiệp × 8–10 lần mỗi bên", main1.items.single().copy(perSide = true).targetLabel(Measure.BODY))
    }

    @Test fun refreshedGuidanceKeepsPersonalNotesPreferencesAndNonblankPreviousHints() {
        val existing = squat.copy(favorite = true, archived = true, seedVersion = 1, notes = "Ghi chú riêng",
            breathing = "Thở ra khi đứng lên", video = "https://example.com/guide")
        val incoming = squat.copy(instructions = "Hướng dẫn mới", breathing = "", notes = "Ghi chú trong tệp",
            favorite = false, archived = false, seedVersion = null, safety = "Giữ ghế chắc")
        val merged = mergeExerciseGuidance(existing, incoming)
        assertEquals("Hướng dẫn mới", merged.instructions)
        assertEquals("Giữ ghế chắc", merged.safety)
        assertEquals(existing.breathing, merged.breathing)
        assertEquals(existing.video, merged.video)
        assertEquals(existing.notes, merged.notes)
        assertEquals(existing.seedVersion, merged.seedVersion)
        assertTrue(merged.favorite)
        assertTrue(merged.archived)
        rejected("nội dung khác") { mergeExerciseGuidance(existing, incoming.copy(measure = Measure.LOAD)) }
    }
}
