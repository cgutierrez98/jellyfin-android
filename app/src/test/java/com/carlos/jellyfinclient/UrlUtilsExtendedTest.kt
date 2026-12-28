package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsExtendedTest {
    @Test
    fun imageUrls_handleOptionalTagProperly() {
        val withTag = UrlUtils.buildPrimaryImageUrl("http://host:8096/", "id1", tag = "abc", maxWidth = 300)
        assertEquals("http://host:8096/Items/id1/Images/Primary?maxWidth=300&quality=88&tag=abc", withTag)

        val noTag = UrlUtils.buildPrimaryImageUrl("host:8096", "id1", tag = null)
        assertFalse(noTag.contains("tag="))
        assertTrue(noTag.startsWith("http://host:8096/Items/id1/Images/Primary?"))

        val backdrop = UrlUtils.buildBackdropImageUrl("https://jf.example.com/", "id2", tag = "b1", maxWidth = 1080)
        assertEquals("https://jf.example.com/Items/id2/Images/Backdrop/0?maxWidth=1080&quality=85&tag=b1", backdrop)
    }

    @Test
    fun subtitleAndHlsUrls_includeExpectedResolutionAndParams() {
        val sub = UrlUtils.buildSubtitleUrl(
            serverUrl = "http://192.168.1.37:8096/",
            itemId = "ep1",
            mediaSourceId = "ms1",
            streamIndex = 3,
            accessToken = "tok",
            format = "srt",
        )
        assertEquals(
            "http://192.168.1.37:8096/Videos/ep1/ms1/Subtitles/3/0/Stream.srt?api_key=tok",
            sub,
        )

        val hls = UrlUtils.buildHlsTranscodeUrl(
            serverUrl = "http://192.168.1.37:8096",
            itemId = "mov4k",
            accessToken = "tok",
            deviceId = "firestick-lite",
            maxBitrate = 4_000_000,
        )
        assertTrue(hls.contains("MaxStreamingBitrate=4000000"))
        assertTrue(hls.contains("MaxWidth=1920"))
        assertTrue(hls.contains("MaxHeight=1080"))
    }

    @Test
    fun durationFormatting_handlesEdgeCases() {
        assertEquals("", UrlUtils.formatTicksReadable(null))
        assertEquals("", UrlUtils.formatTicksReadable(0L))
        assertEquals("", UrlUtils.formatTicksReadable(-100L))
        assertEquals("00:00", UrlUtils.formatDurationMs(-5_000L))
        assertEquals(0L, UrlUtils.ticksToMs(-1_000L))
        assertEquals(0L, UrlUtils.msToTicks(-500L))
    }
}
