package com.henry.comingnear.widget

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.MainActivity
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.geofence.LocationTrackingService
import com.henry.comingnear.util.DistanceUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

private const val WIDGET_LOG_TAG = "ComingNearWidget"

internal fun BroadcastReceiver.runWidgetAsync(block: suspend () -> Unit) {
    val pendingResult = goAsync()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    scope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(WIDGET_LOG_TAG, "Widget broadcast work failed", e)
        } finally {
            pendingResult.finish()
        }
    }
}

class ComingNearWidgetReceiver : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        runWidgetAsync {
            ComingNearWidgetUpdater.refreshDistanceAndUpdate(context.applicationContext)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        runWidgetAsync {
            ComingNearWidgetUpdater.notifyStateChanged(context.applicationContext)
        }
    }
}

class ComingNearWidgetActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TOGGLE_TRACKING = "com.henry.comingnear.widget.ACTION_TOGGLE_TRACKING"
        const val ACTION_REFRESH_DISTANCE = "com.henry.comingnear.widget.ACTION_REFRESH_DISTANCE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_TRACKING -> runWidgetAsync {
                ComingNearWidgetUpdater.handleToggleTracking(context.applicationContext)
            }

            ACTION_REFRESH_DISTANCE -> runWidgetAsync {
                ComingNearWidgetUpdater.handleRefreshDistance(context.applicationContext)
            }
        }
    }
}

@OptIn(ExperimentalGlanceRemoteViewsApi::class)
object ComingNearWidgetUpdater {
    private val COMPACT_SIZE = DpSize(110.dp, 110.dp)
    private val EXPANDED_SIZE = DpSize(250.dp, 130.dp)
    private val glanceRemoteViews = GlanceRemoteViews()

    suspend fun notifyStateChanged(
        context: Context,
        distanceMeters: Double? = null,
        updateDistance: Boolean = false,
        refreshedFeedback: Boolean = false,
    ) {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        if (updateDistance) {
            appPreferences.saveLastKnownDistanceMeters(distanceMeters)
        }

        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, ComingNearWidgetReceiver::class.java),
        )
        if (appWidgetIds.isEmpty()) return

        val trackingEnabled = appPreferences.trackingEnabledFlow.first()
        val target = appPreferences.targetLocationFlow.first()
        val persistedDistance = if (target != null) {
            appPreferences.lastKnownDistanceMetersFlow.first()
        } else {
            null
        }

        val uiState = buildWidgetUiState(
            trackingEnabled = trackingEnabled,
            targetLocation = target,
            distanceMeters = persistedDistance,
            refreshedFeedback = refreshedFeedback,
        )

        val compactViews = glanceRemoteViews.compose(
            context = appContext,
            size = COMPACT_SIZE,
        ) {
            ComingNearWidgetContent(
                context = appContext,
                state = uiState,
                isExpanded = false,
            )
        }.remoteViews

        val expandedViews = glanceRemoteViews.compose(
            context = appContext,
            size = EXPANDED_SIZE,
        ) {
            ComingNearWidgetContent(
                context = appContext,
                state = uiState,
                isExpanded = true,
            )
        }.remoteViews

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val responsiveViews = RemoteViews(
                mapOf(
                    SizeF(110f, 110f) to compactViews,
                    SizeF(250f, 110f) to expandedViews,
                ),
            )
            appWidgetIds.forEach { appWidgetId ->
                appWidgetManager.updateAppWidget(appWidgetId, responsiveViews)
            }
        } else {
            appWidgetIds.forEach { appWidgetId ->
                val minWidthDp = appWidgetManager
                    .getAppWidgetOptions(appWidgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                val views = if (minWidthDp >= 220) expandedViews else compactViews
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }

    suspend fun refreshDistanceAndUpdate(
        context: Context,
        refreshedFeedback: Boolean = false,
    ): Double? {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        val target = appPreferences.targetLocationFlow.first()
        val freshDistanceMeters = if (target != null && hasForegroundLocationPermission(appContext)) {
            val location = getLastLocationOrNull(appContext)
            location?.let {
                DistanceUtils.calculateDistance(it.latitude, it.longitude, target.latitude, target.longitude)
            }
        } else {
            null
        }

        // Preserve previously persisted distance when target is set and permission is granted
        // if FusedLocationProvider temporarily returns a null cached location.
        val shouldPersistNewDistance = target == null ||
            !hasForegroundLocationPermission(appContext) ||
            freshDistanceMeters != null

        notifyStateChanged(
            context = appContext,
            distanceMeters = freshDistanceMeters,
            updateDistance = shouldPersistNewDistance,
            refreshedFeedback = refreshedFeedback,
        )
        return freshDistanceMeters
    }

    internal suspend fun handleToggleTracking(context: Context) {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        val geofenceManager = GeofenceManager(appContext)
        val currentlyTracking = appPreferences.trackingEnabledFlow.first()

        if (currentlyTracking) {
            val removed = geofenceManager.removeGeofence()
            if (removed.isSuccess) {
                appPreferences.setTrackingEnabled(false)
                LocationTrackingService.stop(appContext)
            } else {
                Log.e(WIDGET_LOG_TAG, "Failed to remove geofence from widget", removed.exceptionOrNull())
            }
            notifyStateChanged(appContext)
            return
        }

        val target = appPreferences.targetLocationFlow.first()
        val token = appPreferences.telegramBotTokenFlow.first()
        val chatId = appPreferences.telegramChatIdFlow.first()
        // Play Services Geofencing requires ACCESS_FINE_LOCATION (coarse alone is rejected).
        val hasPermissions = hasFineLocationPermission(appContext) &&
            hasBackgroundLocationPermission(appContext)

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
                Log.w(WIDGET_LOG_TAG, "Unable to start LocationTrackingService from widget", e)
            }
        }
        refreshDistanceAndUpdate(appContext)
    }

    internal suspend fun handleRefreshDistance(context: Context) {
        val appContext = context.applicationContext
        try {
            refreshDistanceAndUpdate(appContext, refreshedFeedback = true)
            delay(1_500L)
        } finally {
            withContext(NonCancellable) {
                notifyStateChanged(appContext, refreshedFeedback = false)
            }
        }
    }

    internal fun hasFineLocationPermission(context: Context): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    internal fun hasForegroundLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return hasFineLocationPermission(context) || coarse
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
                    Log.w(WIDGET_LOG_TAG, "Failed to read lastLocation for widget", e)
                    if (continuation.isActive) continuation.resume(null)
                }
                .addOnCanceledListener {
                    if (continuation.isActive) continuation.resume(null)
                }
        } catch (e: SecurityException) {
            Log.w(WIDGET_LOG_TAG, "Missing location permission for widget refresh", e)
            if (continuation.isActive) continuation.resume(null)
        }
    }
}
