package vn.tnt.gym.core.database

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object RestAlerts {
    private const val work = "tnt-rest"
    fun schedule(context: Context, sessionId: String, token: String, delayMillis: Long) {
        val request = OneTimeWorkRequestBuilder<RestWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("session" to sessionId, "token" to token))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(work, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(work)
    }
}

class RestWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val entry = dagger.hilt.EntryPoints.get(applicationContext, WorkerAccess::class.java)
        val repo = entry.repository()
        val preferences = entry.preferences().values.first()
        val id = inputData.getString("session") ?: return Result.success()
        val session = repo.dao.session(id) ?: return Result.success()
        val timer = session.timer ?: return Result.success()
        if (!preferences.restAlerts || timer.remainingPaused != null || timer.token != inputData.getString("token") ||
            timer.bootCount != repo.boot() || repo.remaining(timer) > 0) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("rest", "Nghỉ giữa set", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(1, NotificationCompat.Builder(applicationContext, "rest")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Hết thời gian nghỉ")
            .setContentText(session.title).setAutoCancel(true).build())
        return Result.success()
    }
}

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface WorkerAccess {
    fun repository(): GymRepository
    fun preferences(): PreferencesStore
    fun backups(): vn.tnt.gym.core.backup.Backups
}
