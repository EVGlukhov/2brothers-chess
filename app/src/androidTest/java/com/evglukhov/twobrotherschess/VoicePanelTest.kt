package com.evglukhov.twobrotherschess

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.evglukhov.twobrotherschess.chess.PlayerColor
import com.evglukhov.twobrotherschess.data.bluetooth.*
import com.evglukhov.twobrotherschess.ui.screens.board.*
import com.evglukhov.twobrotherschess.ui.screens.settings.*
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import com.evglukhov.twobrotherschess.data.voice.VoiceChat
import org.junit.Rule
import org.junit.Test

class VoicePanelTest {
    @get:Rule val compose = createComposeRule()

    @Test fun invitationTimesOutButVoiceStaysHighlighted() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val invite = VoiceInvitation()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TwoBrothersChessTheme {
                Column {
                    VoiceInvitationBanner(invite, "Alex", true, Modifier) { error("Unexpected join") }
                    GameBar(null, false, false, true, invite.unread) { invite.read() }
                }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        val message = compose.onNodeWithText(context.getString(R.string.voice_invite_message, "Alex"))
        message.assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5500)
        message.assertDoesNotExist()
        val badge = SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.StateDescription,
            context.getString(R.string.voice_peer_joined),
        )
        compose.onNode(badge).performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNode(badge).assertDoesNotExist()
    }

    @Test fun voiceTabAndMainSettingsShareMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val chat = VoiceChat(context, BluetoothVoiceTransport(context, PeerGame(true, PlayerColor.WHITE, "Alex")))
        val prefs = mutableStateOf(AppPreferences())
        val inGame = mutableStateOf(true)
        compose.setContent {
            TwoBrothersChessTheme {
                val session = PlayerSettings(prefs.value, "test", {}) { prefs.value = it }
                CompositionLocalProvider(LocalPlayerSettings provides session) {
                    if (inGame.value) VoicePanel(chat, prefs.value, "Guest", -1)
                    else SettingsRoute(Modifier, {}, {})
                }
            }
        }
        fun node(id: Int) = compose.onNodeWithText(context.getString(id))
        node(R.string.audio_voice).performClick()
        node(R.string.voice_push).performClick()
        node(R.string.done).performScrollTo().performClick()
        compose.runOnIdle {
            check(prefs.value.voiceOptions().push)
            check(!chat.enabled.value)
            inGame.value = false
        }
        node(R.string.voice_push).performScrollTo().assertIsDisplayed()
        node(R.string.audio_voice).performClick()
        node(R.string.voice_activity).performClick()
        node(R.string.done).performScrollTo().performClick()
        compose.runOnIdle { check(!prefs.value.voiceOptions().push) }
    }

    @Test fun onlyLocalMultiplayerOffersOptIn() {
        val multiplayer = mutableStateOf(false)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val label = context.getString(R.string.voice_tab)
        val chat = VoiceChat(context, BluetoothVoiceTransport(context, PeerGame(true, PlayerColor.WHITE, "Alex")))
        compose.setContent {
            var tab by remember { mutableStateOf<GameTab?>(null) }
            TwoBrothersChessTheme {
                Column(Modifier.requiredWidth(320.dp)) {
                    if (tab == GameTab.Voice) VoicePanel(chat, AppPreferences(), "Guest", -1)
                    GameBar(tab, false, false, multiplayer.value) { tab = it }
                }
            }
        }
        compose.onNodeWithText(label).assertDoesNotExist()
        compose.runOnIdle { multiplayer.value = true }
        compose.onNodeWithText(label).performClick().assertIsSelected()
        compose.onNodeWithText(context.getString(R.string.voice_join)).assertIsDisplayed()
        compose.runOnIdle { check(!chat.enabled.value) }
    }
}
