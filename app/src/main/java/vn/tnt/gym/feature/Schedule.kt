package vn.tnt.gym.feature

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

fun statusLabel(status: Status) = when (status) {
    Status.PLANNED -> "Đã lên lịch"
    Status.IN_PROGRESS -> "Đang tập"
    Status.COMPLETED -> "Hoàn thành"
    Status.PARTIAL -> "Tập một phần"
    Status.MISSED -> "Lỡ buổi"
    Status.SKIPPED -> "Đã bỏ qua"
    Status.RESCHEDULED -> "Đã dời"
}
fun Schedule.displayStatus(): Status =
    if (!restDay && status == Status.PLANNED && day < today().toEpochDay()) Status.MISSED else status

private val weekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
private fun minute(value: String): Int? = runCatching {
    LocalTime.parse(value.trim()).let { it.hour * 60 + it.minute }
}.getOrNull()
private fun clock(minute: Int): String = LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern("HH:mm"))

@Composable fun CalendarScreen(vm: GymViewModel, workout: () -> Unit, programs: () -> Unit) {
    val flow = remember(vm) { vm.repository.dao.schedule() }
    val schedule by flow.collectAsStateWithLifecycle(emptyList())
    var view by rememberSaveable { mutableStateOf("Tháng") }
    var epoch by rememberSaveable { mutableLongStateOf(today().toEpochDay()) }
    var form by remember { mutableStateOf<Schedule?>(null) }
    var moving by remember { mutableStateOf(false) }
    var bulk by rememberSaveable { mutableStateOf(false) }
    val anchor = LocalDate.ofEpochDay(epoch)
    val first = when (view) {
        "Tuần" -> anchor.minusDays((anchor.dayOfWeek.value - 1).toLong())
        "Tháng" -> anchor.withDayOfMonth(1)
        else -> LocalDate.MIN
    }
    val last = when (view) {
        "Tuần" -> first.plusDays(6)
        "Tháng" -> first.plusMonths(1).minusDays(1)
        else -> LocalDate.MAX
    }
    val visible = schedule.filter { it.day in first.toEpochDay()..last.toEpochDay() }
    val entries = if (view == "Tháng") visible.filter { it.day == epoch } else visible
    val programFlow = remember(vm) { vm.repository.dao.programs() }
    val programsById = programFlow.collectAsStateWithLifecycle(emptyList()).value.associateBy { it.id }
    val month = anchor.withDayOfMonth(1)
    val zone = ZoneId.systemDefault()
    val dao = vm.repository.dao
    val rides = if (view == "Tháng") remember(dao, month, zone) {
        dao.calendarRides(month.millis(zone), month.plusMonths(1).millis(zone))
    }.collectAsStateWithLifecycle(emptyList()).value else emptyList()
    val sessions = if (view == "Tháng") remember(dao, month, zone) {
        dao.calendarSessions(month.millis(zone), month.plusMonths(1).millis(zone))
    }.collectAsStateWithLifecycle(emptyList()).value else emptyList()
    fun localDay(stamp: Long) = Instant.ofEpochMilli(stamp).atZone(zone).toLocalDate().toEpochDay()
    val dayRides = rides.filter { localDay(it.started) == epoch }
    val daySessions = sessions.filter { localDay(it.started) == epoch }
    val linkedSessions = daySessions.mapNotNull { it.scheduleId }.toSet()
    Page("Lịch tập") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { moving = false; form = Schedule(day = epoch, title = "") }) { Text("Lên lịch") }
                OutlinedButton(onClick = programs) { Text("Giáo án") }
            }
        }
        item {
            val views = listOf("Tuần", "Tháng", "Danh sách")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                views.forEachIndexed { index, option ->
                    SegmentedButton(selected = view == option, onClick = { view = option },
                        shape = SegmentedButtonDefaults.itemShape(index, views.size)) { Text(option) }
                }
            }
        }
        if (view != "Danh sách") item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = { epoch = (if (view == "Tuần") anchor.minusWeeks(1) else anchor.minusMonths(1)).toEpochDay() }) { Text("Trước") }
                Text(if (view == "Tuần") "${dayLabel(first.toEpochDay())} – ${dayLabel(last.toEpochDay())}"
                    else first.format(DateTimeFormatter.ofPattern("MM/yyyy")), Modifier.weight(1f).padding(top = 12.dp))
                TextButton(onClick = { epoch = (if (view == "Tuần") anchor.plusWeeks(1) else anchor.plusMonths(1)).toEpochDay() }) { Text("Sau") }
            }
        }
        if (view == "Tuần") item {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                repeat(7) { offset ->
                    val day = first.plusDays(offset.toLong())
                    Column {
                        Hint(weekdays[offset])
                        Text(day.dayOfMonth.toString())
                        if (visible.any { it.day == day.toEpochDay() && it.status != Status.RESCHEDULED }) {
                            Text("•", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
        if (view == "Tháng") {
            item {
                val occupied = visible.map { it.day } + rides.map { localDay(it.started) } + sessions.map { localDay(it.started) }
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
                    MonthGrid(first, epoch, occupied.toSet()) { epoch = it }
                }
            }
            item {
                val prefix = if (anchor == today()) "Hôm nay" else "Ngày đã chọn"
                Text("$prefix · ${dayLabel(epoch)}", style = MaterialTheme.typography.titleLarge)
            }
            items(dayRides, key = { "ride-${it.id}" }) { ride ->
                Section("Đạp xe ngoài trời") {
                    Hint(timeLabel(ride.started))
                    Text("${num(ride.metres / 1000)} km · ${duration(ride.updated - ride.started)}")
                }
            }
            items(daySessions, key = { "session-${it.id}" }) { session ->
                Section(session.title) {
                    Hint(timeLabel(session.started) + " · " + statusLabel(session.status))
                    session.ended?.let { Hint("Thời lượng · ${duration(it - session.started)}") }
                    val plan = entries.find { it.id == session.scheduleId }
                    programsById[session.programId ?: plan?.programId]?.let { Hint("Giáo án · ${it.name}") }
                    if (session.ended == null) TextButton(onClick = workout) { Text("Tiếp tục") }
                }
            }
        }
        if (entries.isEmpty() && dayRides.isEmpty() && daySessions.isEmpty()) item {
            Hint(if (view == "Tháng") "Ngày này chưa có lịch tập hoặc hoạt động." else "Chưa có buổi tập trong khoảng này.")
        }
        items(entries.filterNot { it.id in linkedSessions }, key = { it.id }) { entry ->
            Section(entry.title) {
                programsById[entry.programId]?.let { Hint("Giáo án · ${it.name}") }
                Hint(dayLabel(entry.day) + (entry.minute?.let { " · ${clock(it)}" } ?: "") + if (entry.restDay && entry.status == Status.PLANNED) "" else " · " + statusLabel(entry.displayStatus()))
                if (entry.items.isNotEmpty()) Hint("${entry.items.size} bài · ${entry.items.sumOf { it.count }} set dự kiến")
                if (entry.status == Status.PLANNED) {
                    Row {
                        if (!entry.restDay) TextButton(onClick = { vm.run { vm.repository.start(entry.title, entry.items, entry.id); workout() } }) { Text("Tập") }
                        TextButton(onClick = { moving = true; form = entry }) { Text("Dời lịch") }
                        TextButton(onClick = { vm.run { vm.repository.skip(entry.id) } }) { Text(if (entry.restDay) "Hủy ngày nghỉ" else "Bỏ qua") }
                    }
                } else if (entry.status == Status.IN_PROGRESS) TextButton(onClick = workout) { Text("Tiếp tục") }
            }
        }
        item {
            Row {
                TextButton(onClick = { moving = false; form = Schedule(day = epoch, title = "Ngày nghỉ", restDay = true) }) {
                    Text("Thêm ngày nghỉ")
                }
                TextButton(onClick = { bulk = true }, enabled = visible.any { it.status == Status.PLANNED && !it.restDay }) {
                    Text("Dời nhiều buổi")
                }
            }
        }
    }
    if (bulk) {
        var ids by remember { mutableStateOf(setOf<String>()) }
        var offset by rememberSaveable { mutableStateOf("1") }
        val shift = offset.trim().toLongOrNull()
        DialogForm("Dời nhiều buổi", { bulk = false }, confirm = "Dời lịch",
            enabled = ids.isNotEmpty() && shift != null && shift in -365..365 && shift != 0L, save = {
                vm.run { vm.notify("Đã dời ${vm.repository.moveMany(ids, checkNotNull(shift))} buổi.") }
                bulk = false
            }) {
            Field("Số ngày dời (âm để dời sớm)", offset, { offset = it }, numeric = true)
            visible.filter { it.status == Status.PLANNED && !it.restDay }.forEach { entry ->
                Row {
                    Checkbox(entry.id in ids, { checked -> ids = if (checked) ids + entry.id else ids - entry.id })
                    Text("${entry.title} · ${dayLabel(entry.day)}", Modifier.padding(top = 12.dp))
                }
            }
        }
    }
    form?.let { entry ->
        ScheduleForm(entry, moving, vm, { form = null }) { value ->
            vm.run {
                if (moving) vm.repository.move(entry, value.day, value.minute) else vm.repository.dao.save(value)
                epoch = value.day
            }
            form = null
        }
    }
}

@Composable private fun MonthGrid(first: LocalDate, selectedDay: Long, occupied: Set<Long>, select: (Long) -> Unit) {
    val offset = first.dayOfWeek.value - 1
    Column(Modifier.padding(vertical = 8.dp)) {
        Row { weekdays.forEach { HintCell(it, Modifier.weight(1f)) } }
        repeat((offset + first.lengthOfMonth() + 6) / 7) { week ->
            Row {
                repeat(7) { column ->
                    val day = week * 7 + column - offset + 1
                    Box(Modifier.weight(1f)) {
                        if (day in 1..first.lengthOfMonth()) {
                            val epoch = first.withDayOfMonth(day).toEpochDay()
                            TextButton(modifier = Modifier.fillMaxWidth().semantics {
                                selected = epoch == selectedDay
                                contentDescription = dayLabel(epoch) + if (epoch in occupied) ", có hoạt động" else ""
                            }, contentPadding = PaddingValues(0.dp),
                                colors = if (epoch == selectedDay) ButtonDefaults.buttonColors()
                                    else ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface), onClick = { select(epoch) }) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(day.toString())
                                    Box(Modifier.size(4.dp).background(
                                        if (epoch !in occupied) androidx.compose.ui.graphics.Color.Transparent
                                        else if (epoch == selectedDay) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary, CircleShape))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun HintCell(value: String, modifier: Modifier) { Box(modifier, contentAlignment = Alignment.Center) { Hint(value) } }

@Composable private fun ScheduleForm(entry: Schedule, moving: Boolean, vm: GymViewModel, close: () -> Unit, save: (Schedule) -> Unit) {
    val flow = remember(vm) { vm.repository.dao.programs() }
    val programs by flow.collectAsStateWithLifecycle(emptyList())
    var name by rememberSaveable { mutableStateOf(entry.title) }
    var date by rememberSaveable { mutableStateOf(LocalDate.ofEpochDay(entry.day).toString()) }
    var time by rememberSaveable { mutableStateOf(entry.minute?.let(::clock).orEmpty()) }
    var template by remember { mutableStateOf<Template?>(null) }
    var programId by remember { mutableStateOf(entry.programId) }
    val parsedDay = date.day()
    val parsedTime = minute(time)
    DialogForm(if (moving) "Dời lịch" else if (entry.restDay) "Thêm ngày nghỉ" else "Lên lịch tập", close,
        enabled = name.isNotBlank() && parsedDay != null && (time.isBlank() || parsedTime != null), save = {
            save(entry.copy(title = name.trim(), day = checkNotNull(parsedDay).toEpochDay(), minute = parsedTime,
                items = template?.items ?: entry.items, programId = programId))
        }) {
        if (!moving && !entry.restDay) {
            val available = programs.filterNot { it.archived }.flatMap { program -> program.templates.map { program to it } }
            Options(template?.name ?: "Buổi tập tự do", listOf<Pair<Program, Template>?>(null) + available,
                { it?.let { (program, value) -> "${program.name} · ${value.name}" } ?: "Buổi tập tự do" }) {
                programId = it?.first?.id
                template = it?.second
                if (it != null) name = it.second.name
            }
            Field("Tên buổi", name, { name = it })
        }
        Field("Ngày (YYYY-MM-DD)", date, { date = it })
        if (!entry.restDay) Field("Giờ tùy chọn (HH:mm)", time, { time = it })
    }
}

@Composable fun ProgramScreen(vm: GymViewModel, workout: () -> Unit, back: () -> Unit) {
    val stream = remember(vm) { vm.repository.dao.programs() }
    val programs by stream.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Program?>(null) }
    var activateWithCycle by remember { mutableStateOf(false) }
    var cycle by remember { mutableStateOf<Program?>(null) }
    var archived by rememberSaveable { mutableStateOf(false) }
    val available = programs.filter { it.archived == archived }
    Page("Giáo án", back = back) {
        item {
            Button(onClick = { editing = Program(name = "") }) { Text("Tạo giáo án") }
        }
        item {
            Options("Chọn một giáo án mẫu", programPresets(), Program::name) { editing = it }
            TextButton(onClick = { archived = !archived }) { Text(if (archived) "Hiện giáo án đang dùng" else "Xem kho lưu trữ") }
        }
        if (available.isEmpty()) item { Hint("Chưa có giáo án ở đây.") }
        items(available, key = { it.id }) { program ->
            Section(program.name) {
                Hint("${program.weeks} tuần · ${program.templates.size} mẫu buổi" + if (program.active) " · Đang hoạt động" else "")
                if (program.goal.isNotBlank()) Hint(program.goal)
                program.templates.forEach { template ->
                    Row {
                        Text("${template.name} · ${template.items.size} bài", Modifier.weight(1f).padding(top = 10.dp))
                        if (!archived) TextButton(onClick = { vm.run { vm.repository.start(template.name, template.items, programId = program.id); workout() } }) { Text("Tập") }
                    }
                }
                Row {
                    TextButton(onClick = { editing = program }) { Text("Sửa") }
                    TextButton(onClick = {
                        editing = program.copy(id = newId(), name = "${program.name} (bản sao)", active = false, archived = false)
                    }) { Text("Sao chép") }
                    TextButton(onClick = { vm.run { vm.repository.program(program.copy(active = false, archived = !archived)) } }) {
                        Text(if (archived) "Hiện lại" else "Lưu trữ")
                    }
                }
                if (!archived) Row {
                    TextButton(onClick = {
                        if (!program.active && program.templates.isNotEmpty()) {
                            activateWithCycle = true
                            cycle = program
                        } else vm.run { vm.repository.program(program.copy(active = !program.active)) }
                    }) {
                        Text(if (program.active) "Tạm dừng" else "Kích hoạt")
                    }
                    TextButton(onClick = { activateWithCycle = false; cycle = program }, enabled = program.templates.isNotEmpty()) { Text("Lịch theo chu kỳ") }
                }
            }
        }
    }
    editing?.let { ProgramEditor(vm, it) { editing = null } }
    cycle?.let { CycleForm(vm, it, activateWithCycle) { cycle = null } }
}

@Composable private fun ProgramEditor(vm: GymViewModel, original: Program, close: () -> Unit) {
    val flow = remember(vm) { vm.repository.dao.exercises() }
    val exercises by flow.collectAsStateWithLifecycle(emptyList())
    val names = remember(exercises) { exercises.associate { it.id to it.name } }
    var name by remember { mutableStateOf(original.name) }
    var goal by remember { mutableStateOf(original.goal) }
    var weeks by remember { mutableStateOf(original.weeks.toString()) }
    var date by remember { mutableStateOf(original.startDay?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()) }
    var templates by remember { mutableStateOf(original.templates) }
    var selected by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf(false) }
    var prescriptionIndex by remember { mutableStateOf<Int?>(null) }
    val template = templates.getOrNull(selected)
    fun updateTemplate(value: Template) { templates = templates.mapIndexed { index, old -> if (index == selected) value else old } }

    DialogForm("Chỉnh sửa giáo án", close, enabled = name.isNotBlank() && weeks.whole()?.let { it in 1..52 } == true &&
        (date.isBlank() || date.day() != null) && templates.all { it.name.isNotBlank() }, save = {
        vm.run { vm.repository.program(original.copy(name = name.trim(), goal = goal.trim(), weeks = checkNotNull(weeks.whole()),
            startDay = date.day()?.toEpochDay(), templates = templates)) }
        close()
    }) {
        Field("Tên giáo án", name, { name = it })
        Field("Mục tiêu", goal, { goal = it })
        Field("Số tuần (1–52)", weeks, { weeks = it }, numeric = true)
        Field("Ngày bắt đầu (YYYY-MM-DD)", date, { date = it })
        TextButton(onClick = { templates = templates + Template(name = "Buổi ${templates.size + 1}", items = emptyList()); selected = templates.lastIndex }) {
            Text("Thêm mẫu buổi")
        }
        if (template != null) {
            Options(template.name, templates.indices.toList(), { templates[it].name }) { selected = it }
            Field("Tên buổi", template.name, { updateTemplate(template.copy(name = it)) })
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
                }) {
                    Text("${names[item.exerciseId] ?: "Bài tập"} · ${item.count} × ${item.minReps}–${item.maxReps}")
                }
                Row {
                    TextButton(onClick = {
                        moveItem(index, index - 1)
                    }, enabled = index > 0) { Text("Lên") }
                    TextButton(onClick = { moveItem(index, index + 1) }, enabled = index < template.items.lastIndex) { Text("Xuống") }
                    TextButton(onClick = { updateTemplate(template.copy(items = template.items.filterIndexed { i, _ -> i != index })) }) { Text("Xóa bài") }
                }
            }
            TextButton(onClick = { picker = true }) { Text("Thêm bài vào buổi") }
            TextButton(onClick = { templates = templates.filterIndexed { index, _ -> index != selected }; selected = 0 }) { Text("Xóa mẫu buổi") }
        }
    }
    if (picker) ExercisePicker(vm, { picker = false }) {
        if (template != null) updateTemplate(template.copy(items = template.items + Prescription(exerciseId = it.id)))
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
    var count by remember { mutableStateOf(value.count.toString()) }
    var min by remember { mutableStateOf(value.minReps.toString()) }
    var max by remember { mutableStateOf(value.maxReps.toString()) }
    var rest by remember { mutableStateOf(value.restSeconds.toString()) }
    var load by remember { mutableStateOf(input(value.load)) }
    var rir by remember { mutableStateOf(input(value.rir)) }
    var rpe by remember { mutableStateOf(input(value.rpe)) }
    var draft by remember { mutableStateOf(value) }
    var pick by remember { mutableStateOf(false) }
    val c = count.whole(); val a = min.whole(); val b = max.whole(); val t = rest.whole()
    DialogForm("Thông số bài tập", close, enabled = c != null && c in 1..30 && a != null && a > 0 && b != null && b >= a &&
        t != null && t <= 1800 && (load.isBlank() || load.nonnegative() != null) &&
        listOf(rir, rpe).all { it.isBlank() || it.decimal()?.let { number -> number in 0.0..10.0 } == true }, save = {
        save(draft.copy(count = checkNotNull(c), minReps = checkNotNull(a), maxReps = checkNotNull(b), restSeconds = checkNotNull(t),
            load = load.nonnegative(), rir = rir.decimal(), rpe = rpe.decimal()))
    }) {
        Field("Số set", count, { count = it }, numeric = true)
        Field("Rep tối thiểu", min, { min = it }, numeric = true)
        Field("Rep tối đa", max, { max = it }, numeric = true)
        Field("Thời gian nghỉ (giây)", rest, { rest = it }, numeric = true)
        Field("Tạ dự kiến (kg)", load, { load = it }, numeric = true)
        Field("RIR mục tiêu", rir, { rir = it }, numeric = true)
        Field("RPE mục tiêu", rpe, { rpe = it }, numeric = true)
        Field("Nhóm superset (tùy chọn)", draft.group.orEmpty(), { draft = draft.copy(group = it.ifBlank { null }) })
        Field("Ghi chú", draft.notes, { draft = draft.copy(notes = it) })
        Options(draft.kind.label, SetKind.entries, SetKind::label) { draft = draft.copy(kind = it) }
        CheckRow("Tải mỗi tay với tạ đôi", draft.perHand) { draft = draft.copy(perHand = it) }
        TextButton(onClick = { pick = true }) { Text("Thay bài") }
    }
    if (pick) ExercisePicker(vm, { pick = false }) { draft = draft.copy(exerciseId = it.id); pick = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun CycleForm(vm: GymViewModel, value: Program, activate: Boolean, close: () -> Unit) {
    var days by remember { mutableStateOf(setOf<Int>()) }
    var time by remember { mutableStateOf("") }
    DialogForm("Lịch theo chu kỳ", close, enabled = days.isNotEmpty() && (time.isBlank() || minute(time) != null), save = {
        vm.run { vm.repository.generateSchedule(value, days, minute(time), activate); vm.notify("Đã tạo lịch theo chu kỳ.") }
        close()
    }) {
        Hint("Chọn các ngày tập lặp lại trong ${value.weeks} tuần.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            weekdays.forEachIndexed { index, label ->
                FilterChip(selected = index + 1 in days, onClick = {
                    days = if (index + 1 in days) days - (index + 1) else days + (index + 1)
                }, label = { Text(label) })
            }
        }
        Field("Giờ (HH:mm)", time, { time = it })
    }
}

private fun programPresets(): List<Program> {
    fun template(name: String, vararg exercises: String, count: Int = 3, min: Int = 8, max: Int = 12) =
        Template(name = name, items = exercises.map { Prescription(exerciseId = "v1-$it", count = count, minReps = min, maxReps = max) })
    val full = template("Toàn thân", "goblet-squat", "dumbbell-bench-press", "seated-cable-row", "romanian-deadlift")
    val upper = template("Thân trên", "bench-press", "lat-pulldown", "dumbbell-lateral-raise", "cable-curl")
    val lower = template("Thân dưới", "leg-press", "dumbbell-romanian-deadlift", "seated-leg-curl", "standing-calf-raise")
    val push = template("Đẩy", "bench-press", "seated-dumbbell-press", "rope-pushdown")
    val pull = template("Kéo", "lat-pulldown", "one-arm-dumbbell-row", "hammer-curl")
    val legs = template("Chân", "back-squat", "seated-leg-curl", "standing-calf-raise")
    val cardio = Template(name = "Cardio", items = listOf(Prescription("v1-stationary-bike", count = 1, restSeconds = 0, kind = SetKind.TIMED)))
    return listOf(
        Program(name = "Full Body 3 buổi", templates = listOf(full)),
        Program(name = "Upper/Lower 4 buổi", templates = listOf(upper, lower)),
        Program(name = "Push / Pull / Legs", templates = listOf(push, pull, legs)),
        Program(name = "Push / Pull / Legs 6 buổi", templates = listOf(push, pull, legs, push.copy(id = newId()), pull.copy(id = newId()), legs.copy(id = newId()))),
        Program(name = "Bro Split 5 buổi", templates = listOf(
            template("Ngực", "bench-press", "incline-dumbbell-press", "pec-deck"),
            pull.copy(name = "Lưng"), legs, template("Vai", "overhead-press", "dumbbell-lateral-raise", "face-pull"),
            template("Tay", "dumbbell-curl", "rope-pushdown"))),
        Program(name = "Tăng sức mạnh", templates = listOf(
            template("Sức mạnh A", "back-squat", "bench-press", "barbell-row", count = 3, min = 3, max = 5),
            template("Sức mạnh B", "conventional-deadlift", "overhead-press", "pull-up", count = 3, min = 3, max = 5))),
        Program(name = "Người mới", templates = listOf(template("Làm quen", "leg-press", "machine-chest-press", "seated-cable-row", count = 2))),
        Program(name = "Tập tạ và cardio", templates = listOf(full, cardio))
    )
}
