package com.carlos.jellyfinclient.data.remote

import android.content.Context
import android.media.AudioManager
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.local.JellyfinSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RemotePlayRequest(
    val itemId: String,
    val startMs: Long = 0L,
)

sealed interface RemoteCommand {
    data object PlayPause : RemoteCommand
    data object Pause : RemoteCommand
    data object Unpause : RemoteCommand
    data object Stop : RemoteCommand
    data object Rewind : RemoteCommand
    data object FastForward : RemoteCommand
    data object NextTrack : RemoteCommand
    data object PreviousTrack : RemoteCommand
    data class Seek(val positionMs: Long) : RemoteCommand
}

object RemoteControlBus {
    private val _commands = MutableSharedFlow<RemoteCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<RemoteCommand> = _commands

    private val _playRequests = MutableSharedFlow<RemotePlayRequest>(extraBufferCapacity = 4)
    val playRequests: SharedFlow<RemotePlayRequest> = _playRequests

    fun emitCommand(cmd: RemoteCommand) {
        _commands.tryEmit(cmd)
    }

    fun emitPlayRequest(itemId: String, startMs: Long = 0L) {
        _playRequests.tryEmit(RemotePlayRequest(itemId = itemId, startMs = startMs))
    }
}

/**
 * Connects to Jellyfin's /socket WebSocket so this device (especially Fire TV Stick)
 * can receive remote control commands (PlayNow, PlayPause, Rewind, FastForward, Stop,
 * VolumeUp/Down, Mute) sent from CStream on mobile or Jellyfin Web.
 */
class RemoteSessionClient(
    private val context: Context,
    private val onReportCapabilities: suspend () -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket stays open
        .pingInterval(25, TimeUnit.SECONDS)
        .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.secureConnectionSpecs)
        .followSslRedirects(false)
        .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
        .build()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var activeSession: JellyfinSession? = null

    @Volatile
    private var stopped = false

    private var reconnectJob: Job? = null
    private var keepAliveJob: Job? = null

    fun start(session: JellyfinSession) {
        val current = activeSession
        if (!stopped && webSocket != null &&
            current?.serverUrl == session.serverUrl &&
            current.accessToken == session.accessToken &&
            current.deviceId == session.deviceId
        ) {
            return
        }
        stop()
        stopped = false
        activeSession = session
        connect(session)
    }

    fun stop() {
        stopped = true
        reconnectJob?.cancel()
        reconnectJob = null
        keepAliveJob?.cancel()
        keepAliveJob = null
        runCatching { webSocket?.close(1000, "closed") }
        webSocket = null
    }

    private fun buildSocketUrl(session: JellyfinSession): String {
        val base = UrlUtils.normalizeServerUrl(session.serverUrl)
        val wsBase = when {
            base.startsWith("https://", ignoreCase = true) -> "wss://" + base.removePrefix("https://")
            base.startsWith("http://", ignoreCase = true) -> "ws://" + base.removePrefix("http://")
            else -> "ws://$base"
        }
        val encodedToken = URLEncoder.encode(session.accessToken, "UTF-8")
        val encodedDevice = URLEncoder.encode(session.deviceId, "UTF-8")
        return "$wsBase/socket?api_key=$encodedToken&deviceId=$encodedDevice"
    }

    private fun connect(session: JellyfinSession, attempt: Int = 0) {
        if (stopped) return
        val socketUrl = buildSocketUrl(session)
        if (!com.carlos.jellyfinclient.data.api.ConnectionSecurity.isAllowedUrl(socketUrl)) {
            return
        }
        val req = Request.Builder()
            .url(socketUrl)
            .build()

        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                scope.launch {
                    runCatching { onReportCapabilities() }
                }
                keepAliveJob?.cancel()
                keepAliveJob = scope.launch {
                    while (!stopped && webSocket === ws) {
                        delay(30_000)
                        runCatching { ws.send("""{"MessageType":"KeepAlive"}""") }
                    }
                }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (webSocket === ws) {
                    webSocket = null
                    scheduleReconnect(attempt)
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === ws) {
                    webSocket = null
                    scheduleReconnect(attempt)
                }
            }
        })
    }

    private fun scheduleReconnect(attempt: Int) {
        if (stopped) return
        val session = activeSession ?: return
        val delayMs = when {
            attempt < 2 -> 3_000L
            attempt < 5 -> 10_000L
            else -> 30_000L
        }
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!stopped && webSocket == null) {
                connect(session, attempt + 1)
            }
        }
    }

    private fun handleMessage(raw: String) {
        runCatching {
            val root = json.parseToJsonElement(raw).jsonObject
            val msgType = root["MessageType"]?.jsonPrimitive?.content.orEmpty()
            val data = root["Data"] as? JsonObject

            when (msgType) {
                "Play" -> {
                    val itemIds = data?.get("ItemIds")?.jsonArray
                    val firstId = itemIds?.firstOrNull()?.jsonPrimitive?.content.orEmpty()
                    val startTicks = data?.get("StartPositionTicks")?.jsonPrimitive?.longOrNull ?: 0L
                    if (firstId.isNotBlank()) {
                        RemoteControlBus.emitPlayRequest(firstId, UrlUtils.ticksToMs(startTicks))
                    }
                }
                "Playstate" -> {
                    val cmd = data?.get("Command")?.jsonPrimitive?.content.orEmpty()
                    val seekTicks = data?.get("SeekPositionTicks")?.jsonPrimitive?.longOrNull
                    when (cmd) {
                        "PlayPause" -> RemoteControlBus.emitCommand(RemoteCommand.PlayPause)
                        "Pause" -> RemoteControlBus.emitCommand(RemoteCommand.Pause)
                        "Unpause" -> RemoteControlBus.emitCommand(RemoteCommand.Unpause)
                        "Stop" -> RemoteControlBus.emitCommand(RemoteCommand.Stop)
                        "Rewind" -> RemoteControlBus.emitCommand(RemoteCommand.Rewind)
                        "FastForward" -> RemoteControlBus.emitCommand(RemoteCommand.FastForward)
                        "NextTrack" -> RemoteControlBus.emitCommand(RemoteCommand.NextTrack)
                        "PreviousTrack" -> RemoteControlBus.emitCommand(RemoteCommand.PreviousTrack)
                        "Seek" -> if (seekTicks != null) {
                            RemoteControlBus.emitCommand(RemoteCommand.Seek(UrlUtils.ticksToMs(seekTicks)))
                        }
                    }
                }
                "GeneralCommand" -> {
                    val name = data?.get("Name")?.jsonPrimitive?.content.orEmpty()
                    handleGeneralCommand(name)
                }
                "ForceKeepAlive" -> {
                    webSocket?.send("""{"MessageType":"KeepAlive"}""")
                }
            }
        }
    }

    private fun handleGeneralCommand(name: String) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        when (name) {
            "VolumeUp" -> audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI,
            )
            "VolumeDown" -> audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI,
            )
            "ToggleMute" -> audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_TOGGLE_MUTE,
                AudioManager.FLAG_SHOW_UI,
            )
            "Mute" -> audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_MUTE,
                AudioManager.FLAG_SHOW_UI,
            )
            "Unmute" -> audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_UNMUTE,
                AudioManager.FLAG_SHOW_UI,
            )
        }
    }
}
