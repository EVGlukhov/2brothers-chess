package com.evglukhov.twobrotherschess.ui.screens.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.kit.LobbyIcon
import com.evglukhov.twobrotherschess.ui.kit.LobbySymbol
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun GameOptionsPanel(rotate: Boolean, onRotate: (Boolean) -> Unit, onDone: () -> Unit) {
    PassSettingsPanel(
        title = stringResource(R.string.pass_options),
        prompt = stringResource(R.string.pass_options_prompt),
        icon = { SlidersIcon() },
        onDone = onDone,
        patternHeight = 96.dp,
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .clip(ChessUi.selectionShape)
                .background(ChessSurface)
                .border(1.dp, ChessOutline, ChessUi.selectionShape)
                .toggleable(rotate, role = Role.Switch, onValueChange = onRotate)
                .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LobbySymbol(LobbyIcon.Refresh, ChessPrimary, Modifier.size(30.dp))
            Text(
                stringResource(R.string.pass_rotate),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = ChessOnBackground,
            )
            Switch(
                checked = rotate,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ChessPrimary,
                    checkedThumbColor = Color.White,
                    uncheckedTrackColor = ChessOutline,
                    uncheckedThumbColor = ChessOnBackground,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
    }
}
