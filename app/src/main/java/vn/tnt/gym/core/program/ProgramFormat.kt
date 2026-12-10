package vn.tnt.gym.core.program

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import vn.tnt.gym.core.model.*
import java.io.InputStream
import java.time.LocalDate
import java.util.UUID

@Serializable
data class ProgramContent(
    val name: String,
    val goal: String = "",
    val weeks: Int = 4,
    val notes: String = "",
    val templates: List<Template>,
    val cycle: List<CycleDay> = emptyList()
)

/** A portable training plan, deliberately separate from a full application backup. */
@Serializable
data class ProgramFile(
    val id: String,
    val revision: Int = 1,
    val program: ProgramContent,
    val exercises: List<Exercise>,
    val format: String = ProgramFormat.format,
    val schemaVersion: Int = ProgramFormat.schemaVersion
)

object ProgramFormat {
    const val format = "tntgym.program"
    const val schemaVersion = 1
    const val maximum = 2 * 1024 * 1024
    private val identifier = Regex("[A-Za-z0-9][A-Za-z0-9._:-]{0,119}")
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    fun read(bytes: ByteArray): ProgramFile {
        require(bytes.size <= maximum) { "Tệp giáo án vượt quá giới hạn 2 MiB." }
        val text = try { bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF") }
            catch (_: Exception) { throw IllegalArgumentException("Tệp giáo án cần được lưu bằng UTF-8.") }
        checkDepth(text)
        val root = try { json.parseToJsonElement(text) as? JsonObject }
            catch (_: SerializationException) { null }
        require(root != null) { "Tệp giáo án không phải đối tượng JSON hợp lệ." }
        require((root["format"] as? JsonPrimitive)?.content == format) {
            "Đây không phải tệp giáo án TNT Gym. Bản sao lưu cần nhập ở mục Sao lưu và khôi phục."
        }
        require((root["schemaVersion"] as? JsonPrimitive)?.intOrNull == schemaVersion) {
            "Phiên bản tệp giáo án chưa được hỗ trợ. Ứng dụng hiện đọc schemaVersion = 1."
        }
        val rawProgram = root["program"] as? JsonObject
        val rawExercises = root["exercises"] as? JsonArray
        val rawTemplates = rawProgram?.get("templates") as? JsonArray
        require(rawExercises != null && rawTemplates != null) { "Tệp giáo án thiếu danh sách exercises hoặc program.templates." }
        require(rawExercises.all { it is JsonObject && "id" in it } && rawTemplates.all { it is JsonObject && "id" in it }) {
            "Mỗi bài tập và mẫu buổi cần có mã id rõ ràng."
        }
        val file = try { json.decodeFromJsonElement(ProgramFile.serializer(), root) }
            catch (_: SerializationException) {
                throw IllegalArgumentException("Cấu trúc giáo án không hợp lệ: kiểm tra tên trường, kiểu dữ liệu và giá trị measure/kind.")
            }
        validate(file)
        return file
    }

    fun write(file: ProgramFile): ByteArray {
        validate(file)
        return json.encodeToString(file).encodeToByteArray().also {
            require(it.size <= maximum) { "Tệp giáo án vượt quá giới hạn 2 MiB." }
        }
    }

    fun bounded(input: InputStream): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(output.size() + count <= maximum) { "Tệp giáo án vượt quá giới hạn 2 MiB." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    fun validate(file: ProgramFile) {
        require(file.format == format && file.schemaVersion == schemaVersion) { "Phiên bản tệp giáo án chưa được hỗ trợ." }
        validId(file.id, "giáo án")
        require(file.revision in 1..1_000_000) { "revision của giáo án phải từ 1 đến 1000000." }
        require(file.exercises.size in 1..500) { "Giáo án cần từ 1 đến 500 bài tập." }
        require(file.exercises.map { it.id }.distinct().size == file.exercises.size) { "Mã bài tập bị trùng trong tệp." }
        val exercises = file.exercises.associateBy { it.id }
        file.exercises.forEach { exercise ->
            validId(exercise.id, "bài tập")
            text(exercise.name, "Tên bài tập", 160, required = true)
            text(exercise.muscle, "Nhóm cơ", 120, required = true)
            text(exercise.equipment, "Dụng cụ", 160, required = true)
            listOf(exercise.instructions, exercise.notes, exercise.breathing, exercise.mistakes, exercise.safety).forEach {
                text(it, "Hướng dẫn bài tập", 20000)
            }
            listOf(exercise.english, exercise.aliases, exercise.secondary, exercise.pattern, exercise.difficulty, exercise.source).forEach {
                text(it, "Thông tin bài tập", 4000)
            }
            require(exercise.video.length <= 2000 && (exercise.video.isBlank() || runCatching {
                java.net.URI(exercise.video).let { it.scheme in setOf("https", "http") && !it.host.isNullOrBlank() }
            }.getOrDefault(false))) { "Liên kết video của ${exercise.name} phải là địa chỉ http hoặc https hợp lệ." }
        }
        validateContent(file.program, exercises)
    }

    fun validateContent(content: ProgramContent, exercises: Map<String, Exercise>) {
        text(content.name, "Tên giáo án", 160, required = true)
        text(content.goal, "Mục tiêu", 4000)
        text(content.notes, "Ghi chú giáo án", 20000)
        require(content.weeks in 1..52) { "Chu kỳ cần dài từ 1 đến 52 tuần." }
        require(content.templates.size in 1..200) { "Giáo án cần từ 1 đến 200 mẫu buổi." }
        require(content.templates.map { it.id }.distinct().size == content.templates.size) { "Mã mẫu buổi bị trùng trong giáo án." }
        content.templates.forEach { template ->
            validId(template.id, "mẫu buổi")
            text(template.name, "Tên mẫu buổi", 160, required = true)
            text(template.notes, "Ghi chú buổi", 20000)
            require(template.estimatedMinutes == null || template.estimatedMinutes in 1..1440) { "Thời lượng dự kiến phải từ 1 đến 1440 phút." }
            require(template.items.size in 1..100) { "Mỗi mẫu buổi cần từ 1 đến 100 bài tập." }
            template.items.forEach { item ->
                val exercise = exercises[item.exerciseId]
                require(exercise != null) { "Không tìm thấy bài tập ${item.exerciseId} trong tệp giáo án." }
                require(item.count in 1..30) { "Số hiệp của ${exercise.name} phải từ 1 đến 30." }
                require(item.minReps in 1..10000 && item.maxReps in item.minReps..10000) { "Khoảng số lần của ${exercise.name} không hợp lệ." }
                require(item.restSeconds in 0..1800) { "Thời gian nghỉ của ${exercise.name} phải từ 0 đến 1800 giây." }
                require(item.load == null || (item.load.isFinite() && item.load in 0.0..2000.0)) { "Mức tạ của ${exercise.name} không hợp lệ." }
                require(item.load == null || exercise.measure in setOf(Measure.LOAD, Measure.LOADED_BODY, Measure.ASSISTED)) {
                    "Bài ${exercise.name} không dùng tải tạ; hãy bỏ load hoặc chọn loại đo có tạ."
                }
                require(listOf(item.rir, item.rpe).all { it == null || (it.isFinite() && it in 0.0..10.0) }) {
                    "RIR/RPE của ${exercise.name} phải từ 0 đến 10."
                }
                require(item.seconds == null || item.seconds in 1..86400) { "Thời gian bài ${exercise.name} phải từ 1 đến 86400 giây." }
                require(item.distanceKm == null || (item.distanceKm.isFinite() && item.distanceKm > 0 && item.distanceKm <= 2000)) {
                    "Quãng đường của ${exercise.name} phải lớn hơn 0 và không quá 2000 km."
                }
                when (exercise.measure) {
                    Measure.TIME -> require(item.seconds != null && item.distanceKm == null) {
                        "Bài ${exercise.name} đo theo thời gian cần seconds và không dùng distanceKm."
                    }
                    Measure.CARDIO -> require(item.seconds != null || item.distanceKm != null) {
                        "Bài cardio ${exercise.name} cần thời gian seconds hoặc quãng đường distanceKm."
                    }
                    else -> require(item.seconds == null && item.distanceKm == null) {
                        "Bài ${exercise.name} đo theo số lần; hãy dùng minReps/maxReps thay cho thời gian hoặc quãng đường."
                    }
                }
                require(!item.perHand || exercise.equipment == "Dumbbell") { "Tải mỗi tay chỉ áp dụng cho dụng cụ Dumbbell." }
                text(item.notes, "Ghi chú bài tập", 10000)
                item.group?.let { text(it, "Nhóm superset", 120) }
            }
        }
        validateCycle(content.weeks, content.templates, content.cycle)
    }

    fun validateCycle(weeks: Int, templates: List<Template>, cycle: List<CycleDay>) {
        require(weeks in 1..52) { "Chu kỳ cần dài từ 1 đến 52 tuần." }
        require(cycle.size <= weeks * 7) { "Số ngày trong chu kỳ vượt quá số tuần của giáo án." }
        require(cycle.map { it.week to it.day }.distinct().size == cycle.size) { "Chu kỳ có ngày bị trùng." }
        val ids = templates.map { it.id }.toSet()
        require(ids.size == templates.size) { "Mã mẫu buổi bị trùng trong giáo án." }
        cycle.forEach { day ->
            require(day.week in 1..weeks && day.day in 1..7) { "Tuần/ngày trong chu kỳ nằm ngoài phạm vi giáo án." }
            text(day.title, "Tên ngày trong chu kỳ", 160)
            if (day.restDay) require(day.templateId == null) { "Ngày nghỉ không được tham chiếu mẫu buổi tập." }
            else require(day.templateId != null && day.templateId in ids) { "Ngày tập tham chiếu mẫu buổi không tồn tại: ${day.templateId ?: "thiếu mã"}." }
        }
    }

    fun toFile(program: Program, exercises: List<Exercise>): ProgramFile {
        val ids = program.templates.flatMap { it.items }.map { it.exerciseId }.toSet()
        val selected = exercises.filter { it.id in ids }.map { it.copy(favorite = false, archived = false) }
        return ProgramFile(
            id = program.sourceId ?: program.id,
            revision = program.sourceRevision ?: 1,
            program = ProgramContent(program.name, program.goal, program.weeks, program.notes, program.templates, program.cycle),
            exercises = selected
        ).also(::validate)
    }

    /** Produces stable IDs so a moved or completed cycle day is never silently recreated. */
    fun schedule(program: Program, startDay: Long, minute: Int?): List<Schedule> {
        validateCycle(program.weeks, program.templates, program.cycle)
        require(program.cycle.isNotEmpty()) { "Giáo án chưa có lịch từng ngày trong chu kỳ." }
        require(minute == null || minute in 0..1439) { "Giờ tập không hợp lệ." }
        val start = try { LocalDate.ofEpochDay(startDay) } catch (_: Exception) {
            throw IllegalArgumentException("Ngày bắt đầu không hợp lệ.")
        }
        val templates = program.templates.associateBy { it.id }
        return program.cycle.sortedWith(compareBy(CycleDay::week, CycleDay::day)).map { day ->
            val offset = (day.week - 1) * 7 + day.day - 1
            val template = day.templateId?.let(templates::get)
            val epochDay = start.plusDays(offset.toLong()).toEpochDay()
            Schedule(
                id = "cycle-" + UUID.nameUUIDFromBytes("${program.id}:$startDay:${day.week}:${day.day}".encodeToByteArray()),
                day = epochDay,
                minute = minute.takeUnless { day.restDay },
                title = day.title.ifBlank { template?.name ?: "Nghỉ phục hồi" },
                items = template?.items.orEmpty(),
                programId = program.id,
                restDay = day.restDay,
                notes = listOf(template?.notes.orEmpty(), program.notes).filter { it.isNotBlank() }.joinToString("\n\n"),
                estimatedMinutes = template?.estimatedMinutes
            )
        }
    }

    /** Original cycle rows retain their IDs after moves/completion, making the anchor immutable. */
    fun validateCycleAnchor(program: Program, startDay: Long?, existing: List<Schedule>) {
        val originalIds = existing.filter {
            it.programId == program.id && it.previousId == null && it.id.startsWith("cycle-")
        }.map { it.id }.toSet()
        if (originalIds.isEmpty()) return
        val message = "Chu kỳ này đã có lịch. Hãy dùng Dời lịch hoặc Sao chép giáo án để đổi ngày bắt đầu hay cấu trúc chu kỳ."
        require(startDay != null && program.cycle.isNotEmpty()) { message }
        val requestedIds = schedule(program, startDay, null).map { it.id }.toSet()
        require(requestedIds.containsAll(originalIds)) { message }
    }

    fun pendingCycleSchedule(program: Program, startDay: Long, minute: Int?, existing: List<Schedule>): List<Schedule> {
        validateCycleAnchor(program, startDay, existing)
        val existingIds = existing.map { it.id }.toSet()
        return schedule(program, startDay, minute).filter { it.id !in existingIds }
    }

    private fun validId(value: String, kind: String) {
        require(identifier.matches(value)) { "Mã $kind cần 1–120 ký tự chữ Latin, số, dấu chấm, gạch dưới, gạch ngang hoặc dấu hai chấm." }
    }

    private fun text(value: String, label: String, limit: Int, required: Boolean = false) {
        require(value.length <= limit && (!required || value.isNotBlank())) { "$label bị thiếu hoặc dài quá $limit ký tự." }
    }

    private fun checkDepth(value: String) {
        var depth = 0
        var quoted = false
        var escaped = false
        value.forEach { char ->
            if (quoted) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') quoted = false
            } else when (char) {
                '"' -> quoted = true
                '{', '[' -> { depth++; require(depth <= 32) { "Cấu trúc tệp giáo án lồng nhau quá sâu." } }
                '}', ']' -> depth--
            }
        }
    }
}

/** Shared labels for previews/editors; seconds are never displayed as repetitions. */
fun Prescription.targetLabel(measure: Measure): String {
    val target = when (measure) {
        Measure.TIME, Measure.CARDIO -> listOfNotNull(
            seconds?.let { if (it % 60 == 0) "${it / 60} phút" else "$it giây" },
            distanceKm?.let { "${if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()} km" }
        ).joinToString(" · ").ifBlank { "Theo kết quả thực tế" }
        else -> if (minReps == maxReps) "$minReps lần" else "$minReps–$maxReps lần"
    }
    return "$count hiệp × $target" + if (perSide) " mỗi bên" else ""
}
