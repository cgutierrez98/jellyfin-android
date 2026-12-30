package com.carlos.jellyfinclient.data.api

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface JellyfinApi {
    @POST("Users/AuthenticateByName")
    suspend fun authenticateByName(
        @Body request: AuthenticateByNameRequest,
    ): AuthenticationResponse

    @GET("Users/{userId}/Views")
    suspend fun getUserViews(
        @Path("userId") userId: String,
    ): ItemsResponse

    @GET("Users/{userId}/Items/Resume")
    suspend fun getResumeItems(
        @Path("userId") userId: String,
        @Query("Limit") limit: Int = 12,
        @Query("Recursive") recursive: Boolean = true,
        @Query("MediaTypes") mediaTypes: String = "Video",
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @GET("Users/{userId}/Items/Latest")
    suspend fun getLatestItems(
        @Path("userId") userId: String,
        @Query("Limit") limit: Int = 18,
        @Query("IncludeItemTypes") includeItemTypes: String = "Movie,Series",
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): List<BaseItemDto>

    @GET("Users/{userId}/Items")
    suspend fun getItems(
        @Path("userId") userId: String,
        @Query("ParentId") parentId: String? = null,
        @Query("SearchTerm") searchTerm: String? = null,
        @Query("IncludeItemTypes") includeItemTypes: String? = null,
        @Query("Filters") filters: String? = null,
        @Query("PersonIds") personIds: String? = null,
        @Query("Genres") genres: String? = null,
        @Query("Years") years: String? = null,
        @Query("Recursive") recursive: Boolean = true,
        @Query("SortBy") sortBy: String = "SortName",
        @Query("SortOrder") sortOrder: String = "Ascending",
        @Query("StartIndex") startIndex: Int = 0,
        @Query("Limit") limit: Int = 60,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @GET("Users/{userId}/Items/{itemId}")
    suspend fun getItemDetail(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
        @Query("Fields") fields: String = DETAIL_FIELDS,
    ): BaseItemDto

    @GET("Items/{itemId}/Similar")
    suspend fun getSimilarItems(
        @Path("itemId") itemId: String,
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 12,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @GET("Shows/NextUp")
    suspend fun getNextUp(
        @Query("UserId") userId: String,
        @Query("Limit") limit: Int = 12,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @GET("Shows/{seriesId}/Seasons")
    suspend fun getSeasons(
        @Path("seriesId") seriesId: String,
        @Query("UserId") userId: String,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @GET("Shows/{seriesId}/Episodes")
    suspend fun getEpisodes(
        @Path("seriesId") seriesId: String,
        @Query("UserId") userId: String,
        @Query("SeasonId") seasonId: String? = null,
        @Query("Fields") fields: String = DEFAULT_FIELDS,
    ): ItemsResponse

    @POST("Users/{userId}/PlayedItems/{itemId}")
    suspend fun markPlayed(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    ): UserDataDto

    @DELETE("Users/{userId}/PlayedItems/{itemId}")
    suspend fun markUnplayed(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    ): UserDataDto

    @POST("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun markFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    ): UserDataDto

    @DELETE("Users/{userId}/FavoriteItems/{itemId}")
    suspend fun unmarkFavorite(
        @Path("userId") userId: String,
        @Path("itemId") itemId: String,
    ): UserDataDto

    @GET("MediaSegments/{itemId}")
    suspend fun getMediaSegments(
        @Path("itemId") itemId: String,
    ): MediaSegmentsResponse

    @POST("Sessions/Playing")
    suspend fun reportPlaybackStart(@Body request: PlaybackStartRequest)

    @POST("Sessions/Playing/Progress")
    suspend fun reportPlaybackProgress(@Body request: PlaybackProgressRequest)

    @POST("Sessions/Playing/Stopped")
    suspend fun reportPlaybackStopped(@Body request: PlaybackStopRequest)

    @GET("Sessions")
    suspend fun getSessions(): List<SessionInfoDto>

    @DELETE("Devices")
    suspend fun deleteDevice(
        @Query("id") deviceId: String,
    )

    @POST("Sessions/{sessionId}/Playing")
    suspend fun playOnRemoteSession(
        @Path("sessionId") sessionId: String,
        @Query("PlayCommand") playCommand: String = "PlayNow",
        @Query("ItemIds") itemIds: String,
        @Query("StartPositionTicks") startPositionTicks: Long? = null,
    )

    @POST("Sessions/{sessionId}/Playing/{command}")
    suspend fun sendPlaystateCommand(
        @Path("sessionId") sessionId: String,
        @Path("command") command: String,
        @Query("seekPositionTicks") seekPositionTicks: Long? = null,
    )

    @POST("Sessions/{sessionId}/Command/{command}")
    suspend fun sendGeneralCommand(
        @Path("sessionId") sessionId: String,
        @Path("command") command: String,
    )

    @POST("Sessions/Capabilities/Full")
    suspend fun postCapabilities(
        @Body capabilities: ClientCapabilitiesRequest,
    )

    @GET("Items/{itemId}/RemoteSearch/Subtitles/{language}")
    suspend fun searchRemoteSubtitles(
        @Path("itemId") itemId: String,
        @Path("language") language: String,
    ): List<RemoteSubtitleInfoDto>

    @POST("Items/{itemId}/RemoteSearch/Subtitles/{subtitleId}")
    suspend fun downloadRemoteSubtitle(
        @Path("itemId") itemId: String,
        @Path("subtitleId") subtitleId: String,
    )

    companion object {
        const val DEFAULT_FIELDS = "PrimaryImageAspectRatio,Overview,Genres,DateCreated,MediaSources,UserData"
        const val DETAIL_FIELDS = "Overview,Genres,DateCreated,MediaSources,UserData,ChildCount,People"
    }
}
