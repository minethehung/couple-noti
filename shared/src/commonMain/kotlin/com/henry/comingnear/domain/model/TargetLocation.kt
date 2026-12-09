package com.henry.comingnear.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TargetLocation(
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float,
)
