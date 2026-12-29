package com.carlos.jellyfinclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.data.api.RemoteSubtitleInfoDto
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun RemoteSubtitleSearchDialog(
    itemId: String,
    repository: JellyfinRepository,
    onDownloaded: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var language by remember { mutableStateOf("spa") }
    var results by remember { mutableStateOf<List<RemoteSubtitleInfoDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf<String?>(null) }

    fun search(lang: String) {
        language = lang
        loading = true
        statusText = null
        scope.launch {
            repository.searchRemoteSubtitles(itemId, lang)
                .onSuccess { list ->
                    results = list
                    if (list.isEmpty()) statusText = "Sin subtítulos encontrados en este idioma"
                }
                .onFailure { err ->
                    results = emptyList()
                    statusText = err.localizedMessage ?: "No se pudieron buscar subtítulos (revisa el plugin OpenSubtitles en Jellyfin)"
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) { search("spa") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(22.dp))
                Text("Buscar subtítulos online", style = MaterialTheme.typography.titleLarge)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("spa" to "Español", "eng" to "Inglés").forEach { (code, label) ->
                    FilterChip(
                        selected = language == code,
                        onClick = { search(code) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = JellyfinColors.SurfaceElevated,
                            labelColor = JellyfinColors.Muted,
                            selectedContainerColor = JellyfinColors.PrimarySoft,
                            selectedLabelColor = JellyfinColors.PrimaryLight,
                        ),
                    )
                }
            }

            if (loading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = JellyfinColors.Primary)
                }
            } else if (results.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(results.take(15), key = { it.id.ifBlank { it.name } }) { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = {
                                    statusText = "Descargando subtítulo..."
                                    scope.launch {
                                        repository.downloadRemoteSubtitle(itemId, sub.id)
                                            .onSuccess {
                                                statusText = "Subtítulo añadido al servidor. Reabre el vídeo para verlo."
                                                onDownloaded()
                                            }
                                            .onFailure {
                                                statusText = "Error descargando: ${it.localizedMessage ?: "fallo"}"
                                            }
                                    }
                                })
                                .clip(RoundedCornerShape(12.dp))
                                .background(JellyfinColors.SurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name.ifBlank { "Subtítulo ${sub.language.uppercase()}" },
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = buildList {
                                    if (sub.format.isNotBlank()) add(sub.format.uppercase())
                                    if (sub.providerName.isNotBlank()) add(sub.providerName)
                                    if (sub.isHashMatch) add("Hash exacto")
                                    sub.downloadCount?.let { add("$it desc.") }
                                }.joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(text = meta, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Icon(Icons.Rounded.Download, contentDescription = "Descargar", tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            statusText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (it.startsWith("Subtítulo añadido")) JellyfinColors.Success else JellyfinColors.Muted
                    ),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Cerrar", color = JellyfinColors.Muted)
            }
        }
    }
}
