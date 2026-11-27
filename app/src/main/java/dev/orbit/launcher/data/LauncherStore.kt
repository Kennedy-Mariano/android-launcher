package dev.orbit.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orbit_launcher")

/** Persists settings, the home layout and launch counts as JSON blobs in DataStore. */
class LauncherStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private val keySettings = stringPreferencesKey("settings")
    private val keyLayout = stringPreferencesKey("layout")
    private val keyCounts = stringPreferencesKey("launch_counts")

    private fun Preferences.readSettings(): LauncherSettings =
        this[keySettings]?.let { runCatching { json.decodeFromString<LauncherSettings>(it) }.getOrNull() }
            ?: LauncherSettings()

    private fun Preferences.readLayout(): HomeLayout? =
        this[keyLayout]?.let { runCatching { json.decodeFromString<HomeLayout>(it) }.getOrNull() }

    private fun Preferences.readCounts(): Map<String, Int> =
        this[keyCounts]?.let { runCatching { json.decodeFromString<Map<String, Int>>(it) }.getOrNull() }
            ?: emptyMap()

    val settings: Flow<LauncherSettings> = context.dataStore.data.map { it.readSettings() }.distinctUntilChanged()

    /** Emits null until a layout has been created (first run). */
    val layout: Flow<HomeLayout?> = context.dataStore.data.map { it.readLayout() }.distinctUntilChanged()

    val launchCounts: Flow<Map<String, Int>> = context.dataStore.data.map { it.readCounts() }.distinctUntilChanged()

    suspend fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        context.dataStore.edit { it[keySettings] = json.encodeToString(transform(it.readSettings())) }
    }

    suspend fun updateLayout(transform: (HomeLayout) -> HomeLayout) {
        context.dataStore.edit { it[keyLayout] = json.encodeToString(transform(it.readLayout() ?: HomeLayout())) }
    }

    suspend fun setLayoutIfAbsent(layout: HomeLayout) {
        context.dataStore.edit { if (it[keyLayout] == null) it[keyLayout] = json.encodeToString(layout) }
    }

    suspend fun recordLaunch(key: String) {
        context.dataStore.edit {
            val counts = it.readCounts().toMutableMap()
            counts[key] = (counts[key] ?: 0) + 1
            it[keyCounts] = json.encodeToString<Map<String, Int>>(counts)
        }
    }

    suspend fun exportJson(): String {
        val prefs = context.dataStore.data.first()
        return json.encodeToString(Backup(settings = prefs.readSettings(), layout = prefs.readLayout()))
    }

    suspend fun importJson(text: String): Boolean = runCatching {
        val backup = json.decodeFromString<Backup>(text)
        context.dataStore.edit {
            it[keySettings] = json.encodeToString(backup.settings)
            backup.layout?.let { l -> it[keyLayout] = json.encodeToString(l) }
        }
        true
    }.getOrDefault(false)

    suspend fun resetSettings() {
        context.dataStore.edit { it.remove(keySettings) }
    }

    suspend fun resetLayout() {
        context.dataStore.edit { it.remove(keyLayout) }
    }

    suspend fun resetLaunchCounts() {
        context.dataStore.edit { it.remove(keyCounts) }
    }
}
