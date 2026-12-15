package com.henry.comingnear.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
        assertEquals(emptyList(), prefs.locationPresetsFlow.first())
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
    fun addLocationPreset_trimsNamePrependsAndGeneratesUniqueIds() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore(), nowProvider = { 1_000L })

        val first = prefs.addLocationPreset("  Nhà bạn gái  ", TargetLocation(10.77, 106.70, 300f))
        val second = prefs.addLocationPreset("Công ty", TargetLocation(10.78, 106.71, 500f))

        assertEquals("Nhà bạn gái", first.name)
        assertNotEquals(first.id, second.id)

        val presets = prefs.locationPresetsFlow.first()
        assertEquals(listOf(second, first), presets)
    }

    @Test
    fun addLocationPreset_rejectsBlankNameOrNonPositiveRadius() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore())

        assertFailsWith<IllegalArgumentException> {
            prefs.addLocationPreset("   ", TargetLocation(10.77, 106.70, 300f))
        }
        assertFailsWith<IllegalArgumentException> {
            prefs.addLocationPreset("Quán quen", TargetLocation(10.77, 106.70, 0f))
        }
    }

    @Test
    fun updateLocationPreset_updatesMatchingEntryAndPreservesOrder() = runTest {
        var now = 100L
        val prefs = AppPreferences(InMemoryPreferencesDataStore(), nowProvider = { now++ })

        val p1 = prefs.addLocationPreset("Điểm 1", TargetLocation(10.71, 106.61, 200f))
        val p2 = prefs.addLocationPreset("Điểm 2", TargetLocation(10.72, 106.62, 400f))

        val updated = prefs.updateLocationPreset(p1.copy(name = "  Nhà mới  ", radiusMeters = 750f))
        assertTrue(updated)

        val presets = prefs.locationPresetsFlow.first()
        assertEquals(listOf(p2, p1.copy(name = "Nhà mới", radiusMeters = 750f)), presets)
    }

    @Test
    fun deleteLocationPreset_removesPresetWithoutClearingActiveTarget() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore(), nowProvider = { 500L })
        val target = TargetLocation(10.77, 106.70, 300f)
        prefs.saveTargetLocation(target)
        val preset = prefs.addLocationPreset("Nhà bạn gái", target)

        prefs.deleteLocationPreset(preset.id)

        assertEquals(emptyList(), prefs.locationPresetsFlow.first())
        assertEquals(target, prefs.targetLocationFlow.first())
    }

    @Test
    fun applyLocationPreset_setsTargetAndResetsCooldownAtomically() = runTest {
        val prefs = AppPreferences(InMemoryPreferencesDataStore(), nowProvider = { 500L })
        val preset = prefs.addLocationPreset("Quán quen", TargetLocation(10.79, 106.69, 250f))
        prefs.saveLastNotificationTimestamp(1_700_000_000_000L)

        val applied = prefs.applyLocationPreset(preset.id)

        assertEquals(preset.toTargetLocation(), applied)
        assertEquals(preset.toTargetLocation(), prefs.targetLocationFlow.first())
        assertEquals(0L, prefs.lastNotificationTimestampFlow.first())

        assertNull(prefs.applyLocationPreset("missing_id"))
    }

    @Test
    fun locationPresetsFlow_fallsBackToEmptyListWhenJsonIsCorrupted() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        dataStore.edit { it[stringPreferencesKey("location_presets")] = "{not-valid-json" }
        val prefs = AppPreferences(dataStore)

        assertEquals(emptyList(), prefs.locationPresetsFlow.first())
    }
}
