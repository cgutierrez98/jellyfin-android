package com.carlos.jellyfinclient.data.api

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

object UrlUtils {
    const val TICKS_PER_SECOND = 10_000_000L
    const val TICKS_PER_MS = 10_000L

    fun normalizeServerUrl(raw: String): String {
        var trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed = "http://$trimmed"
        }
        return trimmed.trimEnd('/')
    }

    fun buildPrimaryImageUrl(
        serverUrl: String,
        itemId: String,
        tag: String? = null,
        maxWidth: Int = 500,
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val tagParam = if (!tag.isNullOrBlank()) "&tag=${encode(tag)}" else ""
        return "$base/Items/$itemId/Images/Primary?maxWidth=$maxWidth&quality=88$tagParam"
    }

    fun buildBackdropImageUrl(
        serverUrl: String,
        itemId: String,
        tag: String? = null,
        maxWidth: Int = 1280,
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val tagParam = if (!tag.isNullOrBlank()) "&tag=${encode(tag)}" else ""
        return "$base/Items/$itemId/Images/Backdrop/0?maxWidth=$maxWidth&quality=85$tagParam"
    }

    fun buildDirectPlayUrl(
        serverUrl: String,
        itemId: String,
        accessToken: String,
        mediaSourceId: String? = null,
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val msParam = if (!mediaSourceId.isNullOrBlank()) "&MediaSourceId=${encode(mediaSourceId)}" else ""
        return "$base/Videos/$itemId/stream?static=true&api_key=${encode(accessToken)}$msParam"
    }

    fun buildHlsTranscodeUrl(
        serverUrl: String,
        itemId: String,
        accessToken: String,
        deviceId: String,
        mediaSourceId: String? = null,
        maxBitrate: Int = 8_000_000,
        maxWidth: Int = 1920,
        maxHeight: Int = 1080,
    ): String {
        val base = normalizeServerUrl(serverUrl)
        val sourceId = mediaSourceId ?: itemId
        return "$base/Videos/$itemId/master.m3u8" +
            "?api_key=${encode(accessToken)}" +
            "&MediaSourceId=${encode(sourceId)}" +
            "&DeviceId=${encode(deviceId)}" +
            "&VideoCodec=h264" +
            "&AudioCodec=aac,mp3" +
            "&MaxStreamingBitrate=$maxBitrate" +
            "&MaxWidth=$maxWidth" +
            "&MaxHeight=$maxHeight" +
            "&TranscodingMaxAudioChannels=2" +
            "&SegmentContainer=ts" +
            "&BreakOnNonKeyFrames=true"
    }

    fun buildSubtitleUrl(
        serverUrl: String,
        itemId: String,
        mediaSourceId: String,
        streamIndex: Int,
        accessToken: String,
        format: String = "vtt",
    ): String {
        val base = normalizeServerUrl(serverUrl)
        return "$base/Videos/$itemId/$mediaSourceId/Subtitles/$streamIndex/0/Stream.$format?api_key=${encode(accessToken)}"
    }

    fun ticksToMs(ticks: Long): Long = (ticks / TICKS_PER_MS).coerceAtLeast(0L)

    fun msToTicks(ms: Long): Long = (ms * TICKS_PER_MS).coerceAtLeast(0L)

    fun formatDurationMs(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatTicksReadable(ticks: Long?): String {
        if (ticks == null || ticks <= 0L) return ""
        val totalMinutes = (ticks / TICKS_PER_SECOND) / 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0) "${hours}h ${minutes}m" else "${minutes} min"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
