package com.carlos.jellyfinclient.ui.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.RatingBadge
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay

private val searchFilterOptions = listOf(
    "Todas" to "Movie,Series,Episode,BoxSet,Playlist",
    "Películas" to "Movie",
    "Series" to "Series",
    "Colecciones" to "BoxSet",
    "Playlists" to "Playlist",
)

@Composable
fun SearchScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenDetail: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedFilterIndex by remember { mutableStateOf(0) }
    var results by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var voiceHint by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                voiceHint = null
            }
        }
    }

    fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el título que buscas")
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { voiceHint = "Búsqueda por voz no disponible en este dispositivo" }
    }

    LaunchedEffect(query, selectedFilterIndex) {
        if (query.trim().length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300)
        val itemTypes = searchFilterOptions[selectedFilterIndex].second
        results = repository.search(query, includeItemTypes = itemTypes).getOrDefault(emptyList())
        searching = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(18.dp))
        Text(text = "Buscar", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Películas, series, episodios...", color = JellyfinColors.Muted) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = JellyfinColors.PrimaryLight)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = JellyfinColors.Muted)
                        }
                    }
                    IconButton(onClick = { startVoiceSearch() }) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Buscar por voz", tint = JellyfinColors.PrimaryLight)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = JellyfinColors.Surface,
                unfocusedContainerColor = JellyfinColors.Surface,
                focusedBorderColor = JellyfinColors.Primary,
                unfocusedBorderColor = JellyfinColors.Border,
                focusedTextColor = JellyfinColors.OnBackground,
                unfocusedTextColor = JellyfinColors.OnBackground,
                cursorColor = JellyfinColors.Primary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        voiceHint?.let {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Error))
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(searchFilterOptions.size) { index ->
                val active = index == selectedFilterIndex
                FilterChip(
                    selected = active,
                    onClick = { selectedFilterIndex = index },
                    label = { Text(searchFilterOptions[index].first) },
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
        Spacer(modifier = Modifier.height(12.dp))

        when {
            query.trim().length < 2 -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = JellyfinColors.Muted.copy(alpha = 0.45f),
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = "Escribe al menos 2 letras para buscar en tu servidor",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            searching -> {
                Text("Buscando...", style = MaterialTheme.typography.bodySmall)
            }
            results.isEmpty() -> {
                Text("Sin resultados para \"$query\"", style = MaterialTheme.typography.bodySmall)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(results, key = { it.id }) { item ->
                val posterUrl = UrlUtils.buildPrimaryImageUrl(
                    serverUrl = serverUrl,
                    itemId = item.id,
                    tag = item.imageTags["Primary"],
                    maxWidth = 220,
                )
                val typeLabel = when (item.type.lowercase()) {
                    "movie" -> "Película"
                    "series" -> "Serie"
                    "episode" -> "Episodio"
                    else -> item.type
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .clip(RoundedCornerShape(16.dp))
                        .background(JellyfinColors.Surface)
                        .border(1.dp, JellyfinColors.Border, RoundedCornerShape(16.dp))
                        .clickable { onOpenDetail(item.id) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = rememberCrossfadeRequest(posterUrl),
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(52.dp)
                            .height(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.SurfaceElevated),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (typeLabel.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(JellyfinColors.PrimarySoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = JellyfinColors.PrimaryLight,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                            item.productionYear?.let { year ->
                                Text(text = year.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item.communityRating?.let { rating ->
                        RatingBadge(rating)
                    }
                }
            }
        }
    }
}
