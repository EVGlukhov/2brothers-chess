package com.evglukhov.twobrotherschess

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.evglukhov.twobrotherschess.ui.components.ChessBodyText
import com.evglukhov.twobrotherschess.ui.components.ChessPrimaryButton
import com.evglukhov.twobrotherschess.ui.components.ChessScreenTitle
import com.evglukhov.twobrotherschess.ui.components.ChessSecondaryButton
import com.evglukhov.twobrotherschess.ui.screens.splash.SplashScreen
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyRoute
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameRoute
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwoBrothersChessTheme {
                var showSplash by remember { mutableStateOf(true) }

                LaunchedEffect(showSplash) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    if (showSplash) {
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                if (showSplash) {
                    SplashScreen(onFinished = { showSplash = false })
                } else {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        AppNavigator(
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ChessScreenTitle(stringResource(R.string.home_title))
        ChessBodyText(stringResource(R.string.home_subtitle))
        ChessPrimaryButton(
            onClick = onPlayClick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Text(stringResource(R.string.play_button))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    TwoBrothersChessTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            HomeScreen(onPlayClick = {})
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
private fun AppNavigator(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = modifier
    ) {
        composable("home") {
            HomeScreen(
                onPlayClick = { navController.navigate("lobby") }
            )
        }
        composable("lobby") {
            BluetoothLobbyRoute(
                onBackClick = { navController.popBackStack() },
                onFindGameClick = { navController.navigate("find") }
            )
        }
        composable("find") {
            FindGameRoute(onBackClick = { navController.popBackStack() })
        }
    }
}