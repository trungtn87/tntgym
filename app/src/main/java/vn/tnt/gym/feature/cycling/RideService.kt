package vn.tnt.gym.feature.cycling

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.location.*
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import vn.tnt.gym.MainActivity
import vn.tnt.gym.core.database.GymDatabase
import vn.tnt.gym.core.model.Ride
import vn.tnt.gym.core.model.RidePoint
import javax.inject.Inject

@AndroidEntryPoint
class RideService : Service(), LocationListener {
    companion object {
        const val STOP = "vn.tnt.gym.finish_ride"
        val active = MutableStateFlow<String?>(null)
        val message = MutableStateFlow("")
    }
    @Inject lateinit var database: GymDatabase
    private val gps by lazy { getSystemService(LocationManager::class.java) }
    private lateinit var tracker: RideTracker
    private val points = Channel<Pair<RidePoint, Double>>(Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stopping = false
    private var startTick = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            finishRide()
            return START_NOT_STICKY
        }
        if (active.value != null) return START_NOT_STICKY
        val ride = Ride(started = System.currentTimeMillis())
        try {
            val notifications = getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(NotificationChannel("cycling", "Đạp xe", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
                .setAction(MainActivity.OPEN_RIDE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val stop = PendingIntent.getService(this, 0, Intent(this, RideService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
            startForeground(3409, Notification.Builder(this, "cycling")
                .setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("Đang ghi chuyến đạp xe")
                .setContentIntent(open).setOngoing(true).setUsesChronometer(true)
                .addAction(Notification.Action.Builder(null, "Kết thúc", stop).build()).build())
            check(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
                gps.isProviderEnabled(LocationManager.GPS_PROVIDER))
            tracker = RideTracker(ride.id)
            startTick = SystemClock.elapsedRealtime()
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 0f, this)
        } catch (e: RuntimeException) {
            message.value = "Hãy bật GPS và cho phép vị trí chính xác để bắt đầu."
            stopSelf()
            return START_NOT_STICKY
        }
        active.value = ride.id
        message.value = "Đang chờ tín hiệu GPS…"
        scope.launch {
            try {
                val dao = database.gymDao()
                dao.insertRides(listOf(ride))
                for ((point, distance) in points) {
                    dao.recordPoint(point, distance, ride.started + point.stamp - startTick)
                }
                dao.updateRide(ride.id, tracker.metres, ride.started + SystemClock.elapsedRealtime() - startTick)
                message.value = "Đã lưu chuyến đi vào lịch sử."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message.value = "Lỗi lưu chuyến đi. Đã dừng ghi GPS."
            } finally {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val stamp = location.elapsedRealtimeNanos / 1_000_000
        if (stopping || stamp < startTick || !location.hasAccuracy()) return
        if (location.accuracy > 25) message.value = "Tín hiệu GPS yếu"
        val point = tracker.accept(stamp, location.latitude, location.longitude, location.accuracy) ?: return
        message.value = "Đang ghi GPS"
        points.trySend(point to tracker.metres)
    }
    override fun onProviderDisabled(provider: String) {
        tracker.lostSignal()
        message.value = "GPS đã tắt. Bật lại để tiếp tục ghi."
    }
    override fun onProviderEnabled(provider: String) { message.value = "Đang chờ tín hiệu GPS…" }
    @Deprecated("Android location callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    private fun finishRide() {
        stopping = true
        gps.removeUpdates(this)
        points.close()
        message.value = ""
        if (active.value == null) stopSelf()
    }

    override fun onDestroy() {
        gps.removeUpdates(this)
        points.close()
        scope.cancel()
        active.value = null
        super.onDestroy()
    }
}
