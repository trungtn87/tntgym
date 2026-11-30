package vn.tnt.gym

import android.app.Application
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import vn.tnt.gym.core.database.GymRepository
import vn.tnt.gym.core.database.PersonalAutomation
import vn.tnt.gym.core.database.PreferencesStore
import vn.tnt.gym.core.database.Reminder
import vn.tnt.gym.feature.widget.GymWidget
import java.time.LocalDate
import javax.inject.Inject

@HiltAndroidApp
class GymApp : Application() {
    @Inject lateinit var repository: GymRepository
    @Inject lateinit var preferences: PreferencesStore
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        val dao = repository.dao
        val date = LocalDate.now().toEpochDay()
        applicationScope.launch {
            preferences.values.map { it.reminders to it.backupTree }.distinctUntilChanged().collect { (reminders, tree) ->
                PersonalAutomation.setup(this@GymApp, vn.tnt.gym.core.database.GymPreferences(reminders = reminders, backupTree = tree))
            }
        }
        applicationScope.launch {
            var initial = true
            combine(dao.scheduleBetween(date, Long.MAX_VALUE), preferences.values.map { Reminder.WORKOUT.id in it.reminders }.distinctUntilChanged()) { data, enabled ->
                data to enabled
            }.distinctUntilChanged().collect { (_, enabled) ->
                PersonalAutomation.nextWorkout(this@GymApp, dao, enabled, keepPending = initial)
                initial = false
            }
        }
        applicationScope.launch {
            combine(dao.scheduleBetween(date - 7, date + 7), dao.journal("body", 1)) { schedule, body -> schedule to body }
                .distinctUntilChanged().collect { GymWidget().updateAll(this@GymApp) }
        }
    }
}
