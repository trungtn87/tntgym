package vn.tnt.gym.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.database.*
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*
import java.time.Instant
import java.time.ZoneId

@Composable fun WorkoutScreen(vm: GymViewModel, library: () -> Unit, programs: () -> Unit, history: () -> Unit, cycling: () -> Unit) {
    val stream = remember(vm) { vm.repository.dao.active() }
    val active by stream.collectAsStateWithLifecycle(null)
    var start by rememberSaveable { mutableStateOf(false) }
    if (active == null) {
        Page("Tập luyện") {
            item {
                TrainingPanel("Tập tự do", "Buổi tập mới") {
                    Button(onClick = { start = true }, modifier = Modifier.fillMaxWidth()) { Text("Bắt đầu buổi tập tự do") }
                }
            }
            item {
                Section("Hình thức tập") {
                    DestinationRow("Đạp xe ngoài trời", cycling)
                    DestinationRow("Chọn giáo án", programs)
                }
            }
            item { DestinationRow("Thư viện bài tập", library) }
            item { DestinationRow("Nhật ký tập luyện", history) }
        }
    } else active?.let { WorkoutDetail(vm, it, history = false) }
    if (start) {
        var name by rememberSaveable { mutableStateOf("Buổi tập tự do") }
        DialogForm("Bắt đầu tập", { start = false }, "Bắt đầu", name.isNotBlank(), save = {
            vm.run { vm.repository.start(name.trim(), emptyList()) }
            start = false
        }) { Field("Tên buổi tập", name, { name = it }) }
    }
}

@Composable private fun WorkoutDetail(vm: GymViewModel, detail: SessionDetail, history: Boolean) {
    val session = detail.session
    val summary = remember(detail) { Analytics.summarize(listOf(detail)) }
    var showFinish by rememberSaveable(session.id) { mutableStateOf(false) }
    var pick by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    var current by rememberSaveable(session.id) { mutableStateOf<String?>(null) }
    var advanced by rememberSaveable(session.id) { mutableStateOf(false) }
    var showPlanNotes by rememberSaveable(session.id) { mutableStateOf(false) }
    val movements = detail.movements.sortedBy { it.movement.position }
    val movement = movements.firstOrNull { it.movement.id == current } ?: movements.firstOrNull()
    val pendingIds = movements.filter { !it.movement.skipped && (it.sets.isEmpty() || it.sets.any { s -> !s.completed }) }.map { it.movement.id }
    val previousFlow = remember(vm, session.started) {
        vm.repository.dao.range(Long.MIN_VALUE, session.started)
    }
    val previous: List<SessionDetail>? by if (showFinish || history) {
        previousFlow.collectAsStateWithLifecycle(null)
    } else remember { mutableStateOf(null) }
    val previousStats = remember(previous, detail) {
        previous?.firstOrNull { Analytics.equivalent(detail, it) }?.let { it.session.started to Analytics.summarize(listOf(it)) }
    }
    val newRecords = remember(previous, detail, showFinish) {
        if ((showFinish || history) && previous != null) {
            val old = Analytics.records(previous.orEmpty()).associateBy { it.comparisonId to it.label }
            Analytics.records(listOf(detail)).filter { value ->
                old[value.comparisonId to value.label]?.let { value.value > it.value } ?: true
            }.take(8)
        } else emptyList()
    }
    Page(session.title) {
        item {
            Section(if (history) "Kết quả buổi tập" else "Buổi tập đang diễn ra") {
                if (history) Hint(timeLabel(session.started)) else SessionClock(session, vm)
                Text("${summary.sets} set · ${summary.reps} rep · ${num(summary.volume)} kg·rep")
                if (!history) {
                    val planned = movements.sumOf { it.movement.plannedSets ?: it.sets.size }
                    if (planned > 0) LinearProgressIndicator(progress = { (summary.sets.toFloat() / planned).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    Hint("Điền kết quả thực tế rồi đánh dấu hoàn thành từng hiệp.")
                }
                if (session.planNotes.isNotBlank()) {
                    TextButton(onClick = { showPlanNotes = !showPlanNotes }) {
                        Text(if (showPlanNotes) "Thu gọn lưu ý" else "Xem lưu ý buổi tập")
                    }
                    if (showPlanNotes) Text(session.planNotes)
                }
            }
        }
        if (!history) {
            item {
                Button(onClick = { pick = "" }, modifier = Modifier.fillMaxWidth()) { Text("Thêm bài tập") }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showFinish = true }) { Text("Kết thúc") }
                    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Ẩn RIR/RPE" else "Hiện RIR/RPE") }
                }
            }
        } else {
            item {
                TextButton(onClick = { showFinish = true }) { Text("Sửa ghi chú buổi") }
                Hint("Thời lượng ${duration(summary.millis)} · ${statusLabel(session.status)}")
                if (session.notes.isNotBlank()) Text(session.notes)
                if (newRecords.isNotEmpty()) Hint("Kỷ lục ở thời điểm ghi · " + newRecords.take(3)
                    .joinToString(" · ") { "${it.exercise} ${it.label} ${num(it.value)}" })
            }
        }
        if (movements.isEmpty()) item { Hint("Chưa có bài tập trong buổi.") }
        if (!history && movements.size > 1) item {
            Options(movement?.movement?.name.orEmpty(), movements, { it.movement.name }) { current = it.movement.id }
        }
        items(if (history) movements else listOfNotNull(movement), key = { it.movement.id }) { entry ->
            MovementEditor(vm, entry, advanced || history, history, { pick = entry.movement.id }) {
                val group = entry.movement.group
                val others = movements.filter { it.movement.id != entry.movement.id && it.movement.id in pendingIds }
                current = others.firstOrNull { group != null && it.movement.group == group }?.movement?.id
                    ?: others.firstOrNull { it.movement.position > entry.movement.position }?.movement?.id
                    ?: others.firstOrNull()?.movement?.id ?: entry.movement.id
            }
        }
    }
    pick?.let { id ->
        ExercisePicker(vm, { pick = null }) { exercise ->
            vm.run {
                if (id.isEmpty()) vm.repository.addExercise(session.id, exercise)
                else vm.repository.replace(id, exercise)
            }
            pick = null
        }
    }
    if (showFinish) {
        var notes by rememberSaveable { mutableStateOf(session.notes) }
        var rpe by rememberSaveable { mutableStateOf(input(session.rpe)) }
        var partial by rememberSaveable { mutableStateOf(pendingIds.isNotEmpty() || summary.sets == 0) }
        DialogForm(if (history) "Sửa buổi tập" else "Kết thúc buổi tập", { showFinish = false },
            enabled = rpe.isBlank() || rpe.decimal()?.let { it in 0.0..10.0 } == true,
            save = {
                vm.run {
                    if (history) vm.repository.changeSession(session.id, notes, rpe.decimal())
                    else {
                        vm.repository.finish(session.id, notes, rpe.decimal(), partial)
                        vm.notify("Đã lưu buổi tập.")
                    }
                }
                showFinish = false
            }) {
            Text("${summary.sets} set · ${summary.reps} rep · ${num(summary.volume)} kg·rep")
            if (!history) {
                val full = movements.count { !it.movement.skipped && it.sets.isNotEmpty() && it.sets.all(WorkoutSet::completed) }
                Hint("$full/${movements.size} bài hoàn thành · ${duration(System.currentTimeMillis() - session.started)}")
                previousStats?.let { (at, stats) ->
                    Hint("Buổi tương đương ${timeLabel(at)} · ${summary.sets - stats.sets} set · ${num(summary.volume - stats.volume)} kg·rep")
                }
                if (newRecords.isNotEmpty()) {
                    Text("Kỷ lục trong buổi")
                    newRecords.forEach { Hint("${it.exercise} · ${it.label} ${num(it.value)}") }
                }
                CheckRow("Lưu buổi tập dở", partial) { partial = it }
            }
            Field("Mức độ gắng sức (0–10)", rpe, { rpe = it }, numeric = true)
            Field("Ghi chú", notes, { notes = it }, singleLine = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SessionClock(session: Session, vm: GymViewModel) {
    var now by remember(session.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var remaining by remember(session.timer?.token) { mutableLongStateOf(session.timer?.let(vm.repository::remaining) ?: 0) }
    LaunchedEffect(session.id, session.timer?.token) {
        while (true) {
            now = System.currentTimeMillis()
            remaining = session.timer?.let(vm.repository::remaining) ?: 0
            delay(350)
        }
    }
    Text(duration(now - session.started), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
    val timer = session.timer
    if (timer != null) {
        val restarted = timer.remainingPaused == null && (timer.bootCount == null || timer.bootCount != vm.repository.boot())
        Hint(when {
            restarted -> "Đồng hồ đã dừng sau khi thiết bị khởi động lại."
            remaining <= 0 -> "Hết thời gian nghỉ"
            else -> "Nghỉ · ${duration(((remaining + 999) / 1000) * 1000)}"
        })
        FlowRow {
            TextButton(onClick = { vm.editTimer(session.id, "subtract") }) { Text("−15s") }
            TextButton(onClick = { vm.editTimer(session.id, "add") }) { Text("+15s") }
            if (!restarted && remaining > 0) TextButton(onClick = { vm.editTimer(session.id, "pause") }) {
                Text(if (timer.remainingPaused == null) "Tạm dừng" else "Tiếp tục")
            }
            TextButton(onClick = { vm.editTimer(session.id, "stop") }) { Text("Bỏ qua") }
        }
    } else TextButton(onClick = { vm.editTimer(session.id, "start") }) { Text("Nghỉ 90 giây") }
}

@Composable private fun MovementEditor(
    vm: GymViewModel, entry: MovementDetail, advanced: Boolean, history: Boolean,
    replace: () -> Unit, next: () -> Unit
) {
    val movement = entry.movement
    var editNotes by remember { mutableStateOf(false) }
    var showInstructions by rememberSaveable(movement.id) { mutableStateOf(false) }
    var last by remember(movement.id) { mutableStateOf<WorkoutSet?>(null) }
    val convention = entry.sets.firstOrNull()?.perHand ?: false
    LaunchedEffect(movement.id, movement.exerciseId, convention, movement.perSide) {
        last = vm.repository.dao.lastSet(movement.exerciseId, movement.measure, movement.equipment, convention,
            movement.sessionId, perSide = movement.perSide)
    }
    Section(movement.name) {
        Hint("${movement.muscle} · ${movement.equipment} · ${movement.measure.label}")
        val target = buildList {
            movement.plannedSets?.let { add("$it hiệp") }
            when (movement.measure) {
                Measure.TIME, Measure.CARDIO -> {
                    movement.targetSeconds?.let { seconds ->
                        val value = if (seconds % 60 == 0) "${seconds / 60} phút" else "$seconds giây"
                        add(value + if (movement.perSide) " mỗi bên" else "/hiệp")
                    }
                    movement.targetDistanceKm?.let { add("${num(it)} km" + if (movement.perSide) " mỗi bên" else "/hiệp") }
                }
                else -> movement.targetMin?.let { min ->
                    val max = movement.targetMax ?: min
                    add((if (min == max) "$min" else "$min–$max") + " lần" + if (movement.perSide) " mỗi bên" else "/hiệp")
                }
            }
            if (movement.restSeconds > 0) add("Nghỉ ${movement.restSeconds} giây")
        }.joinToString(" · ")
        if (target.isNotBlank()) Hint("Mục tiêu · $target")
        if (movement.instructions.isNotBlank()) {
            TextButton(onClick = { showInstructions = !showInstructions }) {
                Text(if (showInstructions) "Thu gọn cách tập" else "Xem cách tập")
            }
            if (showInstructions) Text(movement.instructions)
        }
        if (movement.group != null) Hint("Superset ${movement.group}")
        last?.let { previous ->
            Hint("Lần trước · " + listOfNotNull(previous.load?.let { "${num(it)} kg" }, previous.reps?.let { "$it rep" },
                previous.seconds?.let { "$it giây" }, previous.distanceKm?.let { "${num(it)} km" }).joinToString(" · ") +
                if (movement.perSide) " mỗi bên" else "")
        }
        VideoLink(movement.video)
        if (movement.notes.isNotBlank()) Text(movement.notes)
        if (movement.skipped) Hint("Đã bỏ qua bài này.")
        if (!movement.skipped) entry.sets.sortedBy { it.position }.forEachIndexed { index, set ->
            key(set.id) { SetEditor(vm, movement, set, index, advanced) }
        }
        if (!movement.skipped) TextButton(onClick = { vm.run { vm.repository.addSet(movement.id) } }) { Text("Thêm set") }
        Row {
            TextButton(onClick = { editNotes = true }) { Text("Ghi chú") }
            if (!history) {
                TextButton(onClick = replace) { Text("Đổi bài") }
                TextButton(onClick = { vm.run { vm.repository.toggleSkipped(movement.id) } }) {
                    Text(if (movement.skipped) "Tập lại" else "Bỏ bài")
                }
            }
        }
        if (!history) Row {
            TextButton(onClick = { vm.run { vm.repository.reorder(movement.id, -1) } }) { Text("Lên") }
            TextButton(onClick = { vm.run { vm.repository.reorder(movement.id, 1) } }) { Text("Xuống") }
            TextButton(onClick = next) { Text(if (movement.group == null) "Bài tiếp theo" else "Chuyển superset") }
        }
    }
    if (editNotes) {
        var draft by rememberSaveable { mutableStateOf(movement.notes) }
        DialogForm("Ghi chú bài tập", { editNotes = false }, save = {
            vm.run { vm.repository.movementNotes(movement.id, draft) }
            editNotes = false
        }) { Field("Ghi chú", draft, { draft = it }, singleLine = false) }
    }
}

@Composable private fun SetEditor(vm: GymViewModel, movement: SessionExercise, set: WorkoutSet, index: Int, advanced: Boolean) {
    var delete by remember { mutableStateOf(false) }
    fun edit(change: (WorkoutSet) -> WorkoutSet) = vm.run { vm.repository.changeSet(set.id, change) }
    HorizontalDivider()
    Row {
        Checkbox(set.completed, { vm.complete(set.id) })
        Text("Set ${index + 1}", Modifier.padding(top = 12.dp).weight(1f))
        Options(set.kind.label, SetKind.entries, SetKind::label) { value -> edit { it.copy(kind = value) } }
    }
    when (movement.measure) {
        Measure.LOAD, Measure.BODY, Measure.ASSISTED, Measure.LOADED_BODY -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (movement.measure != Measure.BODY) {
                    val label = when (movement.measure) {
                        Measure.ASSISTED -> "Trợ lực (kg)"
                        Measure.LOADED_BODY -> "Tạ thêm (kg)"
                        else -> when (movement.equipment) {
                            "Barbell" -> "Tổng tạ (kg)"
                            "Dumbbell" -> if (set.perHand) "kg mỗi tay" else "Tải (kg)"
                            else -> "Tạ (kg)"
                        }
                    }
                    NumericEdit(label, input(set.load), !set.completed, Modifier.weight(1f)) { value -> edit { it.copy(load = value) } }
                }
                NumericEdit(if (movement.perSide) "Lần mỗi bên" else "Rep", set.reps?.toString().orEmpty(), !set.completed, Modifier.weight(1f), integer = true) { value ->
                    edit { it.copy(reps = value?.toInt()) }
                }
            }
            if (movement.measure in setOf(Measure.BODY, Measure.LOADED_BODY, Measure.ASSISTED)) {
                NumericEdit("Cân nặng cơ thể (kg)", input(set.bodyKg), true) { value -> edit { it.copy(bodyKg = value) } }
            }
            if (movement.equipment == "Dumbbell") {
                CheckRow("Nhập tạ mỗi tay", set.perHand) { value -> edit { it.copy(perHand = value) } }
            }
        }
        Measure.TIME, Measure.CARDIO -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericEdit(if (movement.perSide) "Giây mỗi bên" else "Giây", set.seconds?.toString().orEmpty(), !set.completed, Modifier.weight(1f), integer = true) { value ->
                    edit { it.copy(seconds = value?.toInt()) }
                }
                if (movement.measure == Measure.CARDIO) NumericEdit(if (movement.perSide) "Km mỗi bên" else "Quãng đường (km)", input(set.distanceKm), !set.completed,
                    Modifier.weight(1f)) { value -> edit { it.copy(distanceKm = value) } }
            }
            if (movement.measure == Measure.CARDIO && advanced) {
                NumericEdit("Tốc độ (km/h)", input(set.speedKmh), true) { value -> edit { it.copy(speedKmh = value) } }
                NumericEdit("Độ dốc (%)", input(set.incline), true) { value -> edit { it.copy(incline = value) } }
                NumericEdit("Nhịp tim (bpm)", set.heartRate?.toString().orEmpty(), true, integer = true) { value ->
                    edit { it.copy(heartRate = value?.toInt()) }
                }
            }
        }
    }
    if (advanced) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumericEdit("RIR", input(set.rir), true, Modifier.weight(1f), max = 10.0) { value -> edit { it.copy(rir = value) } }
        NumericEdit("RPE", input(set.rpe), true, Modifier.weight(1f), max = 10.0) { value -> edit { it.copy(rpe = value) } }
    }
    TextButton(onClick = { delete = true }) { Text("Xóa set") }
    if (delete) Confirm("Xóa set?", "Set này sẽ bị xóa khỏi buổi tập.", { delete = false }) {
        vm.run { vm.repository.deleteSet(set) }
        delete = false
    }
}

@Composable private fun NumericEdit(
    label: String, stored: String, allowBlank: Boolean, modifier: Modifier = Modifier.fillMaxWidth(),
    integer: Boolean = false, max: Double = if (integer) Int.MAX_VALUE.toDouble() else 1_000_000.0,
    save: (Double?) -> Unit
) {
    var text by rememberSaveable(label) { mutableStateOf(stored) }
    Field(label, text, { value ->
        text = value
        val parsed = if (integer) value.whole()?.toDouble() else value.nonnegative()
        if (parsed != null && parsed <= max) save(parsed)
        else if (value.isBlank() && allowBlank) save(null)
    }, modifier, numeric = true)
}

@Composable fun HistoryScreen(vm: GymViewModel, workout: () -> Unit, back: () -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var period by rememberSaveable { mutableStateOf("Tất cả") }
    var query by rememberSaveable { mutableStateOf("") }
    var filterProgram by rememberSaveable { mutableStateOf<String?>(null) }
    val programsFlow = remember(vm) { vm.repository.dao.programs() }
    val programs by programsFlow.collectAsStateWithLifecycle(emptyList())
    var id by rememberSaveable { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf(false) }
    val now = today()
    val zone = ZoneId.systemDefault()
    val start = when (period) {
        "Hôm nay" -> now
        "Tuần này" -> now.minusDays((now.dayOfWeek.value - 1).toLong())
        "Tháng này" -> now.withDayOfMonth(1)
        "Năm nay" -> now.withDayOfYear(1)
        else -> null
    }
    val stream = remember(vm, offset, start, zone, query, filterProgram) {
        if (start != null || query.isNotBlank() || filterProgram != null) vm.repository.dao.range(
            start?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE,
            Long.MAX_VALUE
        ) else vm.repository.dao.history(30, offset)
    }
    val page by stream.collectAsStateWithLifecycle(emptyList())
    val selectedStream = remember(vm, id) { id?.let(vm.repository.dao::observeDetail) }
    val selected = selectedStream?.collectAsStateWithLifecycle(null)?.value
    if (id != null) {
        Column {
            Row {
                TextButton(onClick = { id = null }) { Text("Quay lại") }
                if (selected != null) {
                    TextButton(onClick = { vm.run { vm.repository.repeat(selected); workout() } }) { Text("Lặp lại") }
                    TextButton(onClick = { delete = true }) { Text("Xóa buổi") }
                }
            }
            selected?.let { WorkoutDetail(vm, it, history = true) }
        }
    } else Page("Nhật ký tập luyện", back = back) {
        item { Options(period, listOf("Tất cả", "Hôm nay", "Tuần này", "Tháng này", "Năm nay"), { it }) { period = it; offset = 0 } }
        item { Field("Tìm buổi, bài tập hoặc nhóm cơ", query, { query = it; offset = 0 }) }
        if (programs.isNotEmpty()) item {
            Options(programs.firstOrNull { it.id == filterProgram }?.name ?: "Tất cả giáo án", listOf(null) + programs,
                { it?.name ?: "Tất cả giáo án" }) { filterProgram = it?.id; offset = 0 }
        }
        val needle = searchKey(query)
        val visible = page.filter { session ->
            (filterProgram == null || filterProgram == session.session.programId) &&
                (searchKey(session.session.title).contains(needle) || session.movements.any {
                    searchKey(it.movement.name + " " + it.movement.muscle).contains(needle)
                })
        }
        if (visible.isEmpty()) item { Hint("Chưa có buổi tập phù hợp.") }
        items(visible, key = { it.session.id }) { detail ->
            val summary = remember(detail) { Analytics.summarize(listOf(detail)) }
            Section(detail.session.title) {
                Hint("${timeLabel(detail.session.started)} · ${statusLabel(detail.session.status)}")
                Text("${summary.sets} set · ${num(summary.volume)} kg·rep")
                TextButton(onClick = { id = detail.session.id }) { Text("Xem buổi tập") }
            }
        }
        if (start == null && query.isBlank() && filterProgram == null) item {
            Row {
                if (offset > 0) TextButton(onClick = { offset = (offset - 30).coerceAtLeast(0) }) { Text("Mới hơn") }
                if (page.size == 30) TextButton(onClick = { offset += 30 }) { Text("Cũ hơn") }
            }
        }
    }
    if (delete) Confirm("Xóa buổi tập?", "Toàn bộ kết quả của buổi này sẽ bị xóa khỏi nhật ký.", { delete = false }) {
        id?.let { current -> vm.run { vm.repository.deleteSession(current) } }
        id = null
        delete = false
    }
}
