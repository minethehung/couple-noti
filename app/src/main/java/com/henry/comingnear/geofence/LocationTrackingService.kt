package com.henry.comingnear.geofence

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.henry.comingnear.MainActivity
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.widget.ComingNearWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the app process alive and feeds lightweight
 * periodic location updates to FusedLocationProvider so Geofence transitions
 * are less likely to be delayed or put to sleep by the OS.
 */
class LocationTrackingService : Service() {

    companion object {
        private const val TAG = "LocationTrackingService"
        const val CHANNEL_ID = "location_tracking_channel"
        private const val CHANNEL_NAME = "Theo dõi vị trí nền"
        const val NOTIFICATION_ID = 2001

        const val ACTION_START = "com.henry.comingnear.action.START_LOCATION_TRACKING"
        const val ACTION_STOP = "com.henry.comingnear.action.STOP_LOCATION_TRACKING"
        const val EXTRA_RADIUS_METERS = "extra_radius_meters"

        private const val OPEN_APP_REQUEST_CODE = 2001
        private const val STOP_ACTION_REQUEST_CODE = 2002

        private const val LOCATION_UPDATE_INTERVAL_MS = 60_000L
        private const val LOCATION_MIN_UPDATE_INTERVAL_MS = 30_000L

        fun start(context: Context, radiusMeters: Float? = null) {
            val intent = Intent(context, LocationTrackingService::class.java).apply {
                action = ACTION_START
                if (radiusMeters != null && radiusMeters > 0f) {
                    putExtra(EXTRA_RADIUS_METERS, radiusMeters)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LocationTrackingService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var appPreferences: AppPreferences
    private lateinit var geofenceManager: GeofenceManager

    private var isLocationUpdatesActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            Log.d(TAG, "Background heartbeat location: (${location.latitude}, ${location.longitude})")
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        appPreferences = createAppPreferences(applicationContext)
        geofenceManager = GeofenceManager(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            handleStopAction()
            return START_NOT_STICKY
        }

        if (!hasLocationPermission()) {
            Log.w(TAG, "Location permission missing; stopping LocationTrackingService")
            stopSelf()
            return START_NOT_STICKY
        }

        val radiusMeters = intent?.getFloatExtra(EXTRA_RADIUS_METERS, -1f)?.takeIf { it > 0f }
        val notification = buildNotification(radiusMeters)

        try {
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (e: SecurityException) {
            Log.e(TAG, "Unable to start foreground location service due to missing permission", e)
            stopSelf()
            return START_NOT_STICKY
        }

        startLocationHeartbeat()

        // If the OS recreated the service after process death (intent == null) or radius wasn't provided,
        // sync state with persisted preferences.
        if (intent == null || radiusMeters == null) {
            syncWithPersistedState(reRegisterGeofence = intent == null)
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopLocationHeartbeat()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStopAction() {
        stopLocationHeartbeat()
        serviceScope.launch {
            try {
                geofenceManager.removeGeofence()
                appPreferences.setTrackingEnabled(false)
                ComingNearWidgetUpdater.notifyStateChanged(applicationContext)
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping tracking from notification action", e)
            } finally {
                ServiceCompat.stopForeground(
                    this@LocationTrackingService,
                    ServiceCompat.STOP_FOREGROUND_REMOVE,
                )
                stopSelf()
            }
        }
    }

    private fun syncWithPersistedState(reRegisterGeofence: Boolean) {
        serviceScope.launch {
            try {
                val trackingEnabled = appPreferences.trackingEnabledFlow.first()
                val target = appPreferences.targetLocationFlow.first()
                if (!trackingEnabled || target == null) {
                    ServiceCompat.stopForeground(
                        this@LocationTrackingService,
                        ServiceCompat.STOP_FOREGROUND_REMOVE,
                    )
                    stopSelf()
                    return@launch
                }

                if (reRegisterGeofence) {
                    geofenceManager.registerGeofence(target)
                }

                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, buildNotification(target.radiusMeters))
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing foreground service state", e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationHeartbeat() {
        if (isLocationUpdatesActive || !hasLocationPermission()) return

        val request = LocationRequest.Builder(
            Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            LOCATION_UPDATE_INTERVAL_MS,
        )
            .setMinUpdateIntervalMillis(LOCATION_MIN_UPDATE_INTERVAL_MS)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper(),
            )
            isLocationUpdatesActive = true
            Log.d(TAG, "Started foreground location heartbeat")
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to request location updates", e)
        }
    }

    private fun stopLocationHeartbeat() {
        if (!isLocationUpdatesActive) return
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isLocationUpdatesActive = false
        Log.d(TAG, "Stopped foreground location heartbeat")
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Giữ tiến trình theo dõi vị trí Geofence hoạt động ổn định trong nền"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    private fun buildNotification(radiusMeters: Float?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST_CODE,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, LocationTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_ACTION_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentText = if (radiusMeters != null && radiusMeters > 0f) {
            "Đang giám sát vùng bán kính ${radiusMeters.toInt()}m để gửi thông báo"
        } else {
            "Đang giám sát vị trí nền cho Geofence"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Coming Near đang theo dõi vị trí")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, "Tắt theo dõi", stopPendingIntent)
            .build()
    }
}
