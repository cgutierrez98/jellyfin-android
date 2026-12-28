package com.carlos.jellyfinclient.data.api

import retrofit2.HttpException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

fun Throwable.toUserFriendlyMessage(fallback: String = "Ha ocurrido un error inesperado"): String {
    return when (this) {
        is ConnectException,
        is NoRouteToHostException,
        is UnknownHostException ->
            "No se pudo conectar con tu servidor Jellyfin. Comprueba que tu PC esté encendido, en la misma Wi-Fi o con Tailscale activo."
        is SocketTimeoutException ->
            "El servidor tardó demasiado en responder. Comprueba tu conexión o si el PC está suspendido."
        is HttpException -> when (code()) {
            401, 403 -> "Sesión no autorizada o credenciales incorrectas."
            404 -> "No se encontró el recurso solicitado en el servidor."
            in 500..599 -> "Error interno del servidor Jellyfin (${code()})."
            else -> "Error HTTP ${code()} al comunicarse con el servidor."
        }
        else -> localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
    }
}
