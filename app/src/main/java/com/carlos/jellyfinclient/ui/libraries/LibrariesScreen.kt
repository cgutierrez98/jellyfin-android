package com.carlos.jellyfinclient.ui.libraries

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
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
fun LibrariesScreen(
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = "Bibliotecas", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${libraries.size} colecciones disponibles",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        val rows = libraries.chunked(2)
        items(rows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { lib ->
                    LibraryCard(
                        library = lib,
                        serverUrl = serverUrl,
                        onClick = { onOpenLibrary(lib.id, lib.name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LibraryCard(
    library: BaseItemDto,
    serverUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = library.collectionType?.lowercase().orEmpty()
    val gradientColors = when (type) {
        "movies" -> listOf(Color(0xFF312E81), Color(0xFF0F172A))
        "tvshows" -> listOf(Color(0xFF0F766E), Color(0xFF0F172A))
        else -> listOf(Color(0xFF334155), Color(0xFF0F172A))
    }
    val icon = when (type) {
        "movies" -> Icons.Rounded.Movie
        "tvshows" -> Icons.Rounded.Tv
        else -> Icons.Rounded.Folder
    }
    val imageUrl = UrlUtils.buildPrimaryImageUrl(
        serverUrl = serverUrl,
        itemId = library.id,
        tag = library.imageTags["Primary"],
        maxWidth = 600,
    )

    Box(
        modifier = modifier
            .height(116.dp)
            .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = onClick)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp)),
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(imageUrl),
            contentDescription = library.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.85f))
                    )
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = library.name,
            style = MaterialTheme.typography.titleMedium.copy(
                color = Color.White,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        )
    }
}

private data class SortOption(
    val label: String,
    val sortBy: String,
    val sortOrder: String,
)

private val librarySortOptions = listOf(
    SortOption("A–Z", "SortName", "Ascending"),
    SortOption("Recientes", "DateCreated", "Descending"),
    SortOption("Valoración", "CommunityRating", "Descending"),
    SortOption("Año", "ProductionYear", "Descending"),
)

@Composable
fun LibraryItemsScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    libraryId: String,
    title: String,
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    var items by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSort by remember { mutableStateOf(librarySortOptions[0]) }
    var onlyUnplayed by remember { mutableStateOf(false) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var selectedYear by remember { mutableStateOf<String?>(null) }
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
                genres = selectedGenre,
                years = selectedYear,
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
                genres = selectedGenre,
                years = selectedYear,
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
            items.isNotEmpty() && lastVisible >= items.size - 9
        }
    }

    LaunchedEffect(libraryId, selectedSort, onlyUnplayed, onlyFavorites, selectedGenre, selectedYear) { loadInitial() }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) loadMore()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = JellyfinColors.OnBackground,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            if (items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(JellyfinColors.Surface)
                        .border(1.dp, JellyfinColors.Border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${items.size}",
                        style = MaterialTheme.typography.labelMedium.copy(color = JellyfinColors.PrimaryLight),
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(librarySortOptions) { opt ->
                val active = opt == selectedSort
                FilterChip(
                    selected = active,
                    onClick = { selectedSort = opt },
                    label = { Text(opt.label) },
                    shape = RoundedCornerShape(10.dp),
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
                    shape = RoundedCornerShape(10.dp),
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
                    shape = RoundedCornerShape(10.dp),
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
                    selected = false,
                    onClick = {
                        scope.launch {
                            repository.getRandomUnplayedItem(libraryId).onSuccess { pick ->
                                if (pick != null) onOpenDetail(pick.id)
                            }
                        }
                    },
                    label = { Text("Sorpréndeme") },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = JellyfinColors.PrimarySoft,
                        labelColor = JellyfinColors.PrimaryLight,
                    ),
                )
            }
        }
        val genreOptions = listOf("Acción", "Comedia", "Drama", "Ciencia ficción", "Suspense", "Terror", "Animación")
        val yearOptions = listOf("2026", "2025", "2024", "2023", "2020")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(genreOptions) { genre ->
                val active = selectedGenre == genre
                FilterChip(
                    selected = active,
                    onClick = { selectedGenre = if (active) null else genre },
                    label = { Text(genre) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = JellyfinColors.Surface,
                        labelColor = JellyfinColors.Muted,
                        selectedContainerColor = JellyfinColors.PrimarySoft,
                        selectedLabelColor = JellyfinColors.PrimaryLight,
                    ),
                )
            }
            items(yearOptions) { yr ->
                val active = selectedYear == yr
                FilterChip(
                    selected = active,
                    onClick = { selectedYear = if (active) null else yr },
                    label = { Text(yr) },
                    shape = RoundedCornerShape(10.dp),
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
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    PosterCard(
                        item = item,
                        serverUrl = serverUrl,
                        onClick = { onOpenDetail(item.id) },
                    )
                }
            }
        }
    }
}
