package com.carlos.jellyfinclient.ui.account

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.local.OfflineDownloadState
import com.carlos.jellyfinclient.data.local.OfflineDownloadStatus
import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import com.carlos.jellyfinclient.data.update.AvailableUpdate
import com.carlos.jellyfinclient.notifications.NewEpisodeScheduler
import com.carlos.jellyfinclient.ui.components.TvRemoteDialog
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.profiles.PinEntryDialog
import com.carlos.jellyfinclient.ui.profiles.SetPinDialog
import com.carlos.jellyfinclient.ui.theme.AppIconManager
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import com.carlos.jellyfinclient.ui.theme.SkinPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AccountScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    onLogout: () -> Unit,
    onSwitchProfile: () -> Unit = {},
) {
    var fallbackUrl by remember(session.fallbackServerUrl) { mutableStateOf(session.fallbackServerUrl) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(text = "Cuenta", style = MaterialTheme.typography.headlineMedium)

        // Profile header + Switch Profile & PIN lock controls
        val savedAccountsForHeader by repository.savedAccountsFlow.collectAsState(initial = emptyList())
        val activeSavedAccount = savedAccountsForHeader.firstOrNull {
            it.userId == session.userId && it.serverUrl.equals(session.serverUrl, ignoreCase = true)
        }
        var showVerifyCurrentPin by remember { mutableStateOf(false) }
        var showSetPinDialog by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(JellyfinColors.Primary, JellyfinColors.PrimaryDark))
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = session.userName.firstOrNull()?.uppercase() ?: "U",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = session.userName, style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (activeSavedAccount?.hasPin == true) "Sesión activa • Protegido con PIN" else "Sesión activa",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSwitchProfile,
                    colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cambiar perfil",
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (activeSavedAccount != null) {
                    Button(
                        onClick = {
                            if (activeSavedAccount.hasPin) showVerifyCurrentPin = true
                            else showSetPinDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeSavedAccount.hasPin) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (activeSavedAccount.hasPin) JellyfinColors.PrimaryLight else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (activeSavedAccount.hasPin) "PIN activo" else "Poner PIN",
                            color = if (activeSavedAccount.hasPin) JellyfinColors.PrimaryLight else Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (showVerifyCurrentPin && activeSavedAccount != null) {
            PinEntryDialog(
                account = activeSavedAccount,
                title = "Introduce tu PIN actual",
                onDismiss = { showVerifyCurrentPin = false },
                onPinEntered = { entered ->
                    val ok = PinHasher.verifyPin(entered, activeSavedAccount.pinHash, activeSavedAccount.pinSalt)
                    if (ok) {
                        showVerifyCurrentPin = false
                        showSetPinDialog = true
                    }
                    ok
                },
            )
        }

        if (showSetPinDialog && activeSavedAccount != null) {
            SetPinDialog(
                accountName = activeSavedAccount.userName,
                hasExistingPin = activeSavedAccount.hasPin,
                onDismiss = { showSetPinDialog = false },
                onSavePin = { newPin ->
                    showSetPinDialog = false
                    scope.launch {
                        repository.setAccountPin(activeSavedAccount.userId, activeSavedAccount.serverUrl, newPin)
                        statusMsg = "PIN del perfil actualizado"
                    }
                },
                onRemovePin = if (activeSavedAccount.hasPin) {
                    {
                        showSetPinDialog = false
                        scope.launch {
                            repository.setAccountPin(activeSavedAccount.userId, activeSavedAccount.serverUrl, null)
                            statusMsg = "PIN del perfil eliminado"
                        }
                    }
                } else null,
            )
        }

        // Connection details card + live LAN/Tailscale badge & latency ping
        var pingStatus by remember { mutableStateOf<String?>(null) }
        var pinging by remember { mutableStateOf(false) }
        val isTailscale = session.serverUrl.contains("://100.") || session.serverUrl.contains(".ts.net", ignoreCase = true)
        val isLan = session.serverUrl.contains("://192.168.") || session.serverUrl.contains("://10.") || session.serverUrl.contains("://172.")
        val networkLabel = when {
            isTailscale -> "Tailscale"
            isLan -> "Red local (LAN)"
            else -> "Externa"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp)),
        ) {
            InfoRow(icon = Icons.Rounded.Dns, label = "Servidor activo • $networkLabel", value = session.serverUrl)
            HorizontalDivider(color = JellyfinColors.Border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
            InfoRow(icon = Icons.Rounded.PhoneAndroid, label = "ID de dispositivo", value = session.deviceId)
            HorizontalDivider(color = JellyfinColors.Border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pingStatus ?: "Pulsa para comprobar latencia",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = when {
                            pingStatus?.startsWith("OK") == true -> JellyfinColors.Success
                            pingStatus?.startsWith("Error") == true -> JellyfinColors.Error
                            else -> JellyfinColors.Muted
                        }
                    ),
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    ) {
                        Text(if (pinging) "..." else "Probar", color = Color.White)
                    }
                }
            }
        }

        // Dual URL (Local + Tailscale/External)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "URL externa / respaldo (Tailscale o HTTPS)", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Si la URL activa no responde al cargar Inicio, la app cambiará automáticamente a esta dirección.",
                style = MaterialTheme.typography.bodySmall,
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
                            statusMsg = "URL de respaldo guardada"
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
                                    statusMsg = "Servidor intercambiado"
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
            statusMsg?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success))
            }
        }

        // Remembered language preferences
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val audioLabel = session.preferredAudioLang.uppercase().ifBlank { "Por defecto" }
            val subLabel = when (session.preferredSubtitleLang.lowercase()) {
                "" -> "Por defecto"
                "off" -> "Desactivados"
                else -> session.preferredSubtitleLang.uppercase()
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Audiotrack, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Idiomas recordados", style = MaterialTheme.typography.titleMedium)
                    Text(text = "Audio: $audioLabel  •  Subtítulos: $subLabel", style = MaterialTheme.typography.bodySmall)
                }
                if (session.preferredAudioLang.isNotBlank() || session.preferredSubtitleLang.isNotBlank()) {
                    Text(
                        text = "Restablecer",
                        style = MaterialTheme.typography.bodySmall.copy(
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
        }

        // Subtitle style preferences
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "Tema / Skin de la app", style = MaterialTheme.typography.titleMedium)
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
                                        .background(
                                            Brush.linearGradient(listOf(palette.primaryLight, palette.primaryDark))
                                        ),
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

        // Subtitle style preferences
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "Estilo de subtítulos", style = MaterialTheme.typography.titleMedium)
            val sizes = listOf(0.85f to "Pequeño", 1.0f to "Normal", 1.25f to "Grande", 1.45f to "Extra")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sizes.forEach { (scale, label) ->
                    val selected = kotlin.math.abs(session.subtitleScale - scale) < 0.05f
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
                Text(text = "Fondo oscuro semitransparente", style = MaterialTheme.typography.bodySmall)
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

        // Prefer HLS 1080p toggle (great for Fire TV Stick Lite / 4K downscaling)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.savePreferHls(!session.preferHls) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Preferir HLS (1080p)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Transcodifica 4K a 1080p H.264 automáticamente. Ideal para Fire TV Stick Lite.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.preferHls,
                onCheckedChange = { checked ->
                    scope.launch { repository.savePreferHls(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // Default player engine toggle (ExoPlayer vs libmpv)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.savePreferMpv(!session.preferMpv) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Usar libmpv por defecto", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Abre vídeos directamente con FFmpeg/libmpv (Hi10P, MKV difíciles, ASS). Desactivado usa ExoPlayer.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.preferMpv,
                onCheckedChange = { checked ->
                    scope.launch { repository.savePreferMpv(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // Auto-delete completed offline downloads toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.saveAutoDeleteWatchedDownloads(!session.autoDeleteWatchedDownloads) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Borrar descarga al terminar de ver", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Elimina automáticamente el archivo offline cuando terminas una película o episodio.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.autoDeleteWatchedDownloads,
                onCheckedChange = { checked ->
                    scope.launch { repository.saveAutoDeleteWatchedDownloads(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // TV Remote Control card
        var showRemoteDialog by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = { showRemoteDialog = true })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SettingsRemote, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(text = "Mando a distancia TV", style = MaterialTheme.typography.titleMedium)
                    Text(text = "Controla pausa, volumen y salto en tu Fire TV.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                text = "Abrir",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = JellyfinColors.PrimaryLight,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        if (showRemoteDialog) {
            TvRemoteDialog(repository = repository, onDismiss = { showRemoteDialog = false })
        }

        // Connected devices / active Jellyfin sessions card
        var devices by remember { mutableStateOf<List<com.carlos.jellyfinclient.data.api.SessionInfoDto>>(emptyList()) }
        var devicesExpanded by remember { mutableStateOf(false) }
        var devicesStatus by remember { mutableStateOf<String?>(null) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        devicesExpanded = !devicesExpanded
                        if (devicesExpanded) {
                            devicesStatus = "Cargando..."
                            scope.launch {
                                repository.getAllSessions()
                                    .onSuccess { list ->
                                        devices = list
                                        devicesStatus = if (list.isEmpty()) "Sin sesiones activas" else null
                                    }
                                    .onFailure { devicesStatus = "No se pudieron cargar los dispositivos" }
                            }
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Dispositivos conectados", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (devicesExpanded) "Pulsa para ocultar" else "Ver Pixel, Fire TV y PC activos en Jellyfin",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    text = if (devicesExpanded) "Ocultar" else "Ver",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = JellyfinColors.PrimaryLight,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            if (devicesExpanded) {
                devicesStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                devices.forEach { d ->
                    val isSelf = d.deviceId == session.deviceId
                    val title = listOfNotNull(
                        d.deviceName.takeIf { it.isNotBlank() },
                        d.client.takeIf { it.isNotBlank() },
                    ).joinToString(" • ").ifBlank { d.deviceId }
                    val lastSeen = d.lastActivityDate.take(16).replace("T", " ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelf) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title + if (isSelf) " (este)" else "",
                                color = if (isSelf) JellyfinColors.PrimaryLight else Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                            val sub = buildList {
                                if (d.userName.isNotBlank()) add(d.userName)
                                if (lastSeen.isNotBlank()) add(lastSeen)
                                d.nowPlayingItem?.name?.takeIf { it.isNotBlank() }?.let { add("Viendo: $it") }
                            }.joinToString(" • ")
                            if (sub.isNotBlank()) Text(text = sub, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!isSelf && d.deviceId.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Desconectar dispositivo",
                                tint = JellyfinColors.Error,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        scope.launch {
                                            repository.revokeDevice(d.deviceId)
                                                .onSuccess {
                                                    devices = devices.filterNot { it.deviceId == d.deviceId }
                                                    devicesStatus = "Dispositivo desconectado"
                                                }
                                                .onFailure { devicesStatus = "No se pudo desconectar (requiere admin)" }
                                        }
                                    },
                            )
                        }
                    }
                }
            }
        }

        // Audio normalization toggle (libmpv dynaudnorm)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.saveNormalizeAudio(!session.normalizeAudio) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Normalizador de audio", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Equilibra diálogos bajos y explosiones en libmpv (dynaudnorm).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.normalizeAudio,
                onCheckedChange = { checked ->
                    scope.launch { repository.saveNormalizeAudio(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // Smart Downloads toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.saveSmartDownloads(!session.smartDownloads) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Descargas inteligentes", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Descarga automáticamente el siguiente capítulo al terminar el actual.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.smartDownloads,
                onCheckedChange = { checked ->
                    scope.launch { repository.saveSmartDownloads(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // New episode alerts toggle (WorkManager periodic check)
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    toggleEpisodeAlerts(!session.newEpisodeAlerts)
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Avisos de nuevos capítulos", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Notificación en segundo plano cuando tu servidor añade episodios nuevos.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.newEpisodeAlerts,
                onCheckedChange = { toggleEpisodeAlerts(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // Allow metered/mobile-data downloads toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvFocusable(shape = RoundedCornerShape(18.dp), onClick = {
                    scope.launch { repository.saveAllowMeteredDownloads(!session.allowMeteredDownloads) }
                })
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Descargas con datos móviles", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Si está desactivado, las descargas offline solo se realizan por Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = session.allowMeteredDownloads,
                onCheckedChange = { checked ->
                    scope.launch { repository.saveAllowMeteredDownloads(checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = JellyfinColors.Primary,
                ),
            )
        }

        // Offline downloads section
        val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }
        val downloads by offlineManager.downloadsFlow.collectAsState()
        var downloadStatuses by remember { mutableStateOf<Map<String, OfflineDownloadStatus>>(emptyMap()) }

        LaunchedEffect(downloads) {
            while (true) {
                val map = downloads.associate { entry ->
                    entry.itemId to (offlineManager.getDownloadStatus(entry.itemId)
                        ?: OfflineDownloadStatus(OfflineDownloadState.FAILED, 0))
                }
                downloadStatuses = map
                val anyActive = map.values.any {
                    it.state == OfflineDownloadState.PENDING || it.state == OfflineDownloadState.DOWNLOADING
                }
                if (!anyActive) break
                delay(1_000)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.DownloadDone, contentDescription = null, tint = JellyfinColors.Success, modifier = Modifier.size(18.dp))
                Text(text = "Descargas offline (${downloads.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (downloads.isEmpty()) {
                Text(
                    text = "Aún no has descargado películas ni episodios para ver sin conexión.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                downloads.forEach { entry ->
                    val status = downloadStatuses[entry.itemId]
                    val sizeText = offlineManager.formatSizeBytes(File(entry.filePath).length())
                    val statusText = when (status?.state) {
                        OfflineDownloadState.DOWNLOADING -> "Descargando ${status.progressPercent}%"
                        OfflineDownloadState.PENDING -> "En cola..."
                        OfflineDownloadState.FAILED -> "Error de descarga"
                        OfflineDownloadState.COMPLETED, null -> sizeText
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = entry.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                val sub = listOfNotNull(entry.subtitle.takeIf { it.isNotBlank() }, statusText).joinToString(" • ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = when (status?.state) {
                                            OfflineDownloadState.DOWNLOADING,
                                            OfflineDownloadState.PENDING -> JellyfinColors.PrimaryLight
                                            OfflineDownloadState.FAILED -> JellyfinColors.Error
                                            else -> JellyfinColors.Muted
                                        }
                                    ),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                        offlineManager.deleteDownload(entry.itemId)
                                    })
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(JellyfinColors.Error.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = JellyfinColors.Error, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (status?.state == OfflineDownloadState.DOWNLOADING || status?.state == OfflineDownloadState.PENDING) {
                            LinearProgressIndicator(
                                progress = { (status.progressPercent / 100f).coerceIn(0f, 1f) },
                                color = JellyfinColors.Primary,
                                trackColor = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }
            }
        }

        // CStream Stats card
        var userStats by remember { mutableStateOf<com.carlos.jellyfinclient.data.repository.UserStats?>(null) }
        LaunchedEffect(session.userId) {
            repository.getUserStats().onSuccess { userStats = it }
        }
        val offlineSizeBytes = remember(downloads) {
            downloads.sumOf { File(it.filePath).length() }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "CStream Stats", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatPill("Películas", (userStats?.watchedMovies ?: 0).toString(), Modifier.weight(1f))
                StatPill("Episodios", (userStats?.watchedEpisodes ?: 0).toString(), Modifier.weight(1f))
                StatPill("Favoritos", (userStats?.favorites ?: 0).toString(), Modifier.weight(1f))
                StatPill("Offline", offlineManager.formatSizeBytes(offlineSizeBytes), Modifier.weight(1f))
            }
        }

        // App updates via GitHub Releases
        var checkingUpdate by remember { mutableStateOf(false) }
        var downloadingUpdate by remember { mutableStateOf(false) }
        var updateProgress by remember { mutableStateOf(0) }
        val globalUpdate by AppUpdateState.availableUpdate.collectAsState()
        var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
        var updateMessage by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(globalUpdate) {
            if (globalUpdate != null && availableUpdate == null) availableUpdate = globalUpdate
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                Text(text = "Actualizaciones (v${BuildConfig.VERSION_NAME})", style = MaterialTheme.typography.titleMedium)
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
            updateMessage?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Clear cache (Coil image cache + downloaded updater APKs)
        var cacheMessage by remember { mutableStateOf<String?>(null) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(JellyfinColors.Surface)
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Caché temporal", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = cacheMessage ?: "Imágenes en caché y APKs de actualización.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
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

        // Saved accounts switcher (multi-user / multi-server)
        val savedAccounts by repository.savedAccountsFlow.collectAsState(initial = emptyList())
        if (savedAccounts.size > 1) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "Cuentas guardadas (${savedAccounts.size})", style = MaterialTheme.typography.titleMedium)
                savedAccounts.forEach { acc ->
                    val isCurrent = acc.userId == session.userId && acc.serverUrl.equals(session.serverUrl, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isCurrent) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                            .clickable(enabled = !isCurrent) { onSwitchProfile() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = acc.userName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = if (isCurrent) JellyfinColors.PrimaryLight else Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                if (acc.hasPin) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Protegido con PIN",
                                        tint = JellyfinColors.Muted,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Text(text = acc.serverUrl, style = MaterialTheme.typography.bodySmall)
                        }
                        if (isCurrent) {
                            Text("Activa", style = MaterialTheme.typography.labelSmall.copy(color = JellyfinColors.Success))
                        } else if (!acc.hasPin) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Eliminar cuenta",
                                tint = JellyfinColors.Muted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { scope.launch { repository.removeSavedAccount(acc) } },
                            )
                        }
                    }
                }
            }
        }

        // Logout row (with confirmation dialog)
        var showLogoutConfirm by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .tvFocusable(shape = RoundedCornerShape(14.dp), onClick = { showLogoutConfirm = true })
                .clip(RoundedCornerShape(14.dp))
                .background(JellyfinColors.Error.copy(alpha = 0.14f))
                .border(1.dp, JellyfinColors.Error.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
                tint = JellyfinColors.Error,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Cerrar sesión",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = JellyfinColors.Error,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        if (showLogoutConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showLogoutConfirm = false },
                containerColor = JellyfinColors.Surface,
                title = { Text("Cerrar sesión", color = JellyfinColors.OnBackground) },
                text = {
                    Text(
                        "¿Seguro que quieres cerrar la sesión de ${session.userName}?",
                        color = JellyfinColors.OnSurfaceSecondary,
                    )
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    }) {
                        Text("Cerrar sesión", color = JellyfinColors.Error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showLogoutConfirm = false }) {
                        Text("Cancelar", color = JellyfinColors.Muted)
                    }
                },
            )
        }
        Spacer(modifier = Modifier.height(72.dp))
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(JellyfinColors.SurfaceElevated)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = JellyfinColors.PrimaryLight,
                fontWeight = FontWeight.ExtraBold,
            ),
            maxLines = 1,
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(color = JellyfinColors.Muted), maxLines = 1)
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(JellyfinColors.PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = JellyfinColors.PrimaryLight,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
