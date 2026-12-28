package com.carlos.jellyfinclient.data.api

import okhttp3.Interceptor
import okhttp3.Response

fun buildMediaBrowserAuthHeader(
    deviceId: String,
    token: String? = null,
    clientName: String = "JellyfinAndroidClient",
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
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val headerValue = buildMediaBrowserAuthHeader(
            deviceId = deviceIdProvider(),
            token = tokenProvider(),
        )
        val request = chain.request().newBuilder()
            .header("Authorization", headerValue)
            .header("Accept", "application/json")
            .build()
        return chain.proceed(request)
    }
}
