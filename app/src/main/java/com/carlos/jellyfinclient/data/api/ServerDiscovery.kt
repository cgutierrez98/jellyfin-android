package com.carlos.jellyfinclient.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

@Serializable
data class DiscoveredServer(
    @SerialName("Address") val address: String = "",
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "Jellyfin",
)

object ServerDiscovery {
    private const val DISCOVERY_PORT = 7359
    private const val DISCOVERY_MESSAGE = "who is JellyfinServer?"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /**
     * Broadcasts the standard Jellyfin UDP discovery probe on the local LAN (port 7359)
     * and returns all responding servers deduplicated by ID/address.
     */
    suspend fun discoverLocalServers(timeoutMs: Int = 2500): List<DiscoveredServer> = withContext(Dispatchers.IO) {
        val found = linkedMapOf<String, DiscoveredServer>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 400
            }
            val payload = DISCOVERY_MESSAGE.toByteArray(Charsets.UTF_8)
            val broadcastAddress = InetAddress.getByName("255.255.255.255")
            socket.send(DatagramPacket(payload, payload.size, broadcastAddress, DISCOVERY_PORT))

            val buffer = ByteArray(1024)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                try {
                    val responsePacket = DatagramPacket(buffer, buffer.size)
                    socket.receive(responsePacket)
                    val text = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8).trim()
                    val server = runCatching { json.decodeFromString<DiscoveredServer>(text) }.getOrNull()
                    if (server != null && server.address.isNotBlank()) {
                        val normalized = UrlUtils.normalizeServerUrl(server.address)
                        val key = server.id.ifBlank { normalized }
                        found[key] = server.copy(address = normalized)
                    }
                } catch (_: SocketTimeoutException) {
                    // Keep listening until deadline
                }
            }
        } catch (_: Exception) {
            // Silently return whatever was found if UDP broadcast is unavailable
        } finally {
            socket?.close()
        }
        found.values.toList()
    }
}
