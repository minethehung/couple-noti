package com.henry.comingnear.data.telegram

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

actual fun createTelegramApi(): TelegramApi = TelegramApiImpl()

class TelegramApiImpl(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = DEFAULT_TELEGRAM_BASE_URL,
) : TelegramApi {

    override suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        validateTelegramInputs(botToken, chatId)?.let { error ->
            return@withContext Result.failure(error)
        }

        val url = "$baseUrl/bot$botToken/sendMessage"
        val jsonPayload = TelegramJson.encodeSendMessageRequest(chatId = chatId, message = message)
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
                    val errorMessage = TelegramJson.extractErrorMessage(bodyString)
                        ?: "HTTP Error ${response.code}: ${response.message}"
                    Result.failure(IOException(errorMessage))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
