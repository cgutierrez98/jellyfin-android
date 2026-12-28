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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.LoadingState
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun TvDetailScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    itemId: String,
    onBack: () -> Unit,
    onPlayItem: (itemId: String, startMs: Long) -> Unit,
) {
    var item by remember(itemId) { mutableStateOf<BaseItemDto?>(null) }
    var seasons by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSeasonId by remember(itemId) { mutableStateOf<String?>(null) }
    var episodes by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var played by remember(itemId) { mutableStateOf(false) }
    var favorite by remember(itemId) { mutableStateOf(false) }
    var loading by remember(itemId) { mutableStateOf(true) }
    var error by remember(itemId) { mutableStateOf<String?>(null) }
    var initialLoadDone by remember(itemId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun load() {
        if (item == null) loading = true
        error = null
        scope.launch {
            repository.getItemDetail(itemId)
                .onSuccess { detail ->
                    item = detail
                    played = detail.userData?.played == true
                    favorite = detail.userData?.isFavorite == true
                    if (detail.type.equals("Series", ignoreCase = true)) {
                        val sList = repository.getSeasons(detail.id).getOrDefault(emptyList())
                        seasons = sList
                        val activeSeason = selectedSeasonId ?: sList.firstOrNull()?.id
                        selectedSeasonId = activeSeason
                        episodes = repository.getEpisodes(detail.id, activeSeason).getOrDefault(emptyList())
                    }
                }
                .onFailure { if (item == null) error = it.toUserFriendlyMessage("No se pudo cargar el detalle") }
            loading = false
            initialLoadDone = true
        }
    }

    LaunchedEffect(itemId) { load() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (initialLoadDone) load() }

    if (loading && item == null) {
        LoadingState()
        return
    }
    if (error != null && item == null) {
        ErrorState(message = error.orEmpty(), onRetry = { load() })
        return
    }

    val detail = item ?: return
    val isSeries = detail.type.equals("Series", ignoreCase = true)
    val backdropId = detail.parentBackdropItemId ?: detail.seriesId ?: detail.id
    val backdropTag = detail.backdropImageTags.firstOrNull() ?: detail.parentBackdropImageTags.firstOrNull()
    val backdropUrl = if (backdropTag != null) {
        UrlUtils.buildBackdropImageUrl(serverUrl, backdropId, backdropTag, maxWidth = 1280)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, detail.id, detail.imageTags["Primary"], maxWidth = 900)
    }
    val posterUrl = UrlUtils.buildPrimaryImageUrl(serverUrl, detail.id, detail.imageTags["Primary"], maxWidth = 500)
    val resumeMs = UrlUtils.ticksToMs(detail.userData?.playbackPositionTicks ?: 0L)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
        contentPadding = PaddingValues(bottom = 42.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
            ) {
                AsyncImage(
                    model = rememberCrossfadeRequest(backdropUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to JellyfinColors.Background.copy(alpha = 0.96f),
                                0.65f to JellyfinColors.Background.copy(alpha = 0.65f),
                                1.0f to Color.Transparent,
                            )
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.6f to Color.Transparent,
                                1.0f to JellyfinColors.Background,
                            )
                        ),
                )

                Box(
                    modifier = Modifier
                        .padding(start = 36.dp, top = 20.dp)
                        .size(42.dp)
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onBack)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 36.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AsyncImage(
                        model = rememberCrossfadeRequest(posterUrl),
                        contentDescription = detail.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(134.dp)
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(12.dp)),
                    )
                    Spacer(modifier = Modifier.width(24.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(0.75f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = detail.name,
                            color = Color.White,
                            fontSize = 32.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            detail.communityRating?.let { RatingBadge(it) }
                            val meta = listOfNotNull(
                                detail.productionYear?.toString(),
                                if (isSeries) "${seasons.size} temp." else UrlUtils.formatTicksReadable(detail.runTimeTicks).takeIf { it.isNotBlank() },
                                detail.genres.take(3).joinToString(" • ").takeIf { it.isNotBlank() },
                            ).joinToString("  •  ")
                            Text(text = meta, style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.OnSurfaceSecondary))
                        }
                        if (!detail.overview.isNullOrBlank()) {
                            Text(
                                text = detail.overview,
                                style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.OnSurfaceSecondary),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val playEnabled = !isSeries || episodes.isNotEmpty()
                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                        if (!playEnabled) return@tvFocusable
                                        if (isSeries) {
                                            val nextEp = episodes.firstOrNull { it.userData?.played != true } ?: episodes.firstOrNull()
                                            if (nextEp != null) {
                                                onPlayItem(nextEp.id, UrlUtils.ticksToMs(nextEp.userData?.playbackPositionTicks ?: 0L))
                                            }
                                        } else {
                                            onPlayItem(detail.id, resumeMs)
                                        }
                                    })
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (playEnabled) Color.White else Color.White.copy(alpha = 0.4f))
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black)
                                val label = when {
                                    isSeries -> "Reproducir episodio"
                                    resumeMs > 5_000L -> "Reanudar ${UrlUtils.formatDurationMs(resumeMs)}"
                                    else -> "Reproducir"
                                }
                                Text(label, color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                        scope.launch {
                                            repository.setFavorite(detail.id, !favorite).onSuccess { favorite = it }
                                        }
                                    })
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (favorite) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (favorite) JellyfinColors.Primary else Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(if (favorite) "Favorito" else "Añadir", color = Color.White, fontWeight = FontWeight.Medium)
                            }
                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                        scope.launch {
                                            repository.setPlayed(detail.id, !played).onSuccess { played = it }
                                        }
                                    })
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (played) JellyfinColors.Success.copy(alpha = 0.2f) else JellyfinColors.SurfaceElevated)
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Visto",
                                    tint = if (played) JellyfinColors.Success else Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(if (played) "Visto" else "Marcar", color = Color.White, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        if (isSeries && seasons.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(seasons, key = { it.id }) { season ->
                        val selected = season.id == selectedSeasonId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedSeasonId = season.id
                                scope.launch {
                                    episodes = repository.getEpisodes(detail.id, season.id).getOrDefault(emptyList())
                                }
                            },
                            label = { Text(season.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = JellyfinColors.Surface,
                                labelColor = JellyfinColors.Muted,
                                selectedContainerColor = JellyfinColors.PrimarySoft,
                                selectedLabelColor = JellyfinColors.PrimaryLight,
                            ),
                        )
                    }
                    if (episodes.any { it.userData?.played != true }) {
                        item(key = "tv_mark_season_played") {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    scope.launch {
                                        episodes.filter { it.userData?.played != true }.forEach { ep ->
                                            repository.setPlayed(ep.id, true)
                                        }
                                        val seasonId = selectedSeasonId
                                        if (seasonId != null) {
                                            episodes = repository.getEpisodes(detail.id, seasonId).getOrDefault(episodes)
                                        }
                                    }
                                },
                                label = { Text("Marcar temp. vista") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = JellyfinColors.SurfaceElevated,
                                    labelColor = JellyfinColors.Success,
                                ),
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(episodes, key = { it.id }) { ep ->
                        val thumbUrl = UrlUtils.buildPrimaryImageUrl(serverUrl, ep.id, ep.imageTags["Primary"], maxWidth = 480)
                        val progress = ep.userData?.playedPercentage?.toFloat()?.div(100f)?.coerceIn(0f, 1f) ?: 0f
                        Column(
                            modifier = Modifier
                                .width(260.dp)
                                .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = {
                                    onPlayItem(ep.id, UrlUtils.ticksToMs(ep.userData?.playbackPositionTicks ?: 0L))
                                }),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(146.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(JellyfinColors.Surface),
                            ) {
                                AsyncImage(
                                    model = rememberCrossfadeRequest(thumbUrl),
                                    contentDescription = ep.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (progress > 0.02f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .background(Color.White.copy(alpha = 0.25f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress)
                                                .height(4.dp)
                                                .background(JellyfinColors.Primary),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${ep.indexNumber?.let { "$it. " }.orEmpty()}${ep.name}",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = UrlUtils.formatTicksReadable(ep.runTimeTicks),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}
