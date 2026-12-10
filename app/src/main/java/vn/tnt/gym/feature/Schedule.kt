package vn.tnt.gym.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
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
    var noteDetails by remember { mutableStateOf<Schedule?>(null) }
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
                if (entry.items.isNotEmpty()) Hint("${entry.items.size} bài · ${entry.items.sumOf { it.count }} hiệp dự kiến" +
                    (entry.estimatedMinutes?.let { " · khoảng $it phút" } ?: ""))
                if (entry.notes.isNotBlank()) {
                    Text(entry.notes, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { noteDetails = entry }) { Text("Xem hướng dẫn") }
                }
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
    noteDetails?.let { entry ->
        AlertDialog(onDismissRequest = { noteDetails = null }, title = { Text(entry.title) },
            text = { Text(entry.notes, Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { noteDetails = null }) { Text("Đóng") } })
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
                items = template?.items ?: entry.items, programId = programId,
                notes = template?.notes ?: entry.notes, estimatedMinutes = template?.estimatedMinutes ?: entry.estimatedMinutes))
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
