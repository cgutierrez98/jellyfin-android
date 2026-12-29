package com.carlos.jellyfinclient.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay

/**
 * Displays a sleek non-focusable floating preview panel after the TV D-pad stays
 * focused on the same poster for [dwellMillis] (default 1.5 seconds).
 */
@Composable
fun BoxScope.TvPosterPreviewOverlay(
    focusedItem: BaseItemDto?,
    serverUrl: String,
    dwellMillis: Long = 1500L,
) {
    var visibleItem by remember { mutableStateOf<BaseItemDto?>(null) }

    LaunchedEffect(focusedItem?.id) {
        visibleItem = null
        if (focusedItem != null) {
            delay(dwellMillis)
            visibleItem = focusedItem
        }
    }

    AnimatedVisibility(
        visible = visibleItem != null,
        enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 3 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 3 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 36.dp, vertical = 22.dp),
    ) {
        val item = visibleItem ?: return@AnimatedVisibility
        val backdropId = item.parentBackdropItemId ?: item.seriesId ?: item.id
        val backdropTag = item.backdropImageTags.firstOrNull() ?: item.parentBackdropImageTags.firstOrNull()
        val imageUrl = if (backdropTag != null) {
            UrlUtils.buildBackdropImageUrl(serverUrl, backdropId, backdropTag, maxWidth = 640)
        } else {
            UrlUtils.buildPrimaryImageUrl(serverUrl, item.id, item.imageTags["Primary"], maxWidth = 420)
        }

        val durationLabel = remember(item.runTimeTicks) {
            val totalMin = (UrlUtils.ticksToMs(item.runTimeTicks ?: 0L) / 60_000L).toInt()
            when {
                totalMin <= 0 -> null
                totalMin >= 60 -> "${totalMin / 60}h ${totalMin % 60}m"
                else -> "${totalMin}m"
            }
        }

        val typeLabel = when (item.type?.lowercase()) {
            "movie" -> "Película"
            "series" -> "Serie"
            "episode" -> "Episodio"
            "boxset" -> "Colección"
            else -> null
        }

        Row(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(138.dp)
                .shadow(22.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            JellyfinColors.Surface.copy(alpha = 0.96f),
                            JellyfinColors.SurfaceElevated.copy(alpha = 0.95f),
                        )
                    )
                )
                .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(18.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(JellyfinColors.Background),
            ) {
                AsyncImage(
                    model = rememberCrossfadeRequest(imageUrl),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = JellyfinColors.OnBackground,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.productionYear?.let { year ->
                        PreviewChip(text = year.toString())
                    }
                    durationLabel?.let { dur ->
                        PreviewChip(text = dur)
                    }
                    item.communityRating?.takeIf { it > 0f }?.let { rating ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = JellyfinColors.Star,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "%.1f".format(rating),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    typeLabel?.let { label ->
                        PreviewChip(text = label, accent = true)
                    }
                }

                Text(
                    text = item.overview?.takeIf { it.isNotBlank() } ?: "Sin sinopsis disponible.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = JellyfinColors.OnSurfaceSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "Pulsa OK para abrir la ficha",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = JellyfinColors.PrimaryLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PreviewChip(text: String, accent: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (accent) JellyfinColors.PrimarySoft else Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            color = if (accent) JellyfinColors.PrimaryLight else JellyfinColors.OnSurfaceSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
