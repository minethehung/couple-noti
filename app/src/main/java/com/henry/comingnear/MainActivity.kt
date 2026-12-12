package com.henry.comingnear

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.data.local.createAppPreferences
import com.henry.comingnear.domain.GeofenceManager
import com.henry.comingnear.ui.HomeScreen
import com.henry.comingnear.ui.MapPickerScreen
import com.henry.comingnear.ui.SettingsScreen
import com.henry.comingnear.ui.theme.ComingNearTheme
import org.maplibre.android.MapLibre

sealed interface Screen {
    data object Home : Screen
    data object MapPicker : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {

    private lateinit var appPreferences: AppPreferences
    private lateinit var geofenceManager: GeofenceManager

    // Permission callbacks
    private var onBackgroundPermissionGrantedCallback: (() -> Unit)? = null

    // Launchers for requesting permissions
    private val requestForegroundPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            Toast.makeText(this, "Đã cấp quyền định vị phía trước", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Quyền định vị bị từ chối. Bản đồ sẽ không thể tự động căn chỉnh vị trí hiện tại.", Toast.LENGTH_LONG).show()
        }
    }

    private val requestBackgroundLocationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            Toast.makeText(this, "Đã cấp quyền định vị chạy nền", Toast.LENGTH_SHORT).show()
            onBackgroundPermissionGrantedCallback?.invoke()
        } else {
            Toast.makeText(this, "Tính năng geofence yêu cầu quyền định vị nền để hoạt động.", Toast.LENGTH_LONG).show()
        }
        onBackgroundPermissionGrantedCallback = null
    }

    private val requestNotificationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(this, "Hãy bật thông báo để nhận các cảnh báo từ ứng dụng.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MapLibre must be initialized before a MapView is created. The no-argument
        // initializer deliberately uses no API key; the picker supplies its own style URL.
        MapLibre.getInstance(applicationContext)

        appPreferences = createAppPreferences(applicationContext)
        geofenceManager = GeofenceManager(applicationContext)

        enableEdgeToEdge()

        // Request foreground location and notifications automatically at startup if not granted
        checkAndRequestStartupPermissions()

        setContent {
            ComingNearTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
                    var showBackgroundPermissionDialog by remember { mutableStateOf(false) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        when (currentScreen) {
                            Screen.Home -> {
                                HomeScreen(
                                    appPreferences = appPreferences,
                                    geofenceManager = geofenceManager,
                                    onNavigateToMap = { currentScreen = Screen.MapPicker },
                                    onNavigateToSettings = { currentScreen = Screen.Settings },
                                    onRequestBackgroundLocationPermission = { callback ->
                                        if (hasBackgroundLocationPermission()) {
                                            callback()
                                        } else {
                                            onBackgroundPermissionGrantedCallback = callback
                                            showBackgroundPermissionDialog = true
                                        }
                                    },
                                )
                            }

                            Screen.MapPicker -> {
                                MapPickerScreen(
                                    appPreferences = appPreferences,
                                    geofenceManager = geofenceManager,
                                    onLocationSaved = {
                                        Toast.makeText(this@MainActivity, "Vị trí đã được lưu", Toast.LENGTH_SHORT).show()
                                        currentScreen = Screen.Home
                                    },
                                    onBackClick = { currentScreen = Screen.Home },
                                )
                            }

                            Screen.Settings -> {
                                SettingsScreen(
                                    appPreferences = appPreferences,
                                    onBackClick = { currentScreen = Screen.Home },
                                )
                            }
                        }

                        // Background Location Explanation Dialog
                        if (showBackgroundPermissionDialog) {
                            AlertDialog(
                                onDismissRequest = {
                                    showBackgroundPermissionDialog = false
                                    onBackgroundPermissionGrantedCallback = null
                                },
                                title = {
                                    Text(
                                        text = "Yêu cầu quyền Định vị chạy nền",
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Để ứng dụng 'Coming Near' phát hiện bạn đi vào vùng bán kính mà không cần mở ứng dụng, hệ thống Android yêu cầu bạn cấp quyền truy cập định vị 'Luôn cho phép' (Allow all the time).",
                                            fontSize = 14.sp,
                                        )
                                        Text(
                                            text = "Chúng tôi hoàn toàn không gửi dữ liệu định vị đi bất kỳ máy chủ nào. Vị trí chỉ được so sánh cục bộ để gửi tin nhắn Telegram trực tiếp từ điện thoại.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showBackgroundPermissionDialog = false
                                            triggerBackgroundLocationRequest()
                                        },
                                    ) {
                                        Text("Tiếp tục")
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            showBackgroundPermissionDialog = false
                                            onBackgroundPermissionGrantedCallback = null
                                        },
                                    ) {
                                        Text("Hủy bỏ")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkAndRequestStartupPermissions() {
        // Request foreground location
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestForegroundPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }

        // Request notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun hasBackgroundLocationPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    private fun triggerBackgroundLocationRequest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Check if foreground is granted first, because Android Q+ requires foreground permission to be granted
            // before or alongside requesting background location.
            val hasForeground = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

            if (hasForeground) {
                requestBackgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            } else {
                Toast.makeText(this, "Vui lòng cấp quyền định vị phía trước trước khi cấp quyền chạy nền.", Toast.LENGTH_LONG).show()
                checkAndRequestStartupPermissions()
            }
        } else {
            onBackgroundPermissionGrantedCallback?.invoke()
            onBackgroundPermissionGrantedCallback = null
        }
    }
}
