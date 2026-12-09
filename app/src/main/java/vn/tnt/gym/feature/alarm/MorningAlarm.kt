package vn.tnt.gym.feature.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.ZonedDateTime

internal class MorningAlarm(val context: Context) {
    val prefs = context.getSharedPreferences("morning_alarm", Context.MODE_PRIVATE)
    val manager = context.getSystemService(AlarmManager::class.java)
    val allowed get() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
    val days get() = prefs.getStringSet("days", setOf("1","2","3","4","5")).orEmpty().map { it.toInt() }.toSet()
    val minute get() = prefs.getInt("minute", 420)
    private val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun screen(): PendingIntent = PendingIntent.getActivity(context, 20, Intent(context, MorningActivity::class.java), flags)

    private fun event(snooze: Boolean, at: Long) = PendingIntent.getForegroundService(context, if (snooze) 22 else 21,
        Intent(context, MorningService::class.java).putExtra("at", at).putExtra("snooze", snooze), flags)

    fun schedule(snooze: Boolean, at: Long) {
        val key = if (snooze) "repeatAt" else "nextAt"
        if (at == 0L) manager.cancel(event(snooze, at))
        else manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, screen()), event(snooze, at))
        prefs.edit().putLong(key, at).apply()
    }

    fun refresh() {
        val enabled = prefs.getBoolean("enabled", false)
        val at = if (enabled && allowed) WeeklyAlarm.next(ZonedDateTime.now(), minute, days).toInstant().toEpochMilli() else 0
        schedule(false, at)
    }
}

class AlarmRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarm = MorningAlarm(context)
        alarm.refresh()
        val repeat = alarm.prefs.getLong("repeatAt", 0)
        if (alarm.allowed && alarm.prefs.contains("mission") &&
            (repeat > 0 || intent.action == Intent.ACTION_BOOT_COMPLETED)) {
            alarm.schedule(true, maxOf(System.currentTimeMillis() + 3000, repeat))
        }
    }
}
