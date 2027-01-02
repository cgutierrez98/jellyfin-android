package com.carlos.jellyfinclient.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.data.api.SessionInfoDto
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.local.OfflineDownloadState
import com.carlos.jellyfinclient.data.local.OfflineDownloadStatus
import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.data.repository.UserStats
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.ui.components.TvRemoteDialog
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.profiles.PinEntryDialog
import com.carlos.jellyfinclient.ui.profiles.SetPinDialog
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AccountScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    onLogout: () -> Unit,
    onSwitchProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    var statusMsg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pendingUpdate by AppUpdateState.availableUpdate.collectAsState()

    val savedAccounts by repository.savedAccountsFlow.collectAsState(initial = emptyList())
    val activeSavedAccount = savedAccounts.firstOrNull {
        it.userId == session.userId && it.serverUrl.equals(session.serverUrl, ignoreCase = true)
    }
    var showVerifyCurrentPin by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showRemoteDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val offlineManager = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }
    val downloads by offlineManager.downloadsFlow.collectAsState()
    var downloadStatuses by remember { mutableStateOf<Map<String, OfflineDownloadStatus>>(emptyMap()) }
    var downloadsExpanded by remember { mutableStateOf(false) }

    var devices by remember { mutableStateOf<List<SessionInfoDto>>(emptyList()) }
    var devicesExpanded by remember { mutableStateOf(false) }
    var devicesStatus by remember { mutableStateOf<String?>(null) }

    var userStats by remember { mutableStateOf<UserStats?>(null) }
    LaunchedEffect(session.userId) {
        repository.getUserStats().onSuccess { userStats = it }
    }
    val offlineSizeBytes = remember(downloads) {
        downloads.sumOf { File(it.filePath).length() }
    }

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

    val isTailscale = session.serverUrl.contains("://100.") || session.serverUrl.contains(".ts.net", ignoreCase = true)
    val isLan = session.serverUrl.contains("://192.168.") || session.serverUrl.contains("://10.") || session.serverUrl.contains("://172.")
    val networkLabel = when {
        isTailscale -> "Tailscale"
        isLan -> "LAN"
        else -> "Externa"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with quick Settings gear icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "Cuenta", style = MaterialTheme.typography.headlineMedium)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .tvFocusable(shape = CircleShape, onClick = onOpenSettings)
                    .clip(CircleShape)
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Ajustes",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                if (pendingUpdate != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-7).dp, y = 7.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(JellyfinColors.Primary),
                    )
                }
            }
        }

        // Profile hero card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(JellyfinColors.SurfaceElevated, JellyfinColors.Surface),
                    ),
                )
                .border(1.dp, JellyfinColors.Border, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(JellyfinColors.Primary, JellyfinColors.PrimaryDark)),
                        ),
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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(text = session.userName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (activeSavedAccount?.hasPin == true) "Sesión activa • Protegido con PIN" else "Sesión activa",
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success),
                    )
                    Text(
                        text = "$networkLabel • ${session.serverUrl}",
                        style = MaterialTheme.typography.labelSmall.copy(color = JellyfinColors.Muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSwitchProfile,
                    colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.SurfaceElevated),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, JellyfinColors.Border, RoundedCornerShape(10.dp)),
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
                            containerColor = if (activeSavedAccount.hasPin) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.dp,
                                if (activeSavedAccount.hasPin) JellyfinColors.Primary else JellyfinColors.Border,
                                RoundedCornerShape(10.dp),
                            ),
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
            statusMsg?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success))
            }
        }

        // CStream Stats strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatPill("Películas", (userStats?.watchedMovies ?: 0).toString(), Modifier.weight(1f))
            StatPill("Episodios", (userStats?.watchedEpisodes ?: 0).toString(), Modifier.weight(1f))
            StatPill("Favoritos", (userStats?.favorites ?: 0).toString(), Modifier.weight(1f))
            StatPill("Offline", offlineManager.formatSizeBytes(offlineSizeBytes), Modifier.weight(1f))
        }

        // ACTIVIDAD Y CONTROL
        MenuSectionHeader("Actividad y control")
        MenuGroupCard {
            MenuActionRow(
                icon = Icons.Rounded.SettingsRemote,
                title = "Mando a distancia TV",
                subtitle = "Controla pausa, salto, intro y volumen en tu Fire TV",
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = JellyfinColors.Muted,
                    )
                },
                onClick = { showRemoteDialog = true },
            )
            MenuDivider()
            MenuActionRow(
                icon = Icons.Rounded.Devices,
                title = "Dispositivos conectados",
                subtitle = if (devicesExpanded) "Pulsa para ocultar" else "Gestionar sesiones activas en Jellyfin",
                trailing = {
                    Text(
                        text = if (devicesExpanded) "Ocultar" else "Ver",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = JellyfinColors.PrimaryLight,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                },
                onClick = {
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
            )
            AnimatedVisibility(
                visible = devicesExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
            MenuDivider()
            MenuActionRow(
                icon = Icons.Rounded.DownloadDone,
                title = "Descargas offline (${downloads.size})",
                subtitle = if (downloads.isEmpty()) "Sin archivos guardados" else offlineManager.formatSizeBytes(offlineSizeBytes) + " ocupados",
                tint = JellyfinColors.Success,
                backgroundColor = JellyfinColors.Success.copy(alpha = 0.14f),
                trailing = {
                    if (downloads.isNotEmpty()) {
                        Text(
                            text = if (downloadsExpanded) "Ocultar" else "Ver",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = JellyfinColors.PrimaryLight,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                },
                onClick = { if (downloads.isNotEmpty()) downloadsExpanded = !downloadsExpanded },
            )
            AnimatedVisibility(
                visible = downloadsExpanded && downloads.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    downloads.forEach { entry ->
                        val status = downloadStatuses[entry.itemId]
                        val sizeText = offlineManager.formatSizeBytes(File(entry.filePath).length())
                        val dlStatusText = when (status?.state) {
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
                                    val sub = listOfNotNull(entry.subtitle.takeIf { it.isNotBlank() }, dlStatusText).joinToString(" • ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = when (status?.state) {
                                                OfflineDownloadState.DOWNLOADING,
                                                OfflineDownloadState.PENDING -> JellyfinColors.PrimaryLight
                                                OfflineDownloadState.FAILED -> JellyfinColors.Error
                                                else -> JellyfinColors.Muted
                                            },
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
        }

        // CUENTAS GUARDADAS (only when multiple)
        if (savedAccounts.size > 1) {
            MenuSectionHeader("Cuentas guardadas (${savedAccounts.size})")
            MenuGroupCard {
                savedAccounts.forEachIndexed { idx, acc ->
                    val isCurrent = acc.userId == session.userId && acc.serverUrl.equals(session.serverUrl, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isCurrent) { onSwitchProfile() }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    if (idx < savedAccounts.lastIndex) MenuDivider()
                }
            }
        }

        // APLICACIÓN
        MenuSectionHeader("Aplicación")
        MenuGroupCard {
            MenuActionRow(
                icon = Icons.Rounded.Settings,
                title = "Ajustes",
                subtitle = if (pendingUpdate != null) {
                    "Actualización v${pendingUpdate?.versionName} disponible • Apariencia, reproductor y red"
                } else {
                    "Apariencia, reproductor, descargas, red y sistema"
                },
                badgeVisible = pendingUpdate != null,
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = JellyfinColors.Muted,
                    )
                },
                onClick = onOpenSettings,
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Logout button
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

        Spacer(modifier = Modifier.height(72.dp))
    }

    if (showRemoteDialog) {
        TvRemoteDialog(repository = repository, onDismiss = { showRemoteDialog = false })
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

    if (showLogoutConfirm) {
        AlertDialog(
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
                TextButton(onClick = {
                    showLogoutConfirm = false
                    onLogout()
                }) {
                    Text("Cerrar sesión", color = JellyfinColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancelar", color = JellyfinColors.Muted)
                }
            },
        )
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(JellyfinColors.Surface)
            .border(1.dp, JellyfinColors.Border, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp, horizontal = 6.dp),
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
