package com.carlos.jellyfinclient.data.api

import okhttp3.ConnectionSpec
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import java.net.URI

/**
 * Enforces transport-level connection security across CStream:
 * - Restricts TLS connections to TLS 1.2 / 1.3 (MODERN_TLS).
 * - Blocks cleartext HTTP/WS to public Internet hosts (only permits private LAN
 *   RFC1918, loopback, Tailscale CGNAT 100.64.0.0/10, .local, and .ts.net).
 */
object ConnectionSecurity {
    val secureConnectionSpecs: List<ConnectionSpec> = listOf(
        ConnectionSpec.MODERN_TLS,
        ConnectionSpec.CLEARTEXT,
    )

    val tlsOnlyConnectionSpecs: List<ConnectionSpec> = listOf(
        ConnectionSpec.MODERN_TLS,
    )

    fun isPrivateOrTailscaleHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (host.isBlank()) return false
        if (host == "localhost" || host == "::1" || host.endsWith(".local") || host.endsWith(".ts.net")) {
            return true
        }
        val parts = host.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val (a, b, _, _) = octets
        return when {
            a == 127 -> true // Loopback 127.0.0.0/8
            a == 10 -> true // RFC1918 10.0.0.0/8
            a == 192 && b == 168 -> true // RFC1918 192.168.0.0/16
            a == 172 && b in 16..31 -> true // RFC1918 172.16.0.0/12
            a == 100 && b in 64..127 -> true // Tailscale / CGNAT 100.64.0.0/10
            else -> false
        }
    }

    fun isAllowedUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host ?: return false
        return when (scheme) {
            "https", "wss" -> true
            "http", "ws" -> isPrivateOrTailscaleHost(host)
            else -> false
        }
    }

    fun validateServerUrl(rawUrl: String): Result<String> = runCatching {
        val normalized = UrlUtils.normalizeServerUrl(rawUrl)
        require(normalized.isNotBlank()) { "Introduce la URL del servidor" }
        val uri = runCatching { URI(normalized) }.getOrNull()
            ?: error("URL del servidor no válida")
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host.orEmpty()
        require(scheme == "http" || scheme == "https") {
            "Solo se permiten conexiones http:// o https://"
        }
        require(host.isNotBlank()) { "Host del servidor no válido" }
        if (scheme == "http" && !isPrivateOrTailscaleHost(host)) {
            error("Por seguridad, los servidores públicos deben usar HTTPS.")
        }
        normalized
    }

    fun checkHttpUrl(url: HttpUrl) {
        if (!url.isHttps && !isPrivateOrTailscaleHost(url.host)) {
            throw SecurityException("Bloqueada conexión HTTP sin cifrar hacia host público: ${url.host}")
        }
    }
}

class CleartextGuardInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        ConnectionSecurity.checkHttpUrl(request.url)
        return chain.proceed(request)
    }
}
