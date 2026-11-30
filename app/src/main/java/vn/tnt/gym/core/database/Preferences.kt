package vn.tnt.gym.core.database

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val Context.gymSettings by preferencesDataStore("gym_settings")

enum class ThemeMode(val label: String) { SYSTEM("Hệ thống"), LIGHT("Sáng"), DARK("Tối") }
data class GymPreferences(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val autoRest: Boolean = true,
    val restAlerts: Boolean = false,
    val reminders: Set<String> = emptySet(),
    val backupTree: String? = null,
    val lockPhotos: Boolean = false
)

class PreferencesStore @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.gymSettings
    private val theme = stringPreferencesKey("theme")
    private val autoRest = booleanPreferencesKey("auto_rest")
    private val restAlerts = booleanPreferencesKey("rest_alerts")
    private val reminders = stringSetPreferencesKey("reminders")
    private val backupTree = stringPreferencesKey("backup_tree")
    private val lockPhotos = booleanPreferencesKey("lock_photos")
    val values = store.data.map {
        GymPreferences(ThemeMode.entries.firstOrNull { mode -> mode.name == it[theme] } ?: ThemeMode.SYSTEM,
            it[autoRest] ?: true, it[restAlerts] ?: false, it[reminders].orEmpty(), it[backupTree], it[lockPhotos] ?: false)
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
