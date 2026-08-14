package com.henry.comingnear.data.telegram

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

interface TelegramApi {
    suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String
    ): Result<Unit>
}

class TelegramApiImpl(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = "https://api.telegram.org"
) : TelegramApi {

    override suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (botToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Bot token is empty"))
        }
        if (chatId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Chat ID is empty"))
        }

        val url = "$baseUrl/bot$botToken/sendMessage"
        
        // Construct JSON body
        // Format: {"chat_id":"CHAT_ID","text":"MESSAGE"}
        // Note: Using simple string formatting to avoid heavy serialization overhead for simple request
        val jsonPayload = """
            {
                "chat_id": "${escapeJsonString(chatId)}",
                "text": "${escapeJsonString(message)}"
            }
        """.trimIndent()

        val requestBody = jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    val errorMessage = extractErrorMessage(bodyString) ?: "HTTP Error ${response.code}: ${response.message}"
                    Result.failure(IOException(errorMessage))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeJsonString(input: String): String {
        return input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }

    private fun extractErrorMessage(jsonResponse: String): String? {
        // Simple regex extraction to avoid org.json (Android-only) dependency in JVM unit tests.
        // Telegram error responses always contain a top-level "description" string field.
        val match = Regex(""""description"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(jsonResponse)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }
}
