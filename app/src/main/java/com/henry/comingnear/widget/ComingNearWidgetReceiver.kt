package com.henry.comingnear.widget

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class ComingNearWidgetReceiver : AppWidgetProvider() {

    companion object {
        private const val TAG = "ComingNearWidget"
        const val ACTION_TOGGLE_TRACKING = "com.henry.comingnear.widget.ACTION_TOGGLE_TRACKING"
        const val ACTION_REFRESH_DISTANCE = "com.henry.comingnear.widget.ACTION_REFRESH_DISTANCE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_TRACKING -> runAsync(context) {
                ComingNearWidgetUpdater.handleToggleTracking(context.applicationContext)
            }

            ACTION_REFRESH_DISTANCE -> runAsync(context) {
                ComingNearWidgetUpdater.handleRefreshDistance(context.applicationContext)
            }

            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        runAsync(context) {
            ComingNearWidgetUpdater.refreshDistanceAndUpdate(context.applicationContext)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        runAsync(context) {
            ComingNearWidgetUpdater.notifyStateChanged(context.applicationContext)
        }
    }

    private fun runAsync(context: Context, block: suspend () -> Unit) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Widget action failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

@OptIn(ExperimentalGlanceRemoteViewsApi::class)
object ComingNearWidgetUpdater {
    private const val TAG = "ComingNearWidget"
    private val COMPACT_SIZE = DpSize(110.dp, 110.dp)
    private val EXPANDED_SIZE = DpSize(250.dp, 110.dp)
    private val glanceRemoteViews = GlanceRemoteViews()

    @Volatile
    private var cachedDistanceMeters: Double? = null

    suspend fun notifyStateChanged(
        context: Context,
        distanceMeters: Double? = null,
        updateDistance: Boolean = false,
        refreshedFeedback: Boolean = false,
    ) {
        val appContext = context.applicationContext
        if (updateDistance) {
            cachedDistanceMeters = distanceMeters?.takeIf { it >= 0.0 }
        }

        val appWidgetManager = AppWidgetManager.getInstance(appContext)
        val appWidgetIds = appWidgetManager.getAppWidgetIds(
            ComponentName(appContext, ComingNearWidgetReceiver::class.java),
        )
        if (appWidgetIds.isEmpty()) return

        val appPreferences = createAppPreferences(appContext)
        val trackingEnabled = appPreferences.trackingEnabledFlow.first()
        val target = appPreferences.targetLocationFlow.first()
        if (target == null) {
            cachedDistanceMeters = null
        }

        val uiState = buildWidgetUiState(
            trackingEnabled = trackingEnabled,
            targetLocation = target,
            distanceMeters = cachedDistanceMeters,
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
            refreshedFeedback = refreshedFeedback,
        )
        return distanceMeters
    }

    internal suspend fun handleToggleTracking(context: Context) {
        val appContext = context.applicationContext
        val appPreferences = createAppPreferences(appContext)
        val geofenceManager = GeofenceManager(appContext)
        val currentlyTracking = appPreferences.trackingEnabledFlow.first()

        if (currentlyTracking) {
            appPreferences.setTrackingEnabled(false)
            notifyStateChanged(appContext)
            LocationTrackingService.stop(appContext)
            geofenceManager.removeGeofence()
            return
        }

        val target = appPreferences.targetLocationFlow.first()
        val token = appPreferences.telegramBotTokenFlow.first()
        val chatId = appPreferences.telegramChatIdFlow.first()
        val hasPermissions = hasForegroundLocationPermission(appContext) &&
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
                Log.w(TAG, "Unable to start LocationTrackingService from widget", e)
            }
        }
        refreshDistanceAndUpdate(appContext)
    }

    internal suspend fun handleRefreshDistance(context: Context) {
        val appContext = context.applicationContext
        refreshDistanceAndUpdate(appContext, refreshedFeedback = true)
        delay(1_500L)
        notifyStateChanged(appContext, refreshedFeedback = false)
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
