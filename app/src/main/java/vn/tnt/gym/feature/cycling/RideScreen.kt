package vn.tnt.gym.feature.cycling

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import vn.tnt.gym.core.database.GymDao
import vn.tnt.gym.core.designsystem.*
import java.util.Locale

private fun km(metres: Double) = String.format(Locale.forLanguageTag("vi-VN"), "%.2f km", metres / 1000)

@Composable
fun RideScreen(dao: GymDao, back: () -> Unit, initialRide: String? = null) {
    val context = LocalContext.current
    val active by RideService.active.collectAsStateWithLifecycle()
    val status by RideService.message.collectAsStateWithLifecycle()
    val rides by remember(dao) { dao.rides() }.collectAsStateWithLifecycle(emptyList())
    var selection by rememberSaveable { mutableStateOf(initialRide) }
    val current = rides.find { it.id == active }
    val service = remember(context) { Intent(context, RideService::class.java) }
    val fine = Manifest.permission.ACCESS_FINE_LOCATION
    fun start() {
        if (context.getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            context.startForegroundService(service)
        } else RideService.message.value = "Hãy bật GPS trên điện thoại."
    }
    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }
    fun startWithNotification() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notification.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else start()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[fine] == true) startWithNotification()
        else RideService.message.value = "Cần quyền vị trí chính xác. Bạn có thể cấp quyền trong cài đặt ứng dụng."
    }
    Page("Đạp xe ngoài trời") {
        item {
            Section(if (active == null) "Ghi chuyến đi" else "Chuyến đi hiện tại") {
                if (active == null) {
                    Button(onClick = {
                        if (context.checkSelfPermission(fine) == PackageManager.PERMISSION_GRANTED) startWithNotification()
                        else permission.launch(arrayOf(fine, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }) { Text("Bắt đầu đạp xe") }
                } else {
                    Button(onClick = { context.startService(Intent(service).setAction(RideService.STOP)) }) {
                        Text("Kết thúc chuyến đi")
                    }
                }
                if (status.isNotEmpty()) Hint(status)
            }
        }
        current?.let { ride ->
            item(key = ride.id) {
                val points by remember(ride.id) { dao.route(ride.id) }.collectAsStateWithLifecycle(emptyList())
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(active, ride.id) {
                    while (active == ride.id) { now = System.currentTimeMillis(); delay(1000) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(timeLabel(ride.started))
                    Text(km(ride.metres) + " · " + duration((if (active == ride.id) now else ride.updated) - ride.started),
                        style = MaterialTheme.typography.headlineSmall)
                    if (points.isNotEmpty()) RideMap(points, live = true)
                    else Hint("Chưa có điểm GPS trên bản đồ.")
                }
            }
        }
        if (active == null) {
            item { Text("Lịch sử đạp xe", style = MaterialTheme.typography.titleLarge) }
            if (rides.isEmpty()) {
                item { Hint("Chưa có chuyến đi nào. Chuyến đạp sẽ được lưu khi bạn bấm kết thúc.") }
            }
            items(rides, key = { "history-" + it.id }) { ride ->
                val expanded = selection == ride.id
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { selection = if (expanded) null else ride.id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(timeLabel(ride.started))
                            Text(km(ride.metres) + " · " + duration(ride.updated - ride.started))
                            Text(if (expanded) "Thu gọn" else "Xem lộ trình")
                        }
                    }
                    if (expanded) {
                        val points by remember(dao, ride.id) { dao.route(ride.id) }
                            .collectAsStateWithLifecycle(emptyList())
                        if (points.isEmpty()) Hint("Chuyến này chưa có điểm GPS.")
                        else RideMap(points, live = false)
                    }
                }
            }
        }
        item { TextButton(onClick = back) { Text("Quay lại") } }
    }
}
