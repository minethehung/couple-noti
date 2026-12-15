package com.henry.comingnear.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

@Serializable
data class LocationPreset(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float,
) {
    fun toTargetLocation(): TargetLocation = TargetLocation(
        latitude = latitude,
        longitude = longitude,
        radiusMeters = radiusMeters,
    )

    fun matches(target: TargetLocation): Boolean = abs(latitude - target.latitude) < COORDINATE_EPSILON &&
        abs(longitude - target.longitude) < COORDINATE_EPSILON &&
        abs(radiusMeters - target.radiusMeters) < RADIUS_EPSILON

    companion object {
        const val MAX_NAME_LENGTH = 40
        private const val COORDINATE_EPSILON = 1e-6
        private const val RADIUS_EPSILON = 0.5f
    }
}
