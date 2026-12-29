package com.carlos.jellyfinclient.ui.tv

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.PosterCard
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay

private val tvSearchFilters = listOf(
    "Todas" to "Movie,Series,Episode,BoxSet,Playlist",
    "Películas" to "Movie",
    "Series" to "Series",
    "Colecciones" to "BoxSet",
    "Playlists" to "Playlist",
)

@Composable
fun TvSearchScreen(
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenDetail: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filterIndex by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var focusedPreviewItem by remember { mutableStateOf<BaseItemDto?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) query = spoken
        }
    }

    LaunchedEffect(query, filterIndex) {
        if (query.trim().length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300)
        results = repository.search(query, tvSearchFilters[filterIndex].second).getOrDefault(emptyList())
        searching = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Buscar",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.width(28.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Películas, series, episodios...", color = JellyfinColors.Muted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = JellyfinColors.PrimaryLight) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = JellyfinColors.Muted)
                            }
                        }
                        IconButton(onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Di el título que buscas")
                            }
                            runCatching { voiceLauncher.launch(intent) }
                        }) {
                            Icon(Icons.Rounded.Mic, contentDescription = "Buscar por voz", tint = JellyfinColors.PrimaryLight)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = JellyfinColors.Surface,
                    unfocusedContainerColor = JellyfinColors.Surface,
                    focusedBorderColor = JellyfinColors.Primary,
                    unfocusedBorderColor = JellyfinColors.Border,
                    focusedTextColor = JellyfinColors.OnBackground,
                    unfocusedTextColor = JellyfinColors.OnBackground,
                    cursorColor = JellyfinColors.Primary,
                ),
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            tvSearchFilters.forEachIndexed { idx, (label, _) ->
                FilterChip(
                    selected = idx == filterIndex,
                    onClick = { filterIndex = idx },
                    label = { Text(label) },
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
            searching -> Text("Buscando...", style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.Muted))
            query.trim().length >= 2 && results.isEmpty() ->
                Text("Sin resultados para \"$query\"", style = MaterialTheme.typography.bodyMedium.copy(color = JellyfinColors.Muted))
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(top = 6.dp, bottom = 170.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(results, key = { it.id }) { item ->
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
        Spacer(modifier = Modifier.height(4.dp))
    }
    TvPosterPreviewOverlay(focusedItem = focusedPreviewItem, serverUrl = serverUrl)
    }
}
