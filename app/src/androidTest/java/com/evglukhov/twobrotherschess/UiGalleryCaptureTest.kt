package com.evglukhov.twobrotherschess

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothGameService
import com.evglukhov.twobrotherschess.data.bluetooth.NearbyBluetoothDevice
import com.evglukhov.twobrotherschess.data.bluetooth.PeerGame
import com.evglukhov.twobrotherschess.data.bluetooth.PeerTime
import com.evglukhov.twobrotherschess.data.bluetooth.Side
import com.evglukhov.twobrotherschess.data.voice.VoiceChat
import com.evglukhov.twobrotherschess.data.bluetooth.BluetoothVoiceTransport
import com.evglukhov.twobrotherschess.game.ClockReading
import com.evglukhov.twobrotherschess.game.Decision
import com.evglukhov.twobrotherschess.game.GameConfig
import com.evglukhov.twobrotherschess.game.GameSession
import com.evglukhov.twobrotherschess.ui.kit.ChessSideDrawer
import com.evglukhov.twobrotherschess.ui.kit.MainBottomBar
import com.evglukhov.twobrotherschess.ui.kit.MainTab
import com.evglukhov.twobrotherschess.ui.screens.NearbySettings
import com.evglukhov.twobrotherschess.ui.screens.board.GameBoardScreen
import com.evglukhov.twobrotherschess.ui.screens.board.GameDialog
import com.evglukhov.twobrotherschess.ui.screens.board.GameTab
import com.evglukhov.twobrotherschess.ui.screens.board.rememberBoardModel
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyScreen
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyStatus
import com.evglukhov.twobrotherschess.ui.screens.bluetoothlobby.BluetoothLobbyUiState
import com.evglukhov.twobrotherschess.ui.screens.findgame.ConnectionState
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameScreen
import com.evglukhov.twobrotherschess.ui.screens.findgame.FindGameUiState
import com.evglukhov.twobrotherschess.ui.screens.findgame.ScanError
import com.evglukhov.twobrotherschess.ui.screens.findgame.ScanState
import com.evglukhov.twobrotherschess.ui.screens.home.HomeScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PassAndPlayScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PassDeviceScreen
import com.evglukhov.twobrotherschess.ui.screens.play.PlayScreen
import com.evglukhov.twobrotherschess.ui.screens.settings.AppPreferences
import com.evglukhov.twobrotherschess.ui.screens.settings.CUSTOM_PHOTO
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.PORTRAITS
import com.evglukhov.twobrotherschess.ui.screens.settings.PlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference
import com.evglukhov.twobrotherschess.ui.screens.settings.Setting
import com.evglukhov.twobrotherschess.ui.screens.settings.SettingsDialog
import com.evglukhov.twobrotherschess.ui.screens.settings.SettingsScreen
import com.evglukhov.twobrotherschess.ui.screens.splash.SplashScreen
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

class UiGalleryCaptureTest {
    @get:Rule val c = createComposeRule()

    @Test fun gallery() {
        Gallery(c).run()
    }
}

/** Drives every screen and dialog through Compose and saves a PNG per capture. */
private class Gallery(private val c: ComposeContentTestRule) {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val folder = File(ctx.filesDir, "uiGallery26")
    internal val prefs = AppPreferences(playerName = "Alex Glukhov")
    private var page by mutableStateOf<@Composable () -> Unit>({})
    private var serial by mutableIntStateOf(0)

    fun run() {
        folder.mkdirs()
        c.setContent {
            TwoBrothersChessTheme {
                CompositionLocalProvider(
                    LocalPlayerSettings provides PlayerSettings(prefs, "1.0", {}, {})
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Image(
                            painterResource(R.drawable.tbc_app_background), null,
                            Modifier.matchParentSize(), contentScale = ContentScale.FillBounds
                        )
                        key(serial) { page() }
                    }
                }
            }
        }
        captureMain()
        captureSettings()
        captureSettingDialogs()
        capturePassAndPlay()
        captureLobby()
        captureFindGame()
        captureBoards()
        captureGameTabs()
        capturePeerDialogs()
    }

    internal fun show(content: @Composable () -> Unit) {
        c.runOnIdle { page = content; serial++ }
        c.waitForIdle()
    }

    internal fun snap(name: String, delay: Long = 280) {
        c.waitForIdle()
        Thread.sleep(delay)
        val image = checkNotNull(inst.uiAutomation.takeScreenshot())
        File(folder, "$name.png").outputStream().use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
        }
        image.recycle()
    }

    internal fun tap(id: Int): Boolean {
        val node = c.onAllNodesWithText(ctx.getString(id), substring = true)
        if (node.fetchSemanticsNodes().isEmpty()) return false
        node.onLast().performClick()
        c.waitForIdle()
        return true
    }

    internal fun scrollBottom() {
        if (c.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isEmpty()) return
        c.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
    }

    @Composable internal fun frame(tab: MainTab, body: @Composable (Modifier) -> Unit) {
        Scaffold(containerColor = Color.Transparent, bottomBar = { MainBottomBar(tab, {}, {}, {}) }) {
            body(Modifier.padding(it))
        }
    }

    @Composable internal fun settings() {
        frame(MainTab.Settings) { SettingsScreen(it, prefs, "1.0", {}, {}, {}) }
    }

    @Composable internal fun board(kind: String = "") {
        val moves = if (kind == "mate") listOf("f2f3", "e7e5", "g2g4", "d8h4")
        else listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6")
        val match = remember {
            GameSession.restore(GameConfig("Alex Glukhov", "Guest", 5), moves).apply {
                if (kind == "draw") finish(Decision.AGREED_DRAW)
                if (kind == "win") finish(Decision.RESIGNATION, PlayerColor.BLACK)
                if (kind == "timeout") expire()
            }
        }
        var paused by remember { mutableStateOf(kind == "pause") }
        val voice = remember {
            if (kind == "local") {
                val match = PeerGame(true, PlayerColor.WHITE, "Alex")
                VoiceChat(ctx, BluetoothVoiceTransport(ctx, match))
            } else null
        }
        GameBoardScreen(
            state = match.state, config = match.config,
            profile = prefs.updated(Preference.Dimensions, if (kind == "3d") 1 else 0),
            clock = { ClockReading(267000L, 281000L) },
            paused = paused, onPause = { paused = !paused }, rotate = true,
            showMoves = true, showCoordinates = true, showLast = true, confirmMoves = false,
            onMove = {}, onUndo = {}, boardModel = rememberBoardModel(), onBack = {}, saveExit = {},
            localSide = if (voice != null) PlayerColor.WHITE else null,
            voice = voice,
        )
    }
}

private fun Gallery.captureMain() {
    show { SplashScreen({}) }; snap("01-Splash")
    show { frame(MainTab.Home) { HomeScreen(it) } }; snap("01-Home")
    show { frame(MainTab.Home) { HomeScreen(it) {} } }; snap("01-Resume")
    show {
        frame(MainTab.Play) {
            PlayScreen(
                onLocalMultiplayerClick = {},
                onOnlineMultiplayerClick = {},
                onPassAndPlayClick = {},
                onMenuClick = {},
            )
        }
    }; snap("01-Play")
    show {
        frame(MainTab.Play) {
            PlayScreen(
                onLocalMultiplayerClick = {},
                onOnlineMultiplayerClick = {},
                onPassAndPlayClick = {},
                onMenuClick = {},
            )
            ChessSideDrawer({})
        }
    }
    snap("01-Drawer")
}

private fun Gallery.captureSettings() {
    show { settings() }
    snap("02-Settings")
    scrollBottom()
    snap("02-SettingsBottom", 600)
    show { NearbySettings(Modifier.systemBarsPadding(), {}) }
    snap("02-Nearby")
}

private fun Gallery.captureSettingDialogs() {
    fun option(item: Setting, p: AppPreferences = prefs, title: String = item.name) {
        show { settings(); SettingsDialog(item, p, "1.0", {}, {}) }
        snap("03-$title")
    }
    for (item in Setting.entries) {
        if (item != Setting.Nearby && item != Setting.System) option(item)
    }
    option(Setting.Profile, prefs.updated(Preference.Avatar, PORTRAITS), "Portraits")
    option(Setting.Profile, prefs.updated(Preference.Avatar, CUSTOM_PHOTO), "Custom")
    option(Setting.Time, prefs.updated(Preference.Time, 3), "CustomTime")
    option(Setting.BoardView, prefs.updated(Preference.Dimensions, 1), "Angle")
    option(Setting.Voice, prefs.updated(Preference.VoiceEnabled, 1), "VoiceOn")
    if (tap(R.string.voice_advanced)) snap("03-Advanced")
    show { settings(); SettingsDialog(Setting.Board, prefs, "1.0", {}, {}) }
    if (tap(R.string.settings_pieces)) snap("03-Pieces")
}

private fun Gallery.capturePassAndPlay() {
    show { PassAndPlayScreen({}, {}) }
    snap("04-Setup")
    if (tap(R.string.pass_time)) snap("04-Time")
    for (side in listOf(true, false)) {
        show { PassDeviceScreen(side, {}, {}) }
        snap(if (side) "04-White" else "04-Black")
    }
    show {
        PassAndPlayScreen({}, {})
        GameDialog(
            stringResource(R.string.restart_title), stringResource(R.string.game_replace_save), "↻",
            R.string.new_match, {}, {}, R.string.game_back
        )
    }
    snap("04-Replace")
}

private fun Gallery.captureLobby() {
    fun lobby(state: BluetoothLobbyUiState = BluetoothLobbyUiState()) {
        show { frame(MainTab.Play) { BluetoothLobbyScreen(state, {}, {}, {}, {}, it) } }
    }
    lobby(); snap("05-Lobby")
    if (tap(R.string.create_game)) snap("05-Create")
    lobby(BluetoothLobbyUiState(status = BluetoothLobbyStatus.Hosting, hostingSecondsRemaining = 112))
    snap("05-Hosting")
    lobby(BluetoothLobbyUiState(status = BluetoothLobbyStatus.IncomingInvitation()))
    snap("05-Invitation")
    lobby(BluetoothLobbyUiState(showDeclined = true))
    snap("05-Declined")
}

private fun Gallery.captureFindGame() {
    val device = NearbyBluetoothDevice(
        "Pixel 9", "02:00:00:00:00:01", Side.Random,
        BluetoothGameService.room(Side.Random, 180, PeerTime(5))
    )
    fun find(state: FindGameUiState, name: String, invite: NearbyBluetoothDevice? = null) {
        show {
            frame(MainTab.Play) {
                Box(it) { FindGameScreen(state, {}, {}, { _, _ -> }, invitation = invite) }
            }
        }
        snap("05-$name")
    }
    find(FindGameUiState(ScanState.Scanning), "Searching")
    find(FindGameUiState(ScanState.Finished), "Empty")
    val found = FindGameUiState(ScanState.Finished, listOf(device))
    find(found, "Found")
    find(found, "Join", device)
    if (tap(R.string.join_game)) snap("05-ChooseSide")
    find(found.copy(connection = ConnectionState.WaitingForHostDecision("Pixel 9")), "Waiting", device)
    find(FindGameUiState(ScanState.Failed(ScanError.BluetoothDisabled)), "BluetoothOff")
}

private fun Gallery.captureBoards() {
    for (kind in listOf("2d", "pause", "mate", "win", "draw", "timeout", "local", "3d")) {
        show { board(kind) }
        snap("06-$kind", if (kind == "3d") 6000 else 480)
        if (kind == "local" && tap(R.string.voice_tab)) snap("06-Voice")
    }
}

private fun Gallery.captureGameTabs() {
    for (tab in listOf(GameTab.Moves, GameTab.Stats, GameTab.Menu)) {
        show { board() }
        if (tap(tab.label)) snap("07-" + tab.name)
    }
    for ((id, name) in listOf(
        R.string.game_offer_draw to "Offer",
        R.string.game_resign to "Resign",
        R.string.bar_restart to "Restart",
        R.string.bar_settings to "Board",
        R.string.match_info to "Info",
    )) {
        show { board() }
        if (tap(R.string.bar_menu) && tap(id)) snap("07-$name")
    }
    show { board("pause") }
    if (tap(R.string.game_leave)) snap("07-Leave")
}

private fun Gallery.capturePeerDialogs() {
    for ((name, label, prompt) in listOf(
        Triple("Pause", R.string.game_pause, R.string.peer_pause),
        Triple("Resume", R.string.game_resume, R.string.peer_resume),
        Triple("Undo", R.string.game_undo, R.string.peer_undo),
        Triple("Restart", R.string.restart_title, R.string.peer_restart),
        Triple("Rematch", R.string.game_rematch, R.string.peer_swap),
        Triple("Draw", R.string.game_draw_offer, R.string.peer_draw),
    )) {
        show {
            board("local")
            GameDialog(
                stringResource(label), stringResource(prompt), "?",
                R.string.game_draw_accept, {}, {}, R.string.game_draw_decline
            )
        }
        snap("08-$name")
    }
    show {
        board("local")
        GameDialog(
            stringResource(R.string.peer_lost), stringResource(R.string.peer_retry), "!",
            R.string.game_close, {}, {}
        )
    }
    snap("08-Reconnect")
    show {
        board("local")
        GameDialog(
            stringResource(R.string.peer_left), stringResource(R.string.peer_ended), "i",
            R.string.game_close, {}, {}
        )
    }
    snap("08-Left")
}
