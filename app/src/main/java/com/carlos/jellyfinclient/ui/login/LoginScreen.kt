package com.carlos.jellyfinclient.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.jellyfinclient.data.api.DiscoveredServer
import com.carlos.jellyfinclient.data.api.ServerDiscovery
import com.carlos.jellyfinclient.data.api.toUserFriendlyMessage
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    repository: JellyfinRepository,
    onLoginSuccess: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var discoveredServers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var scanDoneOnce by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun scanLocal() {
        if (scanning) return
        scanning = true
        scope.launch {
            val found = ServerDiscovery.discoverLocalServers()
            discoveredServers = found
            if (serverUrl.isBlank() && found.size == 1) {
                serverUrl = found.first().address
            }
            scanning = false
            scanDoneOnce = true
        }
    }

    LaunchedEffect(Unit) { scanLocal() }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = JellyfinColors.Background.copy(alpha = 0.7f),
        unfocusedContainerColor = JellyfinColors.Background.copy(alpha = 0.5f),
        focusedBorderColor = JellyfinColors.Primary,
        unfocusedBorderColor = JellyfinColors.Border,
        focusedTextColor = JellyfinColors.OnBackground,
        unfocusedTextColor = JellyfinColors.OnBackground,
        focusedLabelColor = JellyfinColors.PrimaryLight,
        unfocusedLabelColor = JellyfinColors.Muted,
        cursorColor = JellyfinColors.Primary,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(JellyfinColors.Primary.copy(alpha = 0.22f), JellyfinColors.Background),
                    radius = 900f,
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(JellyfinColors.Primary, JellyfinColors.PrimaryDark)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "C",
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Conecta tu Jellyfin",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Buscamos tu servidor en la red local o introdúcelo a mano",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))

            // Local server auto-discovery card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Surface.copy(alpha = 0.86f))
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        if (scanning) {
                            CircularProgressIndicator(
                                color = JellyfinColors.PrimaryLight,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Radar,
                                contentDescription = null,
                                tint = JellyfinColors.PrimaryLight,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = if (scanning) "Buscando en red local..." else "Servidores en red local",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = JellyfinColors.OnBackground,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = { scanLocal() })
                            .clip(RoundedCornerShape(8.dp))
                            .background(JellyfinColors.PrimarySoft)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (scanning) "..." else "Reescanear",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = JellyfinColors.PrimaryLight,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = discoveredServers.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        discoveredServers.forEach { server ->
                            val selected = serverUrl == server.address
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = {
                                        serverUrl = server.address
                                    })
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (selected) JellyfinColors.Primary else JellyfinColors.Border,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = if (selected) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = server.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = server.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!scanning && scanDoneOnce && discoveredServers.isEmpty()) {
                    Text(
                        text = "No se detectaron servidores en esta Wi-Fi. Puedes escribir la URL manualmente abajo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(JellyfinColors.Surface.copy(alpha = 0.92f))
                    .border(1.dp, JellyfinColors.Border, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Servidor") },
                    placeholder = { Text("http://192.168.1.50:8096", color = JellyfinColors.Muted.copy(alpha = 0.6f)) },
                    leadingIcon = { Icon(Icons.Rounded.Dns, contentDescription = null, tint = JellyfinColors.PrimaryLight) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Usuario") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = JellyfinColors.PrimaryLight) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = JellyfinColors.PrimaryLight) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.Error),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        errorMessage = null
                        loading = true
                        scope.launch {
                            val result = repository.login(serverUrl, username, password)
                            loading = false
                            result.onSuccess { onLoginSuccess() }
                                .onFailure { err ->
                                    errorMessage = err.toUserFriendlyMessage("No se pudo conectar al servidor")
                                }
                        }
                    },
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = JellyfinColors.Primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text("Iniciar sesión", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (onCancel != null) {
                    androidx.compose.material3.TextButton(
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Volver a perfiles", color = JellyfinColors.Muted)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Soporta HTTP local, Tailscale y HTTPS",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}
