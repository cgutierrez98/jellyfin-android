package com.carlos.jellyfinclient

import com.carlos.jellyfinclient.data.api.AuthHeaderInterceptor
import com.carlos.jellyfinclient.data.api.AuthenticateByNameRequest
import com.carlos.jellyfinclient.data.api.JellyfinApi
import com.carlos.jellyfinclient.data.api.PlaybackProgressRequest
import com.carlos.jellyfinclient.data.api.PlaybackStartRequest
import com.carlos.jellyfinclient.data.api.PlaybackStopRequest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class JellyfinApiMockServerTest {
    private lateinit var server: MockWebServer
    private lateinit var api: JellyfinApi
    private var currentToken: String? = null

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(
                AuthHeaderInterceptor(
                    deviceIdProvider = { "test-device-1" },
                    tokenProvider = { currentToken },
                )
            )
            .build()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(JellyfinApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun authenticateByName_sendsAuthHeaderWithoutToken() = runTest {
        currentToken = null
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"User":{"Id":"u1","Name":"Carlos"},"AccessToken":"tok-123"}""")
        )
        val res = api.authenticateByName(AuthenticateByNameRequest("carlos", "secret"))
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/Users/AuthenticateByName", req.path)
        assertTrue(req.getHeader("Authorization")!!.contains("DeviceId=\"test-device-1\""))
        assertTrue(!req.getHeader("Authorization")!!.contains("Token="))
        assertEquals("tok-123", res.accessToken)
    }

    @Test
    fun getItems_passesTokenAndFilterParams() = runTest {
        currentToken = "tok-123"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"TotalRecordCount":0,"Items":[]}""")
        )
        api.getItems(
            userId = "u1",
            parentId = "lib1",
            includeItemTypes = "Movie",
            filters = "IsFavorite,IsUnplayed",
            sortBy = "CommunityRating",
            sortOrder = "Descending",
            startIndex = 60,
            limit = 60,
        )
        val req = server.takeRequest()
        assertTrue(req.getHeader("Authorization")!!.contains("Token=\"tok-123\""))
        assertTrue(req.path!!.contains("ParentId=lib1"))
        assertTrue(req.path!!.contains("SortBy=CommunityRating"))
        assertTrue(req.path!!.contains("StartIndex=60"))
        assertTrue(req.path!!.contains("Filters=IsFavorite%2CIsUnplayed"))
    }

    @Test
    fun favoritesPlayedAndPlaybackRoutes_useExpectedMethods() = runTest {
        currentToken = "tok-123"
        repeat(2) {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"IsFavorite":true,"Played":true}"""))
        }
        repeat(3) {
            server.enqueue(MockResponse().setResponseCode(204))
        }

        assertTrue(api.markFavorite("u1", "m1").isFavorite)
        assertTrue(api.markPlayed("u1", "m1").played)
        api.reportPlaybackStart(PlaybackStartRequest(itemId = "m1", mediaSourceId = "ms1"))
        api.reportPlaybackProgress(PlaybackProgressRequest(itemId = "m1", positionTicks = 500L, isPaused = false))
        api.reportPlaybackStopped(PlaybackStopRequest(itemId = "m1", positionTicks = 1000L))

        val r1 = server.takeRequest()
        val r2 = server.takeRequest()
        val r3 = server.takeRequest()
        val r4 = server.takeRequest()
        val r5 = server.takeRequest()

        assertEquals("/Users/u1/FavoriteItems/m1", r1.path)
        assertEquals("POST", r1.method)
        assertEquals("/Users/u1/PlayedItems/m1", r2.path)
        assertEquals("/Sessions/Playing", r3.path)
        assertEquals("/Sessions/Playing/Progress", r4.path)
        assertEquals("/Sessions/Playing/Stopped", r5.path)
    }

    @Test
    fun getMediaSegments_parsesServerSegments() = runTest {
        currentToken = "tok-123"
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"Items":[{"Type":"Intro","StartTicks":10,"EndTicks":90}]}""")
        )
        val segs = api.getMediaSegments("ep1").items
        val req = server.takeRequest()
        assertEquals("/MediaSegments/ep1", req.path)
        assertEquals(1, segs.size)
        assertEquals("Intro", segs.first().type)
    }
}
