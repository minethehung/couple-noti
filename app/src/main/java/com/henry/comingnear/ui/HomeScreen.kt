package com.henry.comingnear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.util.DistanceUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DISTANCE_LOG_TAG = "ComingNearDistance"

private fun formatDistance(distanceMeters: Double): String =
    if (distanceMeters >= 1_000) {
        "Current distance: %.2f km".format(distanceMeters / 1_000)
    } else {
        "Current distance: %.0f m".format(distanceMeters)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    appPreferences: AppPreferences,
    geofenceManager: GeofenceManager,
    onNavigateToMap: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onRequestBackgroundLocationPermission: (onPermissionGranted: () -> Unit) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val trackingEnabled by appPreferences.trackingEnabledFlow.collectAsState(initial = false)
    val targetLocation by appPreferences.targetLocationFlow.collectAsState(initial = null)
    val telegramBotToken by appPreferences.telegramBotTokenFlow.collectAsState(initial = "")
    val telegramChatId by appPreferences.telegramChatIdFlow.collectAsState(initial = "")

    val isTelegramConfigured = telegramBotToken.isNotBlank() && telegramChatId.isNotBlank()
    val isLocationConfigured = targetLocation != null

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var registrationLoading by remember { mutableStateOf(false) }
    var currentDistanceMeters by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(targetLocation) {
        currentDistanceMeters = null
        val target = targetLocation ?: return@LaunchedEffect
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_COARSE_LOCATION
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
                        target.longitude
                    ).also { distance ->
                        Log.d(
                            DISTANCE_LOG_TAG,
                            "Distance calculated: current=(%.6f, %.6f), target=(%.6f, %.6f), distance=%.1f m".format(
                                currentLocation.latitude,
                                currentLocation.longitude,
                                target.latitude,
                                target.longitude,
                                distance
                            )
                        )
                    }
                }
            }
            delay(30_000)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Coming Near ❤️", fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Tracking Status Display
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (trackingEnabled) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TRẠNG THÁI THEO DÕI",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.outline,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (trackingEnabled) Color(0xFF4CAF50) else Color(0xFF9E9E9E)
                                    )
                            )
                            Text(
                                text = if (trackingEnabled) "Đang theo dõi 🟢" else "Đã tắt theo dõi ⚪",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = if (trackingEnabled) Color(0xFF2E7D32) else Color(0xFF616161)
                            )
                        }
                    }
                }

                // Configuration Error warnings
                if (!isTelegramConfigured || !isLocationConfigured) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Cảnh báo",
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Yêu cầu cấu hình trước khi kích hoạt:",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (!isLocationConfigured) {
                                Text(
                                    text = "• Chọn vị trí đích trên bản đồ.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (!isTelegramConfigured) {
                                Text(
                                    text = "• Cài đặt token & chat ID của Bot Telegram.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // Target Location info card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "📍 Vị trí đích giám sát",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider()

                        targetLocation?.let { location ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = currentDistanceMeters?.let(::formatDistance) ?: "Current distance: waiting for location...",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "Vị trí của bạn gái:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Text(
                                    text = String.format("Vĩ độ (Lat): %.6f", location.latitude),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = String.format("Kinh độ (Lng): %.6f", location.longitude),
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Bán kính: ${location.radiusMeters.toInt()} mét",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        } ?: Text(
                            text = "Chưa có vị trí nào được lưu. Hãy bấm nút phía dưới để chọn vị trí.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        )
                    }
                }

                // Switch/Toggle button
                if (isLocationConfigured && isTelegramConfigured) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Kích hoạt định vị nền",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Đăng ký geofence với hệ thống",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }

                        if (registrationLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        } else {
                            Switch(
                                checked = trackingEnabled,
                                onCheckedChange = { enable ->
                                    registrationLoading = true
                                    errorMessage = null
                                    if (enable) {
                                        onRequestBackgroundLocationPermission {
                                            coroutineScope.launch {
                                                val target = targetLocation!!
                                                val result = geofenceManager.registerGeofence(target)
                                                result.fold(
                                                    onSuccess = {
                                                        appPreferences.setTrackingEnabled(true)
                                                    },
                                                    onFailure = { error ->
                                                        errorMessage = "Lỗi đăng ký Geofence: ${error.message}"
                                                    }
                                                )
                                                registrationLoading = false
                                            }
                                        }
                                    } else {
                                        coroutineScope.launch {
                                            val result = geofenceManager.removeGeofence()
                                            result.fold(
                                                onSuccess = {
                                                    appPreferences.setTrackingEnabled(false)
                                                },
                                                onFailure = { error ->
                                                    errorMessage = "Lỗi gỡ bỏ Geofence: ${error.message}"
                                                }
                                            )
                                            registrationLoading = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                // Show error message if register fails
                errorMessage?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Navigation Options
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onNavigateToMap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Default.LocationOn, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isLocationConfigured) "Thay đổi vị trí đích" else "Chọn vị trí đích",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FilledTonalButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTelegramConfigured) "Cấu hình Telegram" else "Cài đặt Telegram",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
