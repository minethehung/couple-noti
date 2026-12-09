package com.henry.comingnear.data.telegram

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

actual fun createTelegramApi(): TelegramApi = TelegramApiImpl()

private val defaultClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TELEGRAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()
}

class TelegramApiImpl(
    private val client: OkHttpClient = defaultClient,
    private val baseUrl: String = DEFAULT_TELEGRAM_BASE_URL,
) : TelegramApi {

    override suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String,
    ): Result<Unit> {
        val trimmedToken = botToken.trim()
        val trimmedChatId = chatId.trim()
        validateTelegramInputs(trimmedToken, trimmedChatId)?.let { error ->
            return Result.failure(error)
        }

        val url = "$baseUrl/bot$trimmedToken/sendMessage"
        val jsonPayload = TelegramJson.encodeSendMessageRequest(chatId = trimmedChatId, message = message)
        val requestBody = jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation {
                call.cancel()
            }

            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (!continuation.isActive) return
                        continuation.resume(Result.failure(e))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        response.use { res ->
                            if (!continuation.isActive) return
                            try {
                                val bodyString = res.body?.string() ?: ""
                                if (res.isSuccessful) {
                                    continuation.resume(Result.success(Unit))
                                } else {
                                    val errorMessage = TelegramJson.extractErrorMessage(bodyString)
                                        ?: "HTTP Error ${res.code}: ${res.message}"
                                    continuation.resume(Result.failure(IOException(errorMessage)))
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (continuation.isActive) {
                                    continuation.resume(Result.failure(e))
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}
