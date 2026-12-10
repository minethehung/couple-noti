package com.henry.comingnear.ios

import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.data.telegram.TelegramApi
import com.henry.comingnear.data.telegram.createTelegramApi
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.util.DistanceUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class SettingsSnapshot(
    val targetLocation: TargetLocation?,
    val trackingEnabled: Boolean,
    val botToken: String,
    val chatId: String,
    val notificationMessage: String,
    val cooldownMinutes: Long,
    val lastNotificationTimestamp: Long,
)

data class TelegramTestResult(
    val success: Boolean,
    val errorMessage: String?,
)

interface IosCancellable {
    fun cancel()
}

private class JobCancellable(
    private val job: Job,
) : IosCancellable {
    override fun cancel() {
        job.cancel()
    }
}

object IosAppBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val preferences: AppPreferences by lazy { createAppPreferences() }
    private val telegramApi: TelegramApi by lazy { createTelegramApi() }

    fun observeSettings(onChange: (SettingsSnapshot) -> Unit): IosCancellable {
        val coreFlow = combine(
            preferences.targetLocationFlow,
            preferences.trackingEnabledFlow,
            preferences.telegramBotTokenFlow,
            preferences.telegramChatIdFlow,
            preferences.notificationMessageFlow,
        ) { target, tracking, token, chatId, message ->
            arrayOf<Any?>(target, tracking, token, chatId, message)
        }

        val job = scope.launch {
            combine(
                coreFlow,
                preferences.cooldownMinutesFlow,
                preferences.lastNotificationTimestampFlow,
            ) { core, cooldownMinutes, lastSent ->
                SettingsSnapshot(
                    targetLocation = core[0] as TargetLocation?,
                    trackingEnabled = core[1] as Boolean,
                    botToken = core[2] as String,
                    chatId = core[3] as String,
                    notificationMessage = core[4] as String,
                    cooldownMinutes = cooldownMinutes,
                    lastNotificationTimestamp = lastSent,
                )
            }.collect { snapshot ->
                onChange(snapshot)
            }
        }
        return JobCancellable(job)
    }

    suspend fun saveTargetLocation(
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
    ) {
        preferences.saveTargetLocation(
            TargetLocation(
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
            ),
        )
    }

    suspend fun clearTargetLocation() {
        preferences.clearTargetLocation()
    }

    suspend fun setTrackingEnabled(enabled: Boolean) {
        preferences.setTrackingEnabled(enabled)
    }

    suspend fun saveTelegramSettings(
        botToken: String,
        chatId: String,
        notificationMessage: String,
        cooldownMinutes: Long,
    ) {
        preferences.saveTelegramBotToken(botToken.trim())
        preferences.saveTelegramChatId(chatId.trim())
        preferences.saveNotificationMessage(
            notificationMessage.ifBlank { AppPreferences.DEFAULT_NOTIFICATION_MESSAGE },
        )
        preferences.saveCooldownMinutes(cooldownMinutes)
    }

    suspend fun testTelegram(
        botToken: String,
        chatId: String,
        message: String,
    ): TelegramTestResult {
        val result = telegramApi.sendMessage(
            botToken = botToken.trim(),
            chatId = chatId.trim(),
            message = message.ifBlank { AppPreferences.DEFAULT_NOTIFICATION_MESSAGE },
        )
        return TelegramTestResult(
            success = result.isSuccess,
            errorMessage = result.exceptionOrNull()?.message,
        )
    }

    suspend fun handleGeofenceEnter(): Boolean {
        if (!preferences.trackingEnabledFlow.first()) {
            return false
        }
        if (!preferences.checkAndApplyCooldown()) {
            return false
        }
        val botToken = preferences.telegramBotTokenFlow.first().trim()
        val chatId = preferences.telegramChatIdFlow.first().trim()
        if (botToken.isBlank() || chatId.isBlank()) {
            return false
        }
        val message = preferences.notificationMessageFlow.first()
            .ifBlank { AppPreferences.DEFAULT_NOTIFICATION_MESSAGE }
        return telegramApi.sendMessage(botToken, chatId, message).isSuccess
    }

    fun calculateDistance(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double = DistanceUtils.calculateDistance(lat1, lon1, lat2, lon2)
}
