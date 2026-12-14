package com.henry.comingnear.ui

import android.util.Log
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.R
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.domain.model.LocationPreset
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.geofence.LocationTrackingService
import com.henry.comingnear.geofence.syncTrackingAfterTargetChange
import com.henry.comingnear.ui.theme.ComingNearThemeDefaults
import com.henry.comingnear.ui.theme.MonoMediumTextStyle
import com.henry.comingnear.util.DistanceUtils
import com.henry.comingnear.widget.ComingNearWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DISTANCE_LOG_TAG = "ComingNearDistance"

private fun formatDistanceValue(distanceMeters: Double): String = if (distanceMeters >= 1_000) {
    "%.2f km".format(distanceMeters / 1_000)
} else {
    "%.0f m".format(distanceMeters)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    appPreferences: AppPreferences,
    geofenceManager: GeofenceManager,
    onNavigateToMap: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onRequestBackgroundLocationPermission: (onPermissionGranted: () -> Unit) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val trackingEnabled by appPreferences.trackingEnabledFlow.collectAsState(initial = false)
    val targetLocation by appPreferences.targetLocationFlow.collectAsState(initial = null)
    val locationPresets by appPreferences.locationPresetsFlow.collectAsState(initial = emptyList())
    val telegramBotToken by appPreferences.telegramBotTokenFlow.collectAsState(initial = "")
    val telegramChatId by appPreferences.telegramChatIdFlow.collectAsState(initial = "")

    val isTelegramConfigured = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()
    val isLocationConfigured = targetLocation != null

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var registrationLoading by remember { mutableStateOf(false) }
    var currentDistanceMeters by remember { mutableStateOf<Double?>(null) }
    var showCreatePresetDialog by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<LocationPreset?>(null) }
    var deletingPreset by remember { mutableStateOf<LocationPreset?>(null) }

    LaunchedEffect(targetLocation) {
        currentDistanceMeters = null
        val target = targetLocation ?: return@LaunchedEffect
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!hasLocationPermission) return@LaunchedEffect

        val client = LocationServices.getFusedLocationProviderClient(context)
        while (true) {
            client.lastLocation.addOnSuccessListener { location ->
                currentDistanceMeters = location?.let { currentLocation ->
                    DistanceUtils.calculateDistance(
                        currentLocation.latitude,
                        currentLocation.longitude,
                        target.latitude,
                        target.longitude,
                    ).also { distance ->
                        Log.d(
                            DISTANCE_LOG_TAG,
                            "Distance calculated: current=(%.6f, %.6f), target=(%.6f, %.6f), distance=%.1f m".format(
                                currentLocation.latitude,
                                currentLocation.longitude,
                                target.latitude,
                                target.longitude,
                                distance,
                            ),
                        )
                    }
                }
            }
            delay(30_000)
        }
    }

    LaunchedEffect(trackingEnabled, targetLocation) {
        val target = targetLocation
        if (trackingEnabled && target != null) {
            val hasLocationPermission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (hasLocationPermission) {
                LocationTrackingService.start(context, target.radiusMeters)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Coming Near",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.surface),
        ) {
            val minViewportHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minViewportHeight)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Romantic Proximity & Tracking Status Hero Card
                        TrackingStatusHeroCard(
                            trackingEnabled = trackingEnabled,
                            targetLocation = targetLocation,
                            currentDistanceMeters = currentDistanceMeters,
                        )

                        // Configuration Error warnings
                        if (!isTelegramConfigured || !isLocationConfigured) {
                            ConfigurationWarningCard(
                                isLocationConfigured = isLocationConfigured,
                                isTelegramConfigured = isTelegramConfigured,
                            )
                        }

                        // Target Location Info Card
                        TargetLocationCard(targetLocation = targetLocation)

                        // Saved Location & Distance Presets
                        LocationPresetsCard(
                            presets = locationPresets,
                            activeTarget = targetLocation,
                            isBusy = registrationLoading,
                            onSaveCurrentClick = { showCreatePresetDialog = true },
                            onApplyPreset = { preset ->
                                val currentTarget = targetLocation
                                if (currentTarget != null && preset.matches(currentTarget)) {
                                    Toast.makeText(
                                        context,
                                        "Đang sử dụng preset \"${preset.name}\"",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    return@LocationPresetsCard
                                }
                                errorMessage = null
                                registrationLoading = true
                                coroutineScope.launch {
                                    try {
                                        val applied = appPreferences.applyLocationPreset(preset.id)
                                        if (applied != null) {
                                            syncTrackingAfterTargetChange(
                                                context = context,
                                                appPreferences = appPreferences,
                                                geofenceManager = geofenceManager,
                                                target = applied,
                                            ).fold(
                                                onSuccess = {
                                                    Toast.makeText(
                                                        context,
                                                        "Đã chuyển sang preset \"${preset.name}\"",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                onFailure = { error ->
                                                    errorMessage = "Đã chuyển vị trí nhưng phải tắt theo dõi nền do lỗi Geofence: ${error.message}"
                                                },
                                            )
                                        }
                                    } finally {
                                        registrationLoading = false
                                    }
                                }
                            },
                            onEditPreset = { preset -> editingPreset = preset },
                            onDeletePreset = { preset -> deletingPreset = preset },
                        )

                        // Background Geofence Toggle Row
                        if (isLocationConfigured && isTelegramConfigured) {
                            BackgroundGeofenceToggleCard(
                                trackingEnabled = trackingEnabled,
                                registrationLoading = registrationLoading,
                                onCheckedChange = { enable ->
                                    errorMessage = null
                                    if (enable) {
                                        onRequestBackgroundLocationPermission {
                                            registrationLoading = true
                                            coroutineScope.launch {
                                                val target = targetLocation
                                                if (target != null) {
                                                    val result = geofenceManager.registerGeofence(target)
                                                    result.fold(
                                                        onSuccess = {
                                                            appPreferences.setTrackingEnabled(true)
                                                            LocationTrackingService.start(context, target.radiusMeters)
                                                            ComingNearWidgetUpdater.notifyStateChanged(
                                                                context = context,
                                                                distanceMeters = currentDistanceMeters,
                                                                updateDistance = currentDistanceMeters != null,
                                                            )
                                                        },
                                                        onFailure = { error ->
                                                            errorMessage = "Lỗi đăng ký Geofence: ${error.message}"
                                                        },
                                                    )
                                                }
                                                registrationLoading = false
                                            }
                                        }
                                    } else {
                                        registrationLoading = true
                                        coroutineScope.launch {
                                            val result = geofenceManager.removeGeofence()
                                            result.fold(
                                                onSuccess = {
                                                    appPreferences.setTrackingEnabled(false)
                                                    LocationTrackingService.stop(context)
                                                    ComingNearWidgetUpdater.notifyStateChanged(
                                                        context = context,
                                                        distanceMeters = currentDistanceMeters,
                                                        updateDistance = currentDistanceMeters != null,
                                                    )
                                                },
                                                onFailure = { error ->
                                                    errorMessage = "Lỗi gỡ bỏ Geofence: ${error.message}"
                                                },
                                            )
                                            registrationLoading = false
                                        }
                                    }
                                },
                            )
                        }

                        // Show error message if register fails
                        errorMessage?.let { error ->
                            Text(
                                text = error,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Navigation Action Stack
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onNavigateToMap,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isLocationConfigured) "Thay đổi vị trí đích" else "Chọn vị trí đích",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        FilledTonalButton(
                            onClick = onNavigateToSettings,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isTelegramConfigured) "Cấu hình Telegram" else "Cài đặt Telegram",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePresetDialog) {
        val currentTarget = targetLocation
        if (currentTarget != null) {
            PresetEditorDialog(
                title = "Lưu thành preset",
                initialName = "",
                initialRadiusMeters = currentTarget.radiusMeters,
                latitude = currentTarget.latitude,
                longitude = currentTarget.longitude,
                confirmLabel = "Lưu preset",
                onDismiss = { showCreatePresetDialog = false },
                onConfirm = { name, radiusMeters ->
                    showCreatePresetDialog = false
                    val radiusChanged = radiusMeters != currentTarget.radiusMeters
                    if (radiusChanged) {
                        errorMessage = null
                        registrationLoading = true
                    }
                    coroutineScope.launch {
                        try {
                            val targetToSave = currentTarget.copy(radiusMeters = radiusMeters)
                            appPreferences.addLocationPreset(name, targetToSave)
                            if (radiusChanged) {
                                appPreferences.saveTargetLocation(targetToSave)
                                val syncResult = syncTrackingAfterTargetChange(
                                    context = context,
                                    appPreferences = appPreferences,
                                    geofenceManager = geofenceManager,
                                    target = targetToSave,
                                )
                                if (syncResult.isFailure) {
                                    errorMessage = "Đã lưu preset nhưng phải tắt theo dõi nền do lỗi Geofence: ${syncResult.exceptionOrNull()?.message}"
                                    return@launch
                                }
                            }
                            Toast.makeText(context, "Đã lưu preset \"$name\"", Toast.LENGTH_SHORT).show()
                        } finally {
                            if (radiusChanged) {
                                registrationLoading = false
                            }
                        }
                    }
                },
            )
        } else {
            showCreatePresetDialog = false
        }
    }

    editingPreset?.let { preset ->
        PresetEditorDialog(
            title = "Sửa preset",
            initialName = preset.name,
            initialRadiusMeters = preset.radiusMeters,
            latitude = preset.latitude,
            longitude = preset.longitude,
            confirmLabel = "Cập nhật",
            onDismiss = { editingPreset = null },
            onConfirm = { name, radiusMeters ->
                editingPreset = null
                val shouldSyncActiveTarget =
                    targetLocation?.let { preset.matches(it) } == true && radiusMeters != preset.radiusMeters
                if (shouldSyncActiveTarget) {
                    errorMessage = null
                    registrationLoading = true
                }
                coroutineScope.launch {
                    try {
                        val updatedPreset = preset.copy(name = name, radiusMeters = radiusMeters)
                        appPreferences.updateLocationPreset(updatedPreset)
                        if (shouldSyncActiveTarget) {
                            val updatedTarget = updatedPreset.toTargetLocation()
                            appPreferences.saveTargetLocation(updatedTarget)
                            val syncResult = syncTrackingAfterTargetChange(
                                context = context,
                                appPreferences = appPreferences,
                                geofenceManager = geofenceManager,
                                target = updatedTarget,
                            )
                            if (syncResult.isFailure) {
                                errorMessage = "Đã cập nhật preset nhưng phải tắt theo dõi nền do lỗi Geofence: ${syncResult.exceptionOrNull()?.message}"
                                return@launch
                            }
                        }
                        Toast.makeText(context, "Đã cập nhật preset \"$name\"", Toast.LENGTH_SHORT).show()
                    } finally {
                        if (shouldSyncActiveTarget) {
                            registrationLoading = false
                        }
                    }
                }
            },
        )
    }

    deletingPreset?.let { preset ->
        DeletePresetConfirmDialog(
            preset = preset,
            onDismiss = { deletingPreset = null },
            onConfirm = {
                deletingPreset = null
                coroutineScope.launch {
                    appPreferences.deleteLocationPreset(preset.id)
                    Toast.makeText(context, "Đã xóa preset \"${preset.name}\"", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

@Composable
private fun TrackingStatusHeroCard(
    trackingEnabled: Boolean,
    targetLocation: TargetLocation?,
    currentDistanceMeters: Double?,
) {
    val extendedColors = ComingNearThemeDefaults.extendedColors
    val transitionSpec = tween<Color>(durationMillis = 120, easing = FastOutSlowInEasing)

    val pillContainerColor by animateColorAsState(
        targetValue = if (trackingEnabled) {
            extendedColors.successContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = transitionSpec,
        label = "statusPillContainer",
    )
    val pillContentColor by animateColorAsState(
        targetValue = if (trackingEnabled) {
            extendedColors.onSuccessContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = transitionSpec,
        label = "statusPillContent",
    )
    val dotColor by animateColorAsState(
        targetValue = if (trackingEnabled) {
            extendedColors.success
        } else {
            MaterialTheme.colorScheme.outline
        },
        animationSpec = transitionSpec,
        label = "statusDotColor",
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.couple_proximity_banner),
                    contentDescription = "Minh họa kết nối vị trí cặp đôi",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "TRẠNG THÁI THEO DÕI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillContainerColor)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = if (trackingEnabled) "Đang theo dõi" else "Đã tắt theo dõi",
                        style = MaterialTheme.typography.labelLarge,
                        color = pillContentColor,
                    )
                }

                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val distanceHeadline = when {
                        targetLocation == null -> "--"
                        currentDistanceMeters != null -> formatDistanceValue(currentDistanceMeters)
                        else -> "--"
                    }
                    val distanceSubtitle = when {
                        targetLocation == null -> "Chưa chọn vị trí đích"
                        currentDistanceMeters != null -> "Current distance · Vị trí của bạn gái"
                        else -> "Đang chờ vị trí · Vị trí của bạn gái"
                    }

                    Text(
                        text = distanceHeadline,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = distanceSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigurationWarningCard(
    isLocationConfigured: Boolean,
    isTelegramConfigured: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Cảnh báo",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Yêu cầu cấu hình trước khi kích hoạt:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (!isLocationConfigured) {
                Text(
                    text = "• Chọn vị trí đích trên bản đồ.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (!isTelegramConfigured) {
                Text(
                    text = "• Cài đặt token & chat ID của Bot Telegram.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun TargetLocationCard(targetLocation: TargetLocation?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Vị trí đích giám sát",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                targetLocation?.let { location ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Bán kính: ${location.radiusMeters.toInt()} mét",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (targetLocation != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CoordinateTile(
                        label = "Vĩ độ (Lat)",
                        value = "%.6f".format(targetLocation.latitude),
                        modifier = Modifier.weight(1f),
                    )
                    CoordinateTile(
                        label = "Kinh độ (Lng)",
                        value = "%.6f".format(targetLocation.longitude),
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Chưa có vị trí nào được lưu. Hãy bấm nút phía dưới để chọn vị trí.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoordinateTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoMediumTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BackgroundGeofenceToggleCard(
    trackingEnabled: Boolean,
    registrationLoading: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .toggleable(
                value = trackingEnabled,
                enabled = !registrationLoading,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Kích hoạt định vị nền",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Đăng ký geofence với hệ thống",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (registrationLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Switch(
                    checked = trackingEnabled,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}
