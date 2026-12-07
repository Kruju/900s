package app.ninehundreds.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class AlertMode(val label: String) {
    RING("Ring"), VIBRATE("Vibrate"), BOTH("Both"), SILENT("Silent")
}

enum class KeepGoingMode(val label: String) {
    SAME_AS_FIRST("Same as first block"), FIFTEEN_MIN("15 min")
}

enum class CounterUnit(val label: String) {
    SECONDS("sec"), MINUTES("min"), HOURS("hours"), BLOCKS("× 900s")
}

enum class CsvSeparator(val char: Char, val label: String) {
    COMMA(',', "Comma  ,"), SEMICOLON(';', "Semicolon  ;")
}

data class Settings(
    val blockMinutes: Int = 15,
    val keepGoing: KeepGoingMode = KeepGoingMode.SAME_AS_FIRST,
    val alert: AlertMode = AlertMode.BOTH,
    val ringOnSilent: Boolean = false,
    val counterUnit: CounterUnit = CounterUnit.SECONDS,
    val csvSeparator: CsvSeparator = CsvSeparator.COMMA,
) {
    companion object {
        const val MIN_BLOCK_MINUTES = 5
        const val MAX_BLOCK_MINUTES = 180
    }
}

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs -> transform(prefs.toSettings()).writeTo(prefs) }
    }
}

private object Keys {
    val blockMinutes = intPreferencesKey("block_minutes")
    val keepGoing = stringPreferencesKey("keep_going")
    val alert = stringPreferencesKey("alert")
    val ringOnSilent = booleanPreferencesKey("ring_on_silent")
    val counterUnit = stringPreferencesKey("counter_unit")
    val csvSeparator = stringPreferencesKey("csv_separator")
}

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default

private fun Preferences.toSettings(): Settings = Settings(
    blockMinutes = (this[Keys.blockMinutes] ?: 15)
        .coerceIn(Settings.MIN_BLOCK_MINUTES, Settings.MAX_BLOCK_MINUTES),
    keepGoing = this[Keys.keepGoing].toEnum(KeepGoingMode.SAME_AS_FIRST),
    alert = this[Keys.alert].toEnum(AlertMode.BOTH),
    ringOnSilent = this[Keys.ringOnSilent] ?: false,
    counterUnit = this[Keys.counterUnit].toEnum(CounterUnit.SECONDS),
    csvSeparator = this[Keys.csvSeparator].toEnum(CsvSeparator.COMMA),
)

private fun Settings.writeTo(prefs: MutablePreferences) {
    prefs[Keys.blockMinutes] = blockMinutes
    prefs[Keys.keepGoing] = keepGoing.name
    prefs[Keys.alert] = alert.name
    prefs[Keys.ringOnSilent] = ringOnSilent
    prefs[Keys.counterUnit] = counterUnit.name
    prefs[Keys.csvSeparator] = csvSeparator.name
}
