package vn.tnt.gym.feature.alarm

import android.Manifest
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.*
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import vn.tnt.gym.core.database.GymPreferences
import vn.tnt.gym.core.database.PreferencesStore
import vn.tnt.gym.core.designsystem.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

// A small colour grid for comparing the same scene from roughly the same viewpoint.
private fun signature(image: Bitmap): List<Int> {
    val grid = Bitmap.createScaledBitmap(image, 8, 8, true)
    return (0 until 64).map { grid.getPixel(it % 8, it / 8) }
}

private fun distance(a: Int, b: Int) = abs(Color.red(a) - Color.red(b)) +
    abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b))

@AndroidEntryPoint
class MorningActivity : ComponentActivity() {
    @Inject lateinit var preferences: PreferencesStore
    private lateinit var alarm: MorningAlarm
    private var revision by mutableIntStateOf(0)
    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        alarm = MorningAlarm(this)
        ensureAlarmChannel()
        alarm.prefs.registerOnSharedPreferenceChangeListener(changes)
        setContent {
            val settings by preferences.values.collectAsStateWithLifecycle(GymPreferences())
            GymWindowTheme(settings.theme) {
                revision
                val mission = alarm.prefs.getString("mission", null)
                SideEffect {
                    if (Build.VERSION.SDK_INT >= 27) {
                        setShowWhenLocked(mission != null)
                        setTurnScreenOn(mission != null)
                    } else {
                        val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        if (mission != null) window.addFlags(flags) else window.clearFlags(flags)
                    }
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                        if (mission == null) Setup() else key(mission) { Challenge(mission) }
                    }
                }
            }
        }
    }
    override fun onResume() { super.onResume(); revision++ }
    override fun onDestroy() {
        alarm.prefs.unregisterOnSharedPreferenceChangeListener(changes)
        super.onDestroy()
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable private fun Setup() {
        revision // Observe changes to permissions and persisted alarm state.
        val prefs = alarm.prefs
        var minute by rememberSaveable { mutableIntStateOf(alarm.minute) }
        var mask by rememberSaveable { mutableIntStateOf(alarm.days.fold(0) { bits, day -> bits or (1 shl day) }) }
        var enabled by rememberSaveable { mutableStateOf(prefs.getBoolean("enabled", false)) }
        var motion by rememberSaveable { mutableStateOf(prefs.getBoolean("motion", true)) }
        var notice by rememberSaveable { mutableStateOf("") }
        val notifications = getSystemService(NotificationManager::class.java)
        val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { picture ->
            picture?.let {
                val grid = signature(it)
                if (grid.maxOf { pixel -> distance(pixel, grid.first()) } < 100) notice = "Chọn vật có nhiều chi tiết và chụp lại."
                else {
                    prefs.edit().putString("photo", grid.joinToString(",")).apply()
                    notice = "Đã lưu mẫu để đối chiếu."
                }
            }
        }
        val cameraAvailable = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(packageManager) != null
        val days = (1..7).filter { mask and (1 shl it) != 0 }.toSet()
        Page("Báo thức buổi sáng", back = { finish() }) {
            item {
                Section("Giờ và ngày lặp lại") {
                    SwitchRow("Bật báo thức", enabled) { enabled = it }
                    OutlinedButton(onClick = {
                        TimePickerDialog(this@MorningActivity, { _, h, m -> minute = h * 60 + m },
                            minute / 60, minute % 60, true).show()
                    }) { Text(String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60), style = MaterialTheme.typography.headlineLarge) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("T2","T3","T4","T5","T6","T7","CN").forEachIndexed { i, name ->
                            FilterChip(i + 1 in days, { mask = mask xor (1 shl (i + 1)) }, { Text(name) })
                        }
                    }
                    Hint("Chuông reo vào mọi thứ đã chọn, kể cả ngày nghỉ tập.")
                }
            }
            item {
                Section("Nhiệm vụ ngẫu nhiên") {
                    Hint("TNT Gym chọn nhiệm vụ khi chuông reo. Luôn có tính nhẩm và nhập dãy số ngược.")
                    SwitchRow("Cho phép nhiệm vụ lắc điện thoại", motion) { motion = it }
                    if (cameraAvailable) {
                        Hint("Đăng ký một đồ vật để thêm nhiệm vụ chụp ảnh. Buổi sáng hãy chụp lại từ cùng góc.")
                        OutlinedButton(onClick = { camera.launch(null) }) { Text(if (prefs.contains("photo")) "Thay ảnh mẫu" else "Chụp vật mẫu") }
                        if (prefs.contains("photo")) TextButton(onClick = { prefs.edit().remove("photo").apply() }) { Text("Bỏ nhiệm vụ ảnh") }
                    }
                }
            }
            item {
                if (Build.VERSION.SDK_INT >= 31 && !alarm.allowed) TextButton(onClick = {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                }) { Text("Cho phép báo thức đúng giờ") }
                if (!notifications.areNotificationsEnabled() || notifications.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE) {
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else if (!notifications.areNotificationsEnabled()) startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                        else startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, channelId))
                    }) { Text("Cho phép thông báo báo thức") }
                }
                if (Build.VERSION.SDK_INT >= 34 && !notifications.canUseFullScreenIntent()) TextButton(onClick = {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                }) { Text("Cho phép hiện nhiệm vụ trên màn hình khóa") }
                Button(enabled = !enabled || (days.isNotEmpty() && alarm.allowed && notifications.areNotificationsEnabled() &&
                    notifications.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE), onClick = {
                    prefs.edit().putInt("minute", minute).putBoolean("enabled", enabled)
                        .putBoolean("motion", motion).putStringSet("days", days.map { it.toString() }.toSet()).apply()
                    alarm.refresh()
                    notice = if (enabled) "Đã lưu lịch báo thức." else "Đã tắt lịch báo thức."
                }) { Text("Lưu lịch") }
                val next = prefs.getLong("nextAt", 0)
                if (next > 0 && alarm.allowed) Hint("Lần kế tiếp · " + Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")))
                if (notice.isNotEmpty()) Hint(notice)
            }
        }
    }

    private fun complete() {
        alarm.schedule(true, 0)
        alarm.prefs.edit().remove("mission").remove("progress").apply()
        stopService(Intent(this, MorningService::class.java))
        finish()
    }

    @Composable private fun Challenge(mission: String) {
        revision // Observe changes to permissions and persisted alarm state.
        val prefs = alarm.prefs
        val a = prefs.getInt("a", 0)
        val b = prefs.getInt("b", 0)
        val count = prefs.getInt("progress", 0)
        var input by rememberSaveable { mutableStateOf("") }
        var notice by rememberSaveable { mutableStateOf("") }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { picture ->
            picture?.let {
                val reference = prefs.getString("photo", "").orEmpty().split(",").mapNotNull(String::toIntOrNull)
                if (reference.size == 64 && reference.zip(signature(it)).map { (x,y) -> distance(x,y) }.average() < 105) complete()
                else notice = "Ảnh chưa khớp. Hãy chụp cùng đồ vật và góc đã đăng ký."
            }
        }
        if (mission == "motion") DisposableEffect(Unit) {
            val sensors = getSystemService(SensorManager::class.java)
            var last = 0L
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                override fun onSensorChanged(e: SensorEvent) {
                    if (!hasWindowFocus() || prefs.getString("mission", null) != "motion") return
                    val strength = sqrt(e.values.take(3).sumOf { it.toDouble() * it })
                    if (strength > 17 && e.timestamp - last > 550_000_000L) {
                        last = e.timestamp
                        val n = prefs.getInt("progress", 0) + 1
                        if (n >= 8) complete() else prefs.edit().putInt("progress", n).apply()
                    }
                }
            }
            sensors.registerListener(listener, sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME)
            onDispose { sensors.unregisterListener(listener) }
        }
        Page("Nhiệm vụ buổi sáng") {
            item {
                Section(when (mission) { "photo" -> "Chụp lại đồ vật"; "motion" -> "Lắc điện thoại"; "math" -> "Tính nhẩm"; else -> "Đọc ngược dãy số" }) {
                    when (mission) {
                        "photo" -> Button(onClick = { camera.launch(null) }) { Text("Chụp ảnh để tắt chuông") }
                        "motion" -> Text("Cầm chắc điện thoại và lắc từng nhịp · $count/8")
                        else -> {
                            val sequence = "$a$b"
                            Text(if (mission == "math") "$a + $b = ?" else "Nhập ngược dãy $sequence")
                            Field("Đáp án", input, { input = it }, numeric = true)
                            Button(onClick = {
                                if (input.trim() == (if (mission == "math") (a+b).toString() else sequence.reversed())) complete()
                                else notice = "Chưa đúng, thử lại nhé."
                            }) { Text("Kiểm tra") }
                        }
                    }
                    if (notice.isNotEmpty()) Hint(notice)
                }
            }
            if (alarm.allowed && !prefs.getBoolean("usedSnooze", false) && prefs.getLong("repeatAt", 0) == 0L) item {
                TextButton(onClick = {
                    alarm.schedule(true, System.currentTimeMillis() + 5 * 60_000)
                    prefs.edit().putBoolean("usedSnooze", true).apply()
                    stopService(Intent(this@MorningActivity, MorningService::class.java))
                    finish()
                }) { Text("Báo lại sau 5 phút") }
            }
        }
    }
}
