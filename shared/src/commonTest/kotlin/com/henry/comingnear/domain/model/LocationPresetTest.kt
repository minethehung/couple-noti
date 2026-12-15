package com.henry.comingnear.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocationPresetTest {

    @Test
    fun toTargetLocation_copiesCoordinatesAndRadius() {
        val preset = LocationPreset(
            id = "preset_1",
            name = "Nhà bạn gái",
            latitude = 10.7769,
            longitude = 106.7009,
            radiusMeters = 350f,
        )

        assertEquals(
            TargetLocation(latitude = 10.7769, longitude = 106.7009, radiusMeters = 350f),
            preset.toTargetLocation(),
        )
    }

    @Test
    fun matches_returnsTrueWithinEpsilonAndFalseWhenDifferent() {
        val preset = LocationPreset(
            id = "preset_1",
            name = "Công ty",
            latitude = 10.776900,
            longitude = 106.700900,
            radiusMeters = 500f,
        )

        assertTrue(preset.matches(TargetLocation(10.776900, 106.700900, 500f)))
        assertTrue(preset.matches(TargetLocation(10.7769004, 106.7009004, 500.2f)))
        assertFalse(preset.matches(TargetLocation(10.777000, 106.700900, 500f)))
        assertFalse(preset.matches(TargetLocation(10.776900, 106.700900, 300f)))
    }
}
