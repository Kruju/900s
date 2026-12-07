package app.ninehundreds

import android.app.Application
import android.content.Context
import app.ninehundreds.alarm.AlarmScheduler
import app.ninehundreds.alarm.Notifier
import app.ninehundreds.data.AppDatabase
import app.ninehundreds.data.EntryRepository
import app.ninehundreds.export.CsvExporter
import app.ninehundreds.session.SessionRepository
import app.ninehundreds.session.sessionStore
import app.ninehundreds.settings.SettingsRepository
import app.ninehundreds.settings.settingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class NineApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
    }
}

/** Manual dependency injection: every long-lived object is created once, here. */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    /** For work that must outlive a screen, e.g. in broadcast receivers. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(app.settingsStore)
    val notifier = Notifier(app)
    val alarms = AlarmScheduler(app)
    val sessions = SessionRepository(app.sessionStore, settings, alarms, notifier)
    val entries = EntryRepository(AppDatabase.build(app))
    val exporter = CsvExporter(app)
}

val Context.container: AppContainer
    get() = (applicationContext as NineApp).container
