package com.sentryai.app.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Option
import com.sentryai.app.domain.settings.Sensitivity
import com.sentryai.app.domain.settings.SettingsRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    private object Keys {
        val SENSITIVITY = stringPreferencesKey("sensitivity")
        val CONFIDENCE = floatPreferencesKey("confidence_threshold")
        val PERFORMANCE_STATS = booleanPreferencesKey("show_performance_stats")
        val ZONE = stringPreferencesKey("zone")
        val ALERTS = booleanPreferencesKey("alerts_enabled")
        val ALERT_LABELS = stringSetPreferencesKey("alert_labels")
        val ZONE_ALERTS = booleanPreferencesKey("zone_alerts")
        fun option(option: Option) = booleanPreferencesKey("option_" + option.name.lowercase())
        val HIDDEN = stringSetPreferencesKey("hidden_labels")
        val COOLDOWN = intPreferencesKey("cooldown_seconds")
        val SNOOZE = longPreferencesKey("snooze_until")
        val ACCENT = intPreferencesKey("accent")
        val RETENTION = intPreferencesKey("retention_days")
        val MATCH = floatPreferencesKey("match_threshold")
    }

    override val settings: Flow<AppSettings> = store.data
        .catch { error ->
            // An unreadable file falls back to defaults instead of crashing.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            AppSettings(
                sensitivity = AppSettings.sensitivityFrom(prefs[Keys.SENSITIVITY]),
                confidenceThreshold = AppSettings.clampConfidence(
                    prefs[Keys.CONFIDENCE] ?: AppSettings.DEFAULT_CONFIDENCE,
                ),
                showPerformanceStats = prefs[Keys.PERFORMANCE_STATS] ?: true,
                zone = AppSettings.zoneFrom(prefs[Keys.ZONE]),
                alertsEnabled = prefs[Keys.ALERTS] ?: false,
                alertLabels = prefs[Keys.ALERT_LABELS] ?: setOf("person"),
                zoneAlerts = prefs[Keys.ZONE_ALERTS] ?: true,
                itemAlerts = prefs[Keys.option(Option.ITEM_ALERTS)] ?: true,
                spokenAlerts = prefs[Keys.option(Option.SPOKEN_ALERTS)] ?: false,
                nightOnly = prefs[Keys.option(Option.NIGHT_ONLY)] ?: false,
                batterySaver = prefs[Keys.option(Option.BATTERY_SAVER)] ?: false,
                privateMode = prefs[Keys.option(Option.PRIVATE_MODE)] ?: false,
                hiddenLabels = prefs[Keys.HIDDEN] ?: emptySet(),
                cooldownSeconds = (prefs[Keys.COOLDOWN] ?: 30).coerceIn(10, 300),
                snoozeUntilMs = prefs[Keys.SNOOZE] ?: 0,
                lightTheme = prefs[Keys.option(Option.LIGHT_THEME)] ?: false,
                highContrast = prefs[Keys.option(Option.HIGH_CONTRAST)] ?: false,
                largeText = prefs[Keys.option(Option.LARGE_TEXT)] ?: false,
                accent = prefs[Keys.ACCENT] ?: 0,
                announce = prefs[Keys.option(Option.ANNOUNCE)] ?: false,
                haptics = prefs[Keys.option(Option.HAPTICS)] ?: false,
                welcomed = prefs[Keys.option(Option.WELCOMED)] ?: false,
                retentionDays = prefs[Keys.RETENTION] ?: 0,
                accurateModel = prefs[Keys.option(Option.ACCURATE_MODEL)] ?: false,
                matchThreshold = (prefs[Keys.MATCH] ?: 0.70f).coerceIn(0.5f, 0.9f),
            )
        }

    override suspend fun setSensitivity(value: Sensitivity) {
        store.edit { it[Keys.SENSITIVITY] = value.name }
    }

    override suspend fun setConfidenceThreshold(value: Float) {
        store.edit { it[Keys.CONFIDENCE] = AppSettings.clampConfidence(value) }
    }

    override suspend fun setShowPerformanceStats(value: Boolean) {
        store.edit { it[Keys.PERFORMANCE_STATS] = value }
    }

    override suspend fun setZone(value: ZonePreset) {
        store.edit { it[Keys.ZONE] = value.name }
    }

    override suspend fun setAlertsEnabled(value: Boolean) {
        store.edit { it[Keys.ALERTS] = value }
    }

    override suspend fun setAlertLabel(label: String, enabled: Boolean) {
        store.edit {
            val current = it[Keys.ALERT_LABELS] ?: setOf("person")
            it[Keys.ALERT_LABELS] = if (enabled) current + label else current - label
        }
    }

    override suspend fun setZoneAlerts(value: Boolean) {
        store.edit { it[Keys.ZONE_ALERTS] = value }
    }

    override suspend fun setMatchThreshold(value: Float) {
        store.edit { it[Keys.MATCH] = value.coerceIn(0.5f, 0.9f) }
    }

    override suspend fun setOption(option: Option, value: Boolean) {
        store.edit { it[Keys.option(option)] = value }
    }

    override suspend fun setHidden(label: String, hidden: Boolean) {
        store.edit {
            val current = it[Keys.HIDDEN] ?: emptySet()
            it[Keys.HIDDEN] = if (hidden) current + label else current - label
        }
    }

    override suspend fun setCooldown(seconds: Int) {
        store.edit { it[Keys.COOLDOWN] = seconds }
    }

    override suspend fun setSnoozeUntil(timeMs: Long) {
        store.edit { it[Keys.SNOOZE] = timeMs }
    }

    override suspend fun setAccent(index: Int) {
        store.edit { it[Keys.ACCENT] = index }
    }

    override suspend fun setRetentionDays(days: Int) {
        store.edit { it[Keys.RETENTION] = days }
    }

    override suspend fun reset() {
        store.edit { it.clear() }
    }
}
