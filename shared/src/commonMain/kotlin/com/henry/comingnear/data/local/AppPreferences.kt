package com.henry.comingnear.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.henry.comingnear.domain.model.LocationPreset
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.util.CooldownPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppPreferences(
    private val dataStore: DataStore<Preferences>,
    private val nowProvider: () -> Long = ::currentTimeMillis,
) : IAppPreferences {

    companion object {
        private val KEY_TARGET_LATITUDE = doublePreferencesKey("target_latitude")
        private val KEY_TARGET_LONGITUDE = doublePreferencesKey("target_longitude")
        private val KEY_RADIUS_METERS = floatPreferencesKey("radius_meters")
        private val KEY_TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")
        private val KEY_LOCATION_PRESETS = stringPreferencesKey("location_presets")

        private val KEY_TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        private val KEY_TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        private val KEY_NOTIFICATION_MESSAGE = stringPreferencesKey("notification_message")

        private val KEY_LAST_NOTIFICATION_TIMESTAMP = longPreferencesKey("last_notification_timestamp")
        private val KEY_COOLDOWN_MINUTES = longPreferencesKey("cooldown_minutes")

        private val presetJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        const val DEFAULT_NOTIFICATION_MESSAGE = "Anh tới gần rồi 👀❤️"
        const val DEFAULT_RADIUS_METERS = 500f
        const val DEFAULT_COOLDOWN_MINUTES = 30L
        const val MIN_COOLDOWN_MINUTES = 1L
        const val MAX_COOLDOWN_MINUTES = 24 * 60L
    }

    // Target Location (not part of IAppPreferences — only used by UI)
    val targetLocationFlow: Flow<TargetLocation?> = dataStore.data.map { preferences ->
        val lat = preferences[KEY_TARGET_LATITUDE]
        val lng = preferences[KEY_TARGET_LONGITUDE]
        val radius = preferences[KEY_RADIUS_METERS] ?: DEFAULT_RADIUS_METERS
        if (lat != null && lng != null) {
            TargetLocation(lat, lng, radius)
        } else {
            null
        }
    }

    suspend fun saveTargetLocation(location: TargetLocation) {
        dataStore.edit { preferences ->
            preferences[KEY_TARGET_LATITUDE] = location.latitude
            preferences[KEY_TARGET_LONGITUDE] = location.longitude
            preferences[KEY_RADIUS_METERS] = location.radiusMeters
            // A new target is a new notification context; do not carry over its cooldown.
            preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = 0L
        }
    }

    suspend fun clearTargetLocation() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_TARGET_LATITUDE)
            preferences.remove(KEY_TARGET_LONGITUDE)
            preferences.remove(KEY_RADIUS_METERS)
        }
    }

    // Saved Location & Distance Presets
    val locationPresetsFlow: Flow<List<LocationPreset>> = dataStore.data
        .map { preferences -> preferences[KEY_LOCATION_PRESETS] }
        .distinctUntilChanged()
        .map(::decodePresets)

    suspend fun addLocationPreset(name: String, location: TargetLocation): LocationPreset {
        val cleanName = name.trim().take(LocationPreset.MAX_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "Preset name must not be blank" }
        require(location.radiusMeters > 0f) { "Preset radius must be > 0" }

        lateinit var created: LocationPreset
        dataStore.edit { preferences ->
            val current = decodePresets(preferences[KEY_LOCATION_PRESETS])
            val baseId = "preset_${nowProvider()}"
            var uniqueId = baseId
            var suffix = 1
            while (current.any { it.id == uniqueId }) {
                uniqueId = "${baseId}_$suffix"
                suffix++
            }
            created = LocationPreset(
                id = uniqueId,
                name = cleanName,
                latitude = location.latitude,
                longitude = location.longitude,
                radiusMeters = location.radiusMeters,
            )
            preferences[KEY_LOCATION_PRESETS] = presetJson.encodeToString(listOf(created) + current)
        }
        return created
    }

    suspend fun updateLocationPreset(preset: LocationPreset): Boolean {
        val cleanName = preset.name.trim().take(LocationPreset.MAX_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "Preset name must not be blank" }
        require(preset.radiusMeters > 0f) { "Preset radius must be > 0" }

        var updated = false
        dataStore.edit { preferences ->
            updated = false
            val current = decodePresets(preferences[KEY_LOCATION_PRESETS])
            val next = current.map { existing ->
                if (existing.id == preset.id) {
                    updated = true
                    preset.copy(name = cleanName)
                } else {
                    existing
                }
            }
            if (updated) {
                preferences[KEY_LOCATION_PRESETS] = presetJson.encodeToString(next)
            }
        }
        return updated
    }

    suspend fun deleteLocationPreset(presetId: String) {
        dataStore.edit { preferences ->
            val current = decodePresets(preferences[KEY_LOCATION_PRESETS])
            val next = current.filterNot { it.id == presetId }
            preferences[KEY_LOCATION_PRESETS] = presetJson.encodeToString(next)
        }
    }

    suspend fun applyLocationPreset(presetId: String): TargetLocation? {
        var appliedTarget: TargetLocation? = null
        dataStore.edit { preferences ->
            appliedTarget = null
            val preset = decodePresets(preferences[KEY_LOCATION_PRESETS]).firstOrNull { it.id == presetId }
            if (preset != null) {
                val target = preset.toTargetLocation()
                preferences[KEY_TARGET_LATITUDE] = target.latitude
                preferences[KEY_TARGET_LONGITUDE] = target.longitude
                preferences[KEY_RADIUS_METERS] = target.radiusMeters
                // Applying a preset starts a fresh notification context.
                preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = 0L
                appliedTarget = target
            }
        }
        return appliedTarget
    }

    private fun decodePresets(rawJson: String?): List<LocationPreset> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            presetJson.decodeFromString<List<LocationPreset>>(rawJson)
        }.getOrElse { emptyList() }
    }

    // Tracking State
    override val trackingEnabledFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_TRACKING_ENABLED] ?: false
    }

    override suspend fun setTrackingEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_TRACKING_ENABLED] = enabled
        }
    }

    // Telegram Configurations
    override val telegramBotTokenFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[KEY_TELEGRAM_BOT_TOKEN] ?: ""
    }

    suspend fun saveTelegramBotToken(token: String) {
        dataStore.edit { preferences ->
            preferences[KEY_TELEGRAM_BOT_TOKEN] = token
        }
    }

    override val telegramChatIdFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[KEY_TELEGRAM_CHAT_ID] ?: ""
    }

    suspend fun saveTelegramChatId(chatId: String) {
        dataStore.edit { preferences ->
            preferences[KEY_TELEGRAM_CHAT_ID] = chatId
        }
    }

    override val notificationMessageFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[KEY_NOTIFICATION_MESSAGE] ?: DEFAULT_NOTIFICATION_MESSAGE
    }

    suspend fun saveNotificationMessage(message: String) {
        dataStore.edit { preferences ->
            preferences[KEY_NOTIFICATION_MESSAGE] = message
        }
    }

    // Last Notification Timestamp & Cooldown
    override val lastNotificationTimestampFlow: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] ?: 0L
    }

    val cooldownMinutesFlow: Flow<Long> = dataStore.data.map { preferences ->
        (preferences[KEY_COOLDOWN_MINUTES] ?: DEFAULT_COOLDOWN_MINUTES)
            .coerceIn(MIN_COOLDOWN_MINUTES, MAX_COOLDOWN_MINUTES)
    }

    suspend fun saveCooldownMinutes(minutes: Long) {
        dataStore.edit { preferences ->
            preferences[KEY_COOLDOWN_MINUTES] = minutes.coerceIn(MIN_COOLDOWN_MINUTES, MAX_COOLDOWN_MINUTES)
        }
    }

    override suspend fun saveLastNotificationTimestamp(timestamp: Long) {
        dataStore.edit { preferences ->
            preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = timestamp
        }
    }

    /**
     * Atomically checks if a notification can be sent based on the configured cooldown.
     * If yes, stamps [now] and returns true inside a single DataStore transaction.
     */
    override suspend fun checkAndApplyCooldown(now: Long): Boolean {
        var allowed = false
        dataStore.edit { preferences ->
            allowed = false
            val lastTimestamp = preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] ?: 0L
            val cooldownMinutes = (preferences[KEY_COOLDOWN_MINUTES] ?: DEFAULT_COOLDOWN_MINUTES)
                .coerceIn(MIN_COOLDOWN_MINUTES, MAX_COOLDOWN_MINUTES)
            val cooldownMillis = cooldownMinutes * 60 * 1000L
            if (CooldownPolicy.canSend(lastTimestamp, now, cooldownMillis)) {
                preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = now
                allowed = true
            }
        }
        return allowed
    }

    suspend fun checkAndApplyCooldown(): Boolean = checkAndApplyCooldown(nowProvider())
}
