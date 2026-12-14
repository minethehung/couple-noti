package com.henry.comingnear.ui

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.domain.model.LocationPreset
import com.henry.comingnear.domain.model.TargetLocation
import com.henry.comingnear.geofence.syncTrackingAfterTargetChange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.cos
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPickerScreen(
    appPreferences: AppPreferences,
    geofenceManager: GeofenceManager,
    onLocationSaved: () -> Unit,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultCenter = LatLng(10.762622, 106.660172)
    var initialCenter by remember { mutableStateOf<LatLng?>(null) }
    var selectedCenter by remember { mutableStateOf(defaultCenter) }
    var radiusInput by remember { mutableStateOf("500") }
    var saveAsPreset by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    val parsedRadius = radiusInput.toFloatOrNull()
    val isRadiusValid = parsedRadius != null && parsedRadius > 0f
    val isPresetNameValid = !saveAsPreset || presetNameInput.trim().isNotEmpty()
    val canSave = isRadiusValid && isPresetNameValid && !isSaving
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var zoom by remember { mutableStateOf(15.0) }
    val mapView = remember { MapView(context) }

    LaunchedEffect(Unit) {
        appPreferences.targetLocationFlow.first()?.let { saved ->
            initialCenter = LatLng(saved.latitude, saved.longitude)
            radiusInput = saved.radiusMeters.toInt().toString()
        } ?: run { initialCenter = defaultCenter }
    }

    if (initialCenter == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Choose target location", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            )
        },
    ) { paddingValues ->
        Box(Modifier.fillMaxSize().padding(paddingValues)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    mapView.also { createdMapView ->
                        createdMapView.onCreate(null)
                        createdMapView.getMapAsync { readyMap ->
                            map = readyMap
                            readyMap.setStyle(Style.Builder().fromUri(MapConfig.STYLE_URL)) {
                                readyMap.cameraPosition = CameraPosition.Builder()
                                    .target(initialCenter)
                                    .zoom(15.0)
                                    .build()
                                readyMap.addOnCameraMoveListener {
                                    readyMap.cameraPosition.target?.let { selectedCenter = it }
                                    zoom = readyMap.cameraPosition.zoom
                                }
                            }
                        }
                    }
                },
            )

            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, mapView) {
                val observer = object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) = mapView.onStart()
                    override fun onStop(owner: LifecycleOwner) = mapView.onStop()
                    override fun onDestroy(owner: LifecycleOwner) = mapView.onDestroy()
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    map = null
                }
            }

            // The map center stays fixed on screen, so this overlay is geographically centered
            // on the same coordinate saved to DataStore. Its size is recalculated from zoom.
            val circleColor = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) {
                val previewRadius = parsedRadius?.takeIf { it > 0f } ?: return@Canvas
                val metersPerPixel = 156543.03392 * cos(Math.toRadians(selectedCenter.latitude)) / 2.0.pow(zoom)
                val radiusPx = (previewRadius / metersPerPixel).toFloat()
                drawCircle(
                    color = circleColor.copy(alpha = 0.2f),
                    radius = radiusPx,
                    center = center,
                )
                drawCircle(
                    color = circleColor,
                    radius = radiusPx,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                )
            }

            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Selected map center",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).offset(y = (-20).dp).size(40.dp),
            )

            FilledTonalIconButton(
                onClick = {
                    val fineGranted = ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val coarseGranted = ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (fineGranted || coarseGranted) {
                        LocationServices.getFusedLocationProviderClient(context).lastLocation
                            .addOnSuccessListener { location ->
                                location ?: return@addOnSuccessListener
                                map?.animateCamera(
                                    org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                                        LatLng(location.latitude, location.longitude),
                                        15.0,
                                    ),
                                )
                            }
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
            }

            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Latitude: %.6f".format(selectedCenter.latitude), fontWeight = FontWeight.Bold)
                    Text("Longitude: %.6f".format(selectedCenter.longitude), fontWeight = FontWeight.Bold)

                    OutlinedTextField(
                        value = radiusInput,
                        onValueChange = { input ->
                            radiusInput = input.filter(Char::isDigit).take(6)
                        },
                        enabled = !isSaving,
                        label = { Text("Bán kính thông báo (mét)") },
                        placeholder = { Text("Ví dụ: 200") },
                        suffix = { Text("m") },
                        isError = !isRadiusValid,
                        supportingText = {
                            if (!isRadiusValid) {
                                Text("Vui lòng nhập khoảng cách lớn hơn 0")
                            } else {
                                Text("Nhập khoảng cách tùy ý (khuyến nghị từ 100m trở lên)")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = if (saveAsPreset) ImeAction.Next else ImeAction.Done,
                        ),
                        singleLine = true,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = saveAsPreset,
                                enabled = !isSaving,
                                role = Role.Checkbox,
                                onValueChange = { saveAsPreset = it },
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = saveAsPreset,
                            onCheckedChange = null,
                            enabled = !isSaving,
                        )
                        Text(
                            text = "Lưu thành preset để chọn nhanh lần sau",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    AnimatedVisibility(visible = saveAsPreset) {
                        OutlinedTextField(
                            value = presetNameInput,
                            onValueChange = { input ->
                                presetNameInput = input.take(LocationPreset.MAX_NAME_LENGTH)
                            },
                            enabled = !isSaving,
                            label = { Text("Tên preset") },
                            placeholder = { Text("VD: Nhà bạn gái, Công ty...") },
                            isError = saveAsPreset && presetNameInput.trim().isEmpty() && presetNameInput.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            singleLine = true,
                        )
                    }

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            val validRadius = parsedRadius ?: return@Button
                            if (validRadius <= 0f) return@Button
                            val target = TargetLocation(selectedCenter.latitude, selectedCenter.longitude, validRadius)
                            isSaving = true
                            scope.launch {
                                try {
                                    appPreferences.saveTargetLocation(target)
                                    if (saveAsPreset) {
                                        appPreferences.addLocationPreset(presetNameInput, target)
                                    }
                                    syncTrackingAfterTargetChange(
                                        context = context,
                                        appPreferences = appPreferences,
                                        geofenceManager = geofenceManager,
                                        target = target,
                                    ).fold(
                                        onSuccess = {
                                            onLocationSaved()
                                        },
                                        onFailure = { error ->
                                            Toast.makeText(
                                                context,
                                                "Đã lưu vị trí nhưng tắt theo dõi nền do lỗi Geofence: ${error.message}",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                            onBackClick()
                                        },
                                    )
                                } finally {
                                    isSaving = false
                                }
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Choose this location", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
