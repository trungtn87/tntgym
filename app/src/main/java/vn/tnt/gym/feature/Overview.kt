package vn.tnt.gym.feature

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.tnt.gym.core.analytics.Analytics
import vn.tnt.gym.core.backup.BackupEnvelope
import vn.tnt.gym.core.database.ThemeMode
import vn.tnt.gym.core.database.Reminder
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*
import java.time.LocalDate
import java.time.ZoneId

fun LocalDate.millis(zone: ZoneId = ZoneId.systemDefault()) = atStartOfDay(zone).toInstant().toEpochMilli()

@Composable fun Dashboard(vm: GymViewModel, workout: () -> Unit, calendar: () -> Unit, progress: () -> Unit, cycling: (String) -> Unit) {
    val start = today().minusDays((today().dayOfWeek.value - 1).toLong())
    val dao = vm.repository.dao
    val day = today()
    val ridesFlow = remember(dao, day) { dao.calendarRides(day.millis(), day.plusDays(1).millis()) }
    val rides by ridesFlow.collectAsStateWithLifecycle(emptyList())
    val weekFlow = remember(dao, start) { dao.range(start.millis(), start.plusWeeks(1).millis()) }
    val lastFlow = remember(dao) { dao.history(1, 0) }
    val scheduleFlow = remember(dao) { dao.schedule() }
    val exercisesFlow = remember(dao) { dao.exercises() }
    val bodyFlow = remember(dao) { dao.journal("body", 365) }
    val recentFlow = remember(dao) { dao.history(90, 0) }
    val week by weekFlow.collectAsStateWithLifecycle(emptyList())
    val last by lastFlow.collectAsStateWithLifecycle(emptyList())
    val schedule by scheduleFlow.collectAsStateWithLifecycle(emptyList())
    val exercises by exercisesFlow.collectAsStateWithLifecycle(emptyList())
    val body by bodyFlow.collectAsStateWithLifecycle(emptyList())
    val recent by recentFlow.collectAsStateWithLifecycle(emptyList())
    val current = schedule.filter { it.day == today().toEpochDay() && !it.restDay && it.status in setOf(Status.PLANNED, Status.IN_PROGRESS) }
    val plans = schedule.count { it.day in start.toEpochDay()..start.plusDays(6).toEpochDay() && it.status != Status.RESCHEDULED && !it.restDay }
    val totals = remember(week) { Analytics.summarize(week) }
    val names = remember(exercises) { exercises.associateBy { it.id } }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val weights = body.filter { it.metrics.containsKey("weight") }
    val latest = weights.firstOrNull()
    val records = remember(recent) { Analytics.records(recent).take(3) }

    Page("Tổng quan") {
        if (current.isEmpty()) item {
            val title = if (schedule.none { it.day == day.toEpochDay() && it.status != Status.RESCHEDULED }) {
                "Hôm nay chưa có lịch tập"
            } else "Hôm nay không còn buổi chờ tập"
            TrainingPanel("TNT Gym · ${dayLabel(day.toEpochDay())}", title) {
                Button(onClick = workout, modifier = Modifier.fillMaxWidth()) { Text("Mở tập luyện") }
                TextButton(onClick = calendar) { Text("Xem lịch tập") }
            }
        }
        items(current, key = { it.id }) { plan ->
            TrainingPanel("Hôm nay · ${dayLabel(day.toEpochDay())}", plan.title) {
                val training = plan.items.mapNotNull { names[it.exerciseId] }
                if (training.isNotEmpty()) {
                    Hint(training.map { it.muscle }.distinct().joinToString(" · "))
                    training.forEach { Text(it.name) }
                    val minutes = plan.estimatedMinutes ?: ((plan.items.sumOf {
                        it.count * (it.seconds ?: 40) * (if (it.perSide) 2 else 1) + (it.count - 1).coerceAtLeast(0) * it.restSeconds
                    } + 59) / 60)
                    Hint("${plan.items.sumOf { it.count }} hiệp · Khoảng $minutes phút")
                }
                if (plan.notes.isNotBlank()) Hint(plan.notes.take(180) + if (plan.notes.length > 180) "…" else "")
                Button(onClick = {
                    if (plan.status == Status.IN_PROGRESS) workout()
                    else vm.run { vm.repository.start(plan.title, plan.items, plan.id); workout() }
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (plan.status == Status.IN_PROGRESS) "Tiếp tục tập" else "Bắt đầu tập")
                }
                TextButton(onClick = calendar) { Text("Mở lịch để đổi ngày") }
            }
        }
        item {
            Section("Tuần này") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Metric("${totals.complete}", "Hoàn thành", Modifier.weight(1f))
                    Metric("$plans", "Theo lịch", Modifier.weight(1f))
                    Metric("${totals.sets}", "Set đã tập", Modifier.weight(1f))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    repeat(7) { i ->
                        val date = start.plusDays(i.toLong())
                        val trained = week.any { it.session.started in date.millis() until date.plusDays(1).millis() }
                        val label = if (i == 6) "CN" else "T${i + 2}"
                        val colors = MaterialTheme.colorScheme
                        Column(Modifier.weight(1f).clearAndSetSemantics {
                            contentDescription = "${dayLabel(date.toEpochDay())}, " + if (trained) "đã tập" else "chưa ghi buổi tập"
                        }, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Surface(shape = MaterialTheme.shapes.small,
                                color = if (trained) colors.primaryContainer else colors.surface,
                                border = if (date == day) BorderStroke(1.dp, colors.primary) else null) {
                                Text(if (trained) "${date.dayOfMonth}•" else "${date.dayOfMonth}",
                                    Modifier.padding(horizontal = 4.dp, vertical = 3.dp), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Hint("${duration(totals.millis)} · ${num(totals.volume)} kg·rep")
                last.firstOrNull()?.let { Hint("Gần nhất · ${it.session.title} · ${timeLabel(it.session.started)}") }
            }
        }
        rides.lastOrNull()?.let { ride ->
            item(key = "ride-${ride.id}") {
                val points by remember(dao, ride.id) { dao.route(ride.id) }.collectAsStateWithLifecycle(emptyList())
                Section("Đạp xe ngoài trời") {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Hint("Hôm nay · ${timeLabel(ride.started).substringAfter(" · ")}")
                            Text("${num(ride.metres / 1000)} km", style = MaterialTheme.typography.headlineLarge)
                        }
                        RouteThumbnail(points)
                    }
                    TextButton(onClick = { cycling(ride.id) }) { Text("Xem chuyến đạp") }
                }
            }
        }
        if ("weight" in settings.trackedMetrics) item {
            Section("Cân nặng") {
                if (latest == null) Hint("Chưa có số đo. Thêm cân nặng trong mục Tiến độ.")
                else {
                    val latestWeight = checkNotNull(latest.metrics["weight"])
                    Text("${num(latestWeight)} kg", style = MaterialTheme.typography.headlineSmall)
                    Hint(timeLabel(latest.recorded))
                    val latestDate = java.time.Instant.ofEpochMilli(latest.recorded).atZone(ZoneId.systemDefault()).toLocalDate()
                    listOf(7L, 30L).forEach { days ->
                        weights.firstOrNull { it.recorded < latestDate.minusDays(days - 1).millis() }?.metrics?.get("weight")?.let {
                            Hint("$days ngày · ${num(latestWeight - it)} kg")
                        }
                    }
                    TrendChart(weights.take(30).mapNotNull { row -> row.metrics["weight"]?.let { row.recorded to it } }.reversed())
                }
                TextButton(onClick = progress) { Text("Xem tiến độ") }
            }
        }
        item {
            Section("Nhóm cơ đã tập") {
                if (recent.isEmpty()) Hint("Chưa có buổi tập để theo dõi nhóm cơ.")
                val muscles = recent.flatMap { detail ->
                    Analytics.performed(detail).filter { it.second.kind != SetKind.WARMUP }.map { it.first.muscle to detail.session.started }
                }.groupBy({ it.first }, { it.second })
                muscles.forEach { (muscle, latestTimes) ->
                    Hint("$muscle · ${totals.muscles[muscle] ?: 0} set tuần này · Gần nhất ${timeLabel(latestTimes.max())}")
                }
            }
        }
        if (records.isNotEmpty()) item {
            Section("Kỷ lục từ các buổi gần đây") {
                records.forEach { Hint("${it.exercise} · ${it.label} ${num(it.value)}") }
            }
        }
    }
}

@Composable private fun RouteThumbnail(points: List<RidePoint>) {
    if (points.isEmpty()) return
    val color = MaterialTheme.colorScheme.tertiary
    val positions = remember(points) {
        val longitudeScale = kotlin.math.cos(Math.toRadians(points.first().lat))
        val west = points.minOf { it.lon }
        val north = points.maxOf { it.lat }
        points.map { Offset(((it.lon - west) * longitudeScale).toFloat(), (north - it.lat).toFloat()) }
    }
    Canvas(Modifier.size(100.dp, 68.dp).padding(5.dp)) {
        val w = positions.maxOf { it.x }
        val h = positions.maxOf { it.y }
        val scale = minOf(size.width / w.coerceAtLeast(1e-8f), size.height / h.coerceAtLeast(1e-8f))
        val origin = Offset((size.width - w * scale) / 2, (size.height - h * scale) / 2)
        for (i in 1 until positions.size) {
            if (!points[i].newSegment) drawLine(color, origin + positions[i - 1] * scale, origin + positions[i] * scale, 2.dp.toPx())
        }
        drawCircle(color, 3.dp.toPx(), origin + positions.last() * scale)
    }
}

@Composable private fun Metric(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Hint(label)
    }
}

@Composable fun ProfileScreen(vm: GymViewModel, settings: () -> Unit, library: () -> Unit) {
    val context = LocalContext.current
    val profileFlow = remember(vm) { vm.repository.dao.profile() }
    val profile by profileFlow.collectAsStateWithLifecycle(null)
    var editing by remember { mutableStateOf(false) }
    Page("Cá nhân") {
        item {
            Section(profile?.name?.takeIf(String::isNotBlank) ?: "Hồ sơ của bạn") {
                val value = profile
                if (value == null) Hint("Thông tin hồ sơ là tùy chọn.")
                else {
                    if (value.height != null) Hint("Chiều cao ${num(value.height)} cm")
                    if (value.initialWeight != null) Hint("Cân nặng ban đầu ${num(value.initialWeight)} kg")
                }
                Button(onClick = { editing = true }) { Text("Chỉnh sửa hồ sơ") }
            }
        }
        item {
            Section("Quản lý cá nhân") {
                DestinationRow("Cài đặt và sao lưu", settings)
                DestinationRow("Báo thức buổi sáng") {
                    context.startActivity(Intent(context, vn.tnt.gym.feature.alarm.MorningActivity::class.java))
                }
                DestinationRow("Thư viện bài tập", library)
            }
        }
        item { BodyTrackingSettings(vm) }
    }
    if (editing) ProfileForm(vm, profile ?: Profile()) { editing = false }
}

@Composable private fun ProfileForm(vm: GymViewModel, value: Profile, close: () -> Unit) {
    var draft by remember { mutableStateOf(value) }
    var height by rememberSaveable { mutableStateOf(input(value.height)) }
    var initial by rememberSaveable { mutableStateOf(input(value.initialWeight)) }
    val valid = listOf(height, initial).all { it.isBlank() || (it.decimal() ?: 0.0) > 0 } &&
        (draft.birth.isBlank() || draft.birth.day()?.let { !it.isAfter(today()) } == true)
    DialogForm("Hồ sơ cá nhân", close, enabled = valid, save = {
        vm.run { vm.repository.profile(draft.copy(height = height.decimal(), initialWeight = initial.decimal())) }
        close()
    }) {
        Field("Tên hiển thị", draft.name, { draft = draft.copy(name = it) })
        Field("Ngày sinh (YYYY-MM-DD)", draft.birth, { draft = draft.copy(birth = it) })
        Field("Giới tính", draft.gender, { draft = draft.copy(gender = it) })
        Field("Chiều cao (cm)", height, { height = it }, numeric = true)
        Field("Cân nặng ban đầu (kg)", initial, { initial = it }, numeric = true)
    }
}

@Composable fun SettingsScreen(vm: GymViewModel, back: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingReminder by rememberSaveable { mutableStateOf<String?>(null) }
    val directory = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.run {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            vm.preferences.backupTree(uri.toString())
            vm.notify("Đã bật sao lưu mỗi tuần.")
        }
    }
    var operation by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var includePhotos by rememberSaveable { mutableStateOf(false) }
    var selectedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Pair<BackupEnvelope, Archive>?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val reminder = pendingReminder
        pendingReminder = null
        if (allowed) vm.run {
            if (reminder == null) vm.preferences.restAlerts(true) else vm.preferences.reminder(reminder, true)
        } else vm.notify("Thông báo chưa được cấp quyền.")
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let { vm.export(it, password, includePhotos) }
        password = ""
    }
    val recover = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let { vm.run { vm.backups.exportRecovery(it); vm.notify("Đã xuất bản sao trước khôi phục.") } }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedUri = uri
            password = ""
            operation = "restore"
        }
    }
    Page("Cài đặt", back = back) {
        item {
            Section("Giao diện") {
                Options(settings.theme.label, ThemeMode.entries, ThemeMode::label) { value -> vm.run { vm.preferences.theme(value) } }
            }
        }
        item {
            Section("Đồng hồ nghỉ") {
                SwitchRow("Tự bắt đầu sau khi hoàn thành set", settings.autoRest) { vm.run { vm.preferences.autoRest(it) } }
                SwitchRow("Thông báo khi hết giờ nghỉ", settings.restAlerts) { value ->
                    if (value && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else vm.run { vm.preferences.restAlerts(value) }
                }
            }
        }
        item {
            Section("Riêng tư") {
                SwitchRow("Khóa nhật ký hình thể", settings.lockPhotos, enabled = !settings.lockPhotos) { enabled ->
                    val secure = context.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
                    if (enabled && !secure) vm.notify("Thiết lập khóa màn hình trước khi bật bảo vệ.")
                    else vm.run { vm.preferences.lockPhotos(enabled) }
                }
                if (settings.lockPhotos) Hint("Mở nhật ký bằng khóa màn hình để tắt bảo vệ.")
            }
        }
        item {
            Section("Nhắc nhở") {
                Reminder.entries.forEach { reminder ->
                    SwitchRow(reminder.label, reminder.id in settings.reminders) { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= 33) {
                            pendingReminder = reminder.id
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else vm.run { vm.preferences.reminder(reminder.id, enabled) }
                    }
                }
            }
        }
        item {
            Section("Sao lưu và chuyển thiết bị") {
                Hint("Bản sao lưu chứa dữ liệu cá nhân. Hãy đặt mật khẩu nếu lưu ở vị trí người khác có thể truy cập.")
                Button(onClick = { password = ""; operation = "export" }) { Text("Xuất bản sao lưu") }
                OutlinedButton(onClick = { open.launch(arrayOf("*/*")) }) { Text("Chọn bản sao để khôi phục") }
                TextButton(onClick = { recover.launch("tnt-gym-truoc-khoi-phuc.tntgym") }) { Text("Xuất bản sao trước khôi phục") }
                Hint("Sao lưu mỗi tuần lưu dữ liệu dạng đọc được, không gồm ảnh, vào thư mục bạn chọn.")
                if (settings.backupTree == null) TextButton(onClick = { directory.launch(null) }) { Text("Bật sao lưu mỗi tuần") }
                else TextButton(onClick = { vm.run { vm.preferences.backupTree(null) } }) { Text("Tắt sao lưu mỗi tuần") }
            }
        }
    }
    operation?.let { action ->
        DialogForm(if (action == "export") "Xuất bản sao lưu" else "Đọc bản sao lưu",
            { operation = null; password = "" }, if (action == "export") "Chọn nơi lưu" else "Kiểm tra tệp",
            enabled = action != "export" || password.isEmpty() || password.length >= 12, save = {
                operation = null
                if (action == "export") create.launch("tnt-gym-${today()}.tntgym")
                else {
                    val secret = password
                    password = ""
                    selectedUri?.let { uri -> vm.run { preview = vm.backups.preview(uri, secret) } }
                }
            }) {
            Hint(if (action == "export") "Bỏ trống để lưu dạng đọc được. Mật khẩu mã hóa cần ít nhất 12 ký tự."
                else "Nhập mật khẩu nếu bản sao lưu đã được mã hóa.")
            if (action == "export") Row {
                Checkbox(includePhotos, { includePhotos = it })
                Text("Bao gồm ảnh hình thể", Modifier.padding(top = 12.dp))
            }
            OutlinedTextField(password, { password = it }, label = { Text("Mật khẩu") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        }
    }
    preview?.let { (meta, archive) ->
        Confirm("Khôi phục dữ liệu?",
            "Bản sao ngày ${timeLabel(meta.created)} chứa ${archive.sessions.size} buổi tập, ${archive.exercises.size} bài tập và ${archive.journal.size} mục nhật ký và ${archive.photos.size} ảnh. Dữ liệu trên máy được sao lưu trước khi bị thay thế.",
            { preview = null }, "Khôi phục") {
            preview = null
            vm.run {
                val settingsRestored = vm.backups.restore(archive)
                vm.notify(if (settingsRestored) "Đã khôi phục và đối chiếu số bản ghi."
                    else "Đã khôi phục dữ liệu. Thiết lập cần nhập lại.")
            }
        }
    }
}
