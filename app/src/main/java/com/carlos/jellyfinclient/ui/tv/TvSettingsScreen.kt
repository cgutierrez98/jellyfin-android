package com.carlos.jellyfinclient.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import com.carlos.jellyfinclient.data.update.AvailableUpdate
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.AppIconManager
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import com.carlos.jellyfinclient.ui.theme.SkinPalette
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun TvSettingsScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var checkingUpdate by remember { mutableStateOf(false) }
    val globalUpdate by AppUpdateState.availableUpdate.collectAsState()
    var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(globalUpdate) {
        if (globalUpdate != null && availableUpdate == null) availableUpdate = globalUpdate
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Ajustes", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text(
                text = "Reproducción, apariencia y actualizaciones",
                style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left card: Playback & Subtitles
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "REPRODUCCIÓN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = JellyfinColors.Muted,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            scope.launch { repository.savePreferHls(!session.preferHls) }
                        })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Preferir HLS (1080p)", style = MaterialTheme.typography.titleMedium)
                        Text("Ideal para Fire TV Stick Lite y archivos 4K.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = session.preferHls,
                        onCheckedChange = { scope.launch { repository.savePreferHls(it) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = JellyfinColors.Primary),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            scope.launch { repository.savePreferMpv(!session.preferMpv) }
                        })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Usar libmpv por defecto", style = MaterialTheme.typography.titleMedium)
                        Text("Motor FFmpeg/MPV para MKV difíciles o Hi10P.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = session.preferMpv,
                        onCheckedChange = { scope.launch { repository.savePreferMpv(it) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = JellyfinColors.Primary),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            scope.launch { repository.saveNormalizeAudio(!session.normalizeAudio) }
                        })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Normalizador de audio", style = MaterialTheme.typography.titleMedium)
                        Text("Equilibra diálogos y explosiones en libmpv.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = session.normalizeAudio,
                        onCheckedChange = { scope.launch { repository.saveNormalizeAudio(it) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = JellyfinColors.Primary),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            scope.launch { repository.saveAutoSkipIntroCredits(!session.autoSkipIntroCredits) }
                        })
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Salto automático de intro/créditos", style = MaterialTheme.typography.titleMedium)
                        Text("Salta intros, resúmenes y créditos automáticamente.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = session.autoSkipIntroCredits,
                        onCheckedChange = { scope.launch { repository.saveAutoSkipIntroCredits(it) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = JellyfinColors.Primary),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tamaño de subtítulos", style = MaterialTheme.typography.titleMedium)
                    val sizes = listOf(0.85f to "S", 1.0f to "M", 1.25f to "L", 1.45f to "XL")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sizes.forEach { (scale, label) ->
                            val selected = abs(session.subtitleScale - scale) < 0.05f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        scope.launch { repository.saveSubtitleStyle(scale, session.subtitleBackground) }
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) JellyfinColors.Primary else JellyfinColors.Border,
                                        RoundedCornerShape(10.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Right card: Appearance & System
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "APARIENCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = JellyfinColors.Muted,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    ),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSkin.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { skin ->
                                val palette = SkinPalette.forSkin(skin)
                                val selected = JellyfinColors.activeSkin == skin
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = {
                                            scope.launch {
                                                repository.saveAppSkin(skin.id)
                                                AppIconManager.applyIconForSkin(context, skin)
                                            }
                                        })
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.background)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) palette.primary else JellyfinColors.Border,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(palette.primaryLight, palette.primaryDark))),
                                    )
                                    Text(
                                        text = skin.displayName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "SISTEMA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = JellyfinColors.Muted,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            val pending = availableUpdate
                            if (pending != null) {
                                updateMessage = "Descargando v${pending.versionName}..."
                                scope.launch {
                                    AppUpdater.downloadAndInstall(context, pending) { pct ->
                                        updateMessage = "Descargando... $pct%"
                                    }.onFailure { err ->
                                        updateMessage = err.localizedMessage ?: "Error al actualizar"
                                    }
                                }
                            } else if (!checkingUpdate) {
                                checkingUpdate = true
                                updateMessage = null
                                scope.launch {
                                    AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                                        .onSuccess { found ->
                                            availableUpdate = found
                                            updateMessage = if (found == null) {
                                                "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})"
                                            } else {
                                                "Disponible v${found.versionName}. Pulsa de nuevo para instalar."
                                            }
                                        }
                                        .onFailure { err ->
                                            updateMessage = err.localizedMessage ?: "No se pudo comprobar actualizaciones"
                                        }
                                    checkingUpdate = false
                                }
                            }
                        })
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (availableUpdate != null) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                        .border(
                            1.dp,
                            if (availableUpdate != null) JellyfinColors.Primary else JellyfinColors.Border,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        text = when {
                            checkingUpdate -> "Buscando actualizaciones..."
                            availableUpdate != null -> "Instalar v${availableUpdate?.versionName}"
                            else -> "Buscar actualizaciones (v${BuildConfig.VERSION_NAME})"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                updateMessage?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted))
                }
                availableUpdate?.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                    Text(
                        text = notes.trim().take(300),
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                    )
                }
            }
        }
    }
}
