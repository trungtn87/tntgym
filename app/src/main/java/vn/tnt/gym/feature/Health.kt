package vn.tnt.gym.feature

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import vn.tnt.gym.core.database.GymPreferences
import vn.tnt.gym.core.database.PreferencesStore
import vn.tnt.gym.core.designsystem.*

private const val privacyText = "TNT Gym chỉ đọc loại dữ liệu bạn chọn cấp quyền khi bạn bấm nhập. Bản sao được lưu trên máy và có thể đi kèm bản sao lưu do bạn chủ động xuất. Bạn có thể thu hồi quyền bất kỳ lúc nào trong Health Connect."

@AndroidEntryPoint
class HealthPrivacyActivity : ComponentActivity() {
    @Inject lateinit var preferences: PreferencesStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by preferences.values.collectAsStateWithLifecycle(GymPreferences())
            GymWindowTheme(settings.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        Page("Quyền riêng tư Health Connect", back = ::finish) { item { Text(privacyText) } }
                    }
                }
            }
        }
    }
}

@Composable fun HealthScreen(vm: GymViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val stream = remember(vm) { vm.repository.dao.journal("health", 100) }
    val entries by stream.collectAsStateWithLifecycle(emptyList())
    val status = remember(context) { vm.health.status(context) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var granted by remember { mutableStateOf(setOf<String>()) }
    var days by remember { mutableLongStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    val available = status == HealthConnectClient.SDK_AVAILABLE
    val permission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        granted = it
    }
    LaunchedEffect(available) {
        if (available) vm.run { granted = vm.health.client(context).permissionController.getGrantedPermissions() }
    }
    Page("Health Connect", back = back) {
        item { Hint(privacyText) }
        if (!available) item {
            Hint(if (status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED)
                "Cần cài đặt hoặc cập nhật Health Connect trên thiết bị này." else "Thiết bị này chưa hỗ trợ Health Connect.")
        } else item {
            Section("Nguồn dữ liệu") {
                vm.health.permissions.forEach { (key, name) ->
                    CheckRow(name, key in selected || key in granted, enabled = key !in granted) { value ->
                        selected = if (value) selected + key else selected - key
                    }
                }
                TextButton(onClick = { vm.run { permission.launch(selected + granted) } },
                    enabled = selected.any { it !in granted }) { Text("Cấp quyền các mục đã chọn") }
                TextButton(onClick = { vm.run { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) } }) {
                    Text("Quản lý quyền trong Health Connect")
                }
                Options("$days ngày", listOf(7L, 14L, 30L), { "$it ngày" }) { days = it }
                Button(enabled = !busy, onClick = {
                    busy = true
                    vm.run {
                        try {
                            granted = vm.health.client(context).permissionController.getGrantedPermissions()
                            check(granted.isNotEmpty()) { "Chưa có quyền đọc dữ liệu Health Connect." }
                            val result = vm.health.import(context, days)
                            vm.notify("Đã đối chiếu ${result.records} bản ghi." +
                                if (result.skipped.isNotEmpty()) " Bỏ qua ${result.skipped.joinToString()}." else "")
                        } finally { busy = false }
                    }
                }) { Text(if (busy) "Đang nhập" else "Nhập dữ liệu") }
            }
        }
        if (entries.isEmpty()) item { Hint("Chưa có bản ghi hoạt động đã nhập. Cân nặng xuất hiện trong Chỉ số cơ thể.") }
        items(entries, key = { it.id }) { entry ->
            Section(entry.label) {
                Hint("${timeLabel(entry.recorded)} · ${entry.source}")
                entry.metrics.forEach { (key, value) -> Hint("${healthUnit(key)} · ${num(value)}") }
            }
        }
    }
}
private fun healthUnit(key: String) = when (key) {
    "steps" -> "Số bước"
    "avgBpm", "restingBpm" -> "Nhịp/phút"
    "hrvMs" -> "Mili giây"
    "sleepMinutes", "activityMinutes" -> "Phút"
    "activeKcal", "totalKcal" -> "kcal"
    "distanceKm" -> "km"
    else -> key
}
