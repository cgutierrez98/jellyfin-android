package com.carlos.jellyfinclient.ui.downloads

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.local.OfflineDownloadState
import com.carlos.jellyfinclient.data.local.OfflineDownloadStatus
import com.carlos.jellyfinclient.ui.components.rememberCrossfadeRequest
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun DownloadsScreen(
    onPlayItem: (itemId: String, startMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }
    val downloads by offlineManager.downloadsFlow.collectAsState()
    var statuses by remember { mutableStateOf<Map<String, OfflineDownloadStatus>>(emptyMap()) }
    var showClearDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<com.carlos.jellyfinclient.data.local.OfflineDownload?>(null) }

    LaunchedEffect(downloads) {
        while (true) {
            val map = downloads.associate { entry ->
                entry.itemId to (offlineManager.getDownloadStatus(entry.itemId)
                    ?: OfflineDownloadStatus(OfflineDownloadState.FAILED, 0))
            }
            statuses = map
            val anyActive = map.values.any {
                it.state == OfflineDownloadState.PENDING || it.state == OfflineDownloadState.DOWNLOADING
            }
            if (!anyActive) break
            delay(1_000)
        }
    }

    val totalBytes = remember(downloads, statuses) {
        downloads.sumOf { File(it.filePath).let { f -> if (f.exists()) f.length() else 0L } }
    }
    val (freeBytes, deviceTotalBytes) = remember(downloads, totalBytes) {
        runCatching {
            val stat = android.os.StatFs(context.filesDir.path)
            stat.availableBytes to stat.totalBytes
        }.getOrDefault(0L to 0L)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(text = "Descargas", style = MaterialTheme.typography.headlineMedium)
                if (downloads.isNotEmpty()) {
                    Text(
                        text = "${downloads.size} elemento${if (downloads.size == 1) "" else "s"} • ${offlineManager.formatSizeBytes(totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (downloads.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { showClearDialog = true })
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.Error.copy(alpha = 0.14f))
                        .border(1.dp, JellyfinColors.Error.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Borrar todo",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = JellyfinColors.Error,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (deviceTotalBytes > 0L) {
            val usedFraction = ((deviceTotalBytes - freeBytes).toFloat() / deviceTotalBytes.toFloat()).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CStream: ${offlineManager.formatSizeBytes(totalBytes)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = JellyfinColors.OnBackground,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = "${offlineManager.formatSizeBytes(freeBytes)} libres",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                    )
                }
                LinearProgressIndicator(
                    progress = { usedFraction },
                    color = JellyfinColors.Primary,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (downloads.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(JellyfinColors.Surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = JellyfinColors.Muted.copy(alpha = 0.6f),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Sin descargas todavía",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Descarga películas o episodios desde su ficha para verlos sin conexión.",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(downloads, key = { it.itemId }) { entry ->
                    val status = statuses[entry.itemId]
                    val completed = status?.state == OfflineDownloadState.COMPLETED
                    val active = status?.state == OfflineDownloadState.DOWNLOADING ||
                        status?.state == OfflineDownloadState.PENDING
                    val sizeText = offlineManager.formatSizeBytes(File(entry.filePath).length())
                    val statusLabel = when (status?.state) {
                        OfflineDownloadState.DOWNLOADING -> {
                            val speed = if (status.speedMBps > 0.1) " • %.1f MB/s".format(status.speedMBps) else ""
                            "Descargando ${status.progressPercent}%$speed"
                        }
                        OfflineDownloadState.PENDING -> "En cola..."
                        OfflineDownloadState.FAILED -> "Error de descarga"
                        OfflineDownloadState.COMPLETED, null -> sizeText
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clip(RoundedCornerShape(14.dp))
                            .background(JellyfinColors.Surface)
                            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (entry.imageUrl.isNotBlank()) {
                                val progressFraction = if (entry.durationMs > 0L) {
                                    (entry.lastPositionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                Box(
                                    modifier = Modifier
                                        .width(54.dp)
                                        .height(78.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(JellyfinColors.SurfaceElevated),
                                ) {
                                    AsyncImage(
                                        model = rememberCrossfadeRequest(entry.imageUrl),
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (progressFraction > 0.02f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(progressFraction)
                                                    .height(3.dp)
                                                    .background(JellyfinColors.Primary),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val resumeNote = if (completed && entry.lastPositionMs > 5_000L) {
                                    "En ${UrlUtils.formatDurationMs(entry.lastPositionMs)}"
                                } else null
                                val meta = listOfNotNull(
                                    entry.subtitle.takeIf { it.isNotBlank() },
                                    statusLabel,
                                    resumeNote,
                                ).joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = when (status?.state) {
                                            OfflineDownloadState.DOWNLOADING,
                                            OfflineDownloadState.PENDING -> JellyfinColors.PrimaryLight
                                            OfflineDownloadState.FAILED -> JellyfinColors.Error
                                            else -> JellyfinColors.Muted
                                        }
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (completed) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .tvFocusable(shape = CircleShape, onClick = {
                                            onPlayItem(entry.itemId, entry.lastPositionMs)
                                        })
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Reproducir",
                                        tint = Color.Black,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        if (active) offlineManager.deleteDownload(entry.itemId)
                                        else deleteTarget = entry
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JellyfinColors.Error.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = if (active) "Cancelar" else "Eliminar",
                                    tint = JellyfinColors.Error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (active) {
                            LinearProgressIndicator(
                                progress = { ((status?.progressPercent ?: 0) / 100f).coerceIn(0f, 1f) },
                                color = JellyfinColors.Primary,
                                trackColor = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = JellyfinColors.Surface,
            title = { Text("Eliminar descarga", color = JellyfinColors.OnBackground) },
            text = {
                Text(
                    "¿Seguro que quieres borrar \"${target.title}\" del dispositivo?",
                    color = JellyfinColors.OnSurfaceSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    offlineManager.deleteDownload(target.itemId)
                    deleteTarget = null
                }) {
                    Text("Eliminar", color = JellyfinColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancelar", color = JellyfinColors.Muted)
                }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = JellyfinColors.Surface,
            title = { Text("Borrar todas las descargas", color = JellyfinColors.OnBackground) },
            text = {
                Text(
                    "Se eliminarán los ${downloads.size} archivos locales y se liberará ${offlineManager.formatSizeBytes(totalBytes)}.",
                    color = JellyfinColors.OnSurfaceSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    downloads.map { it.itemId }.forEach { offlineManager.deleteDownload(it) }
                    showClearDialog = false
                }) {
                    Text("Borrar todo", color = JellyfinColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancelar", color = JellyfinColors.Muted)
                }
            },
        )
    }
}
