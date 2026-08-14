package com.henry.comingnear.data.local

import kotlinx.coroutines.flow.Flow

/**
 * Interface that exposes the preference operations used by background components
 * (notably GeofenceBroadcastReceiver) in a testable, mockable form.
 */
interface IAppPreferences {
    val trackingEnabledFlow: Flow<Boolean>
    val telegramBotTokenFlow: Flow<String>
    val telegramChatIdFlow: Flow<String>
    val notificationMessageFlow: Flow<String>
    val lastNotificationTimestampFlow: Flow<Long>

    suspend fun setTrackingEnabled(enabled: Boolean)
    suspend fun saveLastNotificationTimestamp(timestamp: Long)

    /**
     * Atomically checks the configured notification interval and updates the timestamp if allowed.
     * Returns true if a message is allowed to be sent, false if still in cooldown.
     */
    suspend fun checkAndApplyCooldown(now: Long): Boolean
}
