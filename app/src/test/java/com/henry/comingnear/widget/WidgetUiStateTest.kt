package com.henry.comingnear.widget

import com.henry.comingnear.domain.model.TargetLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetUiStateTest {

    @Test
    fun `formatWidgetDistance formats meters under 1000`() {
        assertEquals("320 m", formatWidgetDistance(320.4))
        assertEquals("0 m", formatWidgetDistance(0.0))
    }

    @Test
    fun `formatWidgetDistance formats kilometers at or above 1000`() {
        assertEquals("1.0 km", formatWidgetDistance(1000.0))
        assertEquals("1.2 km", formatWidgetDistance(1240.0))
    }

    @Test
    fun `formatWidgetDistance returns placeholder when null or negative`() {
        assertEquals("--", formatWidgetDistance(null))
        assertEquals("--", formatWidgetDistance(-1.0))
    }

    @Test
    fun `buildWidgetUiState when tracking active with target and distance`() {
        val target = TargetLocation(latitude = 10.7769, longitude = 106.7009, radiusMeters = 200f)
        val state = buildWidgetUiState(
            trackingEnabled = true,
            targetLocation = target,
            distanceMeters = 320.0,
            refreshedFeedback = false,
        )

        assertEquals("320 m", state.distanceText)
        assertEquals("Cách bạn gái · Bán kính 200 m", state.subtitleText)
        assertEquals("Đang theo dõi", state.statusPillText)
        assertEquals("Đang bật", state.compactStatusText)
        assertEquals("Tạm dừng", state.toggleButtonText)
        assertEquals("Làm mới", state.refreshButtonText)
        assertTrue(state.isTracking)
        assertTrue(state.hasTarget)
    }

    @Test
    fun `buildWidgetUiState when tracking paused`() {
        val target = TargetLocation(latitude = 10.7769, longitude = 106.7009, radiusMeters = 500f)
        val state = buildWidgetUiState(
            trackingEnabled = false,
            targetLocation = target,
            distanceMeters = 1250.0,
            refreshedFeedback = true,
        )

        assertEquals("1.3 km", state.distanceText)
        assertEquals("Cách bạn gái · Bán kính 500 m", state.subtitleText)
        assertEquals("Đã tắt theo dõi", state.statusPillText)
        assertEquals("Đã tắt", state.compactStatusText)
        assertEquals("Tiếp tục", state.toggleButtonText)
        assertEquals("Đã cập nhật", state.refreshButtonText)
        assertFalse(state.isTracking)
        assertTrue(state.hasTarget)
    }

    @Test
    fun `buildWidgetUiState when target missing hides distance`() {
        val state = buildWidgetUiState(
            trackingEnabled = false,
            targetLocation = null,
            distanceMeters = 320.0,
            refreshedFeedback = false,
        )

        assertEquals("--", state.distanceText)
        assertEquals("Chưa đặt vị trí", state.subtitleText)
        assertFalse(state.hasTarget)
    }
}
