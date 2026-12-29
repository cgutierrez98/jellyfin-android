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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.ErrorState
import com.carlos.jellyfinclient.ui.components.LoadingState
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun TvLibrariesScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenLibrary: (libraryId: String, title: String) -> Unit,
) {
    var libraries by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        loading = true
        error = null
        scope.launch {
            repository.getLibraries()
                .onSuccess { libraries = it }
                .onFailure { error = it.toUserFriendlyMessage("Error cargando bibliotecas") }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    if (loading && libraries.isEmpty()) {
        LoadingState()
        return
    }
    if (error != null && libraries.isEmpty()) {
        ErrorState(message = error.orEmpty(), onRetry = { load() })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(horizontal = 36.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = "Bibliotecas",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(libraries, key = { it.id }) { lib ->
                val type = lib.collectionType?.lowercase().orEmpty()
                val gradientColors = when (type) {
                    "movies" -> listOf(Color(0xFF450A0A), Color(0xFF141414))
                    "tvshows" -> listOf(Color(0xFF1E293B), Color(0xFF141414))
                    else -> listOf(Color(0xFF27272A), Color(0xFF141414))
                }
                val icon = when (type) {
                    "movies" -> Icons.Rounded.Movie
                    "tvshows" -> Icons.Rounded.Tv
                    else -> Icons.Rounded.Folder
                }
                val imageUrl = UrlUtils.buildPrimaryImageUrl(serverUrl, lib.id, lib.imageTags["Primary"], maxWidth = 800)

                Box(
                    modifier = Modifier
                        .height(164.dp)
                        .tvFocusable(shape = RoundedCornerShape(16.dp), onClick = { onOpenLibrary(lib.id, lib.name) })
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(gradientColors))
                        .border(1.dp, JellyfinColors.Border, RoundedCornerShape(16.dp)),
                ) {
                    AsyncImage(
                        model = rememberCrossfadeRequest(imageUrl),
                        contentDescription = lib.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.85f)))
                            ),
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                            .size(24.dp),
                    )
                    Text(
                        text = lib.name,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}

private data class TvSortOption(
    val label: String,
    val sortBy: String,
    val sortOrder: String,
)

private val tvSortOptions = listOf(
    TvSortOption("A–Z", "SortName", "Ascending"),
    TvSortOption("Recientes", "DateCreated", "Descending"),
    TvSortOption("Valoración", "CommunityRating", "Descending"),
    TvSortOption("Año", "ProductionYear", "Descending"),
)

@Composable
fun TvLibraryItemsScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    libraryId: String,
    title: String,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSort by remember { mutableStateOf(tvSortOptions[0]) }
    var onlyUnplayed by remember { mutableStateOf(false) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val pageSize = 60

    fun currentFilter(): String? {
        val parts = mutableListOf<String>()
        if (onlyUnplayed) parts.add("IsUnplayed")
        if (onlyFavorites) parts.add("IsFavorite")
        return parts.takeIf { it.isNotEmpty() }?.joinToString(",")
    }

    fun loadInitial() {
        loading = true
        error = null
        hasMore = true
        scope.launch {
            repository.getLibraryItems(
                parentId = libraryId,
                startIndex = 0,
                limit = pageSize,
                sortBy = selectedSort.sortBy,
                sortOrder = selectedSort.sortOrder,
                filters = currentFilter(),
            )
                .onSuccess { page ->
                    items = page
                    hasMore = page.size >= pageSize
                }
                .onFailure { error = it.toUserFriendlyMessage("Error cargando elementos") }
            loading = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        loadingMore = true
        scope.launch {
            repository.getLibraryItems(
                parentId = libraryId,
                startIndex = items.size,
                limit = pageSize,
                sortBy = selectedSort.sortBy,
                sortOrder = selectedSort.sortOrder,
                filters = currentFilter(),
            )
                .onSuccess { page ->
                    items = (items + page).distinctBy { it.id }
                    hasMore = page.size >= pageSize
                }
            loadingMore = false
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            items.isNotEmpty() && lastVisible >= items.size - 15
        }
    }

    LaunchedEffect(libraryId, selectedSort, onlyUnplayed, onlyFavorites) { loadInitial() }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) loadMore() }

    var focusedPreviewItem by remember { mutableStateOf<BaseItemDto?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(horizontal = 36.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onBack)
                    .clip(RoundedCornerShape(10.dp))
                    .background(JellyfinColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text(text = title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            if (items.isNotEmpty()) {
                Text(text = "(${items.size})", style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.Muted))
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tvSortOptions) { opt ->
                val active = opt == selectedSort
                FilterChip(
                    selected = active,
                    onClick = { selectedSort = opt },
                    label = { Text(opt.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = JellyfinColors.Surface,
                        labelColor = JellyfinColors.Muted,
                        selectedContainerColor = JellyfinColors.PrimarySoft,
                        selectedLabelColor = JellyfinColors.PrimaryLight,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = onlyUnplayed,
                    onClick = { onlyUnplayed = !onlyUnplayed },
                    label = { Text("No vistos") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = JellyfinColors.Surface,
                        labelColor = JellyfinColors.Muted,
                        selectedContainerColor = JellyfinColors.PrimarySoft,
                        selectedLabelColor = JellyfinColors.PrimaryLight,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text("Favoritos") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = JellyfinColors.Surface,
                        labelColor = JellyfinColors.Muted,
                        selectedContainerColor = JellyfinColors.PrimarySoft,
                        selectedLabelColor = JellyfinColors.PrimaryLight,
                    ),
                )
            }
        }

        when {
            loading && items.isEmpty() -> LoadingState()
            error != null && items.isEmpty() -> ErrorState(error.orEmpty(), onRetry = { loadInitial() })
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(top = 8.dp, bottom = 170.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    PosterCard(
                        item = item,
                        serverUrl = serverUrl,
                        onClick = { onOpenDetail(item.id) },
                        onFocusChanged = { focused ->
                            if (focused) focusedPreviewItem = item
                            else if (focusedPreviewItem?.id == item.id) focusedPreviewItem = null
                        },
                    )
                }
            }
        }
    }
    TvPosterPreviewOverlay(focusedItem = focusedPreviewItem, serverUrl = serverUrl)
    }
}
