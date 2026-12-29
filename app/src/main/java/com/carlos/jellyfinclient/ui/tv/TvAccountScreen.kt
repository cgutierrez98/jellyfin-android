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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SwapHoriz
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
import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import com.carlos.jellyfinclient.data.update.AvailableUpdate
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.profiles.PinEntryDialog
import com.carlos.jellyfinclient.ui.profiles.SetPinDialog
import com.carlos.jellyfinclient.ui.theme.AppIconManager
import com.carlos.jellyfinclient.ui.theme.AppSkin
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import com.carlos.jellyfinclient.ui.theme.SkinPalette
import kotlinx.coroutines.launch

@Composable
fun TvAccountScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    onLogout: () -> Unit,
    onSwitchProfile: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var checkingUpdate by remember { mutableStateOf(false) }
    val globalUpdate by AppUpdateState.availableUpdate.collectAsState()
    var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var pingStatus by remember { mutableStateOf<String?>(null) }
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
        Text(text = "Cuenta y ajustes", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left card: Profile & Server
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(JellyfinColors.Primary, JellyfinColors.PrimaryDark))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = session.userName.firstOrNull()?.uppercase() ?: "U",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(text = session.userName, style = MaterialTheme.typography.titleLarge)
                        Text(text = session.serverUrl, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (session.fallbackServerUrl.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                scope.launch { repository.swapToFallbackServer() }
                            })
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White)
                        Text("Cambiar a ${session.fallbackServerUrl}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            pingStatus = "Probando conexión..."
                            scope.launch {
                                repository.pingServer(session.serverUrl)
                                    .onSuccess { ms -> pingStatus = "Conexión OK • ${ms} ms" }
                                    .onFailure { err -> pingStatus = "Error: ${err.localizedMessage ?: "sin respuesta"}" }
                            }
                        })
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.SurfaceElevated)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(pingStatus ?: "Probar latencia del servidor", color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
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
                                            updateMessage = if (found == null) "Ya tienes la última versión (v${BuildConfig.VERSION_NAME})" else "Disponible v${found.versionName}. Pulsa de nuevo para instalar."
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

                val savedAccounts by repository.savedAccountsFlow.collectAsState(initial = emptyList())
                val activeSavedAccount = savedAccounts.firstOrNull {
                    it.userId == session.userId && it.serverUrl.equals(session.serverUrl, ignoreCase = true)
                }
                var showVerifyPin by remember { mutableStateOf(false) }
                var showSetPin by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onSwitchProfile)
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.SurfaceElevated)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Cambiar de perfil", color = Color.White, style = MaterialTheme.typography.bodySmall)
                }

                if (activeSavedAccount != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                if (activeSavedAccount.hasPin) showVerifyPin = true
                                else showSetPin = true
                            })
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (activeSavedAccount.hasPin) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (activeSavedAccount.hasPin) JellyfinColors.PrimaryLight else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (activeSavedAccount.hasPin) "PIN del perfil: activo (cambiar/quitar)" else "Configurar PIN del perfil",
                            color = if (activeSavedAccount.hasPin) JellyfinColors.PrimaryLight else Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                if (showVerifyPin && activeSavedAccount != null) {
                    PinEntryDialog(
                        account = activeSavedAccount,
                        title = "Introduce tu PIN actual",
                        onDismiss = { showVerifyPin = false },
                        onPinEntered = { entered ->
                            val ok = PinHasher.verifyPin(entered, activeSavedAccount.pinHash, activeSavedAccount.pinSalt)
                            if (ok) {
                                showVerifyPin = false
                                showSetPin = true
                            }
                            ok
                        },
                    )
                }

                if (showSetPin && activeSavedAccount != null) {
                    SetPinDialog(
                        accountName = activeSavedAccount.userName,
                        hasExistingPin = activeSavedAccount.hasPin,
                        onDismiss = { showSetPin = false },
                        onSavePin = { newPin ->
                            showSetPin = false
                            scope.launch {
                                repository.setAccountPin(activeSavedAccount.userId, activeSavedAccount.serverUrl, newPin)
                            }
                        },
                        onRemovePin = if (activeSavedAccount.hasPin) {
                            {
                                showSetPin = false
                                scope.launch {
                                    repository.setAccountPin(activeSavedAccount.userId, activeSavedAccount.serverUrl, null)
                                }
                            }
                        } else null,
                    )
                }

                var showLogoutConfirm by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { showLogoutConfirm = true })
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.Error.copy(alpha = 0.16f)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = JellyfinColors.Error, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cerrar sesión", color = JellyfinColors.Error, fontWeight = FontWeight.SemiBold)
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
            }

            // Right card: Playback & Subtitles for TV
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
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

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tema / Skin", style = MaterialTheme.typography.titleMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppSkin.entries.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { skin ->
                                    val palette = SkinPalette.forSkin(skin)
                                    val selected = JellyfinColors.activeSkin == skin
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                                scope.launch {
                                                    repository.saveAppSkin(skin.id)
                                                    AppIconManager.applyIconForSkin(context, skin)
                                                }
                                            })
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.background)
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) palette.primary else JellyfinColors.Border,
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(palette.primary),
                                        )
                                        Text(
                                            text = skin.displayName,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tamaño de subtítulos", style = MaterialTheme.typography.titleMedium)
                    val sizes = listOf(0.85f to "S", 1.0f to "M", 1.25f to "L", 1.45f to "XL")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sizes.forEach { (scale, label) ->
                            val selected = kotlin.math.abs(session.subtitleScale - scale) < 0.05f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        scope.launch { repository.saveSubtitleStyle(scale, session.subtitleBackground) }
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated),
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
        }
    }
}
