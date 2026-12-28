package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ErrorMessagesTest {
    private fun httpError(code: Int): HttpException {
        val body = "{}".toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(code, body))
    }

    @Test
    fun networkExceptions_returnFriendlySpanishMessage() {
        listOf(
            ConnectException("Connection refused"),
            NoRouteToHostException("No route"),
            UnknownHostException("jellyfin.local"),
        ).forEach { ex ->
            val msg = ex.toUserFriendlyMessage()
            assertTrue("Expected server connection hint for $ex, got: $msg", msg.contains("servidor Jellyfin"))
            assertTrue("Expected Tailscale hint for $ex, got: $msg", msg.contains("Tailscale"))
        }
    }

    @Test
    fun timeoutException_returnsTimeoutHint() {
        val msg = SocketTimeoutException("timeout").toUserFriendlyMessage()
        assertTrue(msg.contains("tardó demasiado"))
    }

    @Test
    fun httpExceptions_mapCommonStatusCodes() {
        assertTrue(httpError(401).toUserFriendlyMessage().contains("autorizada"))
        assertTrue(httpError(403).toUserFriendlyMessage().contains("autorizada"))
        assertTrue(httpError(404).toUserFriendlyMessage().contains("No se encontró"))
        assertTrue(httpError(500).toUserFriendlyMessage().contains("500"))
        assertTrue(httpError(503).toUserFriendlyMessage().contains("503"))
        assertTrue(httpError(418).toUserFriendlyMessage().contains("418"))
    }

    @Test
    fun genericExceptions_useMessageOrFallback() {
        assertTrue(IllegalStateException("Error custom").toUserFriendlyMessage().contains("Error custom"))
        assertTrue(RuntimeException().toUserFriendlyMessage("Fallback").contains("Fallback"))
    }
}
