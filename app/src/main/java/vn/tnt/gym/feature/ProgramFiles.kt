package vn.tnt.gym.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*
import vn.tnt.gym.core.program.ProgramFile
import vn.tnt.gym.core.program.targetLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val programWeekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

private fun programMinute(value: String): Int? = runCatching {
    LocalTime.parse(value.trim()).let { it.hour * 60 + it.minute }
}.getOrNull()

private fun suggestedStart(): LocalDate = today().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))

private fun programFileError(error: Exception): String = error.message
    ?.takeIf { message -> message.any { it.code > 127 } }
    ?: "Không đọc hoặc ghi được tệp. Hãy kiểm tra tệp và thử lại."

internal fun prescriptionSummary(value: Prescription, measure: Measure? = null): String {
    val unit = measure ?: if (value.distanceKm != null) Measure.CARDIO else if (value.seconds != null) Measure.TIME else Measure.BODY
    return value.targetLabel(unit) +
        (value.load?.let { " · ${num(it)} kg" } ?: "") +
        (if (value.restSeconds > 0) " · nghỉ ${value.restSeconds} giây" else "")
}

@Composable fun ProgramScreen(vm: GymViewModel, workout: () -> Unit, back: () -> Unit) {
    val stream = remember(vm) { vm.repository.dao.programs() }
    val programs by stream.collectAsStateWithLifecycle(emptyList())
    val exerciseStream = remember(vm) { vm.repository.dao.exercises() }
    val exercises by exerciseStream.collectAsStateWithLifecycle(emptyList())
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    var editing by remember { mutableStateOf<Program?>(null) }
    var editingNew by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<Program?>(null) }
    var activateWithCycle by remember { mutableStateOf(false) }
    var cycle by remember { mutableStateOf<Program?>(null) }
    var archived by rememberSaveable { mutableStateOf(false) }
    var preview by remember { mutableStateOf<ProgramFile?>(null) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf<String?>(null) }
    val busy = reading || writing
    val available = programs.filter { it.archived == archived }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            reading = true
            fileError = null
            vm.run {
                try { preview = vm.programFiles.preview(uri) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { fileError = programFileError(error) }
                finally { reading = false }
            }
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val id = exportId
        if (uri != null && id != null) {
            writing = true
            fileError = null
            vm.run {
                try {
                    val value = checkNotNull(vm.repository.dao.allPrograms().find { it.id == id }) { "Không tìm thấy giáo án để xuất." }
                    vm.programFiles.export(uri, value)
                    vm.notify("Đã xuất giáo án. Bạn có thể dùng tệp cho chu kỳ tiếp theo.")
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { fileError = programFileError(error) }
                finally { writing = false; exportId = null }
            }
        } else exportId = null
    }

    Page("Giáo án", back = back) {
        item {
            TrainingPanel("CHU KỲ TẬP LUYỆN", "Giáo án của bạn") {
                Text("Nhập lịch tập từ tệp, chọn ngày bắt đầu và theo dõi từng tuần.")
                Button(onClick = {
                    importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                }, enabled = !busy) { Text("Nhập giáo án") }
                OutlinedButton(onClick = { editingNew = true; editing = Program(name = "") }, enabled = !busy) { Text("Tự tạo giáo án") }
            }
        }
        if (busy) item {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Hint(if (reading) "Đang đọc giáo án…" else "Đang xuất giáo án…")
        }
        fileError?.let { message -> item {
            Section("Chưa thực hiện được") {
                Text(message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { fileError = null }) { Text("Đóng thông báo") }
            }
        } }
        item {
            TextButton(onClick = { archived = !archived }) {
                Text(if (archived) "Xem giáo án hiện có" else "Xem kho lưu trữ")
            }
        }
        if (available.isEmpty()) item {
            Section(if (archived) "Kho lưu trữ đang trống" else "Bắt đầu một chu kỳ mới") {
                Hint(if (archived) "Giáo án đã lưu trữ sẽ xuất hiện ở đây."
                    else "Chọn Nhập giáo án để mở tệp được chuẩn bị cho bạn, hoặc tự tạo các buổi tập.")
            }
        }
        items(available, key = { it.id }) { program ->
            Section(program.name) {
                Hint("${program.weeks} tuần · ${program.templates.size} mẫu buổi" + if (program.active) " · Đang dùng" else "")
                if (program.goal.isNotBlank()) Text(program.goal)
                program.startDay?.let { Hint("Bắt đầu · ${dayLabel(it)}") }
                if (program.cycle.isNotEmpty()) Hint("${program.cycle.count { !it.restDay }} buổi tập · ${program.cycle.count { it.restDay }} ngày nghỉ")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { details = program }) { Text(if (program.cycle.isEmpty()) "Xem các buổi" else "Xem từng tuần") }
                    TextButton(onClick = {
                        exportId = program.id
                        val name = program.name.replace(Regex("[\\\\/:*?\"<>|]+"), "-").take(90)
                        exportFile.launch("$name.tntgym.json")
                    }, enabled = !busy && program.templates.isNotEmpty()) { Text("Xuất tệp") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { editingNew = false; editing = program }) { Text("Sửa") }
                    TextButton(onClick = {
                        editingNew = true
                        editing = program.copy(id = newId(), name = "${program.name} (bản sao)",
                            active = false, archived = false, startDay = null, sourceId = null, sourceRevision = null)
                    }) { Text("Sao chép") }
                    TextButton(onClick = { vm.run { vm.repository.program(program.copy(active = false, archived = !archived)) } }) {
                        Text(if (archived) "Hiện lại" else "Lưu trữ")
                    }
                }
                if (!archived) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        if (!program.active && program.templates.isNotEmpty()) {
                            activateWithCycle = true
                            cycle = program
                        } else vm.run { vm.repository.program(program.copy(active = !program.active)) }
                    }) { Text(if (program.active) "Tạm dừng" else "Dùng giáo án") }
                    TextButton(onClick = { activateWithCycle = false; cycle = program },
                        enabled = program.templates.isNotEmpty()) { Text("Tạo lịch") }
                }
            }
        }
    }
    editing?.let { ProgramEditor(vm, it, editingNew) { editing = null } }
    cycle?.let { CycleForm(vm, it, activateWithCycle) { cycle = null } }
    preview?.let { document ->
        ProgramImportDialog(vm, document, { preview = null })
    }
    details?.let { program ->
        AlertDialog(onDismissRequest = { details = null }, title = { Text(program.name) },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp)) { item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProgramDetails(program.goal, program.notes, program.weeks, program.templates, program.cycle,
                            exercisesById, program.startDay?.let(LocalDate::ofEpochDay),
                            if (program.archived) null else { template ->
                                vm.run {
                                    vm.repository.start(template.name, template.items, programId = program.id,
                                        planNotes = listOf(template.notes, program.notes).filter { it.isNotBlank() }.joinToString("\n\n"))
                                    details = null
                                    workout()
                                }
                            })
                    }
                } }
            }, confirmButton = { TextButton(onClick = { details = null }) { Text("Đóng") } })
    }
}

@Composable private fun ProgramImportDialog(vm: GymViewModel, file: ProgramFile, close: () -> Unit) {
    val content = file.program
    val scheduleFlow = remember(vm) { vm.repository.dao.schedule() }
    val existingSchedule by scheduleFlow.collectAsStateWithLifecycle(emptyList())
    var createSchedule by remember { mutableStateOf(content.cycle.isNotEmpty()) }
    var activate by remember { mutableStateOf(true) }
    var date by rememberSaveable { mutableStateOf(suggestedStart().toString()) }
    var time by rememberSaveable { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val parsedDate = date.day()
    val parsedTime = programMinute(time)
    val proposedDays = remember(content.cycle, parsedDate) {
        content.cycle.mapNotNull { day ->
            runCatching { parsedDate?.plusDays(((day.week - 1) * 7 + day.day - 1).toLong())?.toEpochDay() }.getOrNull()
        }.toSet()
    }
    val overlappingDays = if (createSchedule) existingSchedule.filter { it.status == Status.PLANNED && it.day in proposedDays }
        .map { it.day }.distinct().sorted() else emptyList()
    val valid = !createSchedule || (parsedDate != null && proposedDays.size == content.cycle.size && (time.isBlank() || parsedTime != null))
    DialogForm("Xem trước giáo án", { if (!importing) close() },
        confirm = if (importing) "Đang nhập…" else if (createSchedule) "Nhập và tạo lịch" else "Nhập giáo án",
        enabled = !importing && valid, save = {
            importing = true
            error = null
            vm.run {
                try {
                    vm.repository.importProgram(file,
                        startDay = if (createSchedule) checkNotNull(parsedDate).toEpochDay() else null,
                        minute = if (createSchedule) parsedTime else null, activate = activate)
                    vm.notify(if (createSchedule) "Đã nhập giáo án và tạo lịch từng tuần." else "Đã nhập giáo án.")
                    close()
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { error = programFileError(failure) }
                finally { importing = false }
            }
        }) {
        Text(content.name, style = MaterialTheme.typography.titleLarge)
        Hint("${content.weeks} tuần · ${file.exercises.size} bài tập · phiên bản ${file.revision}")
        if (content.cycle.isNotEmpty()) CheckRow("Tạo lịch cho chu kỳ này", createSchedule, !importing) {
            createSchedule = it; error = null
        } else Hint("Tệp có các mẫu buổi. Sau khi nhập, chọn Tạo lịch để chọn các ngày tập.")
        if (createSchedule) {
            Field("Ngày đầu chu kỳ (YYYY-MM-DD)", date, { date = it; error = null })
            Hint("Ngày 1 trong tệp sẽ bắt đầu vào ngày bạn chọn.")
            Field("Giờ tập tùy chọn (HH:mm)", time, { time = it; error = null })
            if (date.isNotBlank() && parsedDate == null) Text("Nhập ngày theo dạng YYYY-MM-DD.", color = MaterialTheme.colorScheme.error)
            if (time.isNotBlank() && parsedTime == null) Text("Nhập giờ theo dạng HH:mm.", color = MaterialTheme.colorScheme.error)
            if (overlappingDays.isNotEmpty()) {
                Text("Có ${overlappingDays.size} ngày đã có lịch: ${overlappingDays.take(3).joinToString { dayLabel(it) }}" +
                    if (overlappingDays.size > 3) "…" else "", color = MaterialTheme.colorScheme.tertiary)
                Hint("Nhập giáo án sẽ thêm lịch mới vào các ngày này. Bạn có thể đổi ngày đầu chu kỳ hoặc chọn chỉ nhập giáo án.")
            }
        }
        CheckRow("Dùng làm giáo án hiện tại", activate, !importing) { activate = it }
        if (activate) Hint("Giáo án đang dùng sẽ được tạm dừng. Lịch và kết quả đã lưu vẫn được giữ.")
        Hint("Cập nhật hướng dẫn bài tập trùng mã; giữ ghi chú cá nhân và lịch sử.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        HorizontalDivider()
        ProgramDetails(content.goal, content.notes, content.weeks, content.templates, content.cycle,
            remember(file) { file.exercises.associateBy { it.id } }, if (createSchedule) parsedDate else null)
    }
}

@Composable internal fun ProgramDetails(
    goal: String, notes: String, weeks: Int, templates: List<Template>, cycle: List<CycleDay>,
    exercises: Map<String, Exercise>, start: LocalDate?, startWorkout: ((Template) -> Unit)? = null
) {
    if (goal.isNotBlank()) Text(goal)
    if (notes.isNotBlank()) {
        var showNotes by remember(notes) { mutableStateOf(notes.length <= 300) }
        TextButton(onClick = { showNotes = !showNotes }, contentPadding = PaddingValues(0.dp)) {
            Text(if (showNotes) "Thu gọn hướng dẫn" else "Xem hướng dẫn và lưu ý")
        }
        if (showNotes) Text(notes)
    }
    if (cycle.isEmpty()) {
        templates.forEach { TemplateDetails(it, exercises, startWorkout) }
    } else {
        var selectedWeek by remember(cycle) { mutableIntStateOf(cycle.minOf { it.week }) }
        Options("Tuần $selectedWeek / $weeks", cycle.map { it.week }.distinct().sorted(), { "Tuần $it" }) { selectedWeek = it }
        val byId = remember(templates) { templates.associateBy { it.id } }
        cycle.filter { it.week == selectedWeek }.sortedBy { it.day }.forEach { day ->
            val date = runCatching { start?.plusDays(((day.week - 1) * 7 + day.day - 1).toLong()) }.getOrNull()
            Text(date?.format(DateTimeFormatter.ofPattern("EEEE, dd/MM", vietnamese)) ?: "Ngày ${day.day}",
                style = MaterialTheme.typography.titleSmall)
            if (day.restDay) Hint(day.title.ifBlank { "Nghỉ và hồi phục" })
            else byId[day.templateId]?.let { template ->
                if (day.title.isNotBlank() && day.title != template.name) Hint(day.title)
                TemplateDetails(template, exercises, startWorkout)
            }
            HorizontalDivider()
        }
    }
}

@Composable private fun TemplateDetails(template: Template, exercises: Map<String, Exercise>, startWorkout: ((Template) -> Unit)?) {
    var expanded by remember(template.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text(template.name + if (expanded) " ▴" else " ▾")
        }
        Hint("${template.items.size} bài · ${template.items.sumOf { it.count }} hiệp" +
            (template.estimatedMinutes?.let { " · khoảng $it phút" } ?: ""))
        if (expanded) {
            if (template.notes.isNotBlank()) Text(template.notes)
            template.items.forEachIndexed { index, prescription ->
                val exercise = exercises[prescription.exerciseId]
                Text("${index + 1}. ${exercise?.name ?: "Bài tập"}", style = MaterialTheme.typography.titleSmall)
                Hint(prescriptionSummary(prescription, exercise?.measure))
                if (prescription.rir != null) Hint("Chừa khoảng ${num(prescription.rir)} lần còn có thể làm đúng tư thế.")
                if (prescription.notes.isNotBlank()) Text(prescription.notes)
                if (exercise?.instructions?.isNotBlank() == true) Hint(exercise.instructions)
            }
            if (startWorkout != null) OutlinedButton(onClick = { startWorkout(template) }) { Text("Tập buổi này") }
        }
    }
}

@Composable private fun ProgramEditor(vm: GymViewModel, original: Program, isNew: Boolean, close: () -> Unit) {
    val flow = remember(vm) { vm.repository.dao.exercises() }
    val exercises by flow.collectAsStateWithLifecycle(emptyList())
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    var name by remember { mutableStateOf(original.name) }
    var goal by remember { mutableStateOf(original.goal) }
    var notes by remember { mutableStateOf(original.notes) }
    var weeks by remember { mutableStateOf(original.weeks.toString()) }
    var date by remember { mutableStateOf(original.startDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }
    var templates by remember { mutableStateOf(original.templates) }
    var durations by remember { mutableStateOf(original.templates.associate { it.id to it.estimatedMinutes?.toString().orEmpty() }) }
    var selected by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf(false) }
    var prescriptionIndex by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val template = templates.getOrNull(selected)
    fun updateTemplate(value: Template) { templates = templates.mapIndexed { index, old -> if (index == selected) value else old } }
    val requiredWeeks = original.cycle.maxOfOrNull { it.week } ?: 1
    DialogForm("Chỉnh sửa giáo án", { if (!saving) close() }, enabled = !saving && name.isNotBlank() &&
        weeks.whole()?.let { it in requiredWeeks..52 } == true && (date.isBlank() || date.day() != null) &&
        templates.all { it.name.isNotBlank() && (durations[it.id].isNullOrBlank() || durations[it.id]?.whole()?.let { minutes -> minutes in 1..1440 } == true) }, save = {
        saving = true
        error = null
        vm.run {
            try {
                val changed = original.copy(name = name.trim(), goal = goal.trim(), notes = notes.trim(),
                    weeks = checkNotNull(weeks.whole()), startDay = date.day()?.toEpochDay(), templates = templates)
                val contentChanged = changed.copy(startDay = original.startDay) != original
                val revision = if (isNew) 1 else (original.sourceRevision ?: 1) + if (contentChanged) 1 else 0
                check(revision <= 1_000_000) { "Giáo án đã đạt giới hạn phiên bản. Hãy sao chép để bắt đầu một bản mới." }
                vm.repository.program(changed.copy(sourceRevision = revision))
                close()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { error = programFileError(failure) }
            finally { saving = false }
        }
    }) {
        Field("Tên giáo án", name, { name = it })
        Field("Mục tiêu", goal, { goal = it })
        Field("Hướng dẫn chung", notes, { notes = it }, singleLine = false)
        Field("Số tuần ($requiredWeeks–52)", weeks, { weeks = it }, numeric = true)
        Field("Ngày bắt đầu (YYYY-MM-DD)", date, { date = it })
        if (original.cycle.isNotEmpty()) Hint("Giáo án có lịch riêng cho từng tuần. Sửa mẫu buổi sẽ áp dụng khi tạo lịch mới; các buổi đã lên lịch giữ chỉ định đã lưu.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { templates = templates + Template(name = "Buổi ${templates.size + 1}", items = emptyList()); selected = templates.lastIndex }) {
            Text("Thêm mẫu buổi")
        }
        if (template != null) {
            Options(template.name, templates.indices.toList(), { templates[it].name }) { selected = it }
            Field("Tên buổi", template.name, { updateTemplate(template.copy(name = it)) })
            val duration = durations[template.id].orEmpty()
            Field("Thời lượng dự kiến (phút, tùy chọn)", duration, {
                durations = durations + (template.id to it)
                if (it.isBlank() || it.whole()?.let { value -> value in 1..1440 } == true)
                    updateTemplate(template.copy(estimatedMinutes = it.whole()))
            }, numeric = true)
            if (duration.isNotBlank() && duration.whole()?.let { it in 1..1440 } != true)
                Text("Nhập thời lượng từ 1 đến 1440 phút, hoặc để trống.", color = MaterialTheme.colorScheme.error)
            Field("Hướng dẫn cho buổi tập", template.notes, { updateTemplate(template.copy(notes = it)) }, singleLine = false)
            fun moveItem(from: Int, to: Int) {
                if (to !in template.items.indices || from == to) return
                val list = template.items.toMutableList()
                list.add(to, list.removeAt(from))
                updateTemplate(template.copy(items = list))
            }
            template.items.forEachIndexed { index, item ->
                TextButton(onClick = { prescriptionIndex = index }, modifier = Modifier.pointerInput(template.items, index) {
                    var drag = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = { drag = 0f },
                        onDrag = { event, amount -> event.consume(); drag += amount.y },
                        onDragEnd = {
                            if (drag < -40.dp.toPx()) moveItem(index, index - 1)
                            if (drag > 40.dp.toPx()) moveItem(index, index + 1)
                        }
                    )
                }) { Text("${byId[item.exerciseId]?.name ?: "Bài tập"} · ${prescriptionSummary(item, byId[item.exerciseId]?.measure)}") }
                Row {
                    TextButton(onClick = { moveItem(index, index - 1) }, enabled = index > 0) { Text("Lên") }
                    TextButton(onClick = { moveItem(index, index + 1) }, enabled = index < template.items.lastIndex) { Text("Xuống") }
                    TextButton(onClick = { updateTemplate(template.copy(items = template.items.filterIndexed { i, _ -> i != index })) }) { Text("Xóa bài") }
                }
            }
            TextButton(onClick = { picker = true }) { Text("Thêm bài vào buổi") }
            val usedInCycle = original.cycle.any { it.templateId == template.id }
            TextButton(onClick = { templates = templates.filterIndexed { index, _ -> index != selected }; selected = 0 },
                enabled = !usedInCycle) { Text("Xóa mẫu buổi") }
            if (usedInCycle) Hint("Mẫu này đang được dùng trong lịch theo tuần.")
        }
    }
    if (picker) ExercisePicker(vm, { picker = false }) { exercise ->
        if (template != null) updateTemplate(template.copy(items = template.items + Prescription(exerciseId = exercise.id,
            kind = when (exercise.measure) {
                Measure.BODY -> SetKind.BODY
                Measure.TIME, Measure.CARDIO -> SetKind.TIMED
                else -> SetKind.WORK
            }, seconds = if (exercise.measure in listOf(Measure.TIME, Measure.CARDIO)) 60 else null)))
        picker = false
    }
    prescriptionIndex?.let { index ->
        template?.items?.getOrNull(index)?.let { prescription ->
            PrescriptionForm(prescription, vm, { prescriptionIndex = null }) { changed ->
                updateTemplate(template.copy(items = template.items.mapIndexed { i, p -> if (i == index) changed else p }))
                prescriptionIndex = null
            }
        }
    }
}

@Composable private fun PrescriptionForm(value: Prescription, vm: GymViewModel, close: () -> Unit, save: (Prescription) -> Unit) {
    val flow = remember(vm) { vm.repository.dao.exercises() }
    val exercises by flow.collectAsStateWithLifecycle(emptyList())
    var count by remember { mutableStateOf(value.count.toString()) }
    var min by remember { mutableStateOf(value.minReps.toString()) }
    var max by remember { mutableStateOf(value.maxReps.toString()) }
    var rest by remember { mutableStateOf(value.restSeconds.toString()) }
    var load by remember { mutableStateOf(input(value.load)) }
    var seconds by remember { mutableStateOf(value.seconds?.toString().orEmpty()) }
    var distance by remember { mutableStateOf(input(value.distanceKm)) }
    var rir by remember { mutableStateOf(input(value.rir)) }
    var rpe by remember { mutableStateOf(input(value.rpe)) }
    var draft by remember { mutableStateOf(value) }
    var pick by remember { mutableStateOf(false) }
    val exercise = exercises.find { it.id == draft.exerciseId }
    val timed = exercise?.measure in listOf(Measure.TIME, Measure.CARDIO)
    val loaded = exercise?.measure in listOf(Measure.LOAD, Measure.LOADED_BODY, Measure.ASSISTED)
    val c = count.whole(); val a = min.whole(); val b = max.whole(); val t = rest.whole()
    val sec = seconds.whole(); val km = distance.nonnegative()
    val validQuantity = if (timed) {
        (seconds.isBlank() || sec?.let { it in 1..86400 } == true) &&
            (distance.isBlank() || km?.let { it > 0 && it <= 2000 } == true) &&
            (sec != null || (exercise?.measure == Measure.CARDIO && km != null))
    } else a != null && a in 1..10000 && b != null && b in a..10000
    DialogForm("Thông số bài tập", close, enabled = exercise != null && c != null && c in 1..30 && validQuantity &&
        t != null && t in 0..1800 && (!loaded || load.isBlank() || load.nonnegative()?.let { it <= 2000 } == true) &&
        listOf(rir, rpe).all { it.isBlank() || it.decimal()?.let { number -> number in 0.0..10.0 } == true }, save = {
        save(draft.copy(count = checkNotNull(c), minReps = if (timed) 8 else checkNotNull(a),
            maxReps = if (timed) 12 else checkNotNull(b), restSeconds = checkNotNull(t),
            load = if (loaded) load.nonnegative() else null, rir = rir.decimal(), rpe = rpe.decimal(),
            seconds = if (timed) sec else null, distanceKm = if (exercise?.measure == Measure.CARDIO) km else null,
            perHand = draft.perHand && exercise?.equipment == "Dumbbell"))
    }) {
        Text(exercise?.name ?: "Bài tập", style = MaterialTheme.typography.titleMedium)
        Field("Số hiệp", count, { count = it }, numeric = true)
        if (timed) {
            Field("Thời lượng mỗi hiệp (giây)", seconds, { seconds = it }, numeric = true)
            if (exercise?.measure == Measure.CARDIO) Field("Quãng đường mỗi hiệp (km, tùy chọn)", distance, { distance = it }, numeric = true)
        } else {
            Field("Số lần tối thiểu", min, { min = it }, numeric = true)
            Field("Số lần tối đa", max, { max = it }, numeric = true)
        }
        Field("Nghỉ giữa các hiệp (giây)", rest, { rest = it }, numeric = true)
        if (loaded) Field("Tạ dự kiến (kg)", load, { load = it }, numeric = true)
        CheckRow("Thực hiện số lần hoặc thời lượng cho mỗi bên", draft.perSide) { draft = draft.copy(perSide = it) }
        Field("RIR mục tiêu", rir, { rir = it }, numeric = true)
        Field("RPE mục tiêu", rpe, { rpe = it }, numeric = true)
        Field("Nhóm superset (tùy chọn)", draft.group.orEmpty(), { draft = draft.copy(group = it.ifBlank { null }) })
        Field("Ghi chú", draft.notes, { draft = draft.copy(notes = it) }, singleLine = false)
        Options(draft.kind.label, SetKind.entries, SetKind::label) { draft = draft.copy(kind = it) }
        if (loaded && exercise?.equipment == "Dumbbell") CheckRow("Tải mỗi tay với tạ đôi", draft.perHand) { draft = draft.copy(perHand = it) }
        TextButton(onClick = { pick = true }) { Text("Thay bài") }
    }
    if (pick) ExercisePicker(vm, { pick = false }) { exercise ->
        val nowTimed = exercise.measure in listOf(Measure.TIME, Measure.CARDIO)
        draft = draft.copy(exerciseId = exercise.id, kind = when (exercise.measure) {
            Measure.BODY -> SetKind.BODY
            Measure.TIME, Measure.CARDIO -> SetKind.TIMED
            else -> SetKind.WORK
        })
        if (nowTimed && seconds.isBlank()) seconds = "60"
        if (!nowTimed) { min = "8"; max = "12"; seconds = ""; distance = "" }
        if (exercise.measure !in listOf(Measure.LOAD, Measure.LOADED_BODY, Measure.ASSISTED)) load = ""
        pick = false
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun CycleForm(vm: GymViewModel, value: Program, activate: Boolean, close: () -> Unit) {
    var days by remember { mutableStateOf(setOf<Int>()) }
    var date by rememberSaveable { mutableStateOf(value.startDay?.let { LocalDate.ofEpochDay(it).toString() } ?: suggestedStart().toString()) }
    var time by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val explicitCycle = value.cycle.isNotEmpty()
    val parsedDate = date.day()
    val valid = (explicitCycle || days.isNotEmpty()) && parsedDate != null && (time.isBlank() || programMinute(time) != null)
    DialogForm("Tạo lịch theo chu kỳ", { if (!saving) close() }, confirm = if (saving) "Đang tạo…" else "Tạo lịch",
        enabled = !saving && valid, save = {
            saving = true
            error = null
            vm.run {
                try {
                    vm.repository.generateSchedule(value.copy(startDay = checkNotNull(parsedDate).toEpochDay()), days, programMinute(time), activate)
                    vm.notify("Đã tạo lịch theo chu kỳ.")
                    close()
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { error = programFileError(failure) }
                finally { saving = false }
            }
        }) {
        Text(value.name, style = MaterialTheme.typography.titleMedium)
        Field("Ngày đầu chu kỳ (YYYY-MM-DD)", date, { date = it; error = null })
        if (explicitCycle) {
            Hint("Lịch có ${value.cycle.count { !it.restDay }} buổi và ${value.cycle.count { it.restDay }} ngày nghỉ trong ${value.weeks} tuần. Từng tuần sẽ dùng đúng bài và chỉ định trong giáo án.")
            Hint("Ngày 1 trong giáo án sẽ ứng với ngày bạn chọn. Khi đã có lịch, dùng Dời lịch để đổi buổi hoặc Sao chép giáo án để bắt đầu chu kỳ mới.")
        } else {
            Hint("Chọn các ngày tập lặp lại trong ${value.weeks} tuần. Các mẫu buổi sẽ được dùng lần lượt.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                programWeekdays.forEachIndexed { index, label ->
                    FilterChip(selected = index + 1 in days, onClick = {
                        days = if (index + 1 in days) days - (index + 1) else days + (index + 1)
                    }, label = { Text(label) })
                }
            }
        }
        Field("Giờ tập tùy chọn (HH:mm)", time, { time = it; error = null })
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
