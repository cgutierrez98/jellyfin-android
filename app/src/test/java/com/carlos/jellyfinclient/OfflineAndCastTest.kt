package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.PersonDto
import com.carlos.jellyfinclient.data.local.OfflineDownload
import com.carlos.jellyfinclient.data.local.OfflineSubtitle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAndCastTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun offlineDownload_roundTripsWithSubtitlesAndPendingSync() {
        val original = OfflineDownload(
            itemId = "ep-10",
            title = "Ozymandias",
            subtitle = "T5:E14 • Breaking Bad",
            fileName = "Ozymandias_ep-10.mkv",
            filePath = "/tmp/Ozymandias_ep-10.mkv",
            imageUrl = "http://192.168.1.37:8096/Items/ep-10/Images/Primary",
            lastPositionMs = 1_240_000L,
            durationMs = 2_820_000L,
            subtitles = listOf(
                OfflineSubtitle(language = "spa", label = "Español", format = "srt", filePath = "/tmp/sub.srt")
            ),
            pendingSync = true,
            downloadId = 99L,
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<OfflineDownload>(encoded)
        assertEquals(original.itemId, decoded.itemId)
        assertEquals(1_240_000L, decoded.lastPositionMs)
        assertTrue(decoded.pendingSync)
        assertEquals(1, decoded.subtitles.size)
        assertEquals("srt", decoded.subtitles.first().format)
    }

    @Test
    fun baseItemDto_parsesPeopleCastList() {
        val payload = """
            {
              "Id": "m-1",
              "Name": "Interstellar",
              "Type": "Movie",
              "People": [
                { "Id": "p1", "Name": "Matthew McConaughey", "Role": "Cooper", "Type": "Actor", "PrimaryImageTag": "tag1" },
                { "Id": "p2", "Name": "Christopher Nolan", "Type": "Director" }
              ]
            }
        """.trimIndent()
        val item = json.decodeFromString<BaseItemDto>(payload)
        assertEquals(2, item.people.size)
        val actor: PersonDto = item.people.first()
        assertEquals("Matthew McConaughey", actor.name)
        assertEquals("Cooper", actor.role)
        assertEquals("tag1", actor.primaryImageTag)
    }
}
