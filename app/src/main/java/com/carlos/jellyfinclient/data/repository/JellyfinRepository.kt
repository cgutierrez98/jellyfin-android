package com.carlos.jellyfinclient.data.repository

import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.data.api.AuthHeaderInterceptor
import com.carlos.jellyfinclient.data.api.AuthenticateByNameRequest
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.JellyfinApi
import com.carlos.jellyfinclient.data.api.MediaSegmentDto
import com.carlos.jellyfinclient.data.api.PlaybackProgressRequest
import com.carlos.jellyfinclient.data.api.PlaybackStartRequest
import com.carlos.jellyfinclient.data.api.PlaybackStopRequest
import com.carlos.jellyfinclient.data.api.SessionInfoDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.local.SavedAccount
import com.carlos.jellyfinclient.data.local.SessionStore
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

data class UserStats(
    val watchedMovies: Int = 0,
    val watchedEpisodes: Int = 0,
    val favorites: Int = 0,
)

data class HomeFeed(
    val resumeItems: List<BaseItemDto>,
    val latestItems: List<BaseItemDto>,
    val favoriteItems: List<BaseItemDto> = emptyList(),
    val nextUpItems: List<BaseItemDto> = emptyList(),
)

class JellyfinRepository(
    private val sessionStore: SessionStore,
) {
    val sessionFlow: Flow<JellyfinSession?> = sessionStore.sessionFlow
    val savedAccountsFlow: Flow<List<SavedAccount>> = sessionStore.savedAccountsFlow
    val appSkinFlow: Flow<String> = sessionStore.appSkinFlow

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Volatile
    private var cachedApi: JellyfinApi? = null

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedDeviceId: String = "android-init"

    private val swapMutex = Mutex()
    private val discoveryMutex = Mutex()

    @Volatile
    private var lastDiscoveryAttemptMs: Long = 0L

    private fun isLanUrl(url: String): Boolean =
        url.contains("://192.168.") ||
            url.contains("://10.") ||
            url.contains("://172.") ||
            url.contains(".local", ignoreCase = true)

    /**
     * Broadcasts a Jellyfin UDP discovery probe on the LAN (port 7359) when a local IP
     * stops responding (e.g. router DHCP reassigned the server IP).
     */
    suspend fun rediscoverLocalServer(failedUrl: String? = null, force: Boolean = false): String? {
        val now = System.currentTimeMillis()
        if (!force && now - lastDiscoveryAttemptMs < 15_000L) return null
        return discoveryMutex.withLock {
            val recheckNow = System.currentTimeMillis()
            if (!force && recheckNow - lastDiscoveryAttemptMs < 15_000L) return@withLock null
            lastDiscoveryAttemptMs = recheckNow

            val session = sessionStore.sessionFlow.first() ?: return@withLock null
            var expectedServerId = session.serverId.trim()
            if (expectedServerId.isBlank() && session.fallbackServerUrl.isNotBlank()) {
                expectedServerId = fetchServerId(session.fallbackServerUrl).orEmpty()
                if (expectedServerId.isNotBlank()) {
                    sessionStore.saveServerId(expectedServerId)
                }
            }

            val discovered = com.carlos.jellyfinclient.data.api.ServerDiscovery
                .discoverLocalServers(timeoutMs = 2000)
                .filter { it.address.isNotBlank() && !it.address.equals(failedUrl, ignoreCase = true) }
                .filter { candidate ->
                    expectedServerId.isBlank() ||
                        (candidate.id.isNotBlank() && candidate.id.equals(expectedServerId, ignoreCase = true))
                }

            val matched = discovered.firstOrNull { candidate ->
                if (expectedServerId.isNotBlank()) {
                    val actualId = fetchServerId(candidate.address)
                    actualId != null && actualId.equals(expectedServerId, ignoreCase = true)
                } else {
                    pingServer(candidate.address).isSuccess
                }
            } ?: return@withLock null
            val newUrl = matched.address
            if (expectedServerId.isBlank() && matched.id.isNotBlank()) {
                sessionStore.saveServerId(matched.id)
            }

            swapMutex.withLock {
                val latest = sessionStore.sessionFlow.first() ?: return@withLock
                if (failedUrl == null || latest.serverUrl.equals(failedUrl, ignoreCase = true)) {
                    val oldUrl = failedUrl ?: latest.serverUrl
                    cachedApi = null
                    cachedBaseUrl = null
                    cachedToken = null
                    sessionStore.updateServerUrl(
                        newServerUrl = newUrl,
                        fallbackUrl = latest.fallbackServerUrl.takeIf { it.isNotBlank() && !it.equals(newUrl, ignoreCase = true) },
                        replaceUrl = oldUrl,
                    )
                } else if (isLanUrl(latest.fallbackServerUrl) || latest.fallbackServerUrl.isBlank()) {
                    val oldFallback = latest.fallbackServerUrl
                    sessionStore.saveFallbackServerUrl(newUrl)
                    if (oldFallback.isNotBlank()) {
                        sessionStore.replaceSavedAccountServerUrl(oldFallback, newUrl)
                    }
                }
            }
            newUrl
        }
    }

    private fun createApi(serverUrl: String, deviceId: String, token: String?): JellyfinApi {
        val normalized = UrlUtils.normalizeServerUrl(serverUrl)
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalized && cachedToken == token && cachedDeviceId == deviceId) {
            return existing
        }
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        val allowedHost = runCatching { java.net.URI(normalized).host }.getOrNull()
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.secureConnectionSpecs)
            .followSslRedirects(false)
            .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
            .addInterceptor(
                AuthHeaderInterceptor(
                    deviceIdProvider = { deviceId },
                    tokenProvider = { token },
                    allowedHostProvider = { allowedHost },
                )
            )
            .addInterceptor(logging)
            .build()

        val api = Retrofit.Builder()
            .baseUrl("$normalized/")
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(JellyfinApi::class.java)

        cachedApi = api
        cachedBaseUrl = normalized
        cachedToken = token
        cachedDeviceId = deviceId
        return api
    }

    private suspend fun requireSessionAndApi(): Pair<JellyfinSession, JellyfinApi> {
        val session = sessionStore.sessionFlow.first()
            ?: error("No hay sesión activa")
        val api = createApi(session.serverUrl, session.deviceId, session.accessToken)
        return session to api
    }

    suspend fun currentSession(): JellyfinSession? = sessionStore.sessionFlow.first()

    suspend fun login(rawServerUrl: String, username: String, password: String): Result<JellyfinSession> = runCatching {
        val serverUrl = com.carlos.jellyfinclient.data.api.ConnectionSecurity.validateServerUrl(rawServerUrl).getOrThrow()
        require(username.isNotBlank()) { "Introduce tu usuario" }

        val deviceId = sessionStore.getOrCreateDeviceId()
        val authApi = createApi(serverUrl = serverUrl, deviceId = deviceId, token = null)
        val response = authApi.authenticateByName(
            AuthenticateByNameRequest(username = username.trim(), password = password)
        )
        val session = JellyfinSession(
            serverUrl = serverUrl,
            accessToken = response.accessToken,
            userId = response.user.id,
            userName = response.user.name,
            deviceId = deviceId,
        )
        sessionStore.saveSession(session)
        createApi(serverUrl = serverUrl, deviceId = deviceId, token = response.accessToken)
        session
    }

    suspend fun logout() {
        cachedApi = null
        cachedBaseUrl = null
        cachedToken = null
        sessionStore.clearSession()
    }

    private suspend fun <T> withFallback(block: suspend (JellyfinSession, JellyfinApi) -> T): Result<T> {
        var attemptedUrl: String? = null
        val first = runCatching {
            val (session, api) = requireSessionAndApi()
            attemptedUrl = session.serverUrl
            block(session, api)
        }
        if (first.isSuccess) return first
        if (first.exceptionOrNull() is java.io.IOException) {
            // 1. If the failing URL is a local LAN IP, re-scan LAN in case DHCP changed the server IP
            if (attemptedUrl != null && isLanUrl(attemptedUrl!!)) {
                val rediscovered = rediscoverLocalServer(failedUrl = attemptedUrl)
                if (rediscovered != null) {
                    val retried = runCatching {
                        val (session, api) = requireSessionAndApi()
                        block(session, api)
                    }
                    if (retried.isSuccess) return retried
                }
            }
            // 2. Otherwise fall back to the configured secondary URL (e.g. Tailscale)
            if (swapToFallbackServer(expectedCurrentUrl = attemptedUrl)) {
                val second = runCatching {
                    val (session, api) = requireSessionAndApi()
                    block(session, api)
                }
                if (second.isSuccess) return second
            }
        }
        return first
    }

    suspend fun getHomeFeed(): Result<HomeFeed> = withFallback { session, api ->
        val resume = api.getResumeItems(userId = session.userId, limit = 12).items
        val resumeIds = resume.map { it.id }.toSet()
        val nextUp = runCatching {
            api.getNextUp(userId = session.userId, limit = 12).items
                .filterNot { it.id in resumeIds }
        }.getOrDefault(emptyList())
        val latest = api.getLatestItems(userId = session.userId, limit = 18)
        val favorites = runCatching {
            api.getItems(
                userId = session.userId,
                includeItemTypes = "Movie,Series",
                filters = "IsFavorite",
                limit = 20,
            ).items
        }.getOrDefault(emptyList())
        HomeFeed(
            resumeItems = resume,
            latestItems = latest,
            favoriteItems = favorites,
            nextUpItems = nextUp,
        )
    }

    suspend fun getLibraries(): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getUserViews(session.userId).items.filter { view ->
            val type = view.collectionType?.lowercase().orEmpty()
            type !in setOf("playlists", "livetv", "music")
        }
    }

    suspend fun getLibraryItems(
        parentId: String,
        startIndex: Int = 0,
        limit: Int = 60,
        sortBy: String = "SortName",
        sortOrder: String = "Ascending",
        filters: String? = null,
        genres: String? = null,
        years: String? = null,
    ): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getItems(
            userId = session.userId,
            parentId = parentId,
            includeItemTypes = "Movie,Series,Video",
            filters = filters,
            genres = genres,
            years = years,
            sortBy = sortBy,
            sortOrder = sortOrder,
            startIndex = startIndex,
            limit = limit,
        ).items
    }

    suspend fun getItemsByPerson(personId: String): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getItems(
            userId = session.userId,
            personIds = personId,
            includeItemTypes = "Movie,Series",
            limit = 40,
        ).items
    }

    suspend fun getRandomUnplayedItem(parentId: String? = null): Result<BaseItemDto?> = withFallback { session, api ->
        api.getItems(
            userId = session.userId,
            parentId = parentId,
            includeItemTypes = "Movie,Series",
            filters = "IsUnplayed",
            sortBy = "Random",
            limit = 1,
        ).items.firstOrNull()
    }

    suspend fun switchToSavedAccount(account: SavedAccount) {
        val deviceId = sessionStore.getOrCreateDeviceId()
        cachedApi = null
        cachedBaseUrl = null
        cachedToken = null
        sessionStore.saveSession(
            JellyfinSession(
                serverUrl = account.serverUrl,
                accessToken = account.accessToken,
                userId = account.userId,
                userName = account.userName,
                deviceId = deviceId,
                fallbackServerUrl = account.fallbackServerUrl,
            )
        )
    }

    suspend fun removeSavedAccount(account: SavedAccount) {
        sessionStore.removeSavedAccount(account)
    }

    suspend fun moveSavedAccount(account: SavedAccount, delta: Int) {
        sessionStore.moveSavedAccount(account, delta)
    }

    suspend fun ensureActiveSessionSaved() {
        sessionStore.ensureActiveSessionSaved()
    }

    suspend fun setAccountPin(userId: String, serverUrl: String, pin: String?) {
        sessionStore.setAccountPin(userId = userId, serverUrl = serverUrl, pin = pin)
    }

    suspend fun setAccountAvatarColor(userId: String, serverUrl: String, colorIndex: Int) {
        sessionStore.setAccountAvatarColor(userId = userId, serverUrl = serverUrl, colorIndex = colorIndex)
    }

    suspend fun saveSmartDownloads(enabled: Boolean) {
        sessionStore.saveSmartDownloads(enabled)
    }

    suspend fun saveNewEpisodeAlerts(enabled: Boolean) {
        sessionStore.saveNewEpisodeAlerts(enabled)
    }

    suspend fun saveNormalizeAudio(enabled: Boolean) {
        sessionStore.saveNormalizeAudio(enabled)
    }

    suspend fun savePlayerBrightness(brightness: Float) {
        sessionStore.savePlayerBrightness(brightness)
    }

    suspend fun saveAutoSkipIntroCredits(enabled: Boolean) {
        sessionStore.saveAutoSkipIntroCredits(enabled)
    }

    /** Reads the Jellyfin server Id from /System/Info/Public to verify UDP discovery candidates. */
    private suspend fun fetchServerId(rawUrl: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val base = UrlUtils.normalizeServerUrl(rawUrl)
            if (base.isBlank()) return@runCatching null
            val client = OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.secureConnectionSpecs)
                .followSslRedirects(false)
                .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
                .build()
            val req = okhttp3.Request.Builder().url("$base/System/Info/Public").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val obj = json.decodeFromString<kotlinx.serialization.json.JsonObject>(body)
                (obj["Id"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    suspend fun search(
        query: String,
        includeItemTypes: String = "Movie,Series,Episode",
    ): Result<List<BaseItemDto>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        return withFallback { session, api ->
            api.getItems(
                userId = session.userId,
                searchTerm = trimmed,
                includeItemTypes = includeItemTypes,
                limit = 40,
            ).items
        }
    }

    suspend fun getItemDetail(itemId: String): Result<BaseItemDto> = withFallback { session, api ->
        api.getItemDetail(userId = session.userId, itemId = itemId)
    }

    suspend fun getSimilarItems(itemId: String): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getSimilarItems(itemId = itemId, userId = session.userId).items
    }

    suspend fun getSeasons(seriesId: String): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getSeasons(seriesId = seriesId, userId = session.userId).items
    }

    suspend fun getEpisodes(seriesId: String, seasonId: String?): Result<List<BaseItemDto>> = withFallback { session, api ->
        api.getEpisodes(seriesId = seriesId, userId = session.userId, seasonId = seasonId).items
    }

    suspend fun setPlayed(itemId: String, played: Boolean): Result<Boolean> = runCatching {
        val (session, api) = requireSessionAndApi()
        val updated = if (played) {
            api.markPlayed(session.userId, itemId)
        } else {
            api.markUnplayed(session.userId, itemId)
        }
        updated.played
    }

    suspend fun setFavorite(itemId: String, favorite: Boolean): Result<Boolean> = runCatching {
        val (session, api) = requireSessionAndApi()
        val updated = if (favorite) {
            api.markFavorite(session.userId, itemId)
        } else {
            api.unmarkFavorite(session.userId, itemId)
        }
        updated.isFavorite
    }

    suspend fun getMediaSegments(itemId: String): List<MediaSegmentDto> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.getMediaSegments(itemId).items
    }.getOrDefault(emptyList())

    suspend fun saveFallbackServerUrl(rawUrl: String) {
        sessionStore.saveFallbackServerUrl(UrlUtils.normalizeServerUrl(rawUrl))
    }

    suspend fun swapToFallbackServer(expectedCurrentUrl: String? = null): Boolean = swapMutex.withLock {
        val session = sessionStore.sessionFlow.first() ?: return@withLock false
        val fallback = UrlUtils.normalizeServerUrl(session.fallbackServerUrl)
        if (fallback.isBlank()) return@withLock false
        // Another concurrent request already swapped away from the failing URL.
        if (expectedCurrentUrl != null && session.serverUrl != expectedCurrentUrl) {
            return@withLock true
        }
        cachedApi = null
        cachedBaseUrl = null
        sessionStore.updateServerUrl(newServerUrl = fallback, fallbackUrl = session.serverUrl)
        true
    }

    suspend fun savePreferredAudioLang(lang: String) {
        sessionStore.savePreferredAudioLang(lang)
    }

    suspend fun savePreferredSubtitleLang(lang: String) {
        sessionStore.savePreferredSubtitleLang(lang)
    }

    suspend fun savePreferHls(preferHls: Boolean) {
        sessionStore.savePreferHls(preferHls)
    }

    suspend fun saveSubtitleStyle(scale: Float, background: Boolean) {
        sessionStore.saveSubtitleStyle(scale, background)
    }

    suspend fun saveAllowMeteredDownloads(allow: Boolean) {
        sessionStore.saveAllowMeteredDownloads(allow)
    }

    suspend fun savePreferMpv(preferMpv: Boolean) {
        sessionStore.savePreferMpv(preferMpv)
    }

    suspend fun saveAutoDeleteWatchedDownloads(autoDelete: Boolean) {
        sessionStore.saveAutoDeleteWatchedDownloads(autoDelete)
    }

    suspend fun getActiveRemoteSessions(): Result<List<SessionInfoDto>> = withFallback { session, api ->
        api.getSessions().filter {
            it.id.isNotBlank() && it.deviceId != session.deviceId
        }
    }

    suspend fun getAllSessions(): Result<List<SessionInfoDto>> = withFallback { _, api ->
        api.getSessions().filter { it.id.isNotBlank() }
    }

    suspend fun revokeDevice(deviceId: String): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.deleteDevice(deviceId)
    }

    suspend fun playOnRemoteSession(
        sessionId: String,
        itemId: String,
        startPositionMs: Long = 0L,
    ): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.playOnRemoteSession(
            sessionId = sessionId,
            playCommand = "PlayNow",
            itemIds = itemId,
            startPositionTicks = if (startPositionMs > 0L) UrlUtils.msToTicks(startPositionMs) else null,
        )
    }

    suspend fun sendRemotePlaystateCommand(
        sessionId: String,
        command: String,
        seekPositionMs: Long? = null,
    ): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.sendPlaystateCommand(
            sessionId = sessionId,
            command = command,
            seekPositionTicks = seekPositionMs?.let { UrlUtils.msToTicks(it) },
        )
    }

    suspend fun sendRemoteGeneralCommand(
        sessionId: String,
        command: String,
    ): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.sendGeneralCommand(sessionId = sessionId, command = command)
    }

    suspend fun reportCapabilities(): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.postCapabilities(com.carlos.jellyfinclient.data.api.ClientCapabilitiesRequest())
    }

    suspend fun searchRemoteSubtitles(
        itemId: String,
        language: String,
    ): Result<List<com.carlos.jellyfinclient.data.api.RemoteSubtitleInfoDto>> = withFallback { _, api ->
        api.searchRemoteSubtitles(itemId = itemId, language = language)
    }

    suspend fun downloadRemoteSubtitle(
        itemId: String,
        subtitleId: String,
    ): Result<Unit> = runCatching {
        val (_, api) = requireSessionAndApi()
        api.downloadRemoteSubtitle(itemId = itemId, subtitleId = subtitleId)
    }

    suspend fun getUserStats(): Result<UserStats> = withFallback { session, api ->
        val movies = runCatching {
            api.getItems(
                userId = session.userId,
                includeItemTypes = "Movie",
                filters = "IsPlayed",
                limit = 1,
            ).totalRecordCount
        }.getOrDefault(0)
        val episodes = runCatching {
            api.getItems(
                userId = session.userId,
                includeItemTypes = "Episode",
                filters = "IsPlayed",
                limit = 1,
            ).totalRecordCount
        }.getOrDefault(0)
        val favs = runCatching {
            api.getItems(
                userId = session.userId,
                includeItemTypes = "Movie,Series",
                filters = "IsFavorite",
                limit = 1,
            ).totalRecordCount
        }.getOrDefault(0)
        UserStats(watchedMovies = movies, watchedEpisodes = episodes, favorites = favs)
    }

    suspend fun saveAppSkin(skinId: String) {
        sessionStore.saveAppSkin(skinId)
    }

    /**
     * Pings both the active server URL and fallback URL in parallel on startup,
     * automatically switching to whichever responds faster (with a 15ms hysteresis).
     */
    suspend fun selectFastestServer(): String? = kotlinx.coroutines.coroutineScope {
        val session = sessionStore.sessionFlow.first() ?: return@coroutineScope null
        val fallback = session.fallbackServerUrl.trim()
        if (fallback.isBlank() || fallback.equals(session.serverUrl, ignoreCase = true)) {
            return@coroutineScope null
        }
        val currentDeferred = async { pingServer(session.serverUrl).getOrNull() }
        val fallbackDeferred = async { pingServer(fallback).getOrNull() }
        val currentMs = currentDeferred.await()
        val fallbackMs = fallbackDeferred.await()

        if (currentMs == null && isLanUrl(session.serverUrl)) {
            val rediscovered = rediscoverLocalServer(failedUrl = session.serverUrl)
            if (rediscovered != null) return@coroutineScope rediscovered
        }

        val shouldSwap = fallbackMs != null && (currentMs == null || fallbackMs + 15L < currentMs)
        if (shouldSwap) {
            swapMutex.withLock {
                val latest = sessionStore.sessionFlow.first() ?: return@withLock
                if (latest.serverUrl == session.serverUrl) {
                    cachedApi = null
                    cachedBaseUrl = null
                    cachedToken = null
                    sessionStore.updateServerUrl(fallback, session.serverUrl)
                }
            }
            return@coroutineScope fallback
        }
        null
    }

    /** Measures round-trip HTTP latency in milliseconds against /System/Info/Public. */
    suspend fun pingServer(rawUrl: String): Result<Long> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val base = UrlUtils.normalizeServerUrl(rawUrl)
            require(base.isNotBlank()) { "URL vacía" }
            val pingClient = OkHttpClient.Builder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .connectionSpecs(com.carlos.jellyfinclient.data.api.ConnectionSecurity.secureConnectionSpecs)
                .followSslRedirects(false)
                .addInterceptor(com.carlos.jellyfinclient.data.api.CleartextGuardInterceptor())
                .build()
            val req = okhttp3.Request.Builder()
                .url("$base/System/Info/Public")
                .build()
            val start = System.currentTimeMillis()
            pingClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                (System.currentTimeMillis() - start).coerceAtLeast(1L)
            }
        }
    }

    suspend fun reportPlaybackStart(itemId: String, mediaSourceId: String?, positionMs: Long, isDirectPlay: Boolean) {
        runCatching {
            val (_, api) = requireSessionAndApi()
            api.reportPlaybackStart(
                PlaybackStartRequest(
                    itemId = itemId,
                    mediaSourceId = mediaSourceId,
                    positionTicks = UrlUtils.msToTicks(positionMs),
                    playMethod = if (isDirectPlay) "DirectPlay" else "Transcode",
                )
            )
        }
    }

    suspend fun reportPlaybackProgress(
        itemId: String,
        mediaSourceId: String?,
        positionMs: Long,
        isPaused: Boolean,
        isDirectPlay: Boolean,
    ) {
        runCatching {
            val (_, api) = requireSessionAndApi()
            api.reportPlaybackProgress(
                PlaybackProgressRequest(
                    itemId = itemId,
                    mediaSourceId = mediaSourceId,
                    positionTicks = UrlUtils.msToTicks(positionMs),
                    isPaused = isPaused,
                    playMethod = if (isDirectPlay) "DirectPlay" else "Transcode",
                )
            )
        }
    }

    suspend fun reportPlaybackStopped(itemId: String, mediaSourceId: String?, positionMs: Long) {
        runCatching {
            val (_, api) = requireSessionAndApi()
            api.reportPlaybackStopped(
                PlaybackStopRequest(
                    itemId = itemId,
                    mediaSourceId = mediaSourceId,
                    positionTicks = UrlUtils.msToTicks(positionMs),
                )
            )
        }
    }
}
