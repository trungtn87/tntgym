package vn.tnt.gym.feature.alarm

import android.app.*
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import android.os.PowerManager
import kotlin.random.Random

internal const val channelId = "morning_missions"
internal fun Context.ensureAlarmChannel() {
    getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(channelId, "Báo thức nhiệm vụ", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
}

class MorningService : Service() {
    private var player: MediaPlayer? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarm = MorningAlarm(this)
        val prefs = alarm.prefs
        ensureAlarmChannel()
        val screen = alarm.screen()
        startForeground(6421, Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Đến giờ thức dậy")
            .setContentText("Mở nhiệm vụ để tắt chuông").setContentIntent(screen).setFullScreenIntent(screen, true)
            .setCategory(Notification.CATEGORY_ALARM).setOngoing(true).build())
        val snooze = intent?.getBooleanExtra("snooze", false) == true
        val key = if (snooze) "repeatAt" else "nextAt"
        val at = intent?.getLongExtra("at", 0) ?: 0
        val valid = at > 0 && at == prefs.getLong(key, 0) && prefs.getBoolean("enabled", false)
        if (valid) {
            if (snooze) alarm.schedule(true, 0) else alarm.refresh()
            if (!prefs.contains("mission")) {
                val pool = mutableListOf("math", "sequence")
                val sensors = getSystemService(SensorManager::class.java)
                if (prefs.getBoolean("motion", true) && sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null) pool.add("motion")
                if (prefs.contains("photo")) pool.add("photo")
                pool.remove(prefs.getString("last", null))
                val mission = pool.random()
                prefs.edit().putString("mission", mission).putString("last", mission)
                    .putInt("a", Random.nextInt(9, 50)).putInt("b", Random.nextInt(5, 30))
                    .putInt("progress", 0).putBoolean("usedSnooze", false).apply()
            }
        }
        if (!prefs.contains("mission") || prefs.getLong("repeatAt", 0) > System.currentTimeMillis()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (player == null) {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                setWakeMode(this@MorningService, PowerManager.PARTIAL_WAKE_LOCK)
                try {
                    setDataSource(this@MorningService, uri)
                    prepare()
                } catch (_: Exception) {
                    reset()
                    setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                    resources.openRawResourceFd(vn.tnt.gym.R.raw.morning_chime).use { fd ->
                        setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    }
                    prepare()
                }
                isLooping = true
                start()
            }
        }
        return START_STICKY
    }
    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
