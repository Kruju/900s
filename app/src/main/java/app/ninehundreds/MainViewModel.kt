package app.ninehundreds

import android.app.Application
import android.content.Intent
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ninehundreds.data.EntryRow
import app.ninehundreds.data.ProjectEntity
import app.ninehundreds.session.Session
import app.ninehundreds.session.SessionRepository
import app.ninehundreds.session.SessionStatus
import app.ninehundreds.settings.Settings
import app.ninehundreds.util.TimeFormat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A snackbar message, optionally with an action such as Undo. */
data class UiMessage(val text: String, val actionLabel: String? = null, val onAction: (() -> Unit)? = null)

/** Phone settings that affect reliability; refreshed every time the app comes to the front. */
data class SystemStatus(val notificationsOn: Boolean = true, val batteryUnrestricted: Boolean = true)

/** The single ViewModel: exposes state to the screens and forwards their actions. */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    val session: StateFlow<Session> =
        c.sessions.session.stateIn(viewModelScope, SharingStarted.Eagerly, Session())
    val settings: StateFlow<Settings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val entries: StateFlow<List<EntryRow>> =
        c.entries.observeEntries().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val projects: StateFlow<List<ProjectEntity>> =
        c.entries.observeProjects().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _showLog = MutableStateFlow(false)
    val showLog: StateFlow<Boolean> = _showLog.asStateFlow()

    /** Which project the big counter shows; null = all. */
    private val _counterProjectId = MutableStateFlow<String?>(null)
    val counterProjectId: StateFlow<String?> = _counterProjectId.asStateFlow()

    private val _system = MutableStateFlow(SystemStatus())
    val system: StateFlow<SystemStatus> = _system.asStateFlow()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    // --- Lifecycle -------------------------------------------------------------------------

    fun onResume() {
        refreshSystemStatus()
        viewModelScope.launch { c.sessions.catchUp() }
    }

    fun refreshSystemStatus() {
        val app = getApplication<Application>()
        val power = app.getSystemService(PowerManager::class.java)
        _system.value = SystemStatus(
            notificationsOn = c.notifier.canPost(),
            batteryUnrestricted = power.isIgnoringBatteryOptimizations(app.packageName),
        )
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        refreshSystemStatus()
        if (granted) viewModelScope.launch { c.sessions.refreshNotifications() }
    }

    // --- Settings --------------------------------------------------------------------------

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { c.settings.update(transform) }
    }

    fun setBlockMinutes(minutes: Int) = updateSettings {
        it.copy(blockMinutes = minutes.coerceIn(Settings.MIN_BLOCK_MINUTES, Settings.MAX_BLOCK_MINUTES))
    }

    fun setCounterProject(projectId: String?) {
        _counterProjectId.value = projectId
    }

    // --- Timer -----------------------------------------------------------------------------

    fun start(taskName: String) {
        viewModelScope.launch { c.sessions.start(settings.value.blockMinutes, taskName) }
    }

    fun pause() {
        viewModelScope.launch { c.sessions.pause() }
    }

    fun resume() {
        viewModelScope.launch { c.sessions.resume() }
    }

    /** "Finish now": freeze the time, then ask for the name. Back from the form = still paused. */
    fun finishNow() {
        viewModelScope.launch {
            c.sessions.pause()
            _showLog.value = true
        }
    }

    fun keepGoing() {
        viewModelScope.launch { c.sessions.keepGoing() }
    }

    fun silence() {
        viewModelScope.launch { c.sessions.silence() }
    }

    fun discard() {
        viewModelScope.launch {
            c.sessions.clear()
            _showLog.value = false
        }
    }

    fun onCountdownDone() {
        viewModelScope.launch { c.sessions.catchUp() }
    }

    fun openLog() {
        _showLog.value = true
    }

    fun closeLog() {
        _showLog.value = false
    }

    fun keepGoingMillis(): Long = SessionRepository.keepGoingMillis(session.value, settings.value)

    // --- Entries ---------------------------------------------------------------------------

    fun save(name: String, projectName: String?) {
        viewModelScope.launch {
            val s = c.sessions.current()
            if (s.status == SessionStatus.IDLE || name.isBlank()) {
                _showLog.value = false
                return@launch
            }
            // Stop the ringing first, so the alert ends the moment Save is tapped.
            c.notifier.cancelAll()
            val entry = c.entries.logSession(s, System.currentTimeMillis(), name, projectName)
            c.sessions.clear()
            _showLog.value = false
            _messages.send(
                UiMessage("Logged ${TimeFormat.duration(entry.durationSeconds)}", "Undo") {
                    viewModelScope.launch { c.entries.delete(entry.id) }
                },
            )
        }
    }

    fun addManual(name: String, projectName: String?, minutes: Int) {
        viewModelScope.launch {
            val entry = c.entries.addManual(name, projectName, minutes, System.currentTimeMillis())
            _messages.send(UiMessage("Added ${TimeFormat.duration(entry.durationSeconds)}"))
        }
    }

    fun updateEntry(id: String, name: String, projectName: String?, minutes: Int) {
        viewModelScope.launch { c.entries.update(id, name, projectName, minutes) }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            val deleted = c.entries.delete(id) ?: return@launch
            _messages.send(
                UiMessage("Deleted \"${deleted.name}\"", "Undo") {
                    viewModelScope.launch { c.entries.restore(deleted) }
                },
            )
        }
    }

    /** Builds the CSV and returns the share intent, or null when there is nothing to export. */
    suspend fun exportCsv(): Intent? {
        val rows = c.entries.allEntries()
        if (rows.isEmpty()) {
            _messages.send(UiMessage("Nothing to export yet"))
            return null
        }
        val uri = c.exporter.write(rows, settings.value.csvSeparator)
        return c.exporter.shareIntent(uri)
    }
}
