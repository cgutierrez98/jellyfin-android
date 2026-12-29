package com.carlos.jellyfinclient.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.data.repository.HomeFeed
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.LoadingState
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.ResumeCard
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.home.DisneyHubRow
import com.carlos.jellyfinclient.ui.home.PrimeCategoryPills
import com.carlos.jellyfinclient.ui.home.WideMediaCard
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun TvHomeScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenDetail: (String) -> Unit,
    onPlayItem: (itemId: String, startMs: Long) -> Unit,
) {
    var feed by remember { mutableStateOf<HomeFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var initialLoadDone by remember { mutableStateOf(false) }
    var skinFilter by remember { mutableStateOf("All") }
    val activeSkin = JellyfinColors.activeSkin
    val scope = rememberCoroutineScope()

    fun matchesFilter(item: BaseItemDto): Boolean = when (skinFilter) {
        "Movie" -> item.type.equals("Movie", ignoreCase = true)
        "Series" -> item.type.equals("Series", ignoreCase = true) || item.type.equals("Episode", ignoreCase = true)
        "Favorite" -> item.userData?.isFavorite == true
        else -> true
    }

    fun load() {
        if (feed == null) loading = true
        error = null
        scope.launch {
            repository.getHomeFeed()
                .onSuccess { feed = it }
                .onFailure { if (feed == null) error = it.toUserFriendlyMessage("Error cargando inicio") }
            loading = false
            initialLoadDone = true
        }
    }

    LaunchedEffect(Unit) { load() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (initialLoadDone) load()
    }

    if (loading && feed == null) {
        LoadingState()
        return
    }
    if (error != null && feed == null) {
        ErrorState(message = error.orEmpty(), onRetry = { load() })
        return
    }

    val currentFeed = feed ?: return
    val hero = currentFeed.resumeItems.firstOrNull() ?: currentFeed.latestItems.firstOrNull()
    var focusedPreviewItem by remember { mutableStateOf<BaseItemDto?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
        contentPadding = PaddingValues(bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        hero?.let { item ->
            item {
                TvHeroBanner(
                    item = item,
                    serverUrl = serverUrl,
                    isResume = currentFeed.resumeItems.isNotEmpty(),
                    onPlay = {
                        val startMs = UrlUtils.ticksToMs(item.userData?.playbackPositionTicks ?: 0L)
                        if (item.type.equals("Series", ignoreCase = true)) {
                            onOpenDetail(item.id)
                        } else {
                            onPlayItem(item.id, startMs)
                        }
                    },
                    onDetails = { onOpenDetail(item.id) },
                )
            }
        }

        if (activeSkin == AppSkin.DISNEY) {
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    DisneyHubRow(
                        activeFilter = skinFilter,
                        onSelect = { skinFilter = it },
                        onRandom = {
                            scope.launch {
                                repository.getRandomUnplayedItem().onSuccess { pick ->
                                    if (pick != null) onOpenDetail(pick.id)
                                }
                            }
                        },
                    )
                }
            }
        } else if (activeSkin == AppSkin.PRIME) {
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    PrimeCategoryPills(
                        activeFilter = skinFilter,
                        onSelect = { skinFilter = it },
                        onRandom = {
                            scope.launch {
                                repository.getRandomUnplayedItem().onSuccess { pick ->
                                    if (pick != null) onOpenDetail(pick.id)
                                }
                            }
                        },
                    )
                }
            }
        }

        if (currentFeed.resumeItems.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Seguir viendo",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(currentFeed.resumeItems, key = { it.id }) { item ->
                            ResumeCard(
                                item = item,
                                serverUrl = serverUrl,
                                onClick = {
                                    if (item.type.equals("Episode", ignoreCase = true)) {
                                        val startMs = UrlUtils.ticksToMs(item.userData?.playbackPositionTicks ?: 0L)
                                        onPlayItem(item.id, startMs)
                                    } else {
                                        onOpenDetail(item.id)
                                    }
                                },
                                modifier = Modifier.width(260.dp).height(148.dp),
                            )
                        }
                    }
                }
            }
        }

        if (currentFeed.nextUpItems.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Siguiente episodio",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(currentFeed.nextUpItems, key = { "tv_next_${it.id}" }) { item ->
                            ResumeCard(
                                item = item,
                                serverUrl = serverUrl,
                                onClick = { onPlayItem(item.id, 0L) },
                                modifier = Modifier.width(260.dp).height(148.dp),
                            )
                        }
                    }
                }
            }
        }

        val filteredFavs = currentFeed.favoriteItems.filter { matchesFilter(it) }
        if (filteredFavs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (activeSkin == AppSkin.DISNEY) "Mi lista" else "Mis favoritos",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(filteredFavs, key = { "tv_fav_${it.id}" }) { item ->
                            if (activeSkin == AppSkin.PRIME || activeSkin == AppSkin.APPLE_TV) {
                                WideMediaCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onClick = { onOpenDetail(item.id) },
                                    modifier = Modifier.width(260.dp),
                                )
                            } else {
                                PosterCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onClick = { onOpenDetail(item.id) },
                                    onFocusChanged = { focused ->
                                        if (focused) focusedPreviewItem = item
                                        else if (focusedPreviewItem?.id == item.id) focusedPreviewItem = null
                                    },
                                    modifier = Modifier.width(146.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        val filteredLatest = currentFeed.latestItems.filter { matchesFilter(it) }
        if (filteredLatest.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (activeSkin == AppSkin.DISNEY) "Recomendado para ti" else "Añadido recientemente",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(filteredLatest, key = { "tv_latest_${it.id}" }) { item ->
                            if (activeSkin == AppSkin.PRIME || activeSkin == AppSkin.APPLE_TV) {
                                WideMediaCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onClick = { onOpenDetail(item.id) },
                                    modifier = Modifier.width(260.dp),
                                )
                            } else {
                                PosterCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onClick = { onOpenDetail(item.id) },
                                    onFocusChanged = { focused ->
                                        if (focused) focusedPreviewItem = item
                                        else if (focusedPreviewItem?.id == item.id) focusedPreviewItem = null
                                    },
                                    modifier = Modifier.width(146.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    TvPosterPreviewOverlay(focusedItem = focusedPreviewItem, serverUrl = serverUrl)
    }
}

@Composable
private fun TvHeroBanner(
    item: BaseItemDto,
    serverUrl: String,
    isResume: Boolean,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val backdropId = item.parentBackdropItemId ?: item.seriesId ?: item.id
    val backdropTag = item.backdropImageTags.firstOrNull() ?: item.parentBackdropImageTags.firstOrNull()
    val imageUrl = if (backdropTag != null) {
        UrlUtils.buildBackdropImageUrl(serverUrl, backdropId, backdropTag, maxWidth = 1280)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 900)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .background(JellyfinColors.Surface),
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(imageUrl),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Left-to-right scrim for crisp TV legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to JellyfinColors.Background.copy(alpha = 0.96f),
                        0.55f to JellyfinColors.Background.copy(alpha = 0.65f),
                        1.0f to Color.Transparent,
                    )
                ),
        )
        // Bottom scrim blending into background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1.0f to JellyfinColors.Background,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.58f)
                .padding(horizontal = 36.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item.communityRating?.let { RatingBadge(it) }
                val meta = listOfNotNull(
                    item.productionYear?.toString(),
                    UrlUtils.formatTicksReadable(item.runTimeTicks).takeIf { it.isNotBlank() },
                    item.genres.take(2).joinToString(" • ").takeIf { it.isNotBlank() },
                ).joinToString("  •  ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.OnSurfaceSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!item.overview.isNullOrBlank()) {
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.OnSurfaceSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = onPlay)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(24.dp))
                    Text(
                        text = if (isResume) "Reanudar" else "Reproducir",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = onDetails)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC2B2B2B))
                        .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(8.dp))
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Más información",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}
