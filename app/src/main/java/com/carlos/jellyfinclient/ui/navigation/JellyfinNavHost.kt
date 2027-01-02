package com.carlos.jellyfinclient.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.carlos.jellyfinclient.BuildConfig
import com.carlos.jellyfinclient.data.update.AppUpdateState
import com.carlos.jellyfinclient.data.update.AppUpdater
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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
import com.carlos.jellyfinclient.ui.account.AccountScreen
import com.carlos.jellyfinclient.ui.account.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.carlos.jellyfinclient.ui.detail.DetailScreen
import com.carlos.jellyfinclient.ui.downloads.DownloadsScreen
import com.carlos.jellyfinclient.ui.home.HomeScreen
import com.carlos.jellyfinclient.ui.libraries.LibrariesScreen
import com.carlos.jellyfinclient.ui.libraries.LibraryItemsScreen
import com.carlos.jellyfinclient.ui.login.LoginScreen
import com.carlos.jellyfinclient.PipState
import com.carlos.jellyfinclient.ui.person.PersonItemsScreen
import com.carlos.jellyfinclient.ui.player.PlayerScreen
import com.carlos.jellyfinclient.ui.profiles.ProfilePickerScreen
import com.carlos.jellyfinclient.ui.search.SearchScreen
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab("home", "Inicio", Icons.Rounded.Home),
    BottomTab("libraries", "Bibliotecas", Icons.Rounded.VideoLibrary),
    BottomTab("downloads", "Descargas", Icons.Rounded.DownloadDone),
    BottomTab("search", "Buscar", Icons.Rounded.Search),
    BottomTab("account", "Cuenta", Icons.Rounded.Person),
)

sealed interface SessionUiState {
    data object Loading : SessionUiState
    data object LoggedOut : SessionUiState
    data class LoggedIn(val session: JellyfinSession) : SessionUiState
}

private data class BootState(
    val loaded: Boolean = false,
    val session: JellyfinSession? = null,
    val savedAccounts: List<SavedAccount> = emptyList(),
)

@Composable
fun JellyfinNavHost(container: AppContainer) {
    LaunchedEffect(Unit) {
        container.repository.ensureActiveSessionSaved()
    }

    val bootState by remember(container.repository) {
        combine(
            container.repository.sessionFlow,
            container.repository.savedAccountsFlow,
        ) { session, accounts ->
            BootState(loaded = true, session = session, savedAccounts = accounts)
        }
    }.collectAsState(initial = BootState())

    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }
    var profileSelected by remember { mutableStateOf(false) }
    var addingProfile by remember { mutableStateOf(false) }

    val savedAccounts = bootState.savedAccounts
    val activeSession = bootState.session

    val widgetResumeTarget by PipState.pendingResumeTarget.collectAsState()
    LaunchedEffect(widgetResumeTarget, bootState) {
        if (widgetResumeTarget != null && bootState.loaded && activeSession != null) {
            val matching = savedAccounts.firstOrNull {
                it.userId == activeSession.userId && it.serverUrl.equals(activeSession.serverUrl, ignoreCase = true)
            }
            if (matching?.hasPin != true) {
                profileSelected = true
            }
        }
    }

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
            transitionSpec = {
                fadeIn(tween(280)) togetherWith fadeOut(tween(220))
            },
            label = "sessionTransition",
        ) { target ->
            when (target) {
                "loading" -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(JellyfinColors.Background),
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
                    isTv = false,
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
                        AuthenticatedApp(
                            container = container,
                            activeSession = activeSession,
                            onSwitchProfile = { profileSelected = false },
                            onAfterLogout = { profileSelected = false },
                        )
                    }
                }
            }
        }

        // Subtle Netflix-style cold-start splash intro
        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(tween(0)),
            exit = fadeOut(tween(320)),
        ) {
            StartupSplash(onFinished = { showSplash = false })
        }
    }
}

@Composable
private fun StartupSplash(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.76f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            alpha.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        }
        scale.animateTo(1.08f, animationSpec = tween(520, easing = FastOutSlowInEasing))
        delay(120)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JellyfinColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "C",
            color = JellyfinColors.Primary,
            fontSize = 84.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-2).sp,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
        )
    }
}

@Composable
private fun AuthenticatedApp(
    container: AppContainer,
    activeSession: com.carlos.jellyfinclient.data.local.JellyfinSession,
    onSwitchProfile: () -> Unit,
    onAfterLogout: () -> Unit,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }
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

    val widgetResumeTarget by PipState.pendingResumeTarget.collectAsState()
    LaunchedEffect(widgetResumeTarget) {
        val target = widgetResumeTarget ?: return@LaunchedEffect
        PipState.clearPendingResumeTarget()
        navController.navigate("player/${target.first}?startMs=${target.second}")
    }

    Scaffold(
        containerColor = JellyfinColors.Background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
            ) {
                Column {
                    HorizontalDivider(color = JellyfinColors.Border, thickness = 0.75.dp)
                    NavigationBar(
                        containerColor = JellyfinColors.Background.copy(alpha = 0.96f),
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(tab.route) {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Box {
                                        Icon(tab.icon, contentDescription = tab.label)
                                        if (tab.route == "account" && pendingUpdate != null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 3.dp, y = (-2).dp)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(JellyfinColors.Primary),
                                            )
                                        }
                                    }
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = JellyfinColors.PrimaryLight,
                                    selectedTextColor = JellyfinColors.PrimaryLight,
                                    indicatorColor = JellyfinColors.PrimarySoft,
                                    unselectedIconColor = JellyfinColors.Muted,
                                    unselectedTextColor = JellyfinColors.Muted,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val isPlayer = currentRoute?.startsWith("player/") == true
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = if (isPlayer) Modifier.fillMaxSize() else Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) },
        ) {
            composable("home") {
                HomeScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                    onPlayItem = { id, startMs -> navController.navigate("player/$id?startMs=$startMs") },
                )
            }
            composable("libraries") {
                LibrariesScreen(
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
                enterTransition = { slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(240)) { it / 6 } + fadeOut(tween(200)) },
            ) { entry ->
                LibraryItemsScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    libraryId = entry.arguments?.getString("libraryId").orEmpty(),
                    title = entry.arguments?.getString("title").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("downloads") {
                DownloadsScreen(
                    onPlayItem = { id, startMs -> navController.navigate("player/$id?startMs=$startMs") },
                )
            }
            composable("search") {
                SearchScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                )
            }
            composable("account") {
                AccountScreen(
                    repository = container.repository,
                    session = activeSession,
                    onLogout = {
                        scope.launch {
                            container.repository.logout()
                            onAfterLogout()
                        }
                    },
                    onSwitchProfile = onSwitchProfile,
                    onOpenSettings = { navController.navigate("settings") },
                )
            }
            composable(
                route = "settings",
                enterTransition = { slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(240)) { it / 6 } + fadeOut(tween(200)) },
            ) {
                SettingsScreen(
                    repository = container.repository,
                    session = activeSession,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "detail/{itemId}",
                arguments = listOf(navArgument("itemId") { type = NavType.StringType }),
                enterTransition = { slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(240)) { it / 6 } + fadeOut(tween(200)) },
            ) { entry ->
                DetailScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    itemId = entry.arguments?.getString("itemId").orEmpty(),
                    onBack = { navController.popBackStack() },
                    onPlayItem = { id, startMs -> navController.navigate("player/$id?startMs=$startMs") },
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                    onOpenPerson = { pId, pName ->
                        navController.navigate("person/$pId?name=${Uri.encode(pName)}")
                    },
                )
            }
            composable(
                route = "person/{personId}?name={name}",
                arguments = listOf(
                    navArgument("personId") { type = NavType.StringType },
                    navArgument("name") { type = NavType.StringType; defaultValue = "Reparto" },
                ),
                enterTransition = { slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(240)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(240)) { it / 6 } + fadeOut(tween(200)) },
            ) { entry ->
                PersonItemsScreen(
                    repository = container.repository,
                    serverUrl = activeSession.serverUrl,
                    personId = entry.arguments?.getString("personId").orEmpty(),
                    personName = entry.arguments?.getString("name").orEmpty(),
                    onOpenDetail = { id -> navController.navigate("detail/$id") },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "player/{itemId}?startMs={startMs}",
                arguments = listOf(
                    navArgument("itemId") { type = NavType.StringType },
                    navArgument("startMs") { type = NavType.LongType; defaultValue = 0L },
                ),
                enterTransition = { fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.94f) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.96f) },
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
