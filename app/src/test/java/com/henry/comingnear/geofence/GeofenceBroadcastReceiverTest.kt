package com.henry.comingnear.geofence

import android.content.Context
import com.google.android.gms.location.Geofence
import com.henry.comingnear.data.local.IAppPreferences
import com.henry.comingnear.data.telegram.TelegramApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class GeofenceBroadcastReceiverTest {
    @Mock private lateinit var context: Context

    @Mock private lateinit var preferences: IAppPreferences

    @Mock private lateinit var telegramApi: TelegramApi

    private lateinit var receiver: GeofenceBroadcastReceiver

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        receiver = GeofenceBroadcastReceiver()
    }

    @Test
    fun enterEvent_whenTrackingAndCooldownAllow_sendsMessage() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(true))
        whenever(preferences.checkAndApplyCooldown(any())).thenReturn(true)
        whenever(preferences.telegramBotTokenFlow).thenReturn(flowOf("bot123"))
        whenever(preferences.telegramChatIdFlow).thenReturn(flowOf("chat123"))
        whenever(preferences.notificationMessageFlow).thenReturn(flowOf("Coming near"))
        whenever(telegramApi.sendMessage(any(), any(), any())).thenReturn(Result.success(Unit))
        var completed = false

        receiver.processGeofenceEvent(context, Geofence.GEOFENCE_TRANSITION_ENTER, false, 0, preferences, telegramApi, this) { completed = true }
        runCurrent()

        verify(telegramApi).sendMessage(eq("bot123"), eq("chat123"), eq("Coming near"))
        assertTrue(completed)
    }

    @Test
    fun enterEvent_whenTrackingDisabled_doesNotSendMessage() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(false))
        var completed = false

        receiver.processGeofenceEvent(context, Geofence.GEOFENCE_TRANSITION_ENTER, false, 0, preferences, telegramApi, this) { completed = true }
        runCurrent()

        verify(telegramApi, never()).sendMessage(any(), any(), any())
        assertTrue(completed)
    }

    @Test
    fun enterEvent_whenCooldownActive_doesNotSendMessage() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(true))
        whenever(preferences.checkAndApplyCooldown(any())).thenReturn(false)
        var completed = false

        receiver.processGeofenceEvent(context, Geofence.GEOFENCE_TRANSITION_ENTER, false, 0, preferences, telegramApi, this) { completed = true }
        runCurrent()

        verify(telegramApi, never()).sendMessage(any(), any(), any())
        assertTrue(completed)
    }

    @Test
    fun exitEvent_isIgnored() = runTest {
        var completed = false

        receiver.processGeofenceEvent(context, Geofence.GEOFENCE_TRANSITION_EXIT, false, 0, preferences, telegramApi, this) { completed = true }

        verify(telegramApi, never()).sendMessage(any(), any(), any())
        assertTrue(completed)
    }

    @Test
    fun eventWithError_isIgnored() = runTest {
        var completed = false

        receiver.processGeofenceEvent(context, Geofence.GEOFENCE_TRANSITION_ENTER, true, 1, preferences, telegramApi, this) { completed = true }

        verify(telegramApi, never()).sendMessage(any(), any(), any())
        assertTrue(completed)
    }
}
