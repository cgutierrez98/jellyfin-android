package com.carlos.jellyfinclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun ItemQuickActionsDialog(
    item: BaseItemDto,
    repository: JellyfinRepository,
    serverUrl: String,
    onOpenDetail: () -> Unit,
    onChanged: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val offlineManager = remember(context) { (context.applicationContext as JellyfinApp).container.offlineDownloads }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isPlayed by remember(item.id) { mutableStateOf(item.userData?.played == true) }
    var isFavorite by remember(item.id) { mutableStateOf(item.userData?.isFavorite == true) }
    var showSubtitleSearch by remember { mutableStateOf(false) }
    val canDownload = !item.type.equals("Series", ignoreCase = true)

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
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            item.productionYear?.let {
                Text(text = "$it • ${item.type.orEmpty()}", style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(2.dp))

            QuickActionRow(
                icon = Icons.Rounded.PlayArrow,
                label = "Abrir ficha",
                tint = JellyfinColors.PrimaryLight,
                onClick = {
                    onDismiss()
                    onOpenDetail()
                },
            )

            QuickActionRow(
                icon = Icons.Rounded.CheckCircle,
                label = if (isPlayed) "Marcar como no visto" else "Marcar como visto",
                tint = if (isPlayed) JellyfinColors.Success else Color.White,
                onClick = {
                    scope.launch {
                        val target = !isPlayed
                        repository.setPlayed(item.id, target)
                            .onSuccess {
                                isPlayed = target
                                feedback = if (target) "Marcado como visto" else "Marcado como no visto"
                                onChanged()
                            }
                            .onFailure { feedback = "No se pudo actualizar" }
                    }
                },
            )

            if ((item.userData?.playbackPositionTicks ?: 0L) > 0L) {
                QuickActionRow(
                    icon = Icons.Rounded.RestartAlt,
                    label = "Quitar de Seguir viendo (reiniciar)",
                    tint = Color.White,
                    onClick = {
                        scope.launch {
                            repository.reportPlaybackStopped(item.id, null, 0L)
                            feedback = "Progreso reiniciado"
                            onChanged()
                        }
                    },
                )
            }

            QuickActionRow(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                tint = if (isFavorite) JellyfinColors.PrimaryLight else Color.White,
                onClick = {
                    scope.launch {
                        val target = !isFavorite
                        repository.setFavorite(item.id, target)
                            .onSuccess {
                                isFavorite = target
                                feedback = if (target) "Añadido a favoritos" else "Quitado de favoritos"
                            }
                            .onFailure { feedback = "No se pudo actualizar" }
                    }
                },
            )

            if (canDownload) {
                QuickActionRow(
                    icon = Icons.Rounded.Download,
                    label = "Descargar offline",
                    tint = Color.White,
                    onClick = {
                        scope.launch {
                            val session = repository.currentSession()
                            val detail = repository.getItemDetail(item.id).getOrDefault(item)
                            if (session != null) {
                                offlineManager.enqueueDownload(session, detail)
                                    .onSuccess { feedback = "Descarga iniciada" }
                                    .onFailure { feedback = it.localizedMessage ?: "Error al descargar" }
                            } else {
                                feedback = "Sin sesión activa"
                            }
                        }
                    },
                )
                QuickActionRow(
                    icon = Icons.Rounded.Subtitles,
                    label = "Buscar subtítulos online",
                    tint = Color.White,
                    onClick = { showSubtitleSearch = true },
                )
            }

            QuickActionRow(
                icon = Icons.Rounded.Cast,
                label = "Enviar a Fire TV / TV",
                tint = Color.White,
                onClick = {
                    scope.launch {
                        repository.getActiveRemoteSessions()
                            .onSuccess { sessions ->
                                val target = sessions.firstOrNull()
                                if (target == null) {
                                    feedback = "No hay dispositivos TV activos"
                                } else {
                                    repository.playOnRemoteSession(target.id, item.id)
                                        .onSuccess {
                                            feedback = "Enviado a ${target.deviceName ?: target.client ?: "TV"}"
                                        }
                                        .onFailure { feedback = "No se pudo enviar" }
                                }
                            }
                            .onFailure { feedback = "Error buscando dispositivos" }
                    }
                },
            )

            feedback?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success),
                )
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text("Cerrar", color = JellyfinColors.Muted)
            }
        }
    }

    if (showSubtitleSearch) {
        RemoteSubtitleSearchDialog(
            itemId = item.id,
            repository = repository,
            onDismiss = { showSubtitleSearch = false },
        )
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(JellyfinColors.SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, color = tint, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
