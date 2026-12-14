package com.henry.comingnear.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.henry.comingnear.domain.model.TargetLocation
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppPreferencesTest {

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val mutex = Mutex()
        private val state = MutableStateFlow(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = mutex.withLock {
            val updated = transform(state.value)
            state.value = updated
            updated
        }
    }

    @Test
    fun defaults_matchExpectedValues() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())

        assertNull(prefs.targetLocationFlow.first())
        assertFalse(prefs.trackingEnabledFlow.first())
        assertEquals("", prefs.telegramBotTokenFlow.first())
        assertEquals("", prefs.telegramChatIdFlow.first())
        assertEquals("Anh tới gần rồi 👀❤️", prefs.notificationMessageFlow.first())
        assertEquals(0L, prefs.lastNotificationTimestampFlow.first())
        assertEquals(30L, prefs.cooldownMinutesFlow.first())
        assertEquals(500f, AppPreferences.DEFAULT_RADIUS_METERS)
    }

    @Test
    fun saveTargetLocation_resetsLastNotificationTimestampToZero() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())
        prefs.saveLastNotificationTimestamp(1_700_000_000_000L)
        assertEquals(1_700_000_000_000L, prefs.lastNotificationTimestampFlow.first())

        val target = TargetLocation(latitude = 10.7769, longitude = 106.7009, radiusMeters = 250f)
        prefs.saveTargetLocation(target)

        assertEquals(target, prefs.targetLocationFlow.first())
        assertEquals(0L, prefs.lastNotificationTimestampFlow.first())
    }

    @Test
    fun cooldownMinutes_clampsTo1Through1440() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())

        prefs.saveCooldownMinutes(0L)
        assertEquals(1L, prefs.cooldownMinutesFlow.first())

        prefs.saveCooldownMinutes(-100L)
        assertEquals(1L, prefs.cooldownMinutesFlow.first())

        prefs.saveCooldownMinutes(1441L)
        assertEquals(1440L, prefs.cooldownMinutesFlow.first())

        prefs.saveCooldownMinutes(45L)
        assertEquals(45L, prefs.cooldownMinutesFlow.first())
    }

    @Test
    fun checkAndApplyCooldown_respectsBoundaryAndStampsTimestamp() = runTest {
        var fakeNow = 10_000_000L
        val prefs = AppPreferences(InMemoryPreferencesDataStore(), nowProvider = { fakeNow })
        val cooldownMs = 30L * 60L * 1000L

        assertTrue(prefs.checkAndApplyCooldown())
        assertEquals(10_000_000L, prefs.lastNotificationTimestampFlow.first())

        // Just before boundary -> blocked, timestamp unchanged
        assertFalse(prefs.checkAndApplyCooldown(10_000_000L + cooldownMs - 1L))
        assertEquals(10_000_000L, prefs.lastNotificationTimestampFlow.first())

        // Exact boundary -> allowed, timestamp updated
        fakeNow = 10_000_000L + cooldownMs
        assertTrue(prefs.checkAndApplyCooldown())
        assertEquals(10_000_000L + cooldownMs, prefs.lastNotificationTimestampFlow.first())
    }

    @Test
    fun checkAndApplyCooldown_isAtomicUnderConcurrentCalls() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())
        val now = 5_000_000L

        val results = (1..10).map {
            async { prefs.checkAndApplyCooldown(now) }
        }.awaitAll()

        assertEquals(1, results.count { it })
        assertEquals(9, results.count { !it })
        assertEquals(now, prefs.lastNotificationTimestampFlow.first())
    }

    @Test
    fun lastKnownDistanceMeters_persistsAndResetsWhenTargetChangesOrClears() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())
        assertNull(prefs.lastKnownDistanceMetersFlow.first())

        prefs.saveLastKnownDistanceMeters(345.6)
        assertEquals(345.6, prefs.lastKnownDistanceMetersFlow.first())

        // Negative values clear stored distance
        prefs.saveLastKnownDistanceMeters(-1.0)
        assertNull(prefs.lastKnownDistanceMetersFlow.first())

        // Saving a new target clears stale distance from the previous target
        prefs.saveLastKnownDistanceMeters(800.0)
        prefs.saveTargetLocation(TargetLocation(10.7769, 106.7009, 200f))
        assertNull(prefs.lastKnownDistanceMetersFlow.first())

        // Clearing target also clears stored distance
        prefs.saveLastKnownDistanceMeters(150.0)
        prefs.clearTargetLocation()
        assertNull(prefs.lastKnownDistanceMetersFlow.first())
    }
}
