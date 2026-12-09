package vn.tnt.gym.core.backup

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vn.tnt.gym.core.database.GymRepository
import vn.tnt.gym.core.database.PreferencesStore
import vn.tnt.gym.core.model.Archive
import vn.tnt.gym.core.model.Status
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject

@Serializable
data class BackupEnvelope(
    val schema: Int,
    val appVersion: String,
    val created: Long,
    val counts: Map<String, Int>,
    val checksum: String,
    val data: String
)

object BackupFormat {
    const val maximum = 64 * 1024 * 1024
    private val header = "TNTGCM01".encodeToByteArray()
    private val zipHeader = byteArrayOf(0x50, 0x4b, 0x03, 0x04)
    private const val entryName = "backup.json"

    fun write(data: Archive, version: String, password: String = ""): ByteArray {
        val json = Json.encodeToString(data)
        val bytes = Json.encodeToString(BackupEnvelope(1, version, System.currentTimeMillis(), data.counts(), digest(json), json))
            .encodeToByteArray()
        require(bytes.size <= maximum - 64) { "Tệp sao lưu vượt quá giới hạn 64 MiB." }
        val zipped = zip(bytes)
        require(zipped.size <= maximum - 64) { "Tệp sao lưu vượt quá giới hạn 64 MiB." }
        return if (password.isEmpty()) zipped else encrypt(zipped, password)
    }

    fun read(bytes: ByteArray, password: String = ""): Pair<BackupEnvelope, Archive> {
        require(bytes.size <= maximum) { "Tệp sao lưu vượt quá giới hạn 64 MiB." }
        val payload = if (bytes.take(header.size).toByteArray().contentEquals(header)) decrypt(bytes, password) else bytes
        val plain = if (payload.take(zipHeader.size).toByteArray().contentEquals(zipHeader)) unzip(payload) else payload
        val envelope = Json.decodeFromString<BackupEnvelope>(plain.decodeToString(throwOnInvalidSequence = true))
        require(envelope.schema == 1) { "Phiên bản sao lưu chưa được hỗ trợ." }
        require(digest(envelope.data) == envelope.checksum) { "Checksum của bản sao lưu không khớp." }
        val data = Json.decodeFromString<Archive>(envelope.data)
        require(data.counts() == envelope.counts) { "Số bản ghi trong tệp không khớp." }
        validate(data)
        return envelope to data
    }

    private fun zip(bytes: ByteArray): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            zip.putNextEntry(ZipEntry(entryName))
            zip.write(bytes)
            zip.closeEntry()
        }
        return buffer.toByteArray()
    }

    private fun unzip(bytes: ByteArray): ByteArray = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        val entry = zip.nextEntry
        require(entry != null && !entry.isDirectory && entry.name == entryName) { "Cấu trúc tệp ZIP sao lưu không hợp lệ." }
        val payload = bounded(zip)
        require(zip.nextEntry == null) { "Tệp ZIP có thành phần không được hỗ trợ." }
        payload
    }

    private fun validate(data: Archive) {
        require(data.sessions.count { it.activeSlot != null } <= 1)
        require(data.programs.count { it.active } <= 1)
        require(data.profile == null || data.profile.id == 1)
        val sessions = data.sessions.associateBy { it.id }
        val movements = data.movements.associateBy { it.id }
        val schedules = data.schedule.associateBy { it.id }
        require(sessions.size == data.sessions.size && movements.size == data.movements.size && schedules.size == data.schedule.size)
        require(data.schedule.all { s -> s.previousId == null || s.previousId in schedules })
        require(data.sessions.all {
            val active = it.status == Status.IN_PROGRESS
            (if (active) it.activeSlot == 1 && it.ended == null else it.activeSlot == null && it.ended != null) &&
                (it.scheduleId == null || schedules[it.scheduleId]?.status == it.status)
        })
        val rides = data.rides.associateBy { it.id }
        require(rides.size == data.rides.size && data.rides.all {
            it.metres.isFinite() && it.metres >= 0 && it.updated >= it.started
        })
        require(data.ridePoints.all {
            it.rideId in rides && it.lat in -90.0..90.0 && it.lon in -180.0..180.0 &&
                it.stamp >= 0 && it.accuracy.isFinite() && it.accuracy > 0
        })
        require(data.photos.all { photo ->
            photo.jpegBase64.length <= 500_000 && runCatching {
                val image = java.util.Base64.getDecoder().decode(photo.jpegBase64)
                image.size >= 4 && (image[0].toInt() and 255) == 255 && (image[1].toInt() and 255) == 216
            }.getOrDefault(false)
        }) { "Bản sao có ảnh không hợp lệ." }
        require(data.movements.all { it.sessionId in sessions })
        require(data.sets.all { set -> movements[set.sessionExerciseId]?.let { !set.completed || set.validFor(it.measure) } == true })
    }

    private fun digest(value: String) =
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).joinToString("") { "%02x".format(it) }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 600_000, 256)
        val bytes = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        return SecretKeySpec(bytes, "AES").also { bytes.fill(0) }
    }

    private fun encrypt(bytes: ByteArray, password: String): ByteArray {
        require(password.length >= 12) { "Mật khẩu sao lưu cần ít nhất 12 ký tự." }
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return header + salt + nonce + cipher.doFinal(bytes)
    }

    private fun decrypt(bytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty() && bytes.size >= header.size + 44) { "Cần mật khẩu cho bản sao lưu này." }
        val buffer = ByteBuffer.wrap(bytes, header.size, bytes.size - header.size)
        val salt = ByteArray(16).also { buffer.get(it) }
        val nonce = ByteArray(12).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return try { cipher.doFinal(ciphertext) } catch (_: javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException("Mật khẩu sai hoặc tệp mã hóa bị lỗi.")
        }
    }

    fun bounded(input: InputStream): ByteArray {
        val data = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            require(data.size() + read <= maximum) { "Tệp sao lưu vượt quá giới hạn 64 MiB." }
            data.write(buffer, 0, read)
        }
        return data.toByteArray()
    }
}

class Backups @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GymRepository,
    private val preferences: PreferencesStore
) {
    @Suppress("DEPRECATION")
    private fun appVersion() = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    suspend fun export(uri: Uri, password: String, includePhotos: Boolean) = withContext(Dispatchers.IO) {
        val bytes = BackupFormat.write(repository.snapshot(includePhotos).copy(preferences = preferences.portable()), appVersion(), password)
        output(uri, bytes)
    }

    suspend fun output(uri: Uri, bytes: ByteArray) = withContext(Dispatchers.IO) {
        checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "Không mở được tệp đích." }.use { it.write(bytes) }
    }

    suspend fun preview(uri: Uri, password: String) = withContext(Dispatchers.IO) {
        checkNotNull(context.contentResolver.openInputStream(uri)) { "Không đọc được tệp." }.use {
            BackupFormat.read(BackupFormat.bounded(it), password)
        }
    }


    suspend fun restore(data: Archive): Boolean = withContext(Dispatchers.IO) {
        val originalPreferences = preferences.portable()
        repository.restore(data) { before ->
            val bytes = BackupFormat.write(before.copy(preferences = originalPreferences), appVersion())
            val target = AtomicFile(File(context.noBackupFilesDir, "before-restore.tntgym"))
            val stream = target.startWrite()
            try { stream.write(bytes); target.finishWrite(stream) }
            catch (error: Exception) { target.failWrite(stream); throw error }
        }
        repository.seed()
        try {
            data.preferences?.let { preferences.restore(it) }
            true
        } catch (_: java.io.IOException) {
            false
        }
    }

    suspend fun automatic(tree: Uri) = withContext(Dispatchers.IO) {
        val bytes = BackupFormat.write(repository.snapshot(includePhotos = false).copy(preferences = preferences.portable()), appVersion())
        val parent = android.provider.DocumentsContract.buildDocumentUriUsingTree(
            tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
        val name = "tnt-gym-auto-${java.time.LocalDate.now()}.tntgym"
        val file = checkNotNull(android.provider.DocumentsContract.createDocument(context.contentResolver, parent,
            "application/octet-stream", name)) { "Không tạo được tệp sao lưu định kỳ." }
        try {
            output(file, bytes)
        } catch (error: Exception) {
            runCatching { android.provider.DocumentsContract.deleteDocument(context.contentResolver, file) }
            throw error
        }
    }

    suspend fun exportRecovery(uri: Uri) = withContext(Dispatchers.IO) {
        val atomic = AtomicFile(File(context.noBackupFilesDir, "before-restore.tntgym"))
        val bytes = atomic.openRead().use { BackupFormat.bounded(it) }
        output(uri, bytes)
    }
}
