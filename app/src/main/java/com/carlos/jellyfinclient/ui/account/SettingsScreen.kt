package com.carlos.jellyfinclient.ui.account

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.core.content.ContextCompat
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import com.carlos.jellyfinclient.data.update.AvailableUpdate
import com.carlos.jellyfinclient.notifications.NewEpisodeScheduler
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.AppIconManager
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import com.carlos.jellyfinclient.ui.theme.SkinPalette
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@Composable
fun SettingsScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }

    var fallbackUrl by remember(session.fallbackServerUrl) { mutableStateOf(session.fallbackServerUrl) }
    var serverStatusMsg by remember { mutableStateOf<String?>(null) }
    var pingStatus by remember { mutableStateOf<String?>(null) }
    var pinging by remember { mutableStateOf(false) }

    val isTailscale = session.serverUrl.contains("://100.") || session.serverUrl.contains(".ts.net", ignoreCase = true)
    val isLan = session.serverUrl.contains("://192.168.") || session.serverUrl.contains("://10.") || session.serverUrl.contains("://172.")
    val networkLabel = when {
        isTailscale -> "Tailscale"
        isLan -> "Red local (LAN)"
        else -> "Externa"
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch {
                repository.saveNewEpisodeAlerts(true)
                NewEpisodeScheduler.schedule(context)
            }
        }
    }

    fun toggleEpisodeAlerts(enable: Boolean) {
        if (enable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                scope.launch {
                    repository.saveNewEpisodeAlerts(true)
                    NewEpisodeScheduler.schedule(context)
                }
            }
        } else {
            scope.launch {
                repository.saveNewEpisodeAlerts(false)
                NewEpisodeScheduler.cancel(context)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with back button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .tvFocusable(shape = CircleShape, onClick = onBack)
                    .clip(CircleShape)
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(text = "Ajustes", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Reproducción, apariencia, red y sistema",
                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                )
            }
        }

        // APARIENCIA
        MenuSectionHeader("Apariencia")
        MenuGroupCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = "Tema / Skin de la app", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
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
                                        .padding(vertical = 12.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(palette.primaryLight, palette.primaryDark))),
                                    )
                                    Text(
                                        text = skin.displayName,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                    )
                                    Text(
                                        text = if (selected) "Activa" else skin.description,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (selected) palette.primaryLight else palette.muted,
                                            fontSize = 10.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // REPRODUCCIÓN
        MenuSectionHeader("Reproducción")
        MenuGroupCard {
            val audioLabel = session.preferredAudioLang.uppercase().ifBlank { "Por defecto" }
            val subLabel = when (session.preferredSubtitleLang.lowercase()) {
                "" -> "Por defecto"
                "off" -> "Desactivados"
                else -> session.preferredSubtitleLang.uppercase()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MenuIconBadge(icon = Icons.Rounded.Audiotrack)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Idiomas recordados", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text(text = "Audio: $audioLabel • Subtítulos: $subLabel", style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted))
                }
                if (session.preferredAudioLang.isNotBlank() || session.preferredSubtitleLang.isNotBlank()) {
                    Text(
                        text = "Restablecer",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = JellyfinColors.PrimaryLight,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier.clickable {
                            scope.launch {
                                repository.savePreferredAudioLang("")
                                repository.savePreferredSubtitleLang("")
                            }
                        },
                    )
                }
            }
            MenuDivider()
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MenuIconBadge(icon = Icons.Rounded.Subtitles)
                    Text(text = "Estilo de subtítulos", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                }
                val sizes = listOf(0.85f to "Pequeño", 1.0f to "Normal", 1.25f to "Grande", 1.45f to "Extra")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sizes.forEach { (scale, label) ->
                        val selected = abs(session.subtitleScale - scale) < 0.05f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                    scope.launch { repository.saveSubtitleStyle(scale, session.subtitleBackground) }
                                })
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (selected) JellyfinColors.Primary else JellyfinColors.Border,
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (selected) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                ),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = "Fondo oscuro semitransparente", style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted))
                    Switch(
                        checked = session.subtitleBackground,
                        onCheckedChange = { checked ->
                            scope.launch { repository.saveSubtitleStyle(session.subtitleScale, checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = JellyfinColors.Primary,
                        ),
                    )
                }
            }
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.HighQuality,
                title = "Preferir HLS (1080p)",
                subtitle = "Transcodifica 4K a 1080p H.264 automáticamente. Ideal para Fire TV Stick Lite.",
                checked = session.preferHls,
                onCheckedChange = { scope.launch { repository.savePreferHls(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.PlayCircle,
                title = "Usar libmpv por defecto",
                subtitle = "Abre vídeos con FFmpeg/libmpv (Hi10P, MKV difíciles, ASS). Desactivado usa ExoPlayer.",
                checked = session.preferMpv,
                onCheckedChange = { scope.launch { repository.savePreferMpv(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.Equalizer,
                title = "Normalizador de audio",
                subtitle = "Equilibra diálogos bajos y explosiones en libmpv (dynaudnorm).",
                checked = session.normalizeAudio,
                onCheckedChange = { scope.launch { repository.saveNormalizeAudio(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.FastForward,
                title = "Salto automático de intro/créditos",
                subtitle = "Salta automáticamente intros, resúmenes y créditos detectados por Jellyfin.",
                checked = session.autoSkipIntroCredits,
                onCheckedChange = { scope.launch { repository.saveAutoSkipIntroCredits(it) } },
            )
        }

        // DESCARGAS Y NOTIFICACIONES
        MenuSectionHeader("Descargas y notificaciones")
        MenuGroupCard {
            SettingsToggleRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "Descargas inteligentes",
                subtitle = "Descarga automáticamente el siguiente capítulo al terminar el actual.",
                checked = session.smartDownloads,
                onCheckedChange = { scope.launch { repository.saveSmartDownloads(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "Borrar al terminar de ver",
                subtitle = "Elimina el archivo offline cuando terminas una película o episodio.",
                checked = session.autoDeleteWatchedDownloads,
                onCheckedChange = { scope.launch { repository.saveAutoDeleteWatchedDownloads(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.SignalCellularAlt,
                title = "Permitir datos móviles",
                subtitle = "Si está desactivado, las descargas offline solo se realizan por Wi-Fi.",
                checked = session.allowMeteredDownloads,
                onCheckedChange = { scope.launch { repository.saveAllowMeteredDownloads(it) } },
            )
            MenuDivider()
            SettingsToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Avisos de nuevos capítulos",
                subtitle = "Notificación en segundo plano cuando tu servidor añade episodios nuevos.",
                checked = session.newEpisodeAlerts,
                onCheckedChange = { toggleEpisodeAlerts(it) },
            )
        }

        // RED Y SERVIDOR
        MenuSectionHeader("Red y servidor")
        MenuGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MenuIconBadge(icon = Icons.Rounded.Dns)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Servidor activo • $networkLabel", style = MaterialTheme.typography.labelMedium)
                    Text(text = session.serverUrl, style = MaterialTheme.typography.bodyMedium)
                }
            }
            MenuDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MenuIconBadge(icon = Icons.Rounded.PhoneAndroid)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "ID de dispositivo", style = MaterialTheme.typography.labelMedium)
                    Text(text = session.deviceId, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnBackground))
                }
            }
            MenuDivider()
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pingStatus ?: "Comprueba la latencia o reescanea la IP local",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = when {
                            pingStatus?.startsWith("OK") == true -> JellyfinColors.Success
                            pingStatus?.startsWith("Error") == true -> JellyfinColors.Error
                            else -> JellyfinColors.Muted
                        },
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            pinging = true
                            pingStatus = "Buscando IP local..."
                            scope.launch {
                                val found = repository.rediscoverLocalServer(force = true)
                                pingStatus = if (found != null) "OK • Encontrada: $found" else "Error: no se detectó servidor en LAN"
                                pinging = false
                            }
                        },
                        enabled = !pinging,
                        colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Buscar IP", color = Color.White)
                    }
                    Button(
                        onClick = {
                            pinging = true
                            pingStatus = "Probando..."
                            scope.launch {
                                repository.pingServer(session.serverUrl)
                                    .onSuccess { ms -> pingStatus = "OK • $networkLabel • ${ms} ms" }
                                    .onFailure { err -> pingStatus = "Error: ${err.localizedMessage ?: "sin respuesta"}" }
                                pinging = false
                            }
                        },
                        enabled = !pinging,
                        colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (pinging) "..." else "Probar ping", color = Color.White)
                    }
                }
            }
            MenuDivider()
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "URL externa / respaldo (Tailscale o HTTPS)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = "Si la URL activa no responde al abrir Inicio, la app cambiará automáticamente a esta dirección.",
                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                )
                OutlinedTextField(
                    value = fallbackUrl,
                    onValueChange = { fallbackUrl = it },
                    placeholder = { Text("http://100.x.y.z:8096", color = JellyfinColors.Muted.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JellyfinColors.Primary,
                        unfocusedBorderColor = JellyfinColors.Border,
                        focusedTextColor = JellyfinColors.OnBackground,
                        unfocusedTextColor = JellyfinColors.OnBackground,
                        cursorColor = JellyfinColors.Primary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                repository.saveFallbackServerUrl(fallbackUrl)
                                serverStatusMsg = "URL de respaldo guardada"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.Primary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Guardar", fontWeight = FontWeight.SemiBold)
                    }
                    if (session.fallbackServerUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                    scope.launch {
                                        repository.swapToFallbackServer()
                                        serverStatusMsg = "Servidor intercambiado"
                                    }
                                })
                                .clip(RoundedCornerShape(10.dp))
                                .background(JellyfinColors.SurfaceElevated)
                                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Cambiar", style = MaterialTheme.typography.bodySmall.copy(color = Color.White, fontWeight = FontWeight.Medium))
                        }
                    }
                }
                serverStatusMsg?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success))
                }
            }
        }

        // SISTEMA
        var checkingUpdate by remember { mutableStateOf(false) }
        var downloadingUpdate by remember { mutableStateOf(false) }
        var updateProgress by remember { mutableStateOf(0) }
        val globalUpdate by AppUpdateState.availableUpdate.collectAsState()
        var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
        var updateMessage by remember { mutableStateOf<String?>(null) }
        var cacheMessage by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(globalUpdate) {
            if (globalUpdate != null && availableUpdate == null) availableUpdate = globalUpdate
        }

        MenuSectionHeader("Sistema")
        MenuGroupCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MenuIconBadge(icon = Icons.Rounded.SystemUpdate)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Actualizaciones",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "Versión instalada: v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                        )
                    }
                }
                val pending = availableUpdate
                if (pending == null) {
                    Button(
                        onClick = {
                            checkingUpdate = true
                            updateMessage = null
                            scope.launch {
                                AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                                    .onSuccess { found ->
                                        availableUpdate = found
                                        if (found == null) updateMessage = "Ya tienes la última versión."
                                    }
                                    .onFailure { err ->
                                        updateMessage = err.localizedMessage ?: "No se pudo buscar actualizaciones."
                                    }
                                checkingUpdate = false
                            }
                        },
                        enabled = !checkingUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (checkingUpdate) "Buscando..." else "Buscar actualizaciones", color = Color.White)
                    }
                } else {
                    Text(
                        text = "Nueva versión disponible: v${pending.versionName}",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success, fontWeight = FontWeight.SemiBold),
                    )
                    if (pending.notes.isNotBlank()) {
                        Text(
                            text = pending.notes.trim().take(500),
                            style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                        )
                    }
                    if (downloadingUpdate) {
                        LinearProgressIndicator(
                            progress = { (updateProgress / 100f).coerceIn(0f, 1f) },
                            color = JellyfinColors.Primary,
                            trackColor = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                        )
                        Text("Descargando... $updateProgress%", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Button(
                            onClick = {
                                downloadingUpdate = true
                                updateProgress = 0
                                updateMessage = null
                                scope.launch {
                                    AppUpdater.downloadAndInstall(context, pending) { pct -> updateProgress = pct }
                                        .onFailure { err ->
                                            updateMessage = err.localizedMessage ?: "Error descargando la actualización."
                                        }
                                    downloadingUpdate = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.Primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Descargar e instalar v${pending.versionName}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                updateMessage?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            }
            MenuDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MenuIconBadge(icon = Icons.Rounded.CleaningServices)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Caché temporal", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        text = cacheMessage ?: "Imágenes en caché y APKs de actualización.",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = {
                        val freedBytes = runCatching {
                            val dirs = listOf(File(context.cacheDir, "updates"), File(context.cacheDir, "image_cache"))
                            var total = 0L
                            dirs.forEach { d ->
                                if (d.exists()) {
                                    d.walkBottomUp().forEach { f ->
                                        if (f.isFile) {
                                            total += f.length()
                                            f.delete()
                                        }
                                    }
                                }
                            }
                            coil3.SingletonImageLoader.get(context).memoryCache?.clear()
                            total
                        }.getOrDefault(0L)
                        cacheMessage = "Liberados ${offlineManager.formatSizeBytes(freedBytes)}"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Limpiar", color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "CStream v${BuildConfig.VERSION_NAME} • Cliente nativo Jellyfin",
            style = MaterialTheme.typography.labelSmall.copy(color = JellyfinColors.Muted.copy(alpha = 0.7f)),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}
