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
import vn.tnt.gym.core.model.newId
import java.time.Instant
import java.time.LocalDate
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
private val nutrition = JournalKind("Dinh dưỡng", "Bữa ăn hoặc tổng ngày", listOf(
    Metric("kcal", "Năng lượng (kcal)"), Metric("protein", "Protein (g)"), Metric("carbs", "Carbohydrate (g)"),
    Metric("fat", "Chất béo (g)"), Metric("fiber", "Chất xơ (g)"), Metric("water", "Nước (ml)", 30000.0)
))
private val recovery = JournalKind("Phục hồi", "Nhật ký phục hồi", listOf(
    Metric("sleep", "Giờ ngủ", 24.0), Metric("sleepQuality", "Chất lượng ngủ (0–10)", 10.0),
    Metric("energy", "Năng lượng (0–10)", 10.0), Metric("stress", "Căng thẳng (0–10)", 10.0),
    Metric("fatigue", "Mệt mỏi (0–10)", 10.0), Metric("recovery", "Cảm nhận phục hồi (0–10)", 10.0),
    Metric("restingHR", "Nhịp tim nghỉ (bpm)", 300.0, 1.0), Metric("hrv", "HRV (ms)", 500.0),
    *listOf("Ngực", "Lưng", "Vai", "Tay", "Chân", "Mông", "Bụng").mapIndexed { i, name ->
        Metric("sore$i", "Đau cơ $name (0–10)", 10.0)
    }.toTypedArray()
))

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
    val metric = vn.tnt.gym.feature.body.metrics.first { it.key == bodyMetric }
    val points = remember(body, start, end, bodyMetric) {
        body.filter { it.recorded in (start?.millis() ?: Long.MIN_VALUE) until end.millis() }.mapNotNull { row ->
            row.metrics[bodyMetric]?.let { row.recorded to it }
        }.sortedBy { it.first }
    }
    Page("Tiến độ") {
        item { Options(period, periodOptions, { it }) { period = it } }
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
                Options(metric.label, vn.tnt.gym.feature.body.metrics, { it.label }) { bodyMetric = it.key }
                TrendChart(points, metric.label)
                if (bodyMetric == "weight") Analytics.dailyAverage(body, "weight", today(), ZoneId.systemDefault(), 7)?.let {
                    Hint("Trung bình 7 ngày · ${num(it)} kg")
                }
                if (points.size > 1) Hint("Thay đổi trong khoảng đã chọn · ${num(points.last().second - points.first().second)}")
                TextButton(onClick = { journal("body") }) { Text("Xem và nhập số đo") }
            }
        }
        item {
            Section("Theo dõi hằng ngày") {
                TextButton(onClick = { journal("nutrition") }) { Text("Dinh dưỡng") }
                TextButton(onClick = { journal("recovery") }) { Text("Phục hồi") }
                TextButton(onClick = { journal("photos") }) { Text("Nhật ký hình thể") }
                TextButton(onClick = { journal("health") }) { Text("Health Connect") }
                TextButton(onClick = { journal("training") }) { Text("Gợi ý tập luyện") }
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
    val color = MaterialTheme.colorScheme.primary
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
    }
    val kind = when (type) { "body" -> body; "nutrition" -> nutrition; else -> recovery }
    val flow = remember(vm, type) { vm.repository.dao.journal(type, 1000) }
    val foodFlow = remember(vm) { vm.repository.dao.journal("food", 200) }
    val targetsFlow = remember(vm) { vm.repository.dao.journal("nutrition_target", 1) }
    val profileFlow = remember(vm) { vm.repository.dao.profile() }
    val bodyFlow = remember(vm) { vm.repository.dao.journal("body", 1000) }
    val values by flow.collectAsStateWithLifecycle(emptyList())
    val foods by foodFlow.collectAsStateWithLifecycle(emptyList())
    val targets by targetsFlow.collectAsStateWithLifecycle(emptyList())
    val profile by profileFlow.collectAsStateWithLifecycle(null)
    val bodyValues by bodyFlow.collectAsStateWithLifecycle(emptyList())
    val currentWeight = bodyValues.firstNotNullOfOrNull { it.metrics["weight"] }
    val currentHeight = bodyValues.firstNotNullOfOrNull { it.metrics["height"] } ?: profile?.height
    val zone = ZoneId.systemDefault()
    val dayStart = today().millis()
    val tomorrow = today().plusDays(1).millis()
    val todayValues = values.filter { it.recorded in dayStart until tomorrow }
    val todayTotals = todayValues.flatMap { it.metrics.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.sum() }
    val target = targets.firstOrNull()
    var nutritionPeriod by rememberSaveable { mutableLongStateOf(7) }
    var nutritionMetric by rememberSaveable { mutableStateOf("kcal") }
    var activityFactor by rememberSaveable { mutableStateOf<Double?>(null) }
    var backView by rememberSaveable { mutableStateOf(false) }
    var portionFood by remember { mutableStateOf<Journal?>(null) }
    var edit by remember { mutableStateOf<Journal?>(null) }
    var delete by remember { mutableStateOf<Journal?>(null) }
    var compare by rememberSaveable { mutableStateOf(false) }
    var firstId by rememberSaveable { mutableStateOf<String?>(null) }
    var secondId by rememberSaveable { mutableStateOf<String?>(null) }

    Page(kind.title) {
        item { TextButton(onClick = back) { Text("Quay lại") } }
        if (type == "body") item {
            Section("Theo dõi") {
                Analytics.bmi(currentWeight, currentHeight)?.let { Hint("BMI · ${num(it)}") }
                if (currentWeight != null) Hint("Cân nặng mới nhất · ${num(currentWeight)} kg")
                profile?.targetWeight?.let { Hint("Mục tiêu · ${num(it)} kg") }
                if (values.size > 1) TextButton(onClick = { compare = !compare }) { Text("So sánh hai lần đo") }
            }
        }
        if (compare && type == "body") item {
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
        if (type == "nutrition") item {
            Section("Hôm nay") {
                if (todayTotals.isEmpty()) Hint("Chưa có dữ liệu hôm nay.")
                kind.metrics.forEach { metric ->
                    val total = todayTotals[metric.key]
                    val goal = target?.metrics?.get(metric.key)
                    if (total != null || goal != null) Hint("${metric.label} · ${num(total)}" + (goal?.let { " / ${num(it)}" } ?: ""))
                }
                currentWeight?.takeIf { it > 0 }?.let { kg -> todayTotals["protein"]?.let { Hint("Protein · ${num(it / kg)} g/kg") } }
                TextButton(onClick = { edit = target ?: Journal(type = "nutrition_target", recorded = System.currentTimeMillis(), label = "Mục tiêu hằng ngày") }) {
                    Text("Mục tiêu hằng ngày")
                }
                TextButton(onClick = { edit = Journal(type = "food", recorded = System.currentTimeMillis(), label = "") }) { Text("Lưu thực phẩm hoặc món") }
                if (foods.isNotEmpty()) Options("Dùng thực phẩm hoặc món đã lưu", foods, { it.label }) { food ->
                    portionFood = food
                }
            }
        }
        if (type == "nutrition") item {
            Section("Xu hướng dinh dưỡng") {
                val metric = kind.metrics.first { it.key == nutritionMetric }
                Options("$nutritionPeriod ngày", listOf(7L, 30L), { "$it ngày" }) { nutritionPeriod = it }
                Options(metric.label, kind.metrics, { it.label }) { nutritionMetric = it.key }
                val limit = today().minusDays(nutritionPeriod - 1)
                val points = values.mapNotNull { row -> row.metrics[nutritionMetric]?.let {
                    Instant.ofEpochMilli(row.recorded).atZone(zone).toLocalDate() to it
                } }.filter { (date, _) -> date in limit..today() }.groupBy({ it.first }, { it.second })
                    .map { (date, amounts) -> date.millis(zone) to amounts.sum() }.sortedBy { it.first }
                TrendChart(points, metric.label)
                if (points.isNotEmpty()) Hint("Trung bình ngày có ghi nhận · ${num(points.map { it.second }.average())}")
                val birth = profile?.birth?.day()
                val gender = searchKey(profile?.gender.orEmpty().trim())
                val age = birth?.let { java.time.Period.between(it, today()).years }
                val bmr = if (age != null && currentWeight != null && currentHeight != null && gender in setOf("nam", "nu")) {
                    Analytics.bmr(currentWeight, currentHeight, age, male = gender == "nam")
                } else null
                if (bmr != null) {
                    Hint("BMR tham khảo theo Mifflin–St Jeor · ${num(bmr)} kcal/ngày")
                    val options = listOf(1.2 to "Ít vận động", 1.375 to "Vận động nhẹ", 1.55 to "Vận động vừa", 1.725 to "Vận động nhiều")
                    Options(options.firstOrNull { it.first == activityFactor }?.second ?: "Chọn mức vận động để tính TDEE", options, { it.second }) {
                        activityFactor = it.first
                    }
                    activityFactor?.let { Hint("TDEE tham khảo · ${num(bmr * it)} kcal/ngày") }
                }
            }
        }
        if (type == "recovery") item {
            Section("Đau cơ tự ghi nhận") {
                Hint("Dữ liệu tự ghi nhận. Thời gian kể từ buổi tập chỉ dùng để tham khảo.")
                val latest = values.firstOrNull { row -> row.metrics.keys.any { it.startsWith("sore") } }
                latest?.let { Hint("Lần gần nhất · ${timeLabel(it.recorded)}") }
                Options(if (backView) "Mặt sau" else "Mặt trước", listOf(false, true),
                    { if (it) "Mặt sau" else "Mặt trước" }) { backView = it }
                SorenessMap(backView, latest?.metrics.orEmpty())
            }
        }
        item { Button(onClick = { edit = Journal(type = type, recorded = System.currentTimeMillis()) }) { Text("Thêm ${kind.entry.lowercase(vietnamese)}") } }
        if (values.isEmpty()) item { Hint("Chưa có dữ liệu.") }
        items(values, key = { it.id }) { entry ->
            Section(entry.label.ifBlank { kind.entry }) {
                Hint("${timeLabel(entry.recorded)} · ${entry.source}")
                kind.metrics.forEach { metric -> entry.metrics[metric.key]?.let { Hint("${metric.label} · ${num(it)}") } }
                if (entry.notes.isNotBlank()) Text(entry.notes)
                Row {
                    TextButton(onClick = { edit = entry }) { Text("Sửa") }
                    TextButton(onClick = { delete = entry }) { Text("Xóa") }
                    if (type == "nutrition") TextButton(onClick = { edit = entry.copy(id = newId(), recorded = System.currentTimeMillis()) }) { Text("Sao chép") }
                }
            }
        }
    }
    portionFood?.let { food ->
        var portion by rememberSaveable { mutableStateOf("1") }
        val amount = portion.decimal()
        DialogForm(food.label, { portionFood = null }, confirm = "Dùng khẩu phần",
            enabled = amount != null && amount > 0 && amount <= 100, save = {
                val multiplier = checkNotNull(amount)
                edit = food.copy(id = newId(), type = "nutrition", recorded = System.currentTimeMillis(),
                    metrics = food.metrics.mapValues { (_, value) -> value * multiplier })
                portionFood = null
            }) {
            Hint("Chỉ số của món lưu cho một khẩu phần.")
            Field("Số khẩu phần", portion, { portion = it }, numeric = true)
        }
    }
    edit?.let { entry ->
        JournalForm(kind, entry, zone, { edit = null }) { updated ->
            vm.run {
                if (updated.type == "nutrition") {
                    val start = Instant.ofEpochMilli(updated.recorded).atZone(zone).toLocalDate()
                    val other = values.filter { it.id != updated.id && it.recorded in start.millis(zone) until start.plusDays(1).millis(zone) }
                    check(other.none { it.source == "Tổng ngày" } && (updated.source != "Tổng ngày" || other.isEmpty())) {
                        "Ngày này đã có mục nhập. Chỉ dùng tổng ngày hoặc các bữa riêng cho cùng một ngày."
                    }
                }
                vm.repository.dao.save(updated)
            }
            edit = null
        }
    }
    delete?.let { entry -> Confirm("Xóa mục nhật ký?", "Mục này sẽ bị xóa.", { delete = null }, "Xóa") {
        vm.run { vm.repository.dao.delete(entry) }
        delete = null
    } }
}

private val dateTime = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)

@Composable private fun JournalForm(kind: JournalKind, entry: Journal, zone: ZoneId, close: () -> Unit, save: (Journal) -> Unit) {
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
    val values = fields.mapNotNull { (key, value) -> value.decimal()?.let { key to it } }.toMap()
    DialogForm(kind.entry, close, enabled = valid && parsed != null && (values.isNotEmpty() || notes.isNotBlank())
        && (entry.type != "food" || label.isNotBlank()), save = {
        save(entry.copy(recorded = checkNotNull(parsed).atZone(zone).toInstant().toEpochMilli(), source = source,
            label = label, notes = notes, metrics = values))
    }) {
        Field("Tên", label, { label = it })
        if (entry.type == "food") Hint("Nhập chỉ số cho một khẩu phần.")
        Field("Ngày giờ (YYYY-MM-DD HH:mm)", time, { time = it })
        if (entry.type == "nutrition") Options(source, listOf("Thủ công", "Tổng ngày"), { it }) { source = it }
        else if (entry.type == "body") Options(source, listOf("Thủ công", "Thiết bị đo", "Ước tính"), { it }) { source = it }
        kind.metrics.forEach { metric -> Field(metric.label, fields[metric.key].orEmpty(), { fields[metric.key] = it }, numeric = true) }
        Field("Ghi chú", notes, { notes = it }, singleLine = false)
    }
}
