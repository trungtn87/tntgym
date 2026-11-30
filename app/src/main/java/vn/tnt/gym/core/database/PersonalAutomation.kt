package vn.tnt.gym.core.database

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.glance.appwidget.updateAll
import androidx.work.*
import dagger.hilt.EntryPoints
import kotlinx.coroutines.flow.first
import vn.tnt.gym.MainActivity
import vn.tnt.gym.core.model.Status
import vn.tnt.gym.feature.widget.GymWidget
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

enum class Reminder(val id: String, val label: String, val title: String, val hour: Int, val weekly: Boolean = false) {
    WORKOUT("workout", "Lịch tập", "Đến giờ tập", 0),
    WEIGHT("weight", "Cân nặng lúc 07:00", "Ghi cân nặng hôm nay", 7),
    BODY("body", "Số đo cơ thể Chủ nhật lúc 09:00", "Cập nhật số đo cơ thể", 9, true),
    WATER("water", "Uống nước lúc 14:00", "Đến giờ uống nước", 14),
    REPORT("report", "Báo cáo tuần Chủ nhật lúc 20:00", "Xem báo cáo tập luyện tuần này", 20, true)
}

object PersonalAutomation {
    private const val workoutWork = "tnt-next-workout"
    private const val backupWork = "tnt-auto-backup"

    fun setup(context: Context, preferences: GymPreferences) {
        val manager = WorkManager.getInstance(context)
        Reminder.entries.filter { it != Reminder.WORKOUT }.forEach { reminder ->
            val name = "tnt-reminder-${reminder.id}"
            if (reminder.id !in preferences.reminders) {
                manager.cancelUniqueWork(name)
            } else {
                val now = ZonedDateTime.now()
                var next = now.toLocalDate().atTime(reminder.hour, 0).atZone(now.zone)
                while (!next.isAfter(now) || (reminder.weekly && next.dayOfWeek.value != 7)) next = next.plusDays(1)
                val work = PeriodicWorkRequestBuilder<PersonalWorker>(if (reminder.weekly) 7 else 1, TimeUnit.DAYS)
                    .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("kind" to reminder.id)).build()
                manager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.KEEP, work)
            }
        }

        if (preferences.backupTree == null) manager.cancelUniqueWork(backupWork)
        else {
            val work = PeriodicWorkRequestBuilder<PersonalWorker>(7, TimeUnit.DAYS)
                .setInputData(workDataOf("kind" to "backup")).setInitialDelay(1, TimeUnit.DAYS).build()
            manager.enqueueUniquePeriodicWork(backupWork, ExistingPeriodicWorkPolicy.UPDATE, work)
        }
        val updateWidget = PeriodicWorkRequestBuilder<PersonalWorker>(1, TimeUnit.DAYS)
            .setInputData(workDataOf("kind" to "widget")).build()
        manager.enqueueUniquePeriodicWork("tnt-widget-date", ExistingPeriodicWorkPolicy.KEEP, updateWidget)
    }

    suspend fun nextWorkout(context: Context, dao: GymDao, enabled: Boolean, keepPending: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(workoutWork)
            return
        }
        if (keepPending && workManager.getWorkInfosForUniqueWorkFlow(workoutWork).first().any { !it.state.isFinished }) return
        val now = ZonedDateTime.now()
        val next = dao.upcomingSchedule(now.toLocalDate().toEpochDay()).firstNotNullOfOrNull { row ->
            val time = LocalDate.ofEpochDay(row.day).atTime(LocalTime.ofSecondOfDay(checkNotNull(row.minute) * 60L)).atZone(now.zone)
            if (time.isAfter(now)) row to time else null
        }
        if (next == null) {
            workManager.cancelUniqueWork(workoutWork)
            return
        }
        val (entry, time) = next
        val request = OneTimeWorkRequestBuilder<PersonalWorker>()
            .setInitialDelay(Duration.between(now, time).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("kind" to Reminder.WORKOUT.id, "schedule" to entry.id)).build()
        workManager.enqueueUniqueWork(workoutWork, ExistingWorkPolicy.REPLACE, request)
    }

    suspend fun appendWorkout(context: Context, dao: GymDao) {
        val now = ZonedDateTime.now()
        val (next, time) = dao.upcomingSchedule(now.toLocalDate().toEpochDay()).firstNotNullOfOrNull { row ->
            val target = LocalDate.ofEpochDay(row.day).atTime(LocalTime.ofSecondOfDay(checkNotNull(row.minute) * 60L)).atZone(now.zone)
            if (target.isAfter(now)) row to target else null
        } ?: return
        val request = OneTimeWorkRequestBuilder<PersonalWorker>()
            .setInitialDelay(Duration.between(now, time).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("kind" to Reminder.WORKOUT.id, "schedule" to next.id)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(workoutWork, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}

class PersonalWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val entry = EntryPoints.get(applicationContext, WorkerAccess::class.java)
        val preferences = entry.preferences().values.first()
        val kind = inputData.getString("kind")
        if (kind == "backup") {
            val tree = preferences.backupTree ?: return Result.success()
            return try {
                entry.backups().automatic(Uri.parse(tree))
                Result.success()
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { Result.failure() }
        }
        if (kind == "widget") {
            GymWidget().updateAll(applicationContext)
            return Result.success()
        }
        val reminder = Reminder.entries.firstOrNull { it.id == kind } ?: return Result.success()
        if (reminder.id !in preferences.reminders) return Result.success()
        val dao = entry.repository().dao
        val planned = if (reminder == Reminder.WORKOUT) inputData.getString("schedule")?.let { dao.schedule(it) } else null
        if (reminder == Reminder.WORKOUT) PersonalAutomation.appendWorkout(applicationContext, dao)
        val relevant = reminder != Reminder.WORKOUT || (planned?.status == Status.PLANNED && planned.day == LocalDate.now().toEpochDay())
        if (relevant) notify(reminder, planned?.title)
        return Result.success()
    }

    private fun notify(reminder: Reminder, description: String?) {
        if (Build.VERSION.SDK_INT >= 33 && applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("reminder", "Nhắc nhở TNT Gym", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            if (reminder == Reminder.WORKOUT) putExtra(MainActivity.OPEN_WORKOUT, true)
        }
        val pending = PendingIntent.getActivity(applicationContext, reminder.ordinal, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        manager.notify(20 + reminder.ordinal, NotificationCompat.Builder(applicationContext, "reminder")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(reminder.title).setContentText(description)
            .setContentIntent(pending).setAutoCancel(true).build())
    }
}
