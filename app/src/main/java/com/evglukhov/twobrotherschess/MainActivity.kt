package com.evglukhov.twobrotherschess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import com.evglukhov.twobrotherschess.ui.screens.board.ChessBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.rememberBoardModel
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameRoute
import com.evglukhov.twobrotherschess.ui.screens.home.HomeScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PlayScreen
import com.evglukhov.twobrotherschess.ui.screens.splash.SplashScreen
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwoBrothersChessTheme {
                var showSplash by remember { mutableStateOf(true) }

                var firstFrame by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    withFrameNanos { firstFrame = true }
                }
                val boardModel = if (firstFrame) rememberBoardModel() else null

                LaunchedEffect(showSplash) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    if (showSplash) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.isAppearanceLightStatusBars = false
                        controller.isAppearanceLightNavigationBars = false
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                if (showSplash) {
                    SplashScreen(onFinished = { showSplash = false })
                } else {
                    val bluetoothLobbyViewModel: BluetoothLobbyViewModel = viewModel(
                        viewModelStoreOwner = this@MainActivity
                    )
                    AppNavigator(bluetoothLobbyViewModel, boardModel)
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
private fun AppNavigator(bluetoothLobbyViewModel: BluetoothLobbyViewModel, boardModel: BoardModel?) {
    val navController = rememberNavController()
    val currentRoute by navController.currentBackStackEntryAsState()
    val uiState by bluetoothLobbyViewModel.uiState.collectAsState()
    var drawerOpen by remember { mutableStateOf(false) }
    val route = currentRoute?.destination?.route
    val showMainBottomBar = route in setOf("home", "play", "lobby", "find")
    val selectedTab = if (route == "home") MainTab.Home else MainTab.Play
    BackHandler(enabled = drawerOpen) {
        drawerOpen = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.tbc_app_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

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

                    is BluetoothLobbyStatus.IncomingInvitation -> HostingStatusBanner(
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
                        onHomeClick = {
                            navController.popBackStack("home", inclusive = false)
                        },
                        onPlayClick = {
                            if (route == "home") {
                                navController.navigate("play") {
                                    launchSingleTop = true
                                }
                            } else {
                                navController.popBackStack("play", inclusive = false)
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.padding(innerPadding)
            ) {
                composable("home") {
                    HomeScreen(
                        onBoardPreviewClick = { navController.navigate("board") }
                    )
                }
                composable("play") {
                    PlayScreen(
                        onLocalMultiplayerClick = {
                            navController.navigate("lobby") {
                                launchSingleTop = true
                            }
                        },
                        onMenuClick = { drawerOpen = true }
                    )
                }
                composable("lobby") {
                    BluetoothLobbyRoute(
                        viewModel = bluetoothLobbyViewModel,
                        onBackClick = { navController.popBackStack() },
                        onFindGameClick = { navController.navigate("find") },
                        onOpenBoardClick = { navController.navigate("board") }
                    )
                }
                composable("find") {
                    FindGameRoute(
                        onBackClick = { navController.popBackStack() },
                        onOpenBoardClick = { navController.navigate("board") }
                    )
                }
                composable("board") {
                    ChessBoardScreen(
                        onBackClick = { navController.popBackStack() },
                        boardModel = boardModel
                    )
                }
            }
        }

        if (drawerOpen && route in setOf("home", "play")) {
            ChessSideDrawer(onDismiss = { drawerOpen = false })
        }
    }
}