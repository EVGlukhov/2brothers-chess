package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import com.evglukhov.twobrotherschess.ui.screens.board.GameDialog
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun PassAndPlayScreen(
    onBack: () -> Unit,
    onStart: (minutes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTimeControl by rememberSaveable { mutableStateOf(false) }
    var time by rememberSaveable { mutableStateOf(TimeControl.Blitz) }
    val context = LocalContext.current
    var replacing by rememberSaveable { mutableStateOf(false) }
    if (replacing) {
        GameDialog(
            stringResource(R.string.restart_title), stringResource(R.string.game_replace_save), "↻",
            R.string.new_match, { replacing = false; onStart(time.minutes) },
            { replacing = false }, R.string.game_back,
        )
    }
    PassLayout(modifier, onBack) {
        val gap = if (ChessUi.compact) 16.dp else 28.dp
        Spacer(Modifier.height(gap))
        ChessScreenTitle(stringResource(R.string.pass_and_play))
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.pass_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = ChessOnBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(gap))
        PassArtwork(handoff = false)
        Spacer(Modifier.height(gap))
        ChessMenuActionButton(
            title = stringResource(R.string.pass_time),
            subtitle = stringResource(time.label),
            onClick = { showTimeControl = true },
            leadingIcon = { ClockIcon() },
            primary = false,
        )
        Spacer(Modifier.height(gap))
        ChessPrimaryButton({
            if (PassSave(context).available) replacing = true else onStart(time.minutes)
        }, Modifier.fillMaxWidth()) {
            PlayTriangle()
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.pass_start))
        }
        Spacer(Modifier.weight(1f))
    }

    if (showTimeControl) {
        val dismiss = { showTimeControl = false }
        PassSettingsDialog(onDismiss = dismiss) {
            TimeControlPanel(time, { time = it }, dismiss)
        }
    }
}

@Composable
internal fun PassDeviceScreen(
    whiteToMove: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PassLayout(modifier, onBack) {
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))
        PassArtwork(handoff = true)
        Spacer(Modifier.height(24.dp))
        ChessScreenTitle(stringResource(R.string.pass_device))
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(if (whiteToMove) R.string.pass_white else R.string.pass_black),
            color = ChessOnBackground,
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(36.dp))
        ChessPrimaryButton(onContinue, Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.pass_continue))
        }
        Spacer(Modifier.weight(1.45f))
    }
}

@Composable
private fun PassLayout(
    modifier: Modifier,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val availableHeight = maxHeight
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).heightIn(min = availableHeight)
                .padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth()) { ChessBackButton(onBack) }
            content()
        }
    }
}


