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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.profiles.PinEntryDialog
import com.carlos.jellyfinclient.ui.profiles.SetPinDialog
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun TvAccountScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    onLogout: () -> Unit,
    onSwitchProfile: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var pingStatus by remember { mutableStateOf<String?>(null) }
    val savedAccounts by repository.savedAccountsFlow.collectAsState(initial = emptyList())
    val activeSavedAccount = savedAccounts.firstOrNull {
        it.userId == session.userId && it.serverUrl.equals(session.serverUrl, ignoreCase = true)
    }
    var showVerifyPin by remember { mutableStateOf(false) }
    var showSetPin by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 36.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Cuenta", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text(
                text = "Perfil activo, seguridad y servidor conectado",
                style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Muted),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Left card: Profile & Security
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
                            .size(58.dp)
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
                        Text(
                            text = if (activeSavedAccount?.hasPin == true) "Sesión activa • Protegido con PIN" else "Sesión activa",
                            style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Success),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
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
                            .height(44.dp)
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
            }

            // Right card: Server & Connection
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "SERVIDOR Y CONEXIÓN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = JellyfinColors.Muted,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    ),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Servidor activo", style = MaterialTheme.typography.labelMedium.copy(color = JellyfinColors.Muted))
                    Text(session.serverUrl, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ID de dispositivo", style = MaterialTheme.typography.labelMedium.copy(color = JellyfinColors.Muted))
                    Text(session.deviceId, color = JellyfinColors.OnSurfaceSecondary, style = MaterialTheme.typography.bodySmall)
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
                        .height(44.dp)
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
            }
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
