package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun ProfileEditor(prefs: AppPreferences, update: (AppPreferences) -> Unit) {
    val index = prefs[Preference.Avatar]
    var tab by rememberSaveable { mutableIntStateOf(when (index) {
        CUSTOM_PHOTO -> 2
        in PORTRAITS until CUSTOM_PHOTO -> 1
        else -> 0
    }) }
    val name = prefs.playerName
    val clear = stringResource(R.string.profile_clear)
    val edit = stringResource(R.string.profile_edit)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.clickable(onClickLabel = edit) { tab = 2 }.semantics { contentDescription = edit }) {
            PlayerAvatar(prefs, 72.dp)
            Box(Modifier.align(Alignment.BottomEnd).size(24.dp).background(ChessSurface, CircleShape)
                .border(1.dp, ChessPrimary, CircleShape), contentAlignment = Alignment.Center) {
                Text("+", color = ChessPrimary)
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { update(prefs.copy(playerName = it.takePlayerName())) },
            label = { Text(stringResource(R.string.settings_name)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            supportingText = {
                Text("${name.codePointCount(0, name.length)} / $NAME_LIMIT",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.End)
            },
            trailingIcon = if (name.isEmpty()) null else ({
                IconButton({ update(prefs.copy(playerName = "")) }, Modifier.semantics { contentDescription = clear }) {
                    Text("×", style = MaterialTheme.typography.titleLarge)
                }
            }),
        )
    }
    Row(Modifier.fillMaxWidth().selectableGroup().clip(ChessUi.shape).border(1.dp, ChessOutline, ChessUi.shape)) {
        listOf(R.string.profile_avatars, R.string.profile_portraits, R.string.profile_custom).forEachIndexed { i, label ->
            Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(ChessUi.shape)
                .background(if (tab == i) ChessPrimary else ChessSurface)
                .selectable(tab == i, role = Role.Tab) { tab = i }.padding(3.dp),
                contentAlignment = Alignment.Center) {
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center, color = if (tab == i) ChessOnPrimary else ChessOnBackground)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    if (tab == 2) {
        PhotoEditor(prefs.photo) { photo ->
            val selected = if (photo != null) CUSTOM_PHOTO else if (index == CUSTOM_PHOTO) INITIALS else index
            update(prefs.copy(photo = photo).updated(Preference.Avatar, selected))
        }
        if (prefs.photo != null && index != CUSTOM_PHOTO) {
            TextButton({ update(prefs.updated(Preference.Avatar, CUSTOM_PHOTO)) }) {
                Text(stringResource(R.string.profile_select))
            }
        }
    } else {
        AvatarGrid(tab == 1, index) { update(prefs.updated(Preference.Avatar, it)) }
    }
    if (index != INITIALS) {
        TextButton(onClick = { update(prefs.updated(Preference.Avatar, INITIALS)) }) {
            Text(stringResource(R.string.profile_letters))
        }
    } else Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = ChessOutline)
    Text(stringResource(R.string.profile_player), Modifier.fillMaxWidth().padding(vertical = 8.dp),
        style = MaterialTheme.typography.titleMedium, color = ChessOnBackground)
    for ((key, label) in listOf(Preference.ShowRating to R.string.profile_rating, Preference.Online to R.string.profile_online)) {
        val checked = prefs[key] == 1
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, role = Role.Switch) { update(prefs.updated(key, if (it) 1 else 0)) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingIcon(if (key == Preference.ShowRating) Setting.Type else Setting.Profile)
            Text(stringResource(label), Modifier.weight(1f), color = ChessOnBackground)
            GoldSwitch(checked, null)
        }
    }
}

@Composable
private fun AvatarGrid(portraits: Boolean, selected: Int, onSelect: (Int) -> Unit) {
    val sheet = ImageBitmap.imageResource(R.drawable.profile_atlas)
    val labels = stringArrayResource(R.array.profile_symbols)
    val range = if (portraits) PORTRAITS until CUSTOM_PHOTO else 0 until PORTRAITS
    val columns = if (portraits) 4 else 6
    val scroll = key(portraits) { rememberScrollState() }
    Column(Modifier.heightIn(max = 212.dp).verticalScroll(scroll).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        range.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in row) {
                    val label = if (portraits) stringResource(R.string.profile_portrait, i - PORTRAITS + 1) else labels[i]
                    Box(Modifier.weight(1f).aspectRatio(1f).semantics { contentDescription = label }
                        .choice(selected == i) { onSelect(i) }.padding(3.dp)) {
                        PresetAvatar(i, Modifier.fillMaxSize().clip(ChessUi.selectionShape), sheet)
                        if (selected == i) LobbySymbol(LobbyIcon.Check, ChessOnPrimary, Modifier.align(Alignment.TopEnd)
                            .size(20.dp).background(ChessPrimary, CircleShape).padding(2.dp))
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}