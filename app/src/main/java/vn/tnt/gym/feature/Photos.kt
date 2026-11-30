package vn.tnt.gym.feature

import android.app.Activity
import android.app.KeyguardManager
import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.tnt.gym.core.database.GymDao
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.PhotoInfo
import vn.tnt.gym.core.model.ProgressPhoto
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.util.Base64

@Composable fun PhotosScreen(vm: GymViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val locked by vm.settings.collectAsStateWithLifecycle()
    val host = context.activity()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val keyguard = context.getSystemService(KeyguardManager::class.java)
    var unlocked by remember { mutableStateOf(false) }
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        unlocked = it.resultCode == Activity.RESULT_OK
    }
    DisposableEffect(host, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) unlocked = false }
        lifecycle.addObserver(observer)
        host?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            lifecycle.removeObserver(observer)
            host?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val dao = vm.repository.dao
    val stream = remember(dao) { dao.photos() }
    val measurementsFlow = remember(dao) { dao.journal("body", 200) }
    val measurements by measurementsFlow.collectAsStateWithLifecycle(emptyList())
    val rows by stream.collectAsStateWithLifecycle(emptyList())
    var draft by remember { mutableStateOf<String?>(null) }
    var cameraFile by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var comparison by rememberSaveable { mutableStateOf<String?>(null) }
    var month by rememberSaveable { mutableStateOf("Tất cả") }
    var confirm by remember { mutableStateOf<PhotoInfo?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.run { draft = withContext(Dispatchers.IO) { readPhoto(context.contentResolver, uri) } }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = cameraFile?.let(::File)
        cameraFile = null
        if (file != null) vm.run {
            try {
                if (saved) draft = withContext(Dispatchers.IO) {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.camera", file)
                    readPhoto(context.contentResolver, uri)
                }
            } finally { withContext(Dispatchers.IO) { file.delete() } }
        }
    }
    if (locked.lockPhotos && !unlocked) {
        Page("Nhật ký hình thể") {
            item { TextButton(onClick = back) { Text("Quay lại") } }
            item {
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 30) {
                        BiometricPrompt.Builder(context).setTitle("Mở nhật ký hình thể")
                            .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                            .build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { unlocked = true }
                                override fun onAuthenticationError(code: Int, message: CharSequence?) {
                                    if (code == 14 || code == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS) {
                                        vm.notify("Thiết lập khóa màn hình trước khi mở album.")
                                    }
                                }
                            })
                    } else {
                        @Suppress("DEPRECATION")
                        val intent = keyguard.createConfirmDeviceCredentialIntent("Mở nhật ký hình thể", null)
                        if (intent == null) vm.notify("Thiết lập khóa màn hình trước khi mở album.")
                        else credential.launch(intent)
                    }
                }) { Text("Xác thực để xem ảnh") }
            }
        }
        return
    }
    val zone = ZoneId.systemDefault()
    fun monthOf(row: PhotoInfo) = YearMonth.from(Instant.ofEpochMilli(row.recorded).atZone(zone)).toString()
    val visible = rows.filter { month == "Tất cả" || monthOf(it) == month }
    Page("Nhật ký hình thể") {
        item { TextButton(onClick = back) { Text("Quay lại") } }
        item {
            Hint("Ảnh được lưu trong vùng riêng của TNT Gym.")
            if (locked.lockPhotos) TextButton(onClick = { vm.run { vm.preferences.lockPhotos(false) } }) {
                Text("Tắt khóa nhật ký hình thể")
            }
            Row {
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Chọn ảnh") }
                TextButton(onClick = {
                    vm.run {
                        val file = withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "capture").apply { mkdirs() }
                            val cutoff = System.currentTimeMillis() - 86_400_000
                            dir.listFiles()?.filter { it.name.startsWith("progress-") && it.lastModified() < cutoff }?.forEach(File::delete)
                            File.createTempFile("progress-", ".jpg", dir)
                        }
                        cameraFile = file.path
                        try {
                            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.camera", file))
                        } catch (error: Exception) {
                            cameraFile = null
                            withContext(Dispatchers.IO) { file.delete() }
                            throw error
                        }
                    }
                }) { Text("Chụp ảnh") }
            }
        }
        if (rows.isNotEmpty()) item { Options(month, listOf("Tất cả") + rows.map(::monthOf).distinct(), { it }) { month = it } }
        if (selected != null) item {
            Section(if (comparison == null) "Ảnh đã chọn" else "So sánh ảnh") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    selected?.let { PhotoImage(dao, it, Modifier.weight(1f)) }
                    comparison?.let { PhotoImage(dao, it, Modifier.weight(1f)) }
                }
                TextButton(onClick = { selected = null; comparison = null }) { Text("Đóng ảnh") }
            }
        }
        if (visible.isEmpty()) item { Hint("Chưa có ảnh trong album.") }
        items(visible, key = { it.id }) { row ->
            Section(row.angle) {
                Hint(timeLabel(row.recorded))
                measurements.firstOrNull { it.id == row.measurementId }?.let { Hint("Số đo liên kết · ${timeLabel(it.recorded)}") }
                Row {
                    TextButton(onClick = { selected = row.id; comparison = null }) { Text("Xem ảnh") }
                    if (selected != null && selected != row.id) TextButton(onClick = { comparison = row.id }) { Text("So sánh") }
                    TextButton(onClick = { confirm = row }) { Text("Xóa") }
                }
            }
        }
    }
    draft?.let { image ->
        var angle by rememberSaveable { mutableStateOf("Chính diện") }
        var date by rememberSaveable { mutableStateOf(today().toString()) }
        var measurement by rememberSaveable { mutableStateOf<String?>(null) }
        DialogForm("Lưu ảnh hình thể", { draft = null }, enabled = date.day() != null, save = {
            val time = if (date.day() == today()) System.currentTimeMillis() else checkNotNull(date.day()).millis()
            vm.run { dao.save(ProgressPhoto(recorded = time, angle = angle, measurementId = measurement, jpegBase64 = image)) }
            draft = null
        }) {
            Options(angle, listOf("Chính diện", "Bên trái", "Bên phải", "Sau lưng", "Góc khác"), { it }) { angle = it }
            Field("Ngày (YYYY-MM-DD)", date, { date = it })
            Options(measurements.find { it.id == measurement }?.let { timeLabel(it.recorded) } ?: "Liên kết lần đo",
                listOf(null) + measurements, { it?.let { timeLabel(it.recorded) } ?: "Bỏ liên kết" }) { measurement = it?.id }
        }
    }
    confirm?.let { row -> Confirm("Xóa ảnh?", "Ảnh sẽ bị xóa khỏi thiết bị.", { confirm = null }, "Xóa") {
        vm.run { dao.deletePhoto(row.id) }
        if (selected == row.id) selected = comparison
        if (comparison == row.id || selected == comparison) comparison = null
        confirm = null
    } }
}

@Composable private fun PhotoImage(dao: GymDao, id: String, modifier: Modifier) {
    val image by produceState<Bitmap?>(null, id) {
        value = withContext(Dispatchers.IO) {
            dao.photo(id)?.let { data ->
                runCatching { Base64.getDecoder().decode(data) }.getOrNull()?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            }
        }
    }
    image?.let { Image(it.asImageBitmap(), "Ảnh hình thể", modifier.height(260.dp), contentScale = ContentScale.Fit) }
}

private fun readPhoto(resolver: ContentResolver, uri: Uri): String {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val largest = maxOf(info.size.width, info.size.height)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            if (largest > 1000) decoder.setTargetSize(
                (info.size.width * 1000L / largest).toInt().coerceAtLeast(1),
                (info.size.height * 1000L / largest).toInt().coerceAtLeast(1))
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        val sample = (maxOf(options.outWidth, options.outHeight) / 1000).coerceAtLeast(1)
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    } ?: error("Không đọc được ảnh đã chọn.")
    return encodePhoto(bitmap)
}

private fun encodePhoto(bitmap: Bitmap): String {
    try {
        val output = ByteArrayOutputStream()
        for (quality in listOf(88, 75, 60, 45, 30)) {
            output.reset()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) { "Không mã hóa được ảnh." }
            if (output.size() <= 350_000) return Base64.getEncoder().encodeToString(output.toByteArray())
        }
        error("Ảnh quá lớn. Hãy chọn ảnh có kích thước nhỏ hơn.")
    } finally { bitmap.recycle() }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
