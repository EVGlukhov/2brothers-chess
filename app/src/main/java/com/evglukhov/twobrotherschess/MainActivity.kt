package com.evglukhov.twobrotherschess

import android.os.Bundle
import com.evglukhov.twobrotherschess.ui.kit.Cue
import com.evglukhov.twobrotherschess.ui.kit.LocalAudio
import com.evglukhov.twobrotherschess.ui.kit.ProvideGameAudio
import android.content.Intent
import com.evglukhov.twobrotherschess.data.bluetooth.GameAlerts
import com.evglukhov.twobrotherschess.ui.screens.NearbySettings
import com.evglukhov.twobrotherschess.ui.screens.settings.SettingsRoute
import com.evglukhov.twobrotherschess.ui.screens.settings.ProvidePlayerSettings
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.evglukhov.twobrotherschess.ui.kit.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.kit.ChessSideDrawer
import com.evglukhov.twobrotherschess.ui.kit.HostingStatusBanner
import com.evglukhov.twobrotherschess.ui.kit.MainBottomBar
import com.evglukhov.twobrotherschess.ui.kit.MainTab
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyStatus
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyViewModel
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyRoute
import com.evglukhov.twobrotherschess.ui.screens.board.BoardModel
import com.evglukhov.twobrotherschess.ui.screens.board.rememberBoardModel
import com.evglukhov.twobrotherschess.ui.screens.findgame.ConnectionState
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameRoute
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameViewModel
import com.evglukhov.twobrotherschess.ui.screens.home.HomeScreen
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineGameRoute
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineGameViewModel
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineLobbyRoute
import com.evglukhov.twobrotherschess.ui.screens.online.OnlineLobbyViewModel
import com.evglukhov.twobrotherschess.ui.screens.play.PlayScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PassAndPlayScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PassDeviceScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PassGameRoute
import com.evglukhov.twobrotherschess.ui.screens.splash.SplashScreen
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme


class MainActivity : ComponentActivity() {
    private val alertPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val alerts = GameAlerts(this)
        if (alerts.enabled && alerts.allowed()) alerts.start()
    }

    private var invitation by mutableStateOf<String?>(null)

    private fun readInvitation(intent: Intent) {
        val action = intent.action ?: return
        if (!action.startsWith(GameAlerts.JOIN)) return
        val key = action.removePrefix(GameAlerts.JOIN)
        if (key.length == 36 && GameAlerts(this).invitation(key) != null) invitation = key
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readInvitation(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowCompat.getInsetsController(window, window.decorView)
                .hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.evglukhov.twobrotherschess.data.online.OnlineRuntime.initialize(application)
        if (savedInstanceState == null) readInvitation(intent)
        enableEdgeToEdge()
        setContent {
            TwoBrothersChessTheme {
                var showSplash by remember { mutableStateOf(invitation == null && savedInstanceState == null) }

                var firstFrame by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    withFrameNanos { firstFrame = true }
                }
                val boardModel = if (firstFrame) rememberBoardModel() else null

                LaunchedEffect(showSplash) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.isAppearanceLightStatusBars = false
                    controller.isAppearanceLightNavigationBars = false
                    controller.hide(WindowInsetsCompat.Type.navigationBars())
                    if (showSplash) {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                        if (savedInstanceState == null) {
                            GameAlerts(this@MainActivity).initialize { alertPermissions.launch(it) }
                        }
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(R.drawable.tbc_app_background),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.matchParentSize()
                    )
                    if (showSplash) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        val bluetoothLobbyViewModel: BluetoothLobbyViewModel = viewModel(
                            viewModelStoreOwner = this@MainActivity
                        )
                        ProvidePlayerSettings {
                            ProvideGameAudio {
                                AppNavigator(
                                    bluetoothLobbyViewModel,
                                    viewModel<OnlineLobbyViewModel>(viewModelStoreOwner = this@MainActivity),
                                    viewModel<OnlineGameViewModel>(viewModelStoreOwner = this@MainActivity),
                                    boardModel,
                                    invitation,
                                ) { invitation = null }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChessSecondaryButtonPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ChessSecondaryButton(onClick = {}) {
                    Text(stringResource(R.string.offer_draw))
                }
            }
        }
    }
}

@Composable
private fun AppNavigator(
    bluetoothLobbyViewModel: BluetoothLobbyViewModel,
    onlineLobbyViewModel: OnlineLobbyViewModel,
    onlineGameViewModel: OnlineGameViewModel,
    boardModel: BoardModel?,
    invitation: String?,
    onConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val currentRoute by navController.currentBackStackEntryAsState()
    val uiState by bluetoothLobbyViewModel.uiState.collectAsState()
    val audio = LocalAudio.current
    val incoming = uiState.status is BluetoothLobbyStatus.IncomingInvitation
    LaunchedEffect(incoming) {
        if (incoming) audio.play(Cue.Invitation)
    }
    var drawerOpen by remember { mutableStateOf(false) }
    val route = currentRoute?.destination?.route
    val joiningGame = currentRoute?.takeIf { route == "find" || route == "invite/{key}" }?.let { entry ->
        val guestState by viewModel<FindGameViewModel>(viewModelStoreOwner = entry).uiState.collectAsState()
        guestState.connection is ConnectionState.Accepted
    } == true
    val inGame = route == "passDevice" || route == "passBoard/{minutes}" || route == "onlineGame" || joiningGame || uiState.status is BluetoothLobbyStatus.InvitationAccepted ||
        (uiState.status as? BluetoothLobbyStatus.IncomingInvitation)?.sendingAcceptance == true
    LaunchedEffect(invitation) {
        if (invitation != null) {
            if (!inGame) {
                drawerOpen = false
                navController.navigate("invite/$invitation") {
                    popUpTo("home")
                }
            }
            onConsumed()
        }
    }
    val showMainBottomBar = !inGame && route in setOf("home", "play", "lobby", "online", "find", "settings")
    val selectedTab = when (route) {
        "home" -> MainTab.Home
        "settings" -> MainTab.Settings
        else -> MainTab.Play
    }
    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                when (val status = uiState.status) {
                    BluetoothLobbyStatus.Hosting -> HostingStatusBanner(
                        title = stringResource(R.string.hosting_waiting_for_player),
                        subtitle = uiState.hostingSecondsRemaining?.let { seconds ->
                            stringResource(
                                R.string.hosting_time_remaining,
                                seconds / 60,
                                seconds % 60
                            )
                        },
                        onOpenLobby = {
                            if (!navController.popBackStack("lobby", inclusive = false)) {
                                navController.navigate("lobby") {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onCancelHosting = bluetoothLobbyViewModel::cancelHosting
                    )

                    is BluetoothLobbyStatus.IncomingInvitation -> if (route != "lobby") HostingStatusBanner(
                        title = stringResource(R.string.hosting_invitation_received),
                        subtitle = null,
                        onOpenLobby = {
                            if (!navController.popBackStack("lobby", inclusive = false)) {
                                navController.navigate("lobby") {
                                    launchSingleTop = true
                                }
                            }
                        },
                        onCancelHosting = bluetoothLobbyViewModel::cancelHosting
                    )

                    else -> Unit
                }
            },
            bottomBar = {
                if (showMainBottomBar) {
                    MainBottomBar(
                        selectedTab = selectedTab,
                        onSettingsClick = {
                            navController.navigate("settings") { launchSingleTop = true }
                        },
                        onHomeClick = {
                            navController.popBackStack("home", inclusive = false)
                        },
                        onPlayClick = {
                            navController.navigate("play") {
                                popUpTo("home")
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            val screenModifier = Modifier.padding(innerPadding)
            NavHost(
                navController = navController,
                startDestination = "home"
            ) {
                composable("home") {
                    HomeScreen(modifier = screenModifier) {
                        navController.navigate("passBoard/resume") { launchSingleTop = true }
                    }
                }
                composable("play") {
                    PlayScreen(
                        modifier = screenModifier,
                        onPassAndPlayClick = { navController.navigate("passSetup") { launchSingleTop = true } },
                        onLocalMultiplayerClick = {
                            navController.navigate("lobby") {
                                launchSingleTop = true
                            }
                        },
                        onOnlineMultiplayerClick = {
                            navController.navigate("online") {
                                launchSingleTop = true
                            }
                        },
                        onMenuClick = { drawerOpen = true }
                    )
                }
                composable("passSetup") {
                    PassAndPlayScreen(
                        modifier = screenModifier,
                        onBack = { navController.popBackStack() },
                        onStart = { minutes ->
                            navController.navigate("passBoard/$minutes") { launchSingleTop = true }
                        }
                    )
                }
                composable("passDevice") {
                    PassDeviceScreen(
                        modifier = screenModifier,
                        whiteToMove = true,
                        onBack = { navController.popBackStack() },
                        onContinue = {
                            navController.popBackStack()
                        }
                    )
                }
                composable("passBoard/{minutes}") {
                    PassGameRoute(
                        onSaved = {
                            navController.navigate("home") {
                                popUpTo("home")
                                launchSingleTop = true
                            }
                        },
                        modifier = screenModifier,
                        boardModel = boardModel,
                        onBackClick = { navController.popBackStack() }
                    )
                }
                composable("lobby") {
                    BluetoothLobbyRoute(
                        modifier = screenModifier,
                        viewModel = bluetoothLobbyViewModel,
                        onBackClick = { navController.popBackStack() },
                        onFindGameClick = { navController.navigate("find") },
                        boardModel = boardModel
                    )
                }
                composable("settings") {
                    SettingsRoute(
                        modifier = screenModifier,
                        onBack = { navController.popBackStack() },
                        onNearby = { navController.navigate("nearbySettings") { launchSingleTop = true } },
                    )
                }
                composable("nearbySettings") {
                    NearbySettings(screenModifier) { navController.popBackStack() }
                }
                composable("invite/{key}") { entry ->
                    val context = LocalContext.current
                    val device = remember(entry) {
                        GameAlerts(context).invitation(entry.arguments?.getString("key").orEmpty())
                    }
                    if (device != null || joiningGame) {
                        FindGameRoute(
                            contentPadding = innerPadding,
                            invitation = device,
                            onBackClick = { navController.popBackStack() },
                            boardModel = boardModel
                        )
                    } else {
                        Box(screenModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.nearby_expired))
                        }
                    }
                }
                composable("find") {
                    FindGameRoute(
                        contentPadding = innerPadding,
                        onBackClick = { navController.popBackStack() },
                        boardModel = boardModel
                    )
                }
                composable("online") {
                    OnlineLobbyRoute(
                        viewModel = onlineLobbyViewModel,
                        nearby = viewModel(),
                        game = onlineGameViewModel,
                        onBackClick = { navController.popBackStack() },
                        onGameStarted = {
                            navController.navigate("onlineGame") { launchSingleTop = true }
                        },
                        modifier = screenModifier.consumeWindowInsets(innerPadding),
                    )
                }
                composable("onlineGame") {
                    OnlineGameRoute(
                        viewModel = onlineGameViewModel,
                        boardModel = boardModel,
                        onExit = { navController.popBackStack() },
                        modifier = screenModifier,
                    )
                }
            }
        }

        if (drawerOpen && route in setOf("home", "play")) {
            ChessSideDrawer(onDismiss = { drawerOpen = false })
        }
    }
}