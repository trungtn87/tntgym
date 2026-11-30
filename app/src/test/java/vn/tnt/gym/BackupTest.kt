package vn.tnt.gym

import org.junit.Assert.*
import org.junit.Test
import vn.tnt.gym.core.backup.BackupEnvelope
import vn.tnt.gym.core.backup.BackupFormat
import vn.tnt.gym.core.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupTest {
    private val backup = Archive(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
        Profile(name = "Kiểm thử"), emptyList(), listOf(Journal(type = "body", recorded = 0, metrics = mapOf("weight" to 70.0))))

    @Test fun plaintextBackupRoundTripAndChecksum() {
        val bytes = BackupFormat.write(backup, "0.1.0")
        val (envelope, restored) = BackupFormat.read(bytes)
        assertEquals(backup, restored)
        val edited = Json.encodeToString<BackupEnvelope>(envelope.copy(data = envelope.data.replace("70.0", "80.0")))
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.read(edited.encodeToByteArray()) }
    }

    @Test fun encryptedBackupRoundTripAndAuthentication() {
        val secret = "password for test"
        val bytes = BackupFormat.write(backup, "0.1.0", secret)
        assertFalse(bytes.decodeToString().contains("Kiểm thử"))
        assertEquals(backup, BackupFormat.read(bytes, secret).second)
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.read(bytes, "wrong password") }
        val broken = bytes.copyOf()
        broken[broken.lastIndex] = (broken.last().toInt() xor 1).toByte()
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.read(broken, secret) }
    }
}
