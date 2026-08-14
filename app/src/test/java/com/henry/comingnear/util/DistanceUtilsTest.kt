package com.henry.comingnear.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceUtilsTest {

    @Test
    fun calculateDistance_sameCoordinates_returnsZero() {
        val lat = 10.762622
        val lng = 106.660172
        
        val distance = DistanceUtils.calculateDistance(lat, lng, lat, lng)
        assertEquals(0.0, distance, 0.001)
    }

    @Test
    fun calculateDistance_knownPoints_returnsApproximateDistance() {
        // District 1 HCMC (approx 10.776, 106.701) to District 3 HCMC (approx 10.781, 106.683)
        // Expected distance: ~2.04 km (2040 meters)
        val lat1 = 10.776
        val lng1 = 106.701
        val lat2 = 10.781
        val lng2 = 106.683
        
        val distance = DistanceUtils.calculateDistance(lat1, lng1, lat2, lng2)
        
        // Assert distance is within 50 meters tolerance
        assertEquals(2040.0, distance, 50.0)
    }
}
