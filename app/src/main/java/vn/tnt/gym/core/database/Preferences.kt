package vn.tnt.gym.core.database

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import vn.tnt.gym.core.model.PortablePreferences
import vn.tnt.gym.core.model.defaultTrackedMetrics
import javax.inject.Inject

private val Context.gymSettings by preferencesDataStore("gym_settings")

enum class ThemeMode(val label: String) { SYSTEM("Hệ thống"), LIGHT("Sáng"), DARK("Tối") }
data class GymPreferences(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoRest: Boolean = true,
    val restAlerts: Boolean = false,
    val reminders: Set<String> = emptySet(),
    val backupTree: String? = null,
    val lockPhotos: Boolean = false,
    val trackedMetrics: Set<String> = defaultTrackedMetrics
)

class PreferencesStore @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.gymSettings
    private val theme = stringPreferencesKey("theme")
    private val autoRest = booleanPreferencesKey("auto_rest")
    private val restAlerts = booleanPreferencesKey("rest_alerts")
    private val reminders = stringSetPreferencesKey("reminders")
    private val backupTree = stringPreferencesKey("backup_tree")
    private val lockPhotos = booleanPreferencesKey("lock_photos")
    private val trackedMetrics = stringSetPreferencesKey("tracked_metrics")
    val values = store.data.map {
        GymPreferences(ThemeMode.entries.firstOrNull { mode -> mode.name == it[theme] } ?: ThemeMode.SYSTEM,
            it[autoRest] ?: true, it[restAlerts] ?: false, it[reminders].orEmpty(), it[backupTree], it[lockPhotos] ?: false,
            it[trackedMetrics] ?: defaultTrackedMetrics)
    }
    suspend fun portable(): PortablePreferences = values.first().let {
        PortablePreferences(it.theme.name, it.autoRest, it.restAlerts, it.reminders, it.trackedMetrics)
    }

    suspend fun restore(value: PortablePreferences) {
        store.edit {
            it[trackedMetrics] = value.trackedMetrics
            it[theme] = ThemeMode.entries.firstOrNull { mode -> mode.name == value.theme }?.name ?: ThemeMode.SYSTEM.name
            it[autoRest] = value.autoRest
            it[restAlerts] = value.restAlerts
            it[reminders] = value.reminders.intersect(Reminder.entries.map(Reminder::id).toSet())
        }
    }

    suspend fun trackMetric(key: String, enabled: Boolean) {
        store.edit { prefs ->
            val current = prefs[trackedMetrics] ?: defaultTrackedMetrics
            prefs[trackedMetrics] = if (enabled) current + key else current - key
        }
    }

    suspend fun theme(value: ThemeMode) { store.edit { it[theme] = value.name } }
    suspend fun autoRest(value: Boolean) { store.edit { it[autoRest] = value } }
    suspend fun reminder(id: String, enabled: Boolean) {
        store.edit { values ->
            val current = values[reminders].orEmpty()
            values[reminders] = if (enabled) current + id else current - id
        }
    }
    suspend fun backupTree(uri: String?) {
        store.edit { if (uri == null) it.remove(backupTree) else it[backupTree] = uri }
    }
    suspend fun lockPhotos(value: Boolean) { store.edit { it[lockPhotos] = value } }
    suspend fun restAlerts(value: Boolean) { store.edit { it[restAlerts] = value } }
}
