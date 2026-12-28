package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.buildMediaBrowserAuthHeader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAndAuthTest {
    @Test
    fun normalizeServerUrl_addsHttpAndTrimsTrailingSlash() {
        assertEquals("http://192.168.1.50:8096", UrlUtils.normalizeServerUrl("192.168.1.50:8096/"))
        assertEquals("https://jellyfin.example.com", UrlUtils.normalizeServerUrl("  https://jellyfin.example.com///  "))
        assertEquals("", UrlUtils.normalizeServerUrl("   "))
    }

    @Test
    fun buildPlaybackUrls_containRequiredParameters() {
        val direct = UrlUtils.buildDirectPlayUrl(
            serverUrl = "http://192.168.1.50:8096/",
            itemId = "abc123",
            accessToken = "tok-xyz",
            mediaSourceId = "ms1",
        )
        assertEquals(
            "http://192.168.1.50:8096/Videos/abc123/stream?static=true&api_key=tok-xyz&MediaSourceId=ms1",
            direct,
        )

        val hls = UrlUtils.buildHlsTranscodeUrl(
            serverUrl = "http://192.168.1.50:8096",
            itemId = "abc123",
            accessToken = "tok-xyz",
            deviceId = "android-1",
            mediaSourceId = "ms1",
        )
        assertTrue(hls.startsWith("http://192.168.1.50:8096/Videos/abc123/master.m3u8?"))
        assertTrue(hls.contains("api_key=tok-xyz"))
        assertTrue(hls.contains("DeviceId=android-1"))
    }

    @Test
    fun ticksConversionAndFormatting_areAccurate() {
        assertEquals(60_000L, UrlUtils.ticksToMs(600_000_000L))
        assertEquals(600_000_000L, UrlUtils.msToTicks(60_000L))
        assertEquals("01:05", UrlUtils.formatDurationMs(65_000L))
        assertEquals("1:01:05", UrlUtils.formatDurationMs(3_665_000L))
        assertEquals("1h 30m", UrlUtils.formatTicksReadable(54_000_000_000L))
        assertEquals("45 min", UrlUtils.formatTicksReadable(27_000_000_000L))
    }

    @Test
    fun authHeader_includesTokenOnlyWhenProvided() {
        val withoutToken = buildMediaBrowserAuthHeader(deviceId = "dev-1", token = null)
        assertTrue(withoutToken.startsWith("MediaBrowser Client=\"JellyfinAndroidClient\""))
        assertTrue(withoutToken.contains("DeviceId=\"dev-1\""))
        assertTrue(!withoutToken.contains("Token="))

        val withToken = buildMediaBrowserAuthHeader(deviceId = "dev-1", token = "secret")
        assertTrue(withToken.contains("Token=\"secret\""))
    }
}
