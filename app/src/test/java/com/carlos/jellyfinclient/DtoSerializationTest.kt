package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.AuthenticationResponse
import com.carlos.jellyfinclient.data.api.DiscoveredServer
import com.carlos.jellyfinclient.data.api.ItemsResponse
import com.carlos.jellyfinclient.data.api.MediaSegmentsResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DtoSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun authenticationResponse_parsesAndIgnoresUnknownFields() {
        val payload = """
            {
              "User": { "Id": "user-1", "Name": "Carlos", "HasPassword": true },
              "AccessToken": "tok-abc",
              "ServerId": "srv-9",
              "UnknownExtra": 42
            }
        """.trimIndent()
        val res = json.decodeFromString<AuthenticationResponse>(payload)
        assertEquals("user-1", res.user.id)
        assertEquals("Carlos", res.user.name)
        assertEquals("tok-abc", res.accessToken)
        assertEquals("srv-9", res.serverId)
    }

    @Test
    fun itemsResponse_parsesExternalSubtitlesAndUserData() {
        val payload = """
            {
              "TotalRecordCount": 1,
              "Items": [
                {
                  "Id": "item-42",
                  "Name": "Dune",
                  "Type": "Movie",
                  "ProductionYear": 2021,
                  "CommunityRating": 8.0,
                  "RunTimeTicks": 93000000000,
                  "Genres": ["Sci-Fi", "Drama"],
                  "UserData": {
                    "PlaybackPositionTicks": 1200000000,
                    "PlayedPercentage": 12.5,
                    "Played": false,
                    "IsFavorite": true
                  },
                  "MediaSources": [
                    {
                      "Id": "ms-42",
                      "Container": "mkv",
                      "MediaStreams": [
                        { "Index": 2, "Type": "Subtitle", "Codec": "srt", "Language": "spa", "IsExternal": true, "DisplayTitle": "Español" },
                        { "Index": 1, "Type": "Audio", "Codec": "aac", "Language": "eng", "IsExternal": false }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val res = json.decodeFromString<ItemsResponse>(payload)
        assertEquals(1, res.totalRecordCount)
        val item = res.items.single()
        assertEquals("item-42", item.id)
        assertTrue(item.userData?.isFavorite == true)
        assertFalse(item.userData?.played == true)
        assertEquals(2, item.mediaSources.single().mediaStreams.size)
        val sub = item.mediaSources.single().mediaStreams.first()
        assertTrue(sub.isExternal)
        assertEquals("spa", sub.language)
    }

    @Test
    fun mediaSegmentsResponse_parsesIntroOutro() {
        val payload = """
            {
              "Items": [
                { "Id": "s1", "Type": "Intro", "StartTicks": 100000000, "EndTicks": 900000000 },
                { "Id": "s2", "Type": "Outro", "StartTicks": 2500000000, "EndTicks": 2800000000 }
              ]
            }
        """.trimIndent()
        val res = json.decodeFromString<MediaSegmentsResponse>(payload)
        assertEquals(2, res.items.size)
        assertEquals("Intro", res.items[0].type)
        assertEquals(900000000L, res.items[0].endTicks)
    }

    @Test
    fun discoveredServer_parsesUdpBroadcastJson() {
        val payload = """{"Address":"http://192.168.1.37:8096","Id":"srv-1","Name":"PC-Casa"}"""
        val server = json.decodeFromString<DiscoveredServer>(payload)
        assertEquals("http://192.168.1.37:8096", server.address)
        assertEquals("srv-1", server.id)
        assertEquals("PC-Casa", server.name)
    }
}
