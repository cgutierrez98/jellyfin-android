package com.carlos.jellyfinclient.data.api

import okhttp3.Interceptor
import okhttp3.Response

fun buildMediaBrowserAuthHeader(
    deviceId: String,
    token: String? = null,
    clientName: String = "CStream",
    deviceName: String = "Android",
    version: String = "1.0.0",
): String {
    val base = buildString {
        append("MediaBrowser Client=\"").append(clientName).append("\", ")
        append("Device=\"").append(deviceName).append("\", ")
        append("DeviceId=\"").append(deviceId).append("\", ")
        append("Version=\"").append(version).append("\"")
        if (!token.isNullOrBlank()) {
            append(", Token=\"").append(token).append("\"")
        }
    }
    return base
}

class AuthHeaderInterceptor(
    private val deviceIdProvider: () -> String,
    private val tokenProvider: () -> String?,
    private val allowedHostProvider: (() -> String?)? = null,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val allowedHost = allowedHostProvider?.invoke()
        val shouldAttachToken = allowedHost.isNullOrBlank() ||
            original.url.host.equals(allowedHost, ignoreCase = true)
        val headerValue = buildMediaBrowserAuthHeader(
            deviceId = deviceIdProvider(),
            token = if (shouldAttachToken) tokenProvider() else null,
        )
        val request = original.newBuilder()
            .header("Authorization", headerValue)
            .header("Accept", "application/json")
            .build()
        return chain.proceed(request)
    }
}
