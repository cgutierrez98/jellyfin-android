package com.carlos.jellyfinclient.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.data.local.OfflineDownloadState
import com.carlos.jellyfinclient.data.local.OfflineDownloadStatus
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import kotlinx.coroutines.delay
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.LoadingState
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.SectionHeader
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    itemId: String,
    onBack: () -> Unit,
    onPlayItem: (itemId: String, startMs: Long) -> Unit,
    onOpenDetail: (String) -> Unit = {},
    onOpenPerson: (personId: String, personName: String) -> Unit = { _, _ -> },
) {
    var item by remember(itemId) { mutableStateOf<BaseItemDto?>(null) }
    var seasons by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSeasonId by remember(itemId) { mutableStateOf<String?>(null) }
    var episodes by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var similarItems by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var played by remember(itemId) { mutableStateOf(false) }
    var favorite by remember(itemId) { mutableStateOf(false) }
    var loading by remember(itemId) { mutableStateOf(true) }
    var error by remember(itemId) { mutableStateOf<String?>(null) }
    var showCastDialog by remember { mutableStateOf(false) }
    var remoteSessions by remember { mutableStateOf<List<com.carlos.jellyfinclient.data.api.SessionInfoDto>>(emptyList()) }
    var castMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    var initialLoadDone by remember(itemId) { mutableStateOf(false) }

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
                    similarItems = repository.getSimilarItems(detail.id).getOrDefault(emptyList())
                }
                .onFailure { if (item == null) error = it.toUserFriendlyMessage("No se pudo cargar el detalle") }
            loading = false
            initialLoadDone = true
        }
    }

    LaunchedEffect(itemId) { load() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (initialLoadDone) {
            load()
        }
    }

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
        UrlUtils.buildPrimaryImageUrl(serverUrl, detail.id, detail.imageTags["Primary"], maxWidth = 800)
    }
    val posterUrl = UrlUtils.buildPrimaryImageUrl(serverUrl, detail.id, detail.imageTags["Primary"], maxWidth = 500)
    val resumeMs = UrlUtils.ticksToMs(detail.userData?.playbackPositionTicks ?: 0L)

    val context = LocalContext.current
    val appContainer = remember { (context.applicationContext as JellyfinApp).container }
    val offlineDownloads by appContainer.offlineDownloads.downloadsFlow.collectAsState()
    val currentSession by appContainer.repository.sessionFlow.collectAsState(initial = null)
    var downloadStatuses by remember { mutableStateOf<Map<String, OfflineDownloadStatus>>(emptyMap()) }

    LaunchedEffect(offlineDownloads) {
        while (true) {
            val map = offlineDownloads.associate { entry ->
                entry.itemId to (appContainer.offlineDownloads.getDownloadStatus(entry.itemId)
                    ?: OfflineDownloadStatus(OfflineDownloadState.FAILED, 0))
            }
            downloadStatuses = map
            val anyActive = map.values.any {
                it.state == OfflineDownloadState.PENDING || it.state == OfflineDownloadState.DOWNLOADING
            }
            if (!anyActive) break
            delay(1_000)
        }
    }

    val movieStatus = downloadStatuses[detail.id]

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
        contentPadding = PaddingValues(bottom = 36.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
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
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.35f),
                                0.55f to Color.Black.copy(alpha = 0.45f),
                                1.0f to JellyfinColors.Background,
                            )
                        ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .padding(start = 14.dp, top = 14.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White,
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AsyncImage(
                        model = rememberCrossfadeRequest(posterUrl),
                        contentDescription = detail.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(104.dp)
                            .height(154.dp)
                            .shadow(16.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(JellyfinColors.Surface)
                            .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(14.dp)),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.name,
                            style = MaterialTheme.typography.headlineSmall.copy(color = Color.White),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            detail.communityRating?.let { RatingBadge(it) }
                            val meta = listOfNotNull(
                                detail.productionYear?.toString(),
                                if (isSeries) "${seasons.size} temp." else UrlUtils.formatTicksReadable(detail.runTimeTicks).takeIf { it.isNotBlank() },
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnSurfaceSecondary),
                                )
                            }
                        }
                        if (detail.genres.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                detail.genres.take(3).forEach { genre ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.12f))
                                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val playEnabled = !isSeries || episodes.isNotEmpty()
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = {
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
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (playEnabled) Color.White else Color.White.copy(alpha = 0.4f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        val label = when {
                            isSeries -> "Reproducir episodio"
                            resumeMs > 5_000L -> "Reanudar ${UrlUtils.formatDurationMs(resumeMs)}"
                            else -> "Reproducir"
                        }
                        Text(label, color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = {
                                scope.launch {
                                    val nextFav = !favorite
                                    repository.setFavorite(detail.id, nextFav)
                                        .onSuccess { favorite = it }
                                        .onFailure {
                                            favorite = nextFav
                                            appContainer.offlineDownloads.queueUserAction(detail.id, "favorite", nextFav)
                                        }
                                }
                            })
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (favorite) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (favorite) JellyfinColors.Primary.copy(alpha = 0.55f) else JellyfinColors.Border,
                                RoundedCornerShape(6.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorito",
                            tint = if (favorite) JellyfinColors.Primary else JellyfinColors.Muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (!isSeries) {
                        val isActiveOrDone = movieStatus != null && movieStatus.state != OfflineDownloadState.FAILED
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = {
                                    if (movieStatus != null) {
                                        appContainer.offlineDownloads.deleteDownload(detail.id)
                                    } else {
                                        currentSession?.let { sess ->
                                            appContainer.offlineDownloads.enqueueDownload(sess, detail)
                                        }
                                    }
                                })
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when (movieStatus?.state) {
                                        OfflineDownloadState.COMPLETED -> JellyfinColors.Success.copy(alpha = 0.16f)
                                        OfflineDownloadState.DOWNLOADING,
                                        OfflineDownloadState.PENDING -> JellyfinColors.PrimarySoft
                                        OfflineDownloadState.FAILED -> JellyfinColors.Error.copy(alpha = 0.16f)
                                        null -> JellyfinColors.SurfaceElevated
                                    }
                                )
                                .border(
                                    1.dp,
                                    when (movieStatus?.state) {
                                        OfflineDownloadState.COMPLETED -> JellyfinColors.Success.copy(alpha = 0.5f)
                                        OfflineDownloadState.DOWNLOADING,
                                        OfflineDownloadState.PENDING -> JellyfinColors.Primary.copy(alpha = 0.5f)
                                        OfflineDownloadState.FAILED -> JellyfinColors.Error.copy(alpha = 0.5f)
                                        null -> JellyfinColors.Border
                                    },
                                    RoundedCornerShape(6.dp),
                                )
                                .padding(horizontal = if (isActiveOrDone && movieStatus?.state != OfflineDownloadState.COMPLETED) 10.dp else 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (movieStatus?.state) {
                                OfflineDownloadState.DOWNLOADING -> Text(
                                    text = "${movieStatus.progressPercent}%",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = JellyfinColors.PrimaryLight,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                OfflineDownloadState.PENDING -> Text(
                                    text = "0%",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = JellyfinColors.PrimaryLight,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                OfflineDownloadState.COMPLETED -> Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = "Descargado (toca para borrar)",
                                    tint = JellyfinColors.Success,
                                    modifier = Modifier.size(20.dp),
                                )
                                OfflineDownloadState.FAILED -> Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Error (toca para borrar)",
                                    tint = JellyfinColors.Error,
                                    modifier = Modifier.size(20.dp),
                                )
                                null -> Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Descargar",
                                    tint = JellyfinColors.Muted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .height(46.dp)
                            .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = {
                                scope.launch {
                                    val nextPlayed = !played
                                    repository.setPlayed(detail.id, nextPlayed)
                                        .onSuccess { played = it }
                                        .onFailure {
                                            played = nextPlayed
                                            appContainer.offlineDownloads.queueUserAction(detail.id, "played", nextPlayed)
                                        }
                                }
                            })
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (played) JellyfinColors.Success.copy(alpha = 0.16f) else JellyfinColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (played) JellyfinColors.Success.copy(alpha = 0.5f) else JellyfinColors.Border,
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (played) JellyfinColors.Success else JellyfinColors.Muted,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (played) "Visto" else "Marcar",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (played) JellyfinColors.Success else JellyfinColors.OnBackground,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }

                    // Send to Fire TV / Remote Jellyfin session
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = {
                                scope.launch {
                                    castMessage = null
                                    remoteSessions = repository.getActiveRemoteSessions().getOrDefault(emptyList())
                                    showCastDialog = true
                                }
                            })
                            .clip(RoundedCornerShape(6.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = "Enviar a TV",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (!detail.overview.isNullOrBlank()) {
                    Text(
                        text = detail.overview,
                        style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.OnSurfaceSecondary),
                    )
                }
            }
        }

        if (isSeries && seasons.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeader(
                        title = "Episodios",
                        trailing = "${episodes.size}",
                        modifier = Modifier.weight(1f),
                    )
                    if (episodes.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val nextThree = episodes.filter { it.userData?.played != true && downloadStatuses[it.id] == null }.take(3)
                        if (nextThree.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        currentSession?.let { sess ->
                                            nextThree.forEach { ep ->
                                                appContainer.offlineDownloads.enqueueDownload(sess, ep)
                                            }
                                        }
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JellyfinColors.SurfaceElevated)
                                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Próx. ${nextThree.size}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        val pendingCount = episodes.count { ep -> downloadStatuses[ep.id] == null }
                        if (pendingCount > 0) {
                            Row(
                                modifier = Modifier
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        currentSession?.let { sess ->
                                            episodes.filter { downloadStatuses[it.id] == null }.forEach { ep ->
                                                appContainer.offlineDownloads.enqueueDownload(sess, ep)
                                            }
                                        }
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JellyfinColors.PrimarySoft)
                                    .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = JellyfinColors.PrimaryLight,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Temporada ($pendingCount)",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = JellyfinColors.PrimaryLight,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            label = { Text(season.name, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = JellyfinColors.Surface,
                                labelColor = JellyfinColors.Muted,
                                selectedContainerColor = JellyfinColors.PrimarySoft,
                                selectedLabelColor = JellyfinColors.PrimaryLight,
                            ),
                        )
                    }
                    if (episodes.any { it.userData?.played != true }) {
                        item(key = "mark_season_played") {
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
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = JellyfinColors.SurfaceElevated,
                                    labelColor = JellyfinColors.Success,
                                ),
                            )
                        }
                    }
                }
            }

            items(episodes, key = { it.id }) { ep ->
                val epStatus = downloadStatuses[ep.id]
                EpisodeRow(
                    episode = ep,
                    serverUrl = serverUrl,
                    downloadStatus = epStatus,
                    onClick = {
                        onPlayItem(ep.id, UrlUtils.ticksToMs(ep.userData?.playbackPositionTicks ?: 0L))
                    },
                    onToggleDownload = {
                        if (epStatus != null) {
                            appContainer.offlineDownloads.deleteDownload(ep.id)
                        } else {
                            currentSession?.let { sess ->
                                appContainer.offlineDownloads.enqueueDownload(sess, ep)
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }

        // Cast / Reparto horizontal row
        val cast = detail.people
            .filter { it.type.equals("Actor", ignoreCase = true) || it.type.isBlank() }
            .distinctBy { "${it.id}_${it.name}" }
            .take(15)
        if (cast.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = "Reparto",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(cast, key = { "${it.id}_${it.name}" }) { person ->
                        Column(
                            modifier = Modifier
                                .width(74.dp)
                                .clickable(enabled = person.id.isNotBlank()) {
                                    onOpenPerson(person.id, person.name)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val personImg = if (!person.primaryImageTag.isNullOrBlank() && person.id.isNotBlank()) {
                                UrlUtils.buildPrimaryImageUrl(serverUrl, person.id, person.primaryImageTag, maxWidth = 180)
                            } else ""
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(JellyfinColors.SurfaceElevated)
                                    .border(1.dp, JellyfinColors.Border, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (personImg.isNotBlank()) {
                                    AsyncImage(
                                        model = rememberCrossfadeRequest(personImg),
                                        contentDescription = person.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = person.name.firstOrNull()?.uppercase() ?: "?",
                                        color = JellyfinColors.Muted,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = JellyfinColors.OnBackground,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            person.role?.takeIf { it.isNotBlank() }?.let { role ->
                                Text(
                                    text = role,
                                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Similar items rail
        if (similarItems.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(
                    title = "Similares",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(similarItems, key = { "sim_${it.id}" }) { sim ->
                        PosterCard(
                            item = sim,
                            serverUrl = serverUrl,
                            onClick = { onOpenDetail(sim.id) },
                            modifier = Modifier.width(114.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCastDialog) {
        AlertDialog(
            onDismissRequest = { showCastDialog = false },
            containerColor = JellyfinColors.Surface,
            title = { Text("Enviar a otro dispositivo", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    castMessage?.let {
                        Text(it, color = JellyfinColors.Success, style = MaterialTheme.typography.bodySmall)
                    }
                    // Native Google Cast / Chromecast (safely skipped on Fire TV without Play Services)
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    if (com.carlos.jellyfinclient.cast.GoogleCastHelper.isAvailable(ctx)) {
                        val connectedName = com.carlos.jellyfinclient.cast.GoogleCastHelper.connectedDeviceName(ctx)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(JellyfinColors.SurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Google Cast (Chromecast)", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = connectedName?.let { "Conectado a $it" } ?: "Toca el icono para elegir TV",
                                    color = if (connectedName != null) JellyfinColors.Success else JellyfinColors.Muted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            androidx.compose.ui.viewinterop.AndroidView(
                                factory = { c ->
                                    val themedCtx = android.view.ContextThemeWrapper(
                                        c,
                                        androidx.appcompat.R.style.Theme_AppCompat_NoActionBar,
                                    )
                                    runCatching {
                                        androidx.mediarouter.app.MediaRouteButton(themedCtx).apply {
                                            runCatching {
                                                com.google.android.gms.cast.framework.CastButtonFactory.setUpMediaRouteButton(themedCtx, this)
                                            }
                                        }
                                    }.getOrElse {
                                        android.view.View(c)
                                    }
                                },
                            )
                        }
                        if (connectedName != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JellyfinColors.PrimarySoft)
                                    .clickable {
                                        scope.launch {
                                            val session = repository.currentSession()
                                            if (session != null) {
                                                val startMs = UrlUtils.ticksToMs(detail.userData?.playbackPositionTicks ?: 0L)
                                                val streamUrl = UrlUtils.buildDirectPlayUrl(
                                                    serverUrl = session.serverUrl,
                                                    itemId = detail.id,
                                                    mediaSourceId = detail.mediaSources.firstOrNull()?.id ?: detail.id,
                                                    accessToken = session.accessToken,
                                                )
                                                val imgUrl = UrlUtils.buildPrimaryImageUrl(session.serverUrl, detail.id, detail.imageTags["Primary"])
                                                com.carlos.jellyfinclient.cast.GoogleCastHelper.loadMedia(
                                                    context = ctx,
                                                    title = detail.name,
                                                    subtitle = detail.seriesName.orEmpty(),
                                                    imageUrl = imgUrl,
                                                    streamUrl = streamUrl,
                                                    startPositionMs = startMs,
                                                ).onSuccess { name -> castMessage = "Reproduciendo en $name" }
                                                    .onFailure { err -> castMessage = err.localizedMessage ?: "Error en Cast" }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Cast, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                                Text("Enviar a $connectedName", color = JellyfinColors.PrimaryLight, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (remoteSessions.isEmpty()) {
                        Text(
                            "No hay otros dispositivos Jellyfin activos ahora mismo (abre CStream en el Fire TV Stick primero).",
                            color = JellyfinColors.Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        remoteSessions.forEach { sess ->
                            val label = listOfNotNull(
                                sess.deviceName.takeIf { it.isNotBlank() },
                                sess.client.takeIf { it.isNotBlank() },
                            ).joinToString(" • ").ifBlank { sess.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JellyfinColors.SurfaceElevated)
                                    .clickable {
                                        scope.launch {
                                            val startMs = UrlUtils.ticksToMs(detail.userData?.playbackPositionTicks ?: 0L)
                                            repository.playOnRemoteSession(sess.id, detail.id, startMs)
                                                .onSuccess { castMessage = "Enviado a $label" }
                                                .onFailure { castMessage = "No se pudo enviar" }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Cast, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                                Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCastDialog = false }) {
                    Text("Cerrar", color = JellyfinColors.PrimaryLight)
                }
            },
        )
    }
}

@Composable
private fun EpisodeRow(
    episode: BaseItemDto,
    serverUrl: String,
    downloadStatus: OfflineDownloadStatus?,
    onClick: () -> Unit,
    onToggleDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbUrl = UrlUtils.buildPrimaryImageUrl(
        serverUrl = serverUrl,
        itemId = episode.id,
        tag = episode.imageTags["Primary"],
        maxWidth = 360,
    )
    val progress = episode.userData?.playedPercentage?.toFloat()?.div(100f)?.coerceIn(0f, 1f) ?: 0f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(JellyfinColors.Surface)
            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(JellyfinColors.SurfaceElevated),
        ) {
            AsyncImage(
                model = rememberCrossfadeRequest(thumbUrl),
                contentDescription = episode.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            episode.indexNumber?.let { num ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "$num",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            if (progress > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(JellyfinColors.PrimaryLight),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.name,
                style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            val runtime = UrlUtils.formatTicksReadable(episode.runTimeTicks)
            val suffix = if (episode.userData?.played == true) " • Visto" else ""
            Text(
                text = "$runtime$suffix".trim(' ', '•'),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (episode.userData?.played == true) JellyfinColors.Success else JellyfinColors.Muted,
                ),
            )
        }
        Box(
            modifier = Modifier
                .height(34.dp)
                .tvFocusable(shape = CircleShape, onClick = onToggleDownload)
                .clip(CircleShape)
                .background(
                    when (downloadStatus?.state) {
                        OfflineDownloadState.COMPLETED -> JellyfinColors.Success.copy(alpha = 0.18f)
                        OfflineDownloadState.DOWNLOADING,
                        OfflineDownloadState.PENDING -> JellyfinColors.PrimarySoft
                        OfflineDownloadState.FAILED -> JellyfinColors.Error.copy(alpha = 0.16f)
                        null -> JellyfinColors.SurfaceElevated
                    }
                )
                .padding(horizontal = if (downloadStatus?.state == OfflineDownloadState.DOWNLOADING || downloadStatus?.state == OfflineDownloadState.PENDING) 9.dp else 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (downloadStatus?.state) {
                OfflineDownloadState.DOWNLOADING -> Text(
                    text = "${downloadStatus.progressPercent}%",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = JellyfinColors.PrimaryLight,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                OfflineDownloadState.PENDING -> Text(
                    text = "0%",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = JellyfinColors.PrimaryLight,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                OfflineDownloadState.COMPLETED -> Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = "Descargado (toca para borrar)",
                    tint = JellyfinColors.Success,
                    modifier = Modifier.size(18.dp),
                )
                OfflineDownloadState.FAILED -> Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Error (toca para borrar)",
                    tint = JellyfinColors.Error,
                    modifier = Modifier.size(18.dp),
                )
                null -> Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Descargar episodio",
                    tint = JellyfinColors.Muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(JellyfinColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Reproducir",
                tint = JellyfinColors.PrimaryLight,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
