package com.henry.comingnear.widget

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.MainActivity
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.geofence.LocationTrackingService
import com.henry.comingnear.util.DistanceUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class ComingNearWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ComingNearWidget()
}

object ComingNearWidgetUpdater {
    private const val TAG = "ComingNearWidget"

    suspend fun notifyStateChanged(
        context: Context,
        distanceMeters: Double? = null,
        updateDistance: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(ComingNearWidget::class.java)
        if (glanceIds.isEmpty()) return

        glanceIds.forEach { glanceId ->
            updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[ComingNearWidget.KEY_REVISION] = (this[ComingNearWidget.KEY_REVISION] ?: 0) + 1
                    if (updateDistance) {
                        if (distanceMeters != null && distanceMeters >= 0.0) {
                            this[ComingNearWidget.KEY_DISTANCE_METERS] = distanceMeters
                        } else {
                            remove(ComingNearWidget.KEY_DISTANCE_METERS)
                        }
                    }
                }
            }
        }
        ComingNearWidget().updateAll(appContext)
    }

    suspend fun refreshDistanceAndUpdate(context: Context): Double? {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        val target = appPreferences.targetLocationFlow.first()
        val distanceMeters = if (target != null && hasForegroundLocationPermission(appContext)) {
            val location = getLastLocationOrNull(appContext)
            location?.let {
                DistanceUtils.calculateDistance(it.latitude, it.longitude, target.latitude, target.longitude)
            }
        } else {
            null
        }

        notifyStateChanged(
            context = appContext,
            distanceMeters = distanceMeters,
            updateDistance = true,
        )
        return distanceMeters
    }

    internal fun hasForegroundLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    internal fun hasBackgroundLocationPermission(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    @SuppressLint("MissingPermission")
    private suspend fun getLastLocationOrNull(context: Context): Location? = suspendCancellableCoroutine { continuation ->
        try {
            LocationServices.getFusedLocationProviderClient(context).lastLocation
                .addOnSuccessListener { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to read lastLocation for widget", e)
                    if (continuation.isActive) continuation.resume(null)
                }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing location permission for widget refresh", e)
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

class ToggleTrackingAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        val geofenceManager = GeofenceManager(appContext)
        val currentlyTracking = appPreferences.trackingEnabledFlow.first()

        if (currentlyTracking) {
            geofenceManager.removeGeofence()
            appPreferences.setTrackingEnabled(false)
            LocationTrackingService.stop(appContext)
            ComingNearWidgetUpdater.notifyStateChanged(appContext)
            return
        }

        val target = appPreferences.targetLocationFlow.first()
        val token = appPreferences.telegramBotTokenFlow.first()
        val chatId = appPreferences.telegramChatIdFlow.first()
        val hasPermissions = ComingNearWidgetUpdater.hasForegroundLocationPermission(appContext) &&
            ComingNearWidgetUpdater.hasBackgroundLocationPermission(appContext)

        if (target == null || token.isBlank() || chatId.isBlank() || !hasPermissions) {
            val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            appContext.startActivity(launchIntent)
            return
        }

        val registered = geofenceManager.registerGeofence(target)
        if (registered.isSuccess) {
            appPreferences.setTrackingEnabled(true)
            try {
                LocationTrackingService.start(appContext, target.radiusMeters)
            } catch (e: Exception) {
                // Android 12+ may restrict starting FGS from background widget broadcast;
                // GeofenceManager registration still remains active.
                Log.w("ComingNearWidget", "Unable to start LocationTrackingService from widget", e)
            }
        }
        ComingNearWidgetUpdater.refreshDistanceAndUpdate(appContext)
    }
}

class RefreshDistanceAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)

        suspend fun setFeedback(showFeedback: Boolean) {
            manager.getGlanceIds(ComingNearWidget::class.java).forEach { id ->
                updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, id) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[ComingNearWidget.KEY_REFRESHED_FEEDBACK] = showFeedback
                        this[ComingNearWidget.KEY_REVISION] = (this[ComingNearWidget.KEY_REVISION] ?: 0) + 1
                    }
                }
            }
            ComingNearWidget().updateAll(appContext)
        }

        ComingNearWidgetUpdater.refreshDistanceAndUpdate(appContext)
        setFeedback(true)
        delay(1_500L)
        setFeedback(false)
    }
}
