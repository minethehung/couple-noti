package com.henry.comingnear.util

import kotlin.math.*

object DistanceUtils {
    /**
     * Calculates the distance in meters between two latitude/longitude points using the Haversine formula.
     * This pure Kotlin implementation allows for easy testing without relying on the Android framework's Location class.
     */
    fun calculateDistance(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val earthRadius = 6371000.0 // meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lon2 - lon1)
        
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLng / 2).pow(2.0)
        
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return earthRadius * c
    }
}
