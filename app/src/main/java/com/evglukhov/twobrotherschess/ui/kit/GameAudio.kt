package com.evglukhov.twobrotherschess.ui.kit

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.screens.settings.LocalPlayerSettings
import com.evglukhov.twobrotherschess.ui.screens.settings.Preference

internal enum class Cue(val resource: Int) {
    Move(R.raw.the_sound_of_a_move_in_a_game_with_one_piece_chess),
    Capture(R.raw.one_chess_piece_fell_on_the_board),
    Rook(R.raw.there_is_such_an_option_small_figures),
    Check(R.raw.check), Promotion(R.raw.promotion), Invalid(R.raw.illegal_move),
    Victory(R.raw.victory), Defeat(R.raw.defeat), Draw(R.raw.draw),
    Tick(R.raw.clock_tick), Timeout(R.raw.timeout), Click(R.raw.button_click),
    Invitation(R.raw.invitation), Connected(R.raw.connected), Disconnected(R.raw.disconnected),
    VoiceJoin(R.raw.voice_join), VoiceLeave(R.raw.voice_leave),
}

internal val LocalAudio = staticCompositionLocalOf { GameAudio() }

private const val PERCENT = 100f

internal class GameAudio {
    private var pool: SoundPool? = null
    private val samples = mutableMapOf<Cue, Int>()
    private val ready = mutableSetOf<Int>()
    var volume = 0f

    fun start(context: Context) {
        if (pool != null) return
        val player = SoundPool.Builder().setMaxStreams(5).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        ).build()
        pool = player
        player.setOnLoadCompleteListener { source, id, status ->
            if (source === pool && status == 0) ready.add(id)
        }
        for (cue in Cue.entries) samples[cue] = player.load(context, cue.resource, 1)
    }

    fun play(cue: Cue) {
        val id = samples[cue] ?: return
        if (volume <= 0f || id !in ready) return
        val gain = volume * when (cue) {
            Cue.Tick, Cue.Click -> .32f
            else -> .75f
        }
        pool?.play(id, gain, gain, 1, 0, 1f)
    }

    fun stop() {
        pool?.release()
        pool = null
        samples.clear()
        ready.clear()
    }
}

@Composable
internal fun ProvideGameAudio(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val audio = remember { GameAudio() }
    val prefs = LocalPlayerSettings.current?.prefs
    val volume = if (prefs != null && prefs[Preference.Sound] == 1) prefs[Preference.Volume] else 0
    SideEffect { audio.volume = volume / PERCENT }
    DisposableEffect(owner, audio, volume > 0) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (volume > 0) audio.start(context)
                Lifecycle.Event.ON_STOP -> audio.stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            audio.stop()
        }
    }
    CompositionLocalProvider(LocalAudio provides audio, content = content)
}
