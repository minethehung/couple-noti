package com.henry.comingnear.data.telegram

import kotlinx.cinterop.BetaInteropApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import kotlin.coroutines.resume

actual fun createTelegramApi(): TelegramApi = IosTelegramApi()

private class IosTelegramApi(
    private val baseUrl: String = DEFAULT_TELEGRAM_BASE_URL,
) : TelegramApi {

    @OptIn(BetaInteropApi::class)
    override suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String,
    ): Result<Unit> {
        validateTelegramInputs(botToken, chatId)?.let { error ->
            return Result.failure(error)
        }

        val urlString = "$baseUrl/bot$botToken/sendMessage"
        val nsUrl = NSURL.URLWithString(urlString)
            ?: return Result.failure(IllegalArgumentException("Invalid Telegram URL"))

        val jsonPayload = TelegramJson.encodeSendMessageRequest(chatId = chatId, message = message)
        val bodyData: NSData? = NSString.create(string = jsonPayload).dataUsingEncoding(NSUTF8StringEncoding)

        val request = NSMutableURLRequest(uRL = nsUrl).apply {
            setHTTPMethod("POST")
            setTimeoutInterval(TELEGRAM_TIMEOUT_SECONDS.toDouble())
            setValue("application/json; charset=utf-8", forHTTPHeaderField = "Content-Type")
            setHTTPBody(bodyData)
        }

        return suspendCancellableCoroutine { continuation ->
            val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data, response, error ->
                if (!continuation.isActive) return@dataTaskWithRequest

                if (error != null) {
                    continuation.resume(Result.failure(Exception(error.localizedDescription)))
                    return@dataTaskWithRequest
                }

                val httpResponse = response as? NSHTTPURLResponse
                if (httpResponse == null) {
                    continuation.resume(Result.failure(Exception("Invalid HTTP response")))
                    return@dataTaskWithRequest
                }

                if (httpResponse.statusCode in 200L..299L) {
                    continuation.resume(Result.success(Unit))
                } else {
                    val bodyString = data?.let {
                        NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString()
                    } ?: ""
                    val errorMessage = TelegramJson.extractErrorMessage(bodyString)
                        ?: "HTTP Error ${httpResponse.statusCode}"
                    continuation.resume(Result.failure(Exception(errorMessage)))
                }
            }

            continuation.invokeOnCancellation {
                task.cancel()
            }

            task.resume()
        }
    }
}
