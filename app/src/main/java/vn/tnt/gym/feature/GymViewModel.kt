package vn.tnt.gym.feature

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import vn.tnt.gym.core.backup.Backups
import vn.tnt.gym.core.database.*
import vn.tnt.gym.core.model.RestTimer
import vn.tnt.gym.core.model.newId
import vn.tnt.gym.core.program.ProgramFiles
import javax.inject.Inject

@HiltViewModel
class GymViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val repository: GymRepository,
    val preferences: PreferencesStore,
    val health: vn.tnt.gym.core.health.HealthImport,
    val backups: Backups,
    val programFiles: ProgramFiles
) : ViewModel() {
    val settings = preferences.values.stateIn(viewModelScope, SharingStarted.Eagerly, GymPreferences())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init {
        run { repository.seed() }
        viewModelScope.launch {
            combine(repository.dao.active(), settings) { detail, pref ->
                val session = detail?.session ?: return@combine null
                val timer = session.timer
                if (pref.restAlerts && timer != null && timer.remainingPaused == null && timer.bootCount == repository.boot() &&
                    repository.remaining(timer) > 0) session.id to timer else null
            }.distinctUntilChanged().collect { current ->
                if (current == null) RestAlerts.cancel(context)
                else RestAlerts.schedule(context, current.first, current.second.token, repository.remaining(current.second))
            }
        }
    }

    fun run(operation: suspend () -> Unit) {
        viewModelScope.launch {
            try { operation() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                notify(if (error is IllegalArgumentException || error is IllegalStateException) {
                    error.message?.takeIf { it.any { c -> c.code > 127 } } ?: "Dữ liệu hoặc thao tác không hợp lệ."
                } else "Không thực hiện được thao tác. Kiểm tra dữ liệu hoặc quyền truy cập tệp.")
            }
        }
    }

    fun notify(message: String) { _messages.tryEmit(message) }

    fun complete(id: String) = run { repository.completeSet(id, settings.value.autoRest) }

    fun editTimer(id: String, action: String) = run {
        repository.timer(id) { previous ->
            val remaining = previous?.let(repository::remaining) ?: 0L
            val now = SystemClock.elapsedRealtime()
            val boot = repository.boot()
            when (action) {
                "stop" -> null
                "pause" -> if (previous?.remainingPaused != null) RestTimer(now + remaining, boot)
                    else previous?.copy(remainingPaused = remaining, token = newId())
                "add" -> previous?.let {
                    if (it.remainingPaused == null) RestTimer(now + remaining + 15000, boot)
                    else it.copy(remainingPaused = remaining + 15000, token = newId())
                }
                "subtract" -> previous?.let {
                    val next = (remaining - 15000).coerceAtLeast(0)
                    if (it.remainingPaused == null) RestTimer(now + next, boot)
                    else it.copy(remainingPaused = next, token = newId())
                }
                else -> RestTimer(now + 90000, boot)
            }
        }
    }

    fun export(uri: Uri, password: String, includePhotos: Boolean) = run {
        backups.export(uri, password, includePhotos)
        notify("Đã xuất bản sao lưu.")
    }
}
