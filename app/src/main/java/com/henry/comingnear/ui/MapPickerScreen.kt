package com.henry.comingnear.ui

import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.location.LocationServices
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.domain.model.TargetLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import kotlin.math.cos
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPickerScreen(
    appPreferences: AppPreferences,
    onLocationSaved: () -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultCenter = LatLng(10.762622, 106.660172)
    var initialCenter by remember { mutableStateOf<LatLng?>(null) }
    var selectedCenter by remember { mutableStateOf(defaultCenter) }
    var selectedRadius by remember { mutableFloatStateOf(500f) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var zoom by remember { mutableStateOf(15.0) }
    val mapView = remember { MapView(context) }

    LaunchedEffect(Unit) {
        appPreferences.targetLocationFlow.first()?.let { saved ->
            initialCenter = LatLng(saved.latitude, saved.longitude)
            selectedRadius = saved.radiusMeters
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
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
                }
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
            Canvas(Modifier.fillMaxSize()) {
                val metersPerPixel = 156543.03392 * cos(Math.toRadians(selectedCenter.latitude)) / 2.0.pow(zoom)
                val radiusPx = (selectedRadius / metersPerPixel).toFloat()
                drawCircle(
                    color = Color(0x332196F3),
                    radius = radiusPx,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF1976D2),
                    radius = radiusPx,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                )
            }

            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Selected map center",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).offset(y = (-20).dp).size(40.dp)
            )

            FilledTonalIconButton(
                onClick = {
                    val fineGranted = ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.ACCESS_FINE_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val coarseGranted = ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (fineGranted || coarseGranted) {
                        LocationServices.getFusedLocationProviderClient(context).lastLocation
                            .addOnSuccessListener { location ->
                                location ?: return@addOnSuccessListener
                                map?.animateCamera(
                                    org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                                        LatLng(location.latitude, location.longitude), 15.0
                                    )
                                )
                            }
                    }
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "Center on my location")
            }

            Card(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Latitude: %.6f".format(selectedCenter.latitude), fontWeight = FontWeight.Bold)
                    Text("Longitude: %.6f".format(selectedCenter.longitude), fontWeight = FontWeight.Bold)
                    Text("Radius: ${selectedRadius.toInt()} m", fontWeight = FontWeight.ExtraBold)

                    val options = listOf(100f, 200f, 300f, 500f, 1000f)
                    val sliderValue = options.indexOf(selectedRadius).coerceAtLeast(0).toFloat()
                    Slider(
                        value = sliderValue,
                        onValueChange = {
                            selectedRadius = options[it.toInt().coerceIn(0, options.lastIndex)]
                        },
                        valueRange = 0f..options.lastIndex.toFloat(),
                        steps = options.size - 2
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        options.forEach { Text("${it.toInt()}m", fontSize = 11.sp) }
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                appPreferences.saveTargetLocation(
                                    TargetLocation(selectedCenter.latitude, selectedCenter.longitude, selectedRadius)
                                )
                                onLocationSaved()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Choose this location", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
