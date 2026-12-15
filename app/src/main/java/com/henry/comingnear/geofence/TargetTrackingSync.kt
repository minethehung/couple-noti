package com.henry.comingnear.geofence

import android.content.Context
import com.henry.comingnear.data.local.IAppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.widget.ComingNearWidgetUpdater
import kotlinx.coroutines.flow.first

/**
 * Re-syncs Play Services geofence, foreground tracking service, and home screen widget
 * after [target] has been persisted to DataStore.
 *
 * If tracking is active and re-registering [target] fails, tracking is disabled cleanly
 * so UI, foreground service notification, widget, and Play Services never diverge.
 */
suspend fun syncTrackingAfterTargetChange(
    context: Context,
    appPreferences: IAppPreferences,
    geofenceManager: GeofenceManager,
    target: TargetLocation,
): Result<Unit> = syncTrackingAfterTargetChange(
    appPreferences = appPreferences,
    target = target,
    registerGeofence = geofenceManager::registerGeofence,
    removeGeofence = geofenceManager::removeGeofence,
    startService = { radius -> LocationTrackingService.start(context, radius) },
    stopService = { LocationTrackingService.stop(context) },
    refreshWidget = { ComingNearWidgetUpdater.refreshDistanceAndUpdate(context) },
)

internal suspend fun syncTrackingAfterTargetChange(
    appPreferences: IAppPreferences,
    target: TargetLocation,
    registerGeofence: suspend (TargetLocation) -> Result<Unit>,
    removeGeofence: suspend () -> Result<Unit>,
    startService: (Float) -> Unit,
    stopService: () -> Unit,
    refreshWidget: suspend () -> Unit,
): Result<Unit> {
    var syncResult = Result.success(Unit)
    if (appPreferences.trackingEnabledFlow.first()) {
        syncResult = registerGeofence(target)
        syncResult.fold(
            onSuccess = {
                startService(target.radiusMeters)
            },
            onFailure = {
                removeGeofence()
                appPreferences.setTrackingEnabled(false)
                stopService()
            },
        )
    }
    refreshWidget()
    return syncResult
}
