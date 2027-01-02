package com.carlos.jellyfinclient.ui.tv

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.offset
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.carlos.jellyfinclient.AppContainer
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.local.SavedAccount
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.login.LoginScreen
import com.carlos.jellyfinclient.ui.player.PlayerScreen
import com.carlos.jellyfinclient.ui.profiles.ProfilePickerScreen
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.launch

private data class TvRailItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val tvRailItems = listOf(
    TvRailItem("home", "Inicio", Icons.Rounded.Home),
    TvRailItem("libraries", "Bibliotecas", Icons.Rounded.VideoLibrary),
    TvRailItem("search", "Buscar", Icons.Rounded.Search),
    TvRailItem("account", "Cuenta", Icons.Rounded.Person),
    TvRailItem("settings", "Ajustes", Icons.Rounded.Settings),
)

private data class TvBootState(
    val loaded: Boolean = false,
    val session: JellyfinSession? = null,
    val savedAccounts: List<SavedAccount> = emptyList(),
)

@Composable
fun TvNavHost(container: AppContainer) {
    LaunchedEffect(Unit) {
        container.repository.ensureActiveSessionSaved()
    }

    val bootState by remember(container.repository) {
        combine(
            container.repository.sessionFlow,
            container.repository.savedAccountsFlow,
        ) { session, accounts ->
            TvBootState(loaded = true, session = session, savedAccounts = accounts)
        }
    }.collectAsState(initial = TvBootState())

    val scope = rememberCoroutineScope()
    var profileSelected by remember { mutableStateOf(false) }
    var addingProfile by remember { mutableStateOf(false) }

    val savedAccounts = bootState.savedAccounts
    val activeSession = bootState.session

    val screenKey = when {
        !bootState.loaded -> "loading"
        addingProfile -> "add_profile"
        savedAccounts.isNotEmpty() && !profileSelected -> "profiles"
        activeSession != null -> "app"
        else -> "login"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
    ) {
        AnimatedContent(
            targetState = screenKey,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "tvSession",
        ) { target ->
            when (target) {
                "loading" -> Box(
                    modifier = Modifier.fillMaxSize().background(JellyfinColors.Background),
                )
                "add_profile" -> LoginScreen(
                    repository = container.repository,
                    onLoginSuccess = {
                        addingProfile = false
                        profileSelected = true
                    },
                    onCancel = if (savedAccounts.isNotEmpty()) {
                        { addingProfile = false }
                    } else null,
                )
                "profiles" -> ProfilePickerScreen(
                    accounts = savedAccounts,
                    isTv = true,
                    onSelectAccount = { acc ->
                        scope.launch {
                            container.repository.switchToSavedAccount(acc)
                            profileSelected = true
                        }
                    },
                    onAddProfile = { addingProfile = true },
                    onSetPin = { acc, pin ->
                        scope.launch { container.repository.setAccountPin(acc.userId, acc.serverUrl, pin) }
                    },
                    onSetAvatarColor = { acc, colorIdx ->
                        scope.launch { container.repository.setAccountAvatarColor(acc.userId, acc.serverUrl, colorIdx) }
                    },
                    onMoveProfile = { acc, delta ->
                        scope.launch { container.repository.moveSavedAccount(acc, delta) }
                    },
                    onDeleteProfile = { acc ->
                        scope.launch {
                            container.repository.removeSavedAccount(acc)
                            if (activeSession != null &&
                                activeSession.userId == acc.userId &&
                                activeSession.serverUrl.equals(acc.serverUrl, ignoreCase = true)
                            ) {
                                container.repository.logout()
                            }
                        }
                    },
                )
                "login" -> LoginScreen(
                    repository = container.repository,
                    onLoginSuccess = { profileSelected = true },
                )
                "app" -> {
                    if (activeSession != null) {
                        TvAuthenticatedApp(
                            container = container,
                            activeSession = activeSession,
                            onSwitchProfile = { profileSelected = false },
                            onAfterLogout = { profileSelected = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvAuthenticatedApp(
    container: AppContainer,
    activeSession: JellyfinSession,
    onSwitchProfile: () -> Unit,
    onAfterLogout: () -> Unit,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isPlayer = currentRoute?.startsWith("player/") == true
    val showRail = !isPlayer
    val pendingUpdate by AppUpdateState.availableUpdate.collectAsState()

    val context = androidx.compose.ui.platform.LocalContext.current
    val remoteClient = remember(context) {
        com.carlos.jellyfinclient.data.remote.RemoteSessionClient(context) {
            container.repository.reportCapabilities()
        }
    }
    DisposableEffect(activeSession.serverUrl, activeSession.accessToken, activeSession.deviceId) {
        remoteClient.start(activeSession)
        onDispose { remoteClient.stop() }
    }
    LaunchedEffect(Unit) {
        com.carlos.jellyfinclient.data.remote.RemoteControlBus.playRequests.collect { req ->
            navController.navigate("player/${req.itemId}?startMs=${req.startMs}")
        }
    }

    LaunchedEffect(Unit) {
        AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME).onSuccess { found ->
            AppUpdateState.availableUpdate.value = found
        }
        container.repository.selectFastestServer()
    }

    var showWhatsNew by remember(context) {
        mutableStateOf(com.carlos.jellyfinclient.ui.components.WhatsNewStore.shouldShow(context))
    }
    if (showWhatsNew) {
        com.carlos.jellyfinclient.ui.components.WhatsNewDialog(
            onDismiss = {
                com.carlos.jellyfinclient.ui.components.WhatsNewStore.markSeen(context)
                showWhatsNew = false
            },
        )
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
    ) {
        if (showRail) {
            Column(
                modifier = Modifier
                    .width(84.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF0A0A0A))
                    .border(width = 1.dp, color = JellyfinColors.Border)
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "C",
                    color = JellyfinColors.Primary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(16.dp))
                tvRailItems.forEach { item ->
                    val selected = currentRoute == item.route ||
                        (item.route == "libraries" && currentRoute?.startsWith("library/") == true)
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .tvFocusable(
                                shape = RoundedCornerShape(14.dp),
                                onClick = {
                                    if (currentRoute != item.route) {
                                        navController.navigate(item.route) {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) JellyfinColors.PrimarySoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) JellyfinColors.PrimaryLight else JellyfinColors.Muted,
                            modifier = Modifier.size(26.dp),
                        )
                        if (item.route == "settings" && pendingUpdate != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-8).dp, y = 8.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(JellyfinColors.Primary),
                            )
                        }
                    }
                }
            }
        }

        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.weight(1f).fillMaxHeight(),
            enterTransition = { fadeIn(tween(200)) },
            exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(200)) },
            popExitTransition = { fadeOut(tween(150)) },
        ) {
            composable("home") {
                TvHomeScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                    onPlayItem = { id, startMs -> navController.navigate("player/$id?startMs=$startMs") },
                )
            }
            composable("libraries") {
                TvLibrariesScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    onOpenLibrary = { id, title ->
                        navController.navigate("library/$id?title=${Uri.encode(title)}")
                    },
                )
            }
            composable(
                route = "library/{libraryId}?title={title}",
                arguments = listOf(
                    navArgument("libraryId") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "Biblioteca" },
                ),
            ) { entry ->
                TvLibraryItemsScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    libraryId = entry.arguments?.getString("libraryId").orEmpty(),
                    title = entry.arguments?.getString("title").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("search") {
                TvSearchScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("account") {
                TvAccountScreen(
                    repository = container.repository,
                    session = activeSession,
                    onLogout = {
                        scope.launch {
                            container.repository.logout()
                            onAfterLogout()
                        }
                    },
                    onSwitchProfile = onSwitchProfile,
                )
            }
            composable("settings") {
                TvSettingsScreen(
                    repository = container.repository,
                    session = activeSession,
                )
            }
            composable(
                route = "detail/{itemId}",
                arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
            ) { entry ->
                TvDetailScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    itemId = entry.arguments?.getString("itemId").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onPlayItem = { id, startMs -> navController.navigate("player/$id?startMs=$startMs") },
                )
            }
            composable(
                route = "player/{itemId}?startMs={startMs}",
                arguments = listOf(
                    navArgument("itemId") { type = NavType.StringType },
                    navArgument("startMs") { type = NavType.LongType; defaultValue = 0L },
                ),
            ) { entry ->
                PlayerScreen(
                    repository = container.repository,
                    session = activeSession,
                    itemId = entry.arguments?.getString("itemId").orEmpty(),
                    startPositionMs = entry.arguments?.getLong("startMs") ?: 0L,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
