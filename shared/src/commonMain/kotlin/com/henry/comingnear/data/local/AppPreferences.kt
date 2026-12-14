package com.henry.comingnear.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.util.CooldownPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AppPreferences(
    private val dataStore: DataStore<Preferences>,
    private val nowProvider: () -> Long = ::currentTimeMillis,
) : IAppPreferences {

    companion object {
        private val KEY_TARGET_LATITUDE = doublePreferencesKey("target_latitude")
        private val KEY_TARGET_LONGITUDE = doublePreferencesKey("target_longitude")
        private val KEY_RADIUS_METERS = floatPreferencesKey("radius_meters")
        private val KEY_TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")

        private val KEY_TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        private val KEY_TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        private val KEY_NOTIFICATION_MESSAGE = stringPreferencesKey("notification_message")

        private val KEY_LAST_NOTIFICATION_TIMESTAMP = longPreferencesKey("last_notification_timestamp")
        private val KEY_COOLDOWN_MINUTES = longPreferencesKey("cooldown_minutes")
        private val KEY_LAST_KNOWN_DISTANCE_METERS = doublePreferencesKey("last_known_distance_meters")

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
            // A new target is a new notification context; do not carry over its cooldown or stale distance.
            preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = 0L
            preferences.remove(KEY_LAST_KNOWN_DISTANCE_METERS)
        }
    }

    suspend fun clearTargetLocation() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_TARGET_LATITUDE)
            preferences.remove(KEY_TARGET_LONGITUDE)
            preferences.remove(KEY_RADIUS_METERS)
            preferences.remove(KEY_LAST_KNOWN_DISTANCE_METERS)
        }
    }

    val lastKnownDistanceMetersFlow: Flow<Double?> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_KNOWN_DISTANCE_METERS]?.takeIf { it >= 0.0 }
    }

    suspend fun saveLastKnownDistanceMeters(distanceMeters: Double?) {
        dataStore.edit { preferences ->
            if (distanceMeters != null && distanceMeters >= 0.0) {
                preferences[KEY_LAST_KNOWN_DISTANCE_METERS] = distanceMeters
            } else {
                preferences.remove(KEY_LAST_KNOWN_DISTANCE_METERS)
            }
        }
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
