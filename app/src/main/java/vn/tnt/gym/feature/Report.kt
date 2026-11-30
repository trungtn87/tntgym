package vn.tnt.gym.feature

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.tnt.gym.core.analytics.Reports
import vn.tnt.gym.core.designsystem.*
import java.time.Instant
import java.time.ZoneId

@Composable fun ReportScreen(vm: GymViewModel, back: () -> Unit) {
    val now = today()
    var fromText by rememberSaveable { mutableStateOf(now.withDayOfMonth(1).toString()) }
    var toText by rememberSaveable { mutableStateOf(now.toString()) }
    var mode by rememberSaveable { mutableStateOf("Tháng này") }
    var format by rememberSaveable { mutableStateOf("CSV") }
    var workout by rememberSaveable { mutableStateOf(true) }
    var body by rememberSaveable { mutableStateOf(false) }
    var nutrition by rememberSaveable { mutableStateOf(false) }
    var recovery by rememberSaveable { mutableStateOf(false) }
    var healthSource by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWorkout by rememberSaveable { mutableStateOf<String?>(null) }
    var output by remember { mutableStateOf<String?>(null) }
    val dao = vm.repository.dao
    val historyFlow = remember(dao) { dao.history(100, 0) }
    val history by historyFlow.collectAsStateWithLifecycle(emptyList())
    val single = history.firstOrNull { it.session.id == selectedWorkout }?.takeIf { mode == "Một buổi" }
    val singleDay = single?.let { Instant.ofEpochMilli(it.session.started).atZone(ZoneId.systemDefault()).toLocalDate() }
    val from = singleDay ?: fromText.day()
    val to = singleDay ?: toText.day()
    val valid = from != null && to != null && !to.isBefore(from) && to.year in 1900..2200 && from.year in 1900..2200 &&
        (mode != "Một buổi" || single != null)
    val lower = if (valid) checkNotNull(from).millis() else 0L
    val upper = if (valid) checkNotNull(to).plusDays(1).millis() else 0L
    val sessionsFlow = remember(dao, lower, upper) { dao.range(lower, upper) }
    val plansFlow = remember(dao) { dao.schedule() }
    val bodyFlow = remember(dao, lower, upper) { dao.journalRange("body", lower, upper) }
    val nutritionFlow = remember(dao, lower, upper) { dao.journalRange("nutrition", lower, upper) }
    val sleepFlow = remember(dao, lower, upper) { dao.journalRange("recovery", lower, upper) }
    val healthFlow = remember(dao, lower, upper) { dao.journalRange("health", lower, upper) }
    val sessions by sessionsFlow.collectAsStateWithLifecycle(emptyList())
    val plans by plansFlow.collectAsStateWithLifecycle(emptyList())
    val measurements by bodyFlow.collectAsStateWithLifecycle(emptyList())
    val meals by nutritionFlow.collectAsStateWithLifecycle(emptyList())
    val sleep by sleepFlow.collectAsStateWithLifecycle(emptyList())
    val health by healthFlow.collectAsStateWithLifecycle(emptyList())
    val report = remember(from, to, valid, workout, body, nutrition, recovery, healthSource, sessions, plans, measurements, meals, sleep, health, single) {
        if (!valid) null else Reports.build(from.toString(), to.toString(), ZoneId.systemDefault(),
            if (single != null) listOf(single) else sessions.takeIf { workout },
            plans.filter { plan ->
                if (single != null) plan.id == single.session.scheduleId
                else plan.day >= checkNotNull(from).toEpochDay() && plan.day <= checkNotNull(to).toEpochDay()
            },
            measurements.takeIf { body && single == null }, meals.takeIf { nutrition && single == null },
            sleep.takeIf { recovery && single == null }, sessionTitle = single?.session?.title,
            health = health.filter { it.source == healthSource }.takeIf { single == null && healthSource != null })
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val text = output
        output = null
        if (uri != null && text != null) vm.run {
            vm.backups.output(uri, text.encodeToByteArray())
            vm.notify("Đã xuất báo cáo.")
        }
    }
    Page("Báo cáo") {
        item { TextButton(onClick = back) { Text("Quay lại") } }
        item {
            Section("Khoảng thời gian") {
                Options(mode, listOf("Một buổi", "Hôm nay", "Tuần này", "Tháng này", "Quý này", "Năm nay", "Tùy chọn"), { it }) {
                    mode = it
                    toText = now.toString()
                    fromText = when (it) {
                        "Hôm nay" -> now
                        "Tuần này" -> now.minusDays((now.dayOfWeek.value - 1).toLong())
                        "Quý này" -> now.withMonth(((now.monthValue - 1) / 3) * 3 + 1).withDayOfMonth(1)
                        "Năm nay" -> now.withDayOfYear(1)
                        "Tùy chọn" -> from ?: now
                        else -> now.withDayOfMonth(1)
                    }.toString()
                }
                if (mode == "Một buổi") {
                    Options(single?.session?.title ?: "Chọn buổi tập", history,
                        { "${timeLabel(it.session.started)} · ${it.session.title}" }) { selectedWorkout = it.session.id }
                    if (history.isEmpty()) Hint("Chưa có buổi đã lưu.")
                } else if (mode == "Tùy chọn") {
                    Field("Từ ngày (YYYY-MM-DD)", fromText, { fromText = it })
                    Field("Đến ngày (YYYY-MM-DD)", toText, { toText = it })
                } else Hint("$fromText – $toText")
                if (!valid && mode != "Một buổi") Hint("Chọn ngày hợp lệ theo thứ tự.")
            }
        }
        item {
            Section("Phạm vi dữ liệu") {
                if (mode == "Một buổi") Hint("Xuất kết quả của buổi tập đã chọn.")
                else {
                    ReportOption("Tập luyện và lịch", workout) { workout = it }
                    ReportOption("Thay đổi số đo cơ thể", body) { body = it }
                    ReportOption("Dinh dưỡng trung bình", nutrition) { nutrition = it }
                    ReportOption("Giấc ngủ tự ghi nhận", recovery) { recovery = it }
                    val sources = health.map { it.source }.distinct().sorted()
                    if (sources.isNotEmpty()) Options(healthSource ?: "Nguồn Health Connect", listOf(null) + sources,
                        { it ?: "Bỏ dữ liệu Health Connect" }) { healthSource = it }
                }
                Options(format, listOf("CSV", "JSON", "Markdown", "Văn bản", "AI_EXPORT"), { it }) { format = it }
                if (format == "AI_EXPORT") Hint("Tệp chỉ gồm các mục được chọn và được lưu ở nơi bạn chỉ định.")
                Button(enabled = report != null && (single != null || workout || body || nutrition || recovery || report.health != null), onClick = {
                    val current = checkNotNull(report)
                    val selectedFormat = format
                    vm.run {
                        output = withContext(Dispatchers.Default) { Reports.export(current, selectedFormat) }
                        val extension = when (selectedFormat) { "CSV" -> "csv"; "Markdown" -> "md"; "Văn bản" -> "txt"; else -> "json" }
                        create.launch("tnt-gym-${fromText}.$extension")
                    }
                }) { Text("Xuất báo cáo") }
            }
        }
        report?.let { result ->
            item {
                Section("Tóm tắt") {
                    result.sessionTitle?.let { Text(it) }
                    result.workout?.let { value ->
                        Text("${value.sessions} buổi · ${value.sets} set · ${value.reps} rep")
                        value.workingVolumeKgReps?.let { Hint("Volume · ${num(it)} kg·rep") }
                        value.completionPercent?.let { Hint("Hoàn thành lịch · ${num(it)}%") }
                    }
                    result.bodyChange?.get("weight")?.let { Hint("Thay đổi cân nặng · ${num(it)} kg") }
                    result.nutritionDailyAverage?.get("kcal")?.let { Hint("Dinh dưỡng trung bình · ${num(it)} kcal/ngày có ghi nhận") }
                    result.sleepHours?.let { Hint("Ngủ trung bình · ${num(it)} giờ") }
                    result.health?.let { Hint("${it.observations} bản ghi · ${it.source}") }
                    result.comments?.forEach { Hint(it) }
                }
            }
        }
    }
}

@Composable private fun ReportOption(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row { Checkbox(value, change); Text(label, Modifier.padding(top = 12.dp)) }
}
