package com.carlos.jellyfinclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.carlos.jellyfinclient.data.api.MediaSegmentDto
import com.carlos.jellyfinclient.data.api.SessionInfoDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun TvRemoteDialog(
    repository: JellyfinRepository,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<SessionInfoDto>>(emptyList()) }
    var selectedSession by remember { mutableStateOf<SessionInfoDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var mediaSegments by remember { mutableStateOf<List<MediaSegmentDto>>(emptyList()) }

    fun refresh() {
        loading = true
        scope.launch {
            repository.getActiveRemoteSessions()
                .onSuccess { list ->
                    sessions = list
                    if (selectedSession == null || list.none { it.id == selectedSession?.id }) {
                        selectedSession = list.firstOrNull()
                    }
                    statusText = if (list.isEmpty()) "No hay dispositivos activos" else null
                }
                .onFailure { err ->
                    statusText = err.localizedMessage ?: "Error consultando sesiones"
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val activeItemId = selectedSession?.nowPlayingItem?.id?.takeIf { it.isNotBlank() }
    LaunchedEffect(activeItemId) {
        mediaSegments = if (activeItemId != null) {
            repository.getMediaSegments(activeItemId)
        } else {
            emptyList()
        }
    }

    val introSegment = mediaSegments.firstOrNull { seg ->
        val t = seg.type.lowercase()
        (t.contains("intro") || t.contains("recap")) && seg.endTicks > 0L
    }
    val outroSegment = mediaSegments.firstOrNull { seg ->
        val t = seg.type.lowercase()
        (t.contains("outro") || t.contains("credits")) && seg.endTicks > 0L
    }

    fun skipToSegment(segment: MediaSegmentDto?, label: String) {
        val target = selectedSession ?: return
        val seg = segment ?: return
        val seekMs = UrlUtils.ticksToMs(seg.endTicks)
        scope.launch {
            repository.sendRemotePlaystateCommand(target.id, "Seek", seekPositionMs = seekMs)
                .onSuccess { statusText = label }
                .onFailure { statusText = "Error: ${it.localizedMessage ?: "Seek"}" }
        }
    }

    fun sendPlaystate(command: String, label: String) {
        val target = selectedSession ?: return
        scope.launch {
            repository.sendRemotePlaystateCommand(target.id, command)
                .onSuccess { statusText = label }
                .onFailure { statusText = "Error: ${it.localizedMessage ?: command}" }
        }
    }

    fun sendCommand(command: String, label: String) {
        val target = selectedSession ?: return
        scope.launch {
            repository.sendRemoteGeneralCommand(target.id, command)
                .onSuccess { statusText = label }
                .onFailure { statusText = "Error: ${it.localizedMessage ?: command}" }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(24.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsRemote,
                        contentDescription = null,
                        tint = JellyfinColors.PrimaryLight,
                        modifier = Modifier.size(22.dp),
                    )
                    Text("Mando TV", style = MaterialTheme.typography.titleLarge)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(JellyfinColors.SurfaceElevated)
                        .clickable { refresh() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (loading) {
                CircularProgressIndicator(
                    color = JellyfinColors.Primary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else if (sessions.isEmpty()) {
                Text(
                    text = statusText ?: "Abre CStream o Jellyfin en tu Fire TV para controlarlo desde aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                // Session selector chips
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sessions.forEach { s ->
                        val isSel = s.id == selectedSession?.id
                        val title = listOfNotNull(s.deviceName, s.client).joinToString(" • ").ifBlank { s.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (isSel) JellyfinColors.Primary else JellyfinColors.Border,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { selectedSession = s }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = if (isSel) JellyfinColors.PrimaryLight else Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                s.nowPlayingItem?.name?.takeIf { it.isNotBlank() }?.let { playing ->
                                    Text(
                                        text = "Reproduciendo: $playing",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Playback controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RemoteCircleButton(Icons.Rounded.SkipPrevious, "Anterior") {
                        sendPlaystate("PreviousTrack", "Anterior")
                    }
                    RemoteCircleButton(Icons.Rounded.Replay10, "-10s") {
                        sendPlaystate("Rewind", "Retroceso")
                    }
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(JellyfinColors.Primary)
                            .clickable { sendPlaystate("PlayPause", "Play / Pausa") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play / Pausa",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    RemoteCircleButton(Icons.Rounded.Forward10, "+10s") {
                        sendPlaystate("FastForward", "Avance")
                    }
                    RemoteCircleButton(Icons.Rounded.SkipNext, "Siguiente") {
                        sendPlaystate("NextTrack", "Siguiente")
                    }
                }

                // Skip Intro / Credits controls (when playing an item)
                if (activeItemId != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val hasIntro = introSegment != null
                        val hasOutro = outroSegment != null
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (hasIntro) 1f else 0.45f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (hasIntro) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (hasIntro) JellyfinColors.Primary else JellyfinColors.Border,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable(enabled = hasIntro) {
                                    skipToSegment(introSegment, "Intro saltada")
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = null,
                                tint = if (hasIntro) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Saltar intro",
                                color = if (hasIntro) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .alpha(if (hasOutro) 1f else 0.45f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (hasOutro) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (hasOutro) JellyfinColors.Primary else JellyfinColors.Border,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable(enabled = hasOutro) {
                                    skipToSegment(outroSegment, "Créditos saltados")
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = if (hasOutro) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Saltar créditos",
                                color = if (hasOutro) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Volume & Stop controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RemoteCircleButton(Icons.AutoMirrored.Rounded.VolumeDown, "Vol -") {
                        sendCommand("VolumeDown", "Volumen -")
                    }
                    RemoteCircleButton(Icons.AutoMirrored.Rounded.VolumeOff, "Silencio") {
                        sendCommand("ToggleMute", "Silencio")
                    }
                    RemoteCircleButton(Icons.AutoMirrored.Rounded.VolumeUp, "Vol +") {
                        sendCommand("VolumeUp", "Volumen +")
                    }
                    RemoteCircleButton(Icons.Rounded.Stop, "Detener", tint = JellyfinColors.Error) {
                        sendPlaystate("Stop", "Detenido")
                    }
                }

                statusText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = JellyfinColors.Muted)
            }
        }
    }
}

@Composable
private fun RemoteCircleButton(
    icon: ImageVector,
    description: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(JellyfinColors.SurfaceElevated)
            .border(1.dp, JellyfinColors.Border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}
