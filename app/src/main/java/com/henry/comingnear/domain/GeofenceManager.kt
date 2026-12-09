package com.henry.comingnear.domain

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.geofence.GeofenceBroadcastReceiver
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class GeofenceManager(private val context: Context) {

    private val geofencingClient: GeofencingClient = LocationServices.getGeofencingClient(context)

    companion object {
        private const val TAG = "GeofenceManager"
        const val GEOFENCE_ID = "girlfriend_location"
        private const val REQUEST_CODE = 1001
    }

    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        // Android 12 (API 31) and higher requires either FLAG_MUTABLE or FLAG_IMMUTABLE.
        // Geofencing PendingIntents MUST be MUTABLE because the system modifies the intent to add geofencing transition details.
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        PendingIntent.getBroadcast(context, REQUEST_CODE, intent, flags)
    }

    /**
     * Registers a geofence around the target location with configured radius.
     * Requires fine location permissions.
     */
    @SuppressLint("MissingPermission")
    suspend fun registerGeofence(location: TargetLocation): Result<Unit> = suspendCancellableCoroutine { continuation ->
        try {
            val geofence = Geofence.Builder()
                .setRequestId(GEOFENCE_ID)
                .setCircularRegion(
                    location.latitude,
                    location.longitude,
                    location.radiusMeters,
                )
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                .build()

            val request = GeofencingRequest.Builder()
                // Initial trigger ENTER sends a broadcast immediately if the user is already within the geofence on registration.
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofence(geofence)
                .build()

            geofencingClient.addGeofences(request, geofencePendingIntent).apply {
                addOnSuccessListener {
                    Log.d(TAG, "Geofence registered successfully: Lat=${location.latitude}, Lng=${location.longitude}, Rad=${location.radiusMeters}m")
                    if (continuation.isActive) {
                        continuation.resume(Result.success(Unit))
                    }
                }
                addOnFailureListener { e ->
                    Log.e(TAG, "Failed to register geofence", e)
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(e))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during geofence registration", e)
            if (continuation.isActive) {
                continuation.resume(Result.failure(e))
            }
        }
    }

    /**
     * Removes the registered geofence.
     */
    suspend fun removeGeofence(): Result<Unit> = suspendCancellableCoroutine { continuation ->
        try {
            geofencingClient.removeGeofences(geofencePendingIntent).apply {
                addOnSuccessListener {
                    Log.d(TAG, "Geofence removed successfully")
                    if (continuation.isActive) {
                        continuation.resume(Result.success(Unit))
                    }
                }
                addOnFailureListener { e ->
                    Log.e(TAG, "Failed to remove geofence", e)
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(e))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception during geofence removal", e)
            if (continuation.isActive) {
                continuation.resume(Result.failure(e))
            }
        }
    }
}
