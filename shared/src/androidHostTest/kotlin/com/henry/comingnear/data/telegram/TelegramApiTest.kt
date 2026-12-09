package com.henry.comingnear.data.telegram

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class TelegramApiTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var telegramApi: TelegramApiImpl

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val testClient = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .writeTimeout(1, TimeUnit.SECONDS)
            .build()

        // Point the base URL directly to mockWebServer local port
        telegramApi = TelegramApiImpl(
            client = testClient,
            baseUrl = mockWebServer.url("").toString().removeSuffix("/"),
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun sendMessage_success_returnsSuccessResult() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"result":{"message_id":123}}"""),
        )

        val result = telegramApi.sendMessage("dummy_token", "12345", "Hello")

        assertTrue(result.isSuccess)

        val request = mockWebServer.takeRequest()
        assertEquals("/botdummy_token/sendMessage", request.path)
        assertEquals("POST", request.method)
        assertTrue(request.body.readUtf8().contains("12345"))
    }

    @Test
    fun sendMessage_apiError_returnsFailureResultWithDescription() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"ok":false,"error_code":400,"description":"Bad Request: chat not found"}"""),
        )

        val result = telegramApi.sendMessage("dummy_token", "invalid_chat", "Hello")

        assertTrue(result.isFailure)
        assertEquals("Bad Request: chat not found", result.exceptionOrNull()?.message)
    }

    @Test
    fun sendMessage_httpErrorGeneric_returnsFailureResultWithHttpCode() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setBody("Internal Server Error"),
        )

        val result = telegramApi.sendMessage("dummy_token", "12345", "Hello")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("500") == true)
    }

    @Test
    fun sendMessage_networkTimeout_returnsFailureResult() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE),
        )

        val result = telegramApi.sendMessage("dummy_token", "12345", "Hello")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException || result.exceptionOrNull()?.cause is IOException)
    }

    @Test
    fun sendMessage_trimsTokenAndChatId() = runBlocking {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"ok":true,"result":{"message_id":124}}"""),
        )

        val result = telegramApi.sendMessage("  dummy_token  ", "  12345  ", "Hello")

        assertTrue(result.isSuccess)

        val request = mockWebServer.takeRequest()
        assertEquals("/botdummy_token/sendMessage", request.path)
        assertEquals("""{"chat_id":"12345","text":"Hello"}""", request.body.readUtf8())
    }
}
