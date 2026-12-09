package com.henry.comingnear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.henry.comingnear.data.local.AppPreferences
import com.henry.comingnear.data.telegram.createTelegramApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appPreferences: AppPreferences,
    onBackClick: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    var token by remember { mutableStateOf("") }
    var chatId by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var cooldownMinutes by remember { mutableStateOf("") }

    // Load initial values from AppPreferences
    LaunchedEffect(Unit) {
        token = appPreferences.telegramBotTokenFlow.first()
        chatId = appPreferences.telegramChatIdFlow.first()
        message = appPreferences.notificationMessageFlow.first()
        cooldownMinutes = appPreferences.cooldownMinutesFlow.first().toString()
    }

    // States for Telegram Test operation
    var testResult by remember { mutableStateOf<Result<Unit>?>(null) }
    var testLoading by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cài đặt Telegram", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                            MaterialTheme.colorScheme.surface,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Info Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Hướng dẫn",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Nhập thông tin Bot Telegram để gửi tin nhắn thông báo khi bạn tới gần vị trí đích.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }

                // Token Input
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Telegram Bot Token") },
                    placeholder = { Text("Nhập bot token từ BotFather...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                    ),
                    singleLine = true,
                )

                OutlinedTextField(
                    value = cooldownMinutes,
                    onValueChange = { cooldownMinutes = it.filter(Char::isDigit) },
                    label = { Text("Notification interval (minutes)") },
                    supportingText = { Text("Minimum 1 minute; resets when the target location changes.") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    singleLine = true,
                )

                // Chat ID Input
                OutlinedTextField(
                    value = chatId,
                    onValueChange = { chatId = it },
                    label = { Text("Telegram Chat ID") },
                    placeholder = { Text("Nhập ID cuộc trò chuyện nhận tin nhắn...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                    ),
                    singleLine = true,
                )

                // Custom Message Input
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Nội dung tin nhắn") },
                    placeholder = { Text("Nhập tin nhắn (ví dụ: Anh tới gần rồi 👀❤️)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    minLines = 2,
                    maxLines = 4,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Test Button
                    FilledTonalButton(
                        onClick = {
                            testLoading = true
                            testResult = null
                            coroutineScope.launch {
                                val api = createTelegramApi()
                                val res = api.sendMessage(
                                    botToken = token,
                                    chatId = chatId,
                                    message = "$message (Gửi thử)",
                                )
                                testResult = res
                                testLoading = false
                            }
                        },
                        enabled = token.isNotBlank() && chatId.isNotBlank() && !testLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (testLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        } else {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gửi thử", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Save Button
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                appPreferences.saveTelegramBotToken(token)
                                appPreferences.saveTelegramChatId(chatId)
                                appPreferences.saveNotificationMessage(message)
                                appPreferences.saveCooldownMinutes(cooldownMinutes.toLongOrNull() ?: AppPreferences.DEFAULT_COOLDOWN_MINUTES)
                                onBackClick()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Lưu cài đặt", fontWeight = FontWeight.Bold)
                    }
                }

                // Test Status Indicator
                testResult?.let { result ->
                    result.fold(
                        onSuccess = {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFE8F5E9), // Light Green
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Thành công",
                                        tint = Color(0xFF2E7D32),
                                    )
                                    Text(
                                        text = "Gửi thử thành công! Hãy kiểm tra Telegram.",
                                        color = Color(0xFF1B5E20),
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp,
                                    )
                                }
                            }
                        },
                        onFailure = { error ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = Color(0xFFFFEBEE), // Light Red
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "❌",
                                        style = LocalTextStyle.current.copy(fontSize = 16.sp),
                                    )
                                    Column {
                                        Text(
                                            text = "Gửi thử thất bại",
                                            color = Color(0xFFC62828),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                        )
                                        Text(
                                            text = error.message ?: "Lỗi kết nối không xác định",
                                            color = Color(0xFFB71C1C),
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
