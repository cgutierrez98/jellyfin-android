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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors

/**
 * Disney+ signature wide cinematic hero card with subtle glowing blue border
 * and left-aligned title / action pill.
 */
@Composable
fun DisneyHeroCard(
    item: BaseItemDto,
    serverUrl: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val backdropUrl = if (item.backdropImageTags.isNotEmpty()) {
        UrlUtils.buildBackdropImageUrl(serverUrl, item.id, item.backdropImageTags.first(), maxWidth = 1280)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 900)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(16f / 10f)
            .shadow(16.dp, RoundedCornerShape(16.dp), ambientColor = JellyfinColors.Primary.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    listOf(
                        JellyfinColors.PrimaryLight.copy(alpha = 0.7f),
                        JellyfinColors.Border,
                        JellyfinColors.Primary.copy(alpha = 0.5f),
                    )
                ),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable { onDetails() },
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(backdropUrl),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0xFF040714).copy(alpha = 0.35f),
                        1.0f to Color(0xFF040714).copy(alpha = 0.96f),
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                item.productionYear?.toString(),
                item.genres.firstOrNull(),
                item.communityRating?.let { "★ %.1f".format(it) },
            ).joinToString(" • ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    color = JellyfinColors.OnSurfaceSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = onPlay)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF040714), modifier = Modifier.size(20.dp))
                    Text("VER AHORA", color = Color(0xFF040714), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .tvFocusable(shape = CircleShape, onClick = onDetails)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Detalles", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private data class DisneyHub(
    val label: String,
    val icon: ImageVector,
    val filterKey: String,
)

/**
 * Signature Disney+ horizontal row of metallic-gradient rounded brand tiles.
 */
@Composable
fun DisneyHubRow(
    activeFilter: String,
    onSelect: (String) -> Unit,
    onRandom: () -> Unit,
) {
    val hubs = listOf(
        DisneyHub("Películas", Icons.Rounded.Movie, "Movie"),
        DisneyHub("Series", Icons.Rounded.Tv, "Series"),
        DisneyHub("Favoritos", Icons.Rounded.Favorite, "Favorite"),
        DisneyHub("Sorpréndeme", Icons.Rounded.AutoAwesome, "Random"),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(hubs) { hub ->
            val selected = activeFilter == hub.filterKey
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(64.dp)
                    .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = {
                        if (hub.filterKey == "Random") onRandom()
                        else onSelect(if (selected) "All" else hub.filterKey)
                    })
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            if (selected) {
                                listOf(JellyfinColors.Primary.copy(alpha = 0.7f), Color(0xFF0A1633))
                            } else {
                                listOf(Color(0xFF1F2A48), Color(0xFF0B1224))
                            }
                        )
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) JellyfinColors.PrimaryLight else JellyfinColors.BorderStrong,
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(hub.icon, contentDescription = hub.label, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(
                        text = hub.label,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Prime Video editorial full-bleed 16:9 banner with left-aligned cyan Play CTA
 * and compact category pills.
 */
@Composable
fun PrimeHeroBanner(
    item: BaseItemDto,
    serverUrl: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val backdropUrl = if (item.backdropImageTags.isNotEmpty()) {
        UrlUtils.buildBackdropImageUrl(serverUrl, item.id, item.backdropImageTags.first(), maxWidth = 1280)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 900)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clickable { onDetails() },
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(backdropUrl),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to JellyfinColors.Background.copy(alpha = 0.94f),
                        0.55f to JellyfinColors.Background.copy(alpha = 0.45f),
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
                        0.6f to JellyfinColors.Background.copy(alpha = 0.25f),
                        1.0f to JellyfinColors.Background,
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "INCLUIDO EN CSTREAM",
                color = JellyfinColors.PrimaryLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item.communityRating?.let { RatingBadge(rating = it) }
                item.productionYear?.let {
                    Text(it.toString(), color = JellyfinColors.Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = onPlay)
                        .clip(RoundedCornerShape(8.dp))
                        .background(JellyfinColors.Primary)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Reproducir", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .tvFocusable(shape = CircleShape, onClick = onDetails)
                        .clip(CircleShape)
                        .background(JellyfinColors.SurfaceElevated.copy(alpha = 0.85f))
                        .border(1.dp, JellyfinColors.BorderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Detalles", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Prime Video style category pill strip that live-filters home rails.
 */
@Composable
fun PrimeCategoryPills(
    activeFilter: String,
    onSelect: (String) -> Unit,
    onRandom: () -> Unit,
) {
    val options = listOf(
        "All" to "Inicio",
        "Movie" to "Películas",
        "Series" to "Series",
        "Favorite" to "Favoritos",
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { (key, label) ->
            val selected = activeFilter == key
            Box(
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(50), onClick = { onSelect(key) })
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Color.White else JellyfinColors.SurfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label,
                    color = if (selected) JellyfinColors.Background else Color.White,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(50), onClick = onRandom)
                    .clip(RoundedCornerShape(50))
                    .background(JellyfinColors.PrimarySoft)
                    .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Sorpréndeme",
                    color = JellyfinColors.PrimaryLight,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

/**
 * Landscape 16:9 card used across Prime Video and Disney+ rails.
 */
@Composable
fun WideMediaCard(
    item: BaseItemDto,
    serverUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(210.dp),
) {
    val imgUrl = if (item.backdropImageTags.isNotEmpty()) {
        UrlUtils.buildBackdropImageUrl(serverUrl, item.id, item.backdropImageTags.first(), maxWidth = 560)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 560)
    }
    val progress = (item.userData?.playedPercentage ?: 0.0).toFloat().div(100f).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(JellyfinColors.SurfaceElevated)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(10.dp)),
        ) {
            AsyncImage(
                model = rememberCrossfadeRequest(imgUrl),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.25f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(JellyfinColors.Primary),
                    )
                }
            }
        }
        Text(
            text = item.name,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Apple TV+ minimalist full-bleed hero with centered editorial typography
 * and crisp frosted-white primary pill button.
 */
@Composable
fun AppleTvHeroCard(
    item: BaseItemDto,
    serverUrl: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val backdropUrl = if (item.backdropImageTags.isNotEmpty()) {
        UrlUtils.buildBackdropImageUrl(serverUrl, item.id, item.backdropImageTags.first(), maxWidth = 1280)
    } else {
        UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 900)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(4f / 3.4f)
            .clip(RoundedCornerShape(22.dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .clickable { onDetails() },
    ) {
        AsyncImage(
            model = rememberCrossfadeRequest(backdropUrl),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.5f to Color(0xFF0A0A0C).copy(alpha = 0.28f),
                        1.0f to Color(0xFF0A0A0C).copy(alpha = 0.94f),
                    )
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.genres.firstOrNull()?.uppercase() ?: "DESTACADO",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
            )
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .tvFocusable(shape = RoundedCornerShape(50), onClick = onPlay)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(19.dp))
                    Text("Reproducir", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .tvFocusable(shape = CircleShape, onClick = onDetails)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "Info", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
