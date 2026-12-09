package com.henry.comingnear.data.telegram

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TelegramJsonTest {

    @Test
    fun encodeSendMessageRequest_serializesChatIdAndEscapesText() {
        val payload = TelegramJson.encodeSendMessageRequest(
            chatId = "12345",
            message = "Line 1\n\"Quoted\" \\ backslash",
        )

        assertTrue(payload.contains(""""chat_id":"12345""""))
        assertTrue(payload.contains(""""text":"Line 1\n\"Quoted\" \\ backslash""""))
    }

    @Test
    fun extractErrorMessage_returnsDescriptionFromTelegramJson() {
        val json = """{"ok":false,"error_code":401,"description":"Unauthorized"}"""
        assertEquals("Unauthorized", TelegramJson.extractErrorMessage(json))
    }

    @Test
    fun extractErrorMessage_returnsNullForNonJsonOrBlankDescription() {
        assertNull(TelegramJson.extractErrorMessage("Internal Server Error"))
        assertNull(TelegramJson.extractErrorMessage("""{"ok":false,"description":"   "}"""))
        assertNull(TelegramJson.extractErrorMessage("""{"ok":false}"""))
    }

    @Test
    fun validateTelegramInputs_rejectsBlankTokenOrChatId() {
        assertIs<IllegalArgumentException>(validateTelegramInputs("", "123"))
        assertIs<IllegalArgumentException>(validateTelegramInputs("   ", "123"))
        assertIs<IllegalArgumentException>(validateTelegramInputs("token", ""))
        assertIs<IllegalArgumentException>(validateTelegramInputs("token", "   "))
        assertNull(validateTelegramInputs("token", "123"))
    }
}
