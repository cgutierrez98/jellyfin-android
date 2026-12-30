package com.carlos.jellyfinclient.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.repository.HomeFeed
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.DownloadDone
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.ItemQuickActionsDialog
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.ResumeCard
import com.carlos.jellyfinclient.ui.components.ShimmerBox
import com.carlos.jellyfinclient.ui.components.TvRemoteDialog
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import com.carlos.jellyfinclient.widget.ResumeWidgetStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenDetail: (String) -> Unit,
    onPlayItem: (itemId: String, startMs: Long) -> Unit,
) {
    var feed by remember { mutableStateOf<HomeFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    var initialLoadDone by remember { mutableStateOf(false) }
    var skinFilter by remember { mutableStateOf("All") }
    val activeSkin = JellyfinColors.activeSkin

    fun matchesFilter(item: BaseItemDto): Boolean = when (skinFilter) {
        "Movie" -> item.type.equals("Movie", ignoreCase = true)
        "Series" -> item.type.equals("Series", ignoreCase = true) || item.type.equals("Episode", ignoreCase = true)
        "Favorite" -> item.userData?.isFavorite == true
        else -> true
    }

    val context = LocalContext.current
    val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }

    fun load(isRefresh: Boolean = false) {
        if (isRefresh) refreshing = true else if (feed == null) loading = true
        error = null
        scope.launch {
            repository.getHomeFeed()
                .onSuccess {
                    feed = it
                    offlineManager.syncPendingProgress(repository)
                    it.resumeItems.firstOrNull()?.let { first ->
                        val sub = if (first.seriesName != null) {
                            "${first.seriesName} • T${first.parentIndexNumber ?: 1}:E${first.indexNumber ?: 1}"
                        } else {
                            first.productionYear?.toString() ?: "Película"
                        }
                        ResumeWidgetStore.saveLatest(
                            context = context,
                            itemId = first.id,
                            title = first.name,
                            subtitle = sub,
                            positionMs = UrlUtils.ticksToMs(first.userData?.playbackPositionTicks ?: 0L),
                        )
                    }
                }
                .onFailure { if (feed == null) error = it.toUserFriendlyMessage("Error cargando inicio") }
            loading = false
            refreshing = false
            initialLoadDone = true
        }
    }

    LaunchedEffect(Unit) { load() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (initialLoadDone) {
            load(isRefresh = false)
        }
    }

    if (loading && feed == null) {
        HomeSkeleton()
        return
    }
    if (error != null && feed == null) {
        val context = LocalContext.current
        val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }
        val downloads by offlineManager.downloadsFlow.collectAsState()
        val sessionSnapshot by repository.sessionFlow.collectAsState(initial = null)
        val hasTailscaleFallback = sessionSnapshot?.fallbackServerUrl?.isNotBlank() == true
        val retryTailscale: () -> Unit = {
            scope.launch {
                repository.swapToFallbackServer()
                load()
            }
        }
        if (downloads.isEmpty()) {
            ErrorState(
                message = error.orEmpty(),
                onRetry = { load() },
                secondaryActionLabel = if (hasTailscaleFallback) "Reintentar por Tailscale / respaldo" else null,
                onSecondaryAction = if (hasTailscaleFallback) retryTailscale else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(JellyfinColors.Background),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(text = "Sin conexión", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { load() },
                            colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.Primary),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Reintentar", fontWeight = FontWeight.SemiBold)
                        }
                        if (hasTailscaleFallback) {
                            Button(
                                onClick = retryTailscale,
                                colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Probar Tailscale", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = JellyfinColors.Success,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Tus descargas offline (${downloads.size})",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                items(downloads, key = { it.itemId }) { dl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusable(shape = RoundedCornerShape(14.dp), onClick = {
                                onPlayItem(dl.itemId, dl.lastPositionMs)
                            })
                            .clip(RoundedCornerShape(14.dp))
                            .background(JellyfinColors.Surface)
                            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dl.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (dl.subtitle.isNotBlank()) {
                                Text(text = dl.subtitle, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir",
                            tint = JellyfinColors.PrimaryLight,
                        )
                    }
                }
            }
        }
        return
    }

    val currentFeed = feed ?: return
    val heroItems = remember(currentFeed.latestItems, currentFeed.resumeItems) {
        (currentFeed.resumeItems.take(2) + currentFeed.latestItems).distinctBy { it.id }.take(5)
    }
    val topTen = currentFeed.latestItems.take(10)
    var showRemoteDialog by remember { mutableStateOf(false) }
    var quickActionItem by remember { mutableStateOf<BaseItemDto?>(null) }
    var activeOtherSession by remember { mutableStateOf<com.carlos.jellyfinclient.data.api.SessionInfoDto?>(null) }

    LaunchedEffect(Unit) {
        repository.getActiveRemoteSessions().onSuccess { list ->
            activeOtherSession = list.firstOrNull { it.nowPlayingItem?.id?.isNotBlank() == true }
        }
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { load(isRefresh = true) },
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Top bar adapted to active skin
            item {
                val brandLabel = when (activeSkin) {
                    AppSkin.NETFLIX -> "Para ti"
                    AppSkin.DISNEY -> "CStream+"
                    AppSkin.PRIME -> "prime video"
                    AppSkin.APPLE_TV -> "tv+"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (activeSkin == AppSkin.PRIME) "CStream" else "C",
                        color = JellyfinColors.Primary,
                        fontSize = if (activeSkin == AppSkin.PRIME) 22.sp else 30.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        text = if (activeSkin == AppSkin.PRIME) "video" else brandLabel,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (activeSkin == AppSkin.PRIME) JellyfinColors.PrimaryLight else Color.White,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { showRemoteDialog = true })
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SettingsRemote,
                            contentDescription = "Mando TV",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (activeSkin == AppSkin.NETFLIX) {
                        Box(
                            modifier = Modifier
                                .tvFocusable(shape = RoundedCornerShape(50), onClick = {
                                    scope.launch {
                                        repository.getRandomUnplayedItem().onSuccess { pick ->
                                            if (pick != null) onOpenDetail(pick.id)
                                        }
                                    }
                                })
                                .clip(RoundedCornerShape(50))
                                .background(JellyfinColors.PrimarySoft)
                                .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Sorpréndeme",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = JellyfinColors.PrimaryLight,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }

            // Pull-from-device banner when another device (e.g. Fire TV) is currently playing
            activeOtherSession?.let { other ->
                val np = other.nowPlayingItem
                if (np != null && np.id.isNotBlank()) {
                    item {
                        val posMs = UrlUtils.ticksToMs(other.playState?.positionTicks ?: 0L)
                        val totalSec = (posMs / 1000L).toInt()
                        val minLabel = "%d:%02d".format(totalSec / 60, totalSec % 60)
                        val device = other.deviceName.ifBlank { other.client.ifBlank { "otro dispositivo" } }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(JellyfinColors.PrimarySoft)
                                .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .tvFocusable(shape = RoundedCornerShape(14.dp), onClick = {
                                    onPlayItem(np.id, posMs)
                                })
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Viéndose en $device",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = JellyfinColors.PrimaryLight,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = "${np.name} • min. $minLabel",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Traer aquí",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }

            // Distinct Hero auto-advancing carousel per skin (5 featured items)
            if (heroItems.isNotEmpty()) {
                item {
                    val pagerState = rememberPagerState(pageCount = { heroItems.size })
                    LaunchedEffect(pagerState, heroItems.size) {
                        if (heroItems.size > 1) {
                            while (true) {
                                kotlinx.coroutines.delay(7_000)
                                val next = (pagerState.currentPage + 1) % heroItems.size
                                pagerState.animateScrollToPage(next)
                            }
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            val item = heroItems[page]
                            val onHeroPlay = {
                                val startMs = UrlUtils.ticksToMs(item.userData?.playbackPositionTicks ?: 0L)
                                if (item.type.equals("Series", ignoreCase = true)) {
                                    onOpenDetail(item.id)
                                } else {
                                    onPlayItem(item.id, startMs)
                                }
                            }
                            when (activeSkin) {
                                AppSkin.NETFLIX -> NetflixBillboard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onPlay = onHeroPlay,
                                    onDetails = { onOpenDetail(item.id) },
                                )
                                AppSkin.DISNEY -> DisneyHeroCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onPlay = onHeroPlay,
                                    onDetails = { onOpenDetail(item.id) },
                                )
                                AppSkin.PRIME -> PrimeHeroBanner(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onPlay = onHeroPlay,
                                    onDetails = { onOpenDetail(item.id) },
                                )
                                AppSkin.APPLE_TV -> AppleTvHeroCard(
                                    item = item,
                                    serverUrl = serverUrl,
                                    onPlay = onHeroPlay,
                                    onDetails = { onOpenDetail(item.id) },
                                )
                            }
                        }
                        if (heroItems.size > 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(heroItems.size) { idx ->
                                    val selected = pagerState.currentPage == idx
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(if (selected) 18.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) JellyfinColors.PrimaryLight else Color.White.copy(alpha = 0.28f)
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Skin-specific navigation strip right below the hero
            if (activeSkin == AppSkin.DISNEY) {
                item {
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
            } else if (activeSkin == AppSkin.PRIME) {
                item {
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

            // Continue Watching rail
            val filteredResume = currentFeed.resumeItems.filter { matchesFilter(it) }
            if (filteredResume.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (activeSkin == AppSkin.PRIME) "Seguir viendo" else "Seguir viendo",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filteredResume, key = { it.id }) { item ->
                                val onClickItem = {
                                    if (item.type.equals("Episode", ignoreCase = true)) {
                                        val startMs = UrlUtils.ticksToMs(item.userData?.playbackPositionTicks ?: 0L)
                                        onPlayItem(item.id, startMs)
                                    } else {
                                        onOpenDetail(item.id)
                                    }
                                }
                                if (activeSkin == AppSkin.PRIME || activeSkin == AppSkin.APPLE_TV) {
                                    WideMediaCard(item = item, serverUrl = serverUrl, onClick = onClickItem)
                                } else {
                                    ResumeCard(
                                        item = item,
                                        serverUrl = serverUrl,
                                        onClick = onClickItem,
                                        onLongClick = { quickActionItem = item },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Next Up rail (next unwatched episode per series)
            val filteredNextUp = currentFeed.nextUpItems.filter { matchesFilter(it) }
            if (filteredNextUp.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Siguiente episodio",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filteredNextUp, key = { "next_${it.id}" }) { item ->
                                if (activeSkin == AppSkin.PRIME || activeSkin == AppSkin.APPLE_TV) {
                                    WideMediaCard(item = item, serverUrl = serverUrl, onClick = { onPlayItem(item.id, 0L) })
                                } else {
                                    ResumeCard(item = item, serverUrl = serverUrl, onClick = { onPlayItem(item.id, 0L) })
                                }
                            }
                        }
                    }
                }
            }

            // Top 10 horizontal rail (Netflix signature)
            if (activeSkin == AppSkin.NETFLIX && topTen.size >= 3) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Novedades destacadas",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(topTen, key = { _, it -> "top_${it.id}" }) { index, item ->
                                TopRankCard(
                                    rank = index + 1,
                                    item = item,
                                    serverUrl = serverUrl,
                                    onClick = { onOpenDetail(item.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Favorites horizontal rail
            val filteredFavs = currentFeed.favoriteItems.filter { matchesFilter(it) }
            if (filteredFavs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = when (activeSkin) {
                                AppSkin.DISNEY -> "Mi lista"
                                AppSkin.APPLE_TV -> "A continuación"
                                else -> "Mis favoritos"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filteredFavs, key = { "fav_${it.id}" }) { item ->
                                if (activeSkin == AppSkin.PRIME) {
                                    WideMediaCard(item = item, serverUrl = serverUrl, onClick = { onOpenDetail(item.id) })
                                } else {
                                    PosterCard(
                                        item = item,
                                        serverUrl = serverUrl,
                                        onClick = { onOpenDetail(item.id) },
                                        onLongClick = { quickActionItem = item },
                                        modifier = Modifier.width(114.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recently added horizontal rail (wide landscape in Prime, posters in Netflix/Disney+)
            val filteredLatest = currentFeed.latestItems.filter { matchesFilter(it) }
            if (filteredLatest.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (activeSkin == AppSkin.DISNEY) "Recomendado para ti" else "Añadido recientemente",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(filteredLatest, key = { "latest_${it.id}" }) { item ->
                                if (activeSkin == AppSkin.PRIME) {
                                    WideMediaCard(item = item, serverUrl = serverUrl, onClick = { onOpenDetail(item.id) })
                                } else {
                                    PosterCard(
                                        item = item,
                                        serverUrl = serverUrl,
                                        onClick = { onOpenDetail(item.id) },
                                        onLongClick = { quickActionItem = item },
                                        modifier = Modifier.width(114.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRemoteDialog) {
        TvRemoteDialog(repository = repository, onDismiss = { showRemoteDialog = false })
    }

    quickActionItem?.let { target ->
        ItemQuickActionsDialog(
            item = target,
            repository = repository,
            serverUrl = serverUrl,
            onOpenDetail = { onOpenDetail(target.id) },
            onChanged = { load(isRefresh = false) },
            onDismiss = { quickActionItem = null },
        )
    }
}

@Composable
private fun NetflixBillboard(
    item: BaseItemDto,
    serverUrl: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val imageUrl = UrlUtils.buildPrimaryImageUrl(
        serverUrl = serverUrl,
        itemId = item.id,
        tag = item.imageTags["Primary"],
        maxWidth = 900,
    )
    val genres = item.genres.take(3).joinToString("  •  ")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .aspectRatio(0.76f)
            .clip(RoundedCornerShape(16.dp))
            .background(JellyfinColors.Surface)
            .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(16.dp))
            .clickable(onClick = onDetails),
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(imageUrl),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.05f),
                        0.45f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.65f),
                        1.0f to Color.Black.copy(alpha = 0.96f),
                    )
                ),
        )
        item.communityRating?.let { rating ->
            RatingBadge(
                rating = rating,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = Color.White,
                    fontSize = 28.sp,
                    letterSpacing = (-0.6).sp,
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val metaText = genres.ifBlank {
                listOfNotNull(
                    item.productionYear?.toString(),
                    UrlUtils.formatTicksReadable(item.runTimeTicks).takeIf { it.isNotBlank() },
                ).joinToString("  •  ")
            }
            if (metaText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = JellyfinColors.OnSurfaceSecondary,
                        fontWeight = FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Iconic Netflix solid white Play button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = onPlay)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reproducir", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                // Secondary translucent dark Info button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .tvFocusable(shape = RoundedCornerShape(6.dp), onClick = onDetails)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC2B2B2B)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Detalles",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopRankCard(
    rank: Int,
    item: BaseItemDto,
    serverUrl: String,
    onClick: () -> Unit,
) {
    val imageUrl = UrlUtils.buildPrimaryImageUrl(
        serverUrl = serverUrl,
        itemId = item.id,
        tag = item.imageTags["Primary"],
        maxWidth = 360,
    )
    Box(
        modifier = Modifier
            .width(148.dp)
            .height(152.dp)
            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onClick),
    ) {
        // Outlined giant Netflix rank number
        Text(
            text = "$rank",
            style = TextStyle(
                fontSize = 112.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF8C8C8C),
                drawStyle = Stroke(width = 4f),
            ),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-2).dp, y = 14.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(102.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(8.dp)),
        ) {
            AsyncImage(
                model = rememberCrossfadeRequest(imageUrl),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun HomeSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ShimmerBox(modifier = Modifier.width(120.dp).height(28.dp), shape = RoundedCornerShape(6.dp))
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.78f),
            shape = RoundedCornerShape(16.dp),
        )
        ShimmerBox(modifier = Modifier.width(150.dp).height(20.dp), shape = RoundedCornerShape(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                ShimmerBox(
                    modifier = Modifier.weight(1f).aspectRatio(2f / 3f),
                    shape = RoundedCornerShape(8.dp),
                )
            }
        }
    }
}
