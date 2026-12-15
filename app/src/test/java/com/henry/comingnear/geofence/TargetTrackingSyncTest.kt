package com.henry.comingnear.geofence

import com.henry.comingnear.data.local.IAppPreferences
import com.henry.comingnear.domain.model.TargetLocation
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class TargetTrackingSyncTest {

    @Mock
    private lateinit var preferences: IAppPreferences

    private val target = TargetLocation(latitude = 10.7769, longitude = 106.7009, radiusMeters = 350f)

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    @Test
    fun whenTrackingDisabled_onlyRefreshesWidget() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(false))
        var registerCalled = false
        var removeCalled = false
        var startedRadius: Float? = null
        var stopCalled = false
        var widgetRefreshed = false

        val result = syncTrackingAfterTargetChange(
            appPreferences = preferences,
            target = target,
            registerGeofence = {
                registerCalled = true
                Result.success(Unit)
            },
            removeGeofence = {
                removeCalled = true
                Result.success(Unit)
            },
            startService = { startedRadius = it },
            stopService = { stopCalled = true },
            refreshWidget = { widgetRefreshed = true },
        )

        assertTrue(result.isSuccess)
        assertEquals(false, registerCalled)
        assertEquals(false, removeCalled)
        assertEquals(null, startedRadius)
        assertEquals(false, stopCalled)
        assertTrue(widgetRefreshed)
        verify(preferences, never()).setTrackingEnabled(any())
    }

    @Test
    fun whenTrackingEnabledAndRegisterSucceeds_updatesServiceAndWidget() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(true))
        var registeredTarget: TargetLocation? = null
        var startedRadius: Float? = null
        var stopCalled = false
        var widgetRefreshed = false

        val result = syncTrackingAfterTargetChange(
            appPreferences = preferences,
            target = target,
            registerGeofence = {
                registeredTarget = it
                Result.success(Unit)
            },
            removeGeofence = { Result.success(Unit) },
            startService = { startedRadius = it },
            stopService = { stopCalled = true },
            refreshWidget = { widgetRefreshed = true },
        )

        assertTrue(result.isSuccess)
        assertEquals(target, registeredTarget)
        assertEquals(350f, startedRadius)
        assertEquals(false, stopCalled)
        assertTrue(widgetRefreshed)
        verify(preferences, never()).setTrackingEnabled(any())
    }

    @Test
    fun whenTrackingEnabledAndRegisterFails_disablesTrackingRemovesOldGeofenceStopsServiceAndRefreshesWidget() = runTest {
        whenever(preferences.trackingEnabledFlow).thenReturn(flowOf(true))
        val expectedError = IllegalStateException("1004: GEOFENCE_INSUFFICIENT_LOCATION_PERMISSION")
        var removeCalled = false
        var startCalled = false
        var stopCalled = false
        var widgetRefreshed = false

        val result = syncTrackingAfterTargetChange(
            appPreferences = preferences,
            target = target,
            registerGeofence = { Result.failure(expectedError) },
            removeGeofence = {
                removeCalled = true
                Result.success(Unit)
            },
            startService = { startCalled = true },
            stopService = { stopCalled = true },
            refreshWidget = { widgetRefreshed = true },
        )

        assertTrue(result.isFailure)
        assertEquals(expectedError, result.exceptionOrNull())
        assertTrue(removeCalled)
        assertEquals(false, startCalled)
        assertTrue(stopCalled)
        assertTrue(widgetRefreshed)
        verify(preferences).setTrackingEnabled(false)
    }
}
