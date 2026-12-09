package vn.tnt.gym.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.Journal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class Metric(val key: String, val label: String, val max: Double = 10000.0, val min: Double = 0.0)
private data class JournalKind(val title: String, val entry: String, val metrics: List<Metric>)
private val body = JournalKind("Chỉ số cơ thể", "Số đo", listOf(
    Metric("weight", "Cân nặng (kg)", 700.0, 0.1), Metric("height", "Chiều cao (cm)", 300.0, 1.0),
    Metric("fatPct", "Mỡ (%)", 100.0), Metric("fatKg", "Khối lượng mỡ (kg)"), Metric("muscleKg", "Khối lượng cơ (kg)"),
    Metric("leanKg", "Khối lượng không mỡ (kg)"), Metric("waterPct", "Nước (%)", 100.0), Metric("visceralFat", "Mỡ nội tạng"),
    *listOf("Cổ", "Vai", "Ngực", "Eo", "Bụng", "Mông", "Bắp tay trái", "Bắp tay phải", "Cẳng tay trái",
        "Cẳng tay phải", "Đùi trái", "Đùi phải", "Bắp chân trái", "Bắp chân phải").mapIndexed { i, name ->
        Metric("circumference$i", "$name (cm)", 500.0, 0.1)
    }.toTypedArray()
))
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun BodyTrackingSettings(vm: GymViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Section("Số đo theo dõi") {
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Thu gọn" else "Chọn chỉ số (${body.metrics.count { it.key in settings.trackedMetrics }})")
        }
        if (expanded) {
            body.metrics.groupBy { if (it.key.startsWith("circumference")) "Số đo vòng" else "Chỉ số cơ thể" }
                .forEach { (group, metrics) ->
                    Text(group, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        metrics.forEach { metric ->
                            val checked = metric.key in settings.trackedMetrics
                            FilterChip(selected = checked, onClick = {
                                vm.run { vm.preferences.trackMetric(metric.key, !checked) }
                            }, label = { Text(metric.label) })
                        }
                    }
                }
        }
    }
}

@Composable fun ProgressScreen(vm: GymViewModel, history: () -> Unit, journal: (String) -> Unit, reports: () -> Unit) {
    val periodOptions = listOf("7 ngày", "30 ngày", "90 ngày", "6 tháng", "1 năm", "Tất cả", "Tùy chọn")
    var customStart by rememberSaveable { mutableStateOf(today().minusDays(29).toString()) }
    var customEnd by rememberSaveable { mutableStateOf(today().toString()) }
    var bodyMetric by rememberSaveable { mutableStateOf("weight") }
    var period by rememberSaveable { mutableStateOf("30 ngày") }
    val end = if (period == "Tùy chọn") customEnd.day()?.takeIf { it.year in 1900..2200 }?.plusDays(1) ?: today().plusDays(1)
        else today().plusDays(1)
    val start = when (period) {
        "7 ngày" -> end.minusDays(7)
        "30 ngày" -> end.minusDays(30)
        "90 ngày" -> end.minusDays(90)
        "6 tháng" -> end.minusMonths(6)
        "1 năm" -> end.minusYears(1)
        "Tùy chọn" -> customStart.day()?.takeIf { it.year in 1900..2200 && it.isBefore(end) } ?: end
        else -> null
    }
    val rangeFlow = remember(vm, start, end) { vm.repository.dao.range(start?.millis() ?: Long.MIN_VALUE, end.millis()) }
    val bodyFlow = remember(vm) { vm.repository.dao.journal("body", 3650) }
    val sessions by rangeFlow.collectAsStateWithLifecycle(emptyList())
    val body by bodyFlow.collectAsStateWithLifecycle(emptyList())
    val totals = remember(sessions) { Analytics.summarize(sessions) }
    val records = remember(sessions) { Analytics.records(sessions) }
    val days = remember(sessions) { sessions.groupingBy { detail ->
        Instant.ofEpochMilli(detail.session.started).atZone(ZoneId.systemDefault()).toLocalDate()
    }.eachCount() }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tracked = vn.tnt.gym.feature.body.metrics.filter { it.key in settings.trackedMetrics }
    val metric = tracked.find { it.key == bodyMetric } ?: tracked.firstOrNull()
    val points = remember(body, start, end, metric) {
        body.filter { it.recorded in (start?.millis() ?: Long.MIN_VALUE) until end.millis() }.mapNotNull { row ->
            row.metrics[metric?.key]?.let { row.recorded to it }
        }.sortedBy { it.first }
    }
    Page("Tiến độ") {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Khoảng thời gian", style = MaterialTheme.typography.titleMedium)
                Options(period, periodOptions, { it }) { period = it }
            }
        }
        if (period == "Tùy chọn") item {
            Field("Từ ngày (YYYY-MM-DD)", customStart, { customStart = it })
            Field("Đến ngày (YYYY-MM-DD)", customEnd, { customEnd = it })
            if (start == end) Hint("Ngày bắt đầu cần trước hoặc bằng ngày kết thúc.")
        }
        item {
            Section("Tập luyện") {
                if (totals.sessions == 0) Hint("Chưa có buổi tập trong khoảng này.")
                else {
                    Text("${totals.sessions} buổi · ${totals.sets} set")
                    Hint("${totals.reps} rep · ${num(totals.volume)} kg·rep · ${duration(totals.millis)}")
                }
                TextButton(onClick = history) { Text("Nhật ký tập luyện") }
                TextButton(onClick = { journal("training") }) { Text("Gợi ý tập luyện") }
                TextButton(onClick = reports) { Text("Báo cáo và xuất dữ liệu") }
            }
        }
        if (days.isNotEmpty()) item {
            Section("Nhịp tập 6 tuần") {
                Hint("${days.size} ngày tập trong khoảng đã chọn")
                ActivityHeatmap(days, end.minusDays(1))
                Text("Số buổi theo tuần", style = MaterialTheme.typography.titleMedium)
                WeeklySessions(days, end.minusDays(1))
            }
        }
        item {
            Section("Chỉ số cơ thể") {
                if (metric == null) Hint("Chọn chỉ số muốn theo dõi trong Cá nhân → Số đo theo dõi.")
                else {
                    Options(metric.label, tracked, { it.label }) { bodyMetric = it.key }
                    TrendChart(points, metric.label)
                    if (metric.key == "weight") Analytics.dailyAverage(body, "weight", today(), ZoneId.systemDefault(), 7)?.let {
                        Hint("Trung bình 7 ngày · ${num(it)} kg")
                    }
                    if (points.size > 1) Hint("Thay đổi trong khoảng đã chọn · ${num(points.last().second - points.first().second)}")
                }
                TextButton(onClick = { journal("body") }) { Text("Xem và nhập số đo") }
                TextButton(onClick = { journal("photos") }) { Text("Nhật ký hình thể") }
                TextButton(onClick = { journal("health") }) { Text("Health Connect") }
            }
        }
        if (totals.muscles.isNotEmpty()) item {
            Section("Working set theo nhóm cơ") {
                val maximum = totals.muscles.values.max()
                totals.muscles.toList().sortedByDescending { it.second }.forEach { (muscle, count) ->
                    Hint("$muscle · $count set")
                    LinearProgressIndicator(progress = { count.toFloat() / maximum }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (records.isNotEmpty()) item { Text("Kỷ lục trong khoảng đã chọn", style = MaterialTheme.typography.titleLarge) }
        items(records.take(30)) { record ->
            ListItem(headlineContent = { Text(record.exercise) }, supportingContent = { Hint("${record.label} · ${num(record.value)} · ${timeLabel(record.at)}") })
        }
    }
}

@Composable fun TrendChart(points: List<Pair<Long, Double>>, metric: String = "Cân nặng (kg)") {
    if (points.isEmpty()) {
        Hint("Chưa có dữ liệu trong khoảng này.")
        return
    }
    if (points.size == 1) {
        Hint("Một lần đo · ${num(points.single().second)}")
        return
    }
    val color = MaterialTheme.colorScheme.tertiary
    val axis = MaterialTheme.colorScheme.outlineVariant
    val minimum = points.minOf { it.second }
    val maximum = points.maxOf { it.second }
    val from = points.first().first
    val to = points.last().first
    Hint("${num(minimum)} – ${num(maximum)}")
    Canvas(Modifier.fillMaxWidth().height(85.dp).semantics {
        contentDescription = "$metric từ ${num(points.first().second)} đến ${num(points.last().second)}"
    }) {
        val pad = 5.dp.toPx()
        val width = size.width - pad * 2
        val height = size.height - pad * 2
        repeat(3) { index ->
            val y = pad + height * index / 2
            drawLine(axis, Offset(pad, y), Offset(size.width - pad, y))
        }
        val positions = points.mapIndexed { index, (time, value) ->
            val x = if (to == from) index.toDouble() / (points.lastIndex) else (time - from).toDouble() / (to - from)
            val y = if (maximum == minimum) 0.5 else 1 - (value - minimum) / (maximum - minimum)
            Offset(pad + width * x.toFloat(), pad + height * y.toFloat())
        }
        positions.zipWithNext().forEach { (a, b) -> drawLine(color, a, b, strokeWidth = 2.dp.toPx()) }
        positions.forEach { drawCircle(color, radius = 2.7.dp.toPx(), center = it) }
    }
}

@Composable fun JournalScreen(vm: GymViewModel, type: String, back: () -> Unit) {
    when (type) {
        "photos" -> { PhotosScreen(vm, back); return }
        "health" -> { HealthScreen(vm, back); return }
        "training" -> { TrainingScreen(vm, back); return }
        "body" -> Unit
        else -> { LaunchedEffect(type) { back() }; return }
    }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val kind = body.copy(metrics = body.metrics.filter { it.key in settings.trackedMetrics })
    val flow = remember(vm, type) { vm.repository.dao.journal(type, 1000) }
    val profileFlow = remember(vm) { vm.repository.dao.profile() }
    val allEntries by flow.collectAsStateWithLifecycle(emptyList())
    val values = allEntries.filter { entry -> entry.metrics.keys.any { it in settings.trackedMetrics } || entry.notes.isNotBlank() }
    val profile by profileFlow.collectAsStateWithLifecycle(null)
    val currentWeight = values.firstNotNullOfOrNull { it.metrics["weight"] }
    val currentHeight = values.firstNotNullOfOrNull { it.metrics["height"] } ?: profile?.height
    val zone = ZoneId.systemDefault()
    var edit by remember { mutableStateOf<Journal?>(null) }
    var delete by remember { mutableStateOf<Journal?>(null) }
    var compare by rememberSaveable { mutableStateOf(false) }
    var firstId by rememberSaveable { mutableStateOf<String?>(null) }
    var secondId by rememberSaveable { mutableStateOf<String?>(null) }

    edit?.let { entry ->
        JournalForm(kind, entry, zone, isNew = allEntries.none { it.id == entry.id }, close = { edit = null }) { updated ->
            vm.run {
                vm.repository.dao.save(updated)
            }
            edit = null
        }
        return
    }

    Page(kind.title) {
        item { TextButton(onClick = back) { Text("Quay lại") } }
        item {
            Section("Theo dõi") {
                if (kind.metrics.isEmpty()) Hint("Chọn chỉ số trong Cá nhân → Số đo theo dõi.")
                if ("weight" in settings.trackedMetrics && "height" in settings.trackedMetrics) Analytics.bmi(currentWeight, currentHeight)?.let { Hint("BMI · ${num(it)}") }
                if ("weight" in settings.trackedMetrics && currentWeight != null) Hint("Cân nặng mới nhất · ${num(currentWeight)} kg")
                if (values.size > 1) TextButton(onClick = { compare = !compare }) { Text("So sánh hai lần đo") }
            }
        }
        if (compare) item {
            Section("So sánh") {
                val first = values.find { it.id == firstId }
                val second = values.find { it.id == secondId }
                Options(first?.let { timeLabel(it.recorded) } ?: "Lần đo đầu", values, { timeLabel(it.recorded) }) { firstId = it.id }
                Options(second?.let { timeLabel(it.recorded) } ?: "Lần đo sau", values, { timeLabel(it.recorded) }) { secondId = it.id }
                if (first != null && second != null) kind.metrics.forEach { metric ->
                    val a = first.metrics[metric.key]
                    val b = second.metrics[metric.key]
                    if (a != null && b != null) Hint("${metric.label} · ${num(b - a)}")
                }
            }
        }
        item { Button(enabled = kind.metrics.isNotEmpty(), onClick = { edit = Journal(type = type, recorded = System.currentTimeMillis()) }) { Text("Thêm ${kind.entry.lowercase(vietnamese)}") } }
        if (values.isEmpty()) item { Hint("Chưa có dữ liệu.") }
        items(values, key = { it.id }) { entry ->
            Section(entry.label.ifBlank { kind.entry }) {
                Hint("${timeLabel(entry.recorded)} · ${entry.source}")
                kind.metrics.forEach { metric -> entry.metrics[metric.key]?.let { Hint("${metric.label} · ${num(it)}") } }
                if (entry.notes.isNotBlank()) Text(entry.notes)
                Row {
                    TextButton(onClick = { edit = entry }) { Text("Sửa") }
                    TextButton(onClick = { delete = entry }) { Text("Xóa") }
                }
            }
        }
    }
    delete?.let { entry -> Confirm("Xóa mục nhật ký?", "Mục này sẽ bị xóa.", { delete = null }, "Xóa") {
        vm.run { vm.repository.dao.delete(entry) }
        delete = null
    } }
}

private val dateTime = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)

@Composable private fun JournalForm(kind: JournalKind, entry: Journal, zone: ZoneId, isNew: Boolean, close: () -> Unit, save: (Journal) -> Unit) {
    var label by remember { mutableStateOf(entry.label) }
    var notes by remember { mutableStateOf(entry.notes) }
    var source by remember { mutableStateOf(entry.source) }
    var time by remember { mutableStateOf(Instant.ofEpochMilli(entry.recorded).atZone(zone).format(dateTime)) }
    val fields = remember(entry.id) { mutableStateMapOf<String, String>().apply { entry.metrics.forEach { (key, value) -> put(key, input(value)) } } }
    val parsed = runCatching { LocalDateTime.parse(time.trim(), dateTime) }.getOrNull()
    val valid = kind.metrics.all { metric ->
        val raw = fields[metric.key].orEmpty()
        raw.isBlank() || raw.decimal()?.let { it in metric.min..metric.max } == true
    }
    val edited = kind.metrics.mapNotNull { metric ->
        fields[metric.key]?.decimal()?.let { metric.key to it }
    }.toMap()
    val values = entry.metrics.filterKeys { key -> kind.metrics.none { it.key == key } } + edited
    var details by rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(onBack = close)
    Page(if (isNew) "Thêm số đo" else "Sửa số đo") {
        item { TextButton(onClick = close) { Text("Quay lại") } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                kind.metrics.forEach { metric ->
                    Field(metric.label, fields[metric.key].orEmpty(), { fields[metric.key] = it }, numeric = true)
                }
                TextButton(onClick = { details = !details }) {
                    Text(if (details) "Thu gọn thông tin" else "Ngày giờ và thông tin khác")
                }
                if (details) {
                    Field("Ngày giờ (YYYY-MM-DD HH:mm)", time, { time = it })
                    Options(source, listOf("Thủ công", "Thiết bị đo", "Ước tính"), { it }) { source = it }
                    Field("Tên lần đo", label, { label = it })
                    Field("Ghi chú", notes, { notes = it }, singleLine = false)
                }
            }
        }
        item {
            Button(modifier = Modifier.fillMaxWidth(),
                enabled = valid && parsed != null && (values.isNotEmpty() || notes.isNotBlank()),
                onClick = {
                    save(entry.copy(recorded = checkNotNull(parsed).atZone(zone).toInstant().toEpochMilli(),
                        source = source, label = label, notes = notes, metrics = values))
                }) { Text("Lưu số đo") }
        }
    }
}
