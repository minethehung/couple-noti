package com.henry.comingnear.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.util.CooldownPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "coming_near_preferences")

class AppPreferences(private val context: Context) : IAppPreferences {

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
        
        const val DEFAULT_NOTIFICATION_MESSAGE = "Anh tới gần rồi 👀❤️"
        const val DEFAULT_RADIUS_METERS = 500f
        const val DEFAULT_COOLDOWN_MINUTES = 30L
        private const val MIN_COOLDOWN_MINUTES = 1L
        private const val MAX_COOLDOWN_MINUTES = 24 * 60L
    }

    // Target Location (not part of IAppPreferences — only used by UI)
    val targetLocationFlow: Flow<TargetLocation?> = context.dataStore.data.map { preferences ->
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
        context.dataStore.edit { preferences ->
            preferences[KEY_TARGET_LATITUDE] = location.latitude
            preferences[KEY_TARGET_LONGITUDE] = location.longitude
            preferences[KEY_RADIUS_METERS] = location.radiusMeters
            // A new target is a new notification context; do not carry over its cooldown.
            preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = 0L
        }
    }

    suspend fun clearTargetLocation() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_TARGET_LATITUDE)
            preferences.remove(KEY_TARGET_LONGITUDE)
            preferences.remove(KEY_RADIUS_METERS)
        }
    }

    // Tracking State
    override val trackingEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_TRACKING_ENABLED] ?: false
    }

    override suspend fun setTrackingEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TRACKING_ENABLED] = enabled
        }
    }

    // Telegram Configurations
    override val telegramBotTokenFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_TELEGRAM_BOT_TOKEN] ?: ""
    }

    suspend fun saveTelegramBotToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TELEGRAM_BOT_TOKEN] = token
        }
    }

    override val telegramChatIdFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_TELEGRAM_CHAT_ID] ?: ""
    }

    suspend fun saveTelegramChatId(chatId: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_TELEGRAM_CHAT_ID] = chatId
        }
    }

    override val notificationMessageFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_NOTIFICATION_MESSAGE] ?: DEFAULT_NOTIFICATION_MESSAGE
    }

    suspend fun saveNotificationMessage(message: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_NOTIFICATION_MESSAGE] = message
        }
    }

    // Last Notification Timestamp & Cooldown
    override val lastNotificationTimestampFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] ?: 0L
    }

    val cooldownMinutesFlow: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[KEY_COOLDOWN_MINUTES] ?: DEFAULT_COOLDOWN_MINUTES
    }

    suspend fun saveCooldownMinutes(minutes: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_COOLDOWN_MINUTES] = minutes.coerceIn(MIN_COOLDOWN_MINUTES, MAX_COOLDOWN_MINUTES)
        }
    }

    override suspend fun saveLastNotificationTimestamp(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[KEY_LAST_NOTIFICATION_TIMESTAMP] = timestamp
        }
    }

    /**
     * Checks if a notification can be sent based on the configured cooldown.
     * If yes, saves the current timestamp and returns true.
     */
    override suspend fun checkAndApplyCooldown(now: Long): Boolean {
        val lastTimestamp = lastNotificationTimestampFlow.first()
        val cooldownMillis = cooldownMinutesFlow.first() * 60 * 1000L
        if (CooldownPolicy.canSend(lastTimestamp, now, cooldownMillis)) {
            saveLastNotificationTimestamp(now)
            return true
        }
        return false
    }
}
