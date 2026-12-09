package com.henry.comingnear.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.henry.comingnear.data.local.IAppPreferences
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.data.telegram.TelegramApi
import com.henry.comingnear.data.telegram.createTelegramApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class GeofenceBroadcastReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "GeofenceReceiver"
    }

    private val telegramApi: TelegramApi = createTelegramApi()

    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent)
        if (geofencingEvent == null) {
            Log.e(TAG, "GeofencingEvent is null in received Intent")
            return
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        processGeofenceEvent(
            context = context,
            geofenceTransition = geofencingEvent.geofenceTransition,
            hasError = geofencingEvent.hasError(),
            errorCode = geofencingEvent.errorCode,
            appPreferences = createAppPreferences(context),
            telegramApi = telegramApi,
            scope = scope,
            onComplete = {
                pendingResult.finish()
            },
        )
    }

    /**
     * Testable logic for processing geofence transition events.
     * Separating this from onReceive allows running pure JVM unit tests on the trigger logic.
     */
    fun processGeofenceEvent(
        context: Context,
        geofenceTransition: Int,
        hasError: Boolean,
        errorCode: Int,
        appPreferences: IAppPreferences,
        telegramApi: TelegramApi,
        scope: CoroutineScope,
        onComplete: () -> Unit,
    ) {
        if (hasError) {
            Log.e(TAG, "GeofencingEvent error code: $errorCode")
            onComplete()
            return
        }

        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
            Log.d(TAG, "Geofence transition ENTER detected!")

            scope.launch {
                try {
                    val trackingEnabled = appPreferences.trackingEnabledFlow.first()
                    if (!trackingEnabled) {
                        Log.d(TAG, "Tracking is disabled, ignoring geofence transition")
                        return@launch
                    }

                    // Check anti-spam/cooldown (30-minute threshold)
                    val now = System.currentTimeMillis()
                    val cooldownAllowed = appPreferences.checkAndApplyCooldown(now)
                    if (!cooldownAllowed) {
                        Log.d(TAG, "Geofence transition ignored due to active cooldown")
                        return@launch
                    }

                    // Fetch telegram configurations
                    val token = appPreferences.telegramBotTokenFlow.first()
                    val chatId = appPreferences.telegramChatIdFlow.first()
                    val message = appPreferences.notificationMessageFlow.first()

                    if (token.isBlank() || chatId.isBlank()) {
                        Log.e(TAG, "Telegram token or chat ID is blank. Cannot send notification.")
                        return@launch
                    }

                    Log.d(TAG, "Sending Telegram message...")
                    val result = telegramApi.sendMessage(
                        botToken = token,
                        chatId = chatId,
                        message = message,
                    )

                    result.fold(
                        onSuccess = {
                            Log.d(TAG, "Telegram notification sent successfully to chat ID: $chatId")
                        },
                        onFailure = { e ->
                            Log.e(TAG, "Failed to send Telegram notification: ${e.message}")
                        },
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error handling geofence transition: ${e.message}", e)
                } finally {
                    onComplete()
                }
            }
        } else {
            Log.d(TAG, "Unhandled geofence transition type: $geofenceTransition")
            onComplete()
        }
    }
}
