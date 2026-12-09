package com.henry.comingnear.data.telegram

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface TelegramApi {
    suspend fun sendMessage(
        botToken: String,
        chatId: String,
        message: String,
    ): Result<Unit>
}

expect fun createTelegramApi(): TelegramApi

internal const val DEFAULT_TELEGRAM_BASE_URL = "https://api.telegram.org"
internal const val TELEGRAM_TIMEOUT_SECONDS = 15L

@Serializable
internal data class TelegramSendMessageRequest(
    @SerialName("chat_id") val chatId: String,
    val text: String,
)

@Serializable
internal data class TelegramErrorResponse(
    val ok: Boolean = false,
    @SerialName("error_code") val errorCode: Int? = null,
    val description: String? = null,
)

internal object TelegramJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeSendMessageRequest(
        chatId: String,
        message: String,
    ): String = json.encodeToString(TelegramSendMessageRequest(chatId = chatId, text = message))

    fun extractErrorMessage(jsonResponse: String): String? = runCatching {
        json.decodeFromString<TelegramErrorResponse>(jsonResponse)
            .description
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

internal fun validateTelegramInputs(
    botToken: String,
    chatId: String,
): Throwable? = when {
    botToken.isBlank() -> IllegalArgumentException("Bot token is empty")
    chatId.isBlank() -> IllegalArgumentException("Chat ID is empty")
    else -> null
}
