package com.carlos.jellyfinclient.ui.profiles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.carlos.jellyfinclient.data.local.PinHasher
import com.carlos.jellyfinclient.data.local.SavedAccount
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val avatarGradients = listOf(
    listOf(Color(0xFFE50914), Color(0xFF9B0610)), // Crimson
    listOf(Color(0xFF0063E5), Color(0xFF003B8E)), // Ocean Blue
    listOf(Color(0xFF00A878), Color(0xFF006B4D)), // Emerald
    listOf(Color(0xFF8B5CF6), Color(0xFF5B21B6)), // Violet
    listOf(Color(0xFFF59E0B), Color(0xFFB45309)), // Amber
    listOf(Color(0xFFEC4899), Color(0xFF9D174D)), // Magenta
)

private fun gradientFor(account: SavedAccount): List<Color> {
    val idx = ((account.avatarColorIndex % avatarGradients.size) + avatarGradients.size) % avatarGradients.size
    return avatarGradients[idx]
}

private enum class PendingPinAction {
    UNLOCK_LOGIN,
    UNLOCK_MANAGE,
    UNLOCK_CHANGE_PIN,
    UNLOCK_REMOVE_PIN,
    UNLOCK_DELETE,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilePickerScreen(
    accounts: List<SavedAccount>,
    isTv: Boolean = false,
    onSelectAccount: (SavedAccount) -> Unit,
    onAddProfile: () -> Unit,
    onSetPin: (SavedAccount, String?) -> Unit,
    onSetAvatarColor: (SavedAccount, Int) -> Unit = { _, _ -> },
    onMoveProfile: (SavedAccount, Int) -> Unit = { _, _ -> },
    onDeleteProfile: (SavedAccount) -> Unit,
) {
    var manageMode by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<Pair<SavedAccount, PendingPinAction>?>(null) }
    var manageTarget by remember { mutableStateOf<SavedAccount?>(null) }
    var setPinTarget by remember { mutableStateOf<SavedAccount?>(null) }
    val showServerSubtitle = remember(accounts) {
        accounts.map { it.serverUrl.lowercase() }.distinct().size > 1
    }

    val tileSize = if (isTv) 128.dp else 112.dp
    val corner = if (isTv) 22.dp else 20.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(JellyfinColors.Primary.copy(alpha = 0.2f), JellyfinColors.Background),
                    radius = 1000f,
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isTv) 48.dp else 24.dp, vertical = if (isTv) 36.dp else 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // CStream emblem
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTv) 42.dp else 36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(JellyfinColors.Primary, JellyfinColors.PrimaryDark))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "C",
                        color = Color.White,
                        fontSize = if (isTv) 24.sp else 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Text(
                    text = "CStream",
                    color = JellyfinColors.OnBackground,
                    fontSize = if (isTv) 24.sp else 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                )
            }

            Spacer(modifier = Modifier.height(if (isTv) 28.dp else 32.dp))

            Text(
                text = if (manageMode) "Gestionar perfiles" else "¿Quién está viendo?",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (isTv) 32.sp else 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (manageMode) {
                    "Toca un perfil para configurar su PIN o eliminarlo"
                } else {
                    "Elige tu perfil para continuar"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (isTv) 15.sp else 13.sp),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(if (isTv) 40.dp else 36.dp))

            FlowRow(
                modifier = Modifier.widthIn(max = if (isTv) 820.dp else 440.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 28.dp else 20.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 28.dp else 22.dp),
            ) {
                accounts.forEach { account ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(tileSize),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(tileSize)
                                .tvFocusable(
                                    shape = RoundedCornerShape(corner),
                                    onClick = {
                                        if (manageMode) {
                                            if (account.hasPin) {
                                                pinTarget = account to PendingPinAction.UNLOCK_MANAGE
                                            } else {
                                                manageTarget = account
                                            }
                                        } else {
                                            if (account.hasPin) {
                                                pinTarget = account to PendingPinAction.UNLOCK_LOGIN
                                            } else {
                                                onSelectAccount(account)
                                            }
                                        }
                                    },
                                ),
                        ) {
                            ProfileAvatarTile(
                                account = account,
                                size = tileSize,
                                cornerRadius = corner,
                            )

                            if (manageMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(corner))
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(corner)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Editar perfil",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            } else if (account.hasPin) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Protegido con PIN",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = account.userName.ifBlank { "Usuario" },
                            color = JellyfinColors.OnBackground,
                            fontSize = if (isTv) 16.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        if (showServerSubtitle) {
                            Text(
                                text = account.serverUrl.removePrefix("http://").removePrefix("https://"),
                                color = JellyfinColors.Muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                // Add profile tile
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(tileSize),
                ) {
                    Box(
                        modifier = Modifier
                            .size(tileSize)
                            .tvFocusable(
                                shape = RoundedCornerShape(corner),
                                onClick = onAddProfile,
                            )
                            .clip(RoundedCornerShape(corner))
                            .background(JellyfinColors.Surface.copy(alpha = 0.8f))
                            .border(1.5.dp, JellyfinColors.BorderStrong, RoundedCornerShape(corner)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Añadir perfil",
                            tint = JellyfinColors.OnSurfaceSecondary,
                            modifier = Modifier.size(if (isTv) 48.dp else 40.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Añadir perfil",
                        color = JellyfinColors.Muted,
                        fontSize = if (isTv) 15.sp else 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isTv) 44.dp else 40.dp))

            // Manage profiles toggle pill
            Row(
                modifier = Modifier
                    .tvFocusable(
                        shape = RoundedCornerShape(50),
                        onClick = { manageMode = !manageMode },
                    )
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (manageMode) JellyfinColors.Primary else JellyfinColors.SurfaceElevated
                    )
                    .border(
                        1.dp,
                        if (manageMode) JellyfinColors.PrimaryLight else JellyfinColors.BorderStrong,
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (manageMode) "Listo" else "Gestionar perfiles",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    // PIN verification dialog
    pinTarget?.let { (account, action) ->
        PinEntryDialog(
            account = account,
            title = when (action) {
                PendingPinAction.UNLOCK_LOGIN -> "Introduce el PIN"
                PendingPinAction.UNLOCK_MANAGE -> "PIN para gestionar"
                PendingPinAction.UNLOCK_CHANGE_PIN -> "PIN actual"
                PendingPinAction.UNLOCK_REMOVE_PIN -> "Confirma tu PIN para quitarlo"
                PendingPinAction.UNLOCK_DELETE -> "Confirma tu PIN para eliminar"
            },
            allowBiometric = !isTv && action == PendingPinAction.UNLOCK_LOGIN,
            onBiometricSuccess = {
                pinTarget = null
                onSelectAccount(account)
            },
            onDismiss = { pinTarget = null },
            onPinEntered = { entered ->
                val ok = PinHasher.verifyPin(entered, account.pinHash, account.pinSalt)
                if (ok) {
                    pinTarget = null
                    when (action) {
                        PendingPinAction.UNLOCK_LOGIN -> onSelectAccount(account)
                        PendingPinAction.UNLOCK_MANAGE -> manageTarget = account
                        PendingPinAction.UNLOCK_CHANGE_PIN -> setPinTarget = account
                        PendingPinAction.UNLOCK_REMOVE_PIN -> onSetPin(account, null)
                        PendingPinAction.UNLOCK_DELETE -> onDeleteProfile(account)
                    }
                }
                ok
            },
        )
    }

    // Manage profile dialog
    manageTarget?.let { account ->
        val latestAccount = accounts.firstOrNull {
            it.userId == account.userId && it.serverUrl.equals(account.serverUrl, ignoreCase = true)
        } ?: account
        Dialog(onDismissRequest = { manageTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(22.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileAvatarTile(account = latestAccount, size = 68.dp, cornerRadius = 16.dp)
                Text(
                    text = latestAccount.userName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (latestAccount.hasPin) "Protegido con PIN" else "Sin PIN de acceso",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (latestAccount.hasPin) JellyfinColors.Success else JellyfinColors.Muted
                    ),
                )
                // Color avatar picker
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    avatarGradients.forEachIndexed { idx, colors ->
                        val selected = ((latestAccount.avatarColorIndex % avatarGradients.size) + avatarGradients.size) % avatarGradients.size == idx
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(colors))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape,
                                )
                                .clickable { onSetAvatarColor(latestAccount, idx) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))

                if (accounts.size > 1) {
                    val idx = accounts.indexOfFirst {
                        it.userId == latestAccount.userId && it.serverUrl.equals(latestAccount.serverUrl, ignoreCase = true)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                    if (idx > 0) onMoveProfile(latestAccount, -1)
                                })
                                .clip(RoundedCornerShape(10.dp))
                                .background(JellyfinColors.SurfaceElevated),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = if (idx > 0) Color.White else JellyfinColors.Muted, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Subir", color = if (idx > 0) Color.White else JellyfinColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                    if (idx >= 0 && idx < accounts.size - 1) onMoveProfile(latestAccount, 1)
                                })
                                .clip(RoundedCornerShape(10.dp))
                                .background(JellyfinColors.SurfaceElevated),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = if (idx >= 0 && idx < accounts.size - 1) Color.White else JellyfinColors.Muted, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bajar", color = if (idx >= 0 && idx < accounts.size - 1) Color.White else JellyfinColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                DialogActionRow(
                    icon = Icons.Rounded.Pin,
                    label = if (latestAccount.hasPin) "Cambiar PIN" else "Configurar PIN",
                    tint = JellyfinColors.PrimaryLight,
                    onClick = {
                        manageTarget = null
                        setPinTarget = latestAccount
                    },
                )

                if (latestAccount.hasPin) {
                    DialogActionRow(
                        icon = Icons.Rounded.LockOpen,
                        label = "Quitar PIN",
                        tint = Color.White,
                        onClick = {
                            manageTarget = null
                            onSetPin(latestAccount, null)
                        },
                    )
                }

                DialogActionRow(
                    icon = Icons.Rounded.Delete,
                    label = "Eliminar perfil",
                    tint = JellyfinColors.Error,
                    bgColor = JellyfinColors.Error.copy(alpha = 0.14f),
                    onClick = {
                        manageTarget = null
                        onDeleteProfile(latestAccount)
                    },
                )

                TextButton(onClick = { manageTarget = null }) {
                    Text("Cerrar", color = JellyfinColors.Muted)
                }
            }
        }
    }

    // Set/Change PIN dialog
    setPinTarget?.let { account ->
        SetPinDialog(
            accountName = account.userName,
            hasExistingPin = account.hasPin,
            onDismiss = { setPinTarget = null },
            onSavePin = { newPin ->
                setPinTarget = null
                onSetPin(account, newPin)
            },
            onRemovePin = if (account.hasPin) {
                {
                    setPinTarget = null
                    onSetPin(account, null)
                }
            } else null,
        )
    }
}

@Composable
private fun DialogActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    bgColor: Color = JellyfinColors.SurfaceElevated,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .tvFocusable(shape = RoundedCornerShape(12.dp), onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, color = tint, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun ProfileAvatarTile(
    account: SavedAccount,
    size: Dp,
    cornerRadius: Dp = 18.dp,
) {
    val context = LocalContext.current
    val colors = gradientFor(account)
    val avatarUrl = remember(account.serverUrl, account.userId) {
        "${account.serverUrl.trimEnd('/')}/Users/${account.userId}/Images/Primary?fillHeight=240&fillWidth=240&quality=90"
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(colors))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = account.userName.firstOrNull()?.uppercase() ?: "U",
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.ExtraBold,
        )
        if (account.serverUrl.isNotBlank() && account.userId.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = account.userName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun PinEntryDialog(
    account: SavedAccount,
    title: String = "Introduce el PIN",
    subtitle: String? = null,
    allowBiometric: Boolean = false,
    onBiometricSuccess: () -> Unit = {},
    onDismiss: () -> Unit,
    onPinEntered: (String) -> Boolean,
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context, allowBiometric) {
        allowBiometric && canUseBiometrics(context) && context.findFragmentActivity() != null
    }
    var digits by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun triggerError(message: String) {
        errorMsg = message
        digits = ""
        scope.launch {
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 360
                    (-18f) at 60
                    18f at 120
                    (-12f) at 180
                    12f at 240
                    (-6f) at 300
                    0f at 360
                },
            )
        }
    }

    LaunchedEffect(digits) {
        if (digits.length == 4) {
            delay(80)
            val ok = onPinEntered(digits)
            if (!ok) {
                triggerError("PIN incorrecto")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.76f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(24.dp))
                    .pointerInput(Unit) { detectTapGestures { /* consume background tap */ } }
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProfileAvatarTile(account = account, size = 56.dp, cornerRadius = 14.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = account.userName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnSurfaceSecondary),
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 4 PIN dots
                Row(
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    repeat(4) { idx ->
                        val filled = idx < digits.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        errorMsg != null -> JellyfinColors.Error.copy(alpha = 0.35f)
                                        filled -> JellyfinColors.Primary
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    color = when {
                                        errorMsg != null -> JellyfinColors.Error
                                        filled -> JellyfinColors.PrimaryLight
                                        else -> JellyfinColors.BorderStrong
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMsg ?: " ",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = JellyfinColors.Error,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )

                Spacer(modifier = Modifier.height(14.dp))

                PinKeypad(
                    onDigit = { d ->
                        if (digits.length < 4) {
                            errorMsg = null
                            digits += d
                        }
                    },
                    onBackspace = {
                        if (digits.isNotEmpty()) {
                            digits = digits.dropLast(1)
                        }
                    },
                    onCancel = onDismiss,
                )

                if (biometricAvailable) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JellyfinColors.PrimarySoft)
                            .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                val activity = context.findFragmentActivity() ?: return@clickable
                                showBiometricPrompt(
                                    activity = activity,
                                    title = "Desbloquear ${account.userName}",
                                    subtitle = "Usa tu huella o rostro para entrar",
                                    onSuccess = onBiometricSuccess,
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = JellyfinColors.PrimaryLight,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Usar huella",
                            color = JellyfinColors.PrimaryLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SetPinDialog(
    accountName: String,
    hasExistingPin: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit,
    onRemovePin: (() -> Unit)? = null,
) {
    var step by remember { mutableIntStateOf(0) } // 0 = enter new, 1 = confirm
    var firstPin by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(digits, step) {
        if (digits.length == 4) {
            delay(100)
            if (step == 0) {
                firstPin = digits
                digits = ""
                step = 1
                errorMsg = null
            } else {
                if (digits == firstPin) {
                    onSavePin(digits)
                } else {
                    errorMsg = "Los PIN no coinciden. Inténtalo de nuevo."
                    firstPin = ""
                    digits = ""
                    step = 0
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.76f))
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 340.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(JellyfinColors.Surface)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(24.dp))
                    .pointerInput(Unit) { detectTapGestures { /* consume background tap */ } }
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(JellyfinColors.PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = JellyfinColors.PrimaryLight,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (step == 0) {
                        if (hasExistingPin) "Nuevo PIN" else "Crear PIN"
                    } else {
                        "Repite el PIN"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Perfil: $accountName",
                    style = MaterialTheme.typography.bodySmall,
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < digits.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) JellyfinColors.Primary else Color.Transparent)
                                .border(
                                    width = 2.dp,
                                    color = if (filled) JellyfinColors.PrimaryLight else JellyfinColors.BorderStrong,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = errorMsg ?: "Elige 4 dígitos",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (errorMsg != null) JellyfinColors.Error else JellyfinColors.Muted,
                    ),
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(14.dp))

                PinKeypad(
                    onDigit = { d ->
                        if (digits.length < 4) {
                            errorMsg = null
                            digits += d
                        }
                    },
                    onBackspace = {
                        if (digits.isNotEmpty()) digits = digits.dropLast(1)
                    },
                    onCancel = onDismiss,
                )

                if (onRemovePin != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRemovePin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JellyfinColors.Error.copy(alpha = 0.16f),
                            contentColor = JellyfinColors.Error,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quitar PIN actual", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onCancel: () -> Unit,
) {
    val firstKeyFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstKeyFocus.requestFocus() }
    }

    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { d ->
                    KeyButton(
                        label = d,
                        modifier = if (d == "1") Modifier.focusRequester(firstKeyFocus) else Modifier,
                        onClick = { onDigit(d) },
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .tvFocusable(shape = CircleShape, onClick = onCancel)
                    .clip(CircleShape)
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Salir",
                    color = JellyfinColors.Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            KeyButton(label = "0", onClick = { onDigit("0") })
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .tvFocusable(shape = CircleShape, onClick = onBackspace)
                    .clip(CircleShape)
                    .background(JellyfinColors.SurfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                    contentDescription = "Borrar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(64.dp)
            .tvFocusable(shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(JellyfinColors.SurfaceElevated)
            .border(1.dp, JellyfinColors.Border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
