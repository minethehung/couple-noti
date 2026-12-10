package com.henry.comingnear.widget

import com.henry.comingnear.domain.model.TargetLocation
import java.util.Locale

data class WidgetUiState(
    val distanceText: String,
    val subtitleText: String,
    val statusPillText: String,
    val compactStatusText: String,
    val toggleButtonText: String,
    val refreshButtonText: String,
    val isTracking: Boolean,
    val hasTarget: Boolean,
)

fun formatWidgetDistance(distanceMeters: Double?): String = when {
    distanceMeters == null || distanceMeters < 0.0 -> "--"
    distanceMeters >= 1_000.0 -> String.format(Locale.US, "%.1f km", distanceMeters / 1_000.0)
    else -> String.format(Locale.US, "%.0f m", distanceMeters)
}

fun buildWidgetUiState(
    trackingEnabled: Boolean,
    targetLocation: TargetLocation?,
    distanceMeters: Double?,
    refreshedFeedback: Boolean,
): WidgetUiState {
    val hasTarget = targetLocation != null
    return WidgetUiState(
        distanceText = if (hasTarget) formatWidgetDistance(distanceMeters) else "--",
        subtitleText = if (targetLocation != null) {
            "Cách bạn gái · Bán kính ${targetLocation.radiusMeters.toInt()} m"
        } else {
            "Chưa đặt vị trí"
        },
        statusPillText = if (trackingEnabled) "Đang theo dõi" else "Đã tắt theo dõi",
        compactStatusText = if (trackingEnabled) "Đang bật" else "Đã tắt",
        toggleButtonText = if (trackingEnabled) "Tạm dừng" else "Tiếp tục",
        refreshButtonText = if (refreshedFeedback) "Đã cập nhật" else "Làm mới",
        isTracking = trackingEnabled,
        hasTarget = hasTarget,
    )
}
