package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.screens.play.PassSettingsDialog
import com.evglukhov.twobrotherschess.ui.screens.play.PassSettingsPanel
import com.evglukhov.twobrotherschess.ui.theme.*

@Composable
internal fun SettingsDialog(
    item: Setting,
    current: AppPreferences,
    version: String,
    onDismiss: () -> Unit,
    onSave: (AppPreferences) -> Unit,
) {
    var draft by rememberSaveable(item) { mutableStateOf(current) }
    val context = LocalContext.current.applicationContext
    fun discard(photo: ProfilePhoto?, keep: ProfilePhoto?) {
        if (photo != null && photo.id != keep?.id) {
            Dispatchers.IO.asExecutor().execute {
                context.avatarFile(photo.id).delete()
            }
        }
    }
    PassSettingsDialog(onDismiss = {
        discard(draft.photo, current.photo)
        onDismiss()
    }) {
        SettingsPanel(item, draft, version, { next ->
            if (draft.photo?.id != current.photo?.id) discard(draft.photo, next.photo)
            draft = next
        }) {
            onSave(draft.copy(playerName = draft.playerName.trim().ifBlank { AppPreferences.DEFAULT_PLAYER_NAME }))
            discard(current.photo, draft.photo)
        }
    }
}

@Composable
internal fun SettingsPanel(
    item: Setting,
    prefs: AppPreferences,
    version: String,
    update: (AppPreferences) -> Unit,
    done: () -> Unit,
) {
    fun set(key: Preference, value: Int) = update(prefs.updated(key, value))
    PassSettingsPanel(
        title = stringResource(item.title),
        prompt = stringResource(if (item == Setting.Profile) R.string.profile_hint else item.prompt),
        icon = { SettingIcon(item, 32.dp) },
        patternHeight = 24.dp,
        onDone = done,
    ) {
        when (item) {
            Setting.Voice -> VoiceOptions(prefs, ::set)
            Setting.BoardView -> BoardViewOptions(prefs, ::set)
            Setting.Board -> BoardOptions(prefs, ::set)
            Setting.Orientation -> OrientationOptions(prefs, ::set)
            Setting.Profile -> ProfileEditor(prefs, update)
            Setting.Notifications, Setting.Sync, Setting.Privacy -> {
                val toggles = when (item) {
                    Setting.Notifications -> listOf(
                        Preference.Invitations to R.string.settings_invitations,
                        Preference.Turn to R.string.settings_turn,
                        Preference.Results to R.string.settings_results,
                        Preference.Achievements to R.string.settings_achievements,
                        Preference.News to R.string.settings_news,
                    )
                    Setting.Sync -> listOf(Preference.Sync to R.string.settings_cloud, Preference.Autosave to R.string.settings_autosave)
                    else -> listOf(Preference.Usage to R.string.settings_usage)
                }
                toggles.forEach { (key, label) ->
                    val enabled = prefs[key] == 1
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .toggleable(enabled, role = Role.Switch) { set(key, if (it) 1 else 0) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(label), Modifier.weight(1f), color = ChessOnBackground)
                        GoldSwitch(enabled, null)
                    }
                }
            }
            Setting.About -> Text(stringResource(R.string.settings_version, version), color = ChessPrimary)
            Setting.Volume -> {
                Text("${prefs[Preference.Volume]}%", color = ChessOnBackground)
                VolumeSlider(prefs[Preference.Volume], onChange = { set(Preference.Volume, it) })
            }
            Setting.System, Setting.Nearby -> Unit // Handled directly in the menu.
            else -> {
                val key = requireNotNull(item.key)
                val labels = item.choices?.let { stringArrayResource(it) }
                    ?: arrayOf(stringResource(R.string.settings_disabled), stringResource(R.string.settings_enabled))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (index in if (item.choices == null) labels.indices.reversed() else labels.indices) {
                        val selected = prefs[key] == index
                        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp)
                            .choice(selected) { set(key, index) }.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RadioButton(selected, null, colors = RadioButtonDefaults.colors(unselectedColor = ChessMutedText))
                            Text(labels[index], Modifier.weight(1f), color = ChessOnBackground)
                            if (item == Setting.Theme) ThemeSample(index)
                        }
                    }
                }
                if (item == Setting.Time && prefs[Preference.Time] == 3) {
                    for ((keyTime, label) in listOf(Preference.Minutes to R.string.settings_minutes,
                        Preference.Increment to R.string.settings_increment)) {
                        val range = keyTime.allowed
                        Text(stringResource(label) + " · " + prefs[keyTime], Modifier.padding(top = 12.dp), color = ChessOnBackground)
                        SettingsSlider(value = prefs[keyTime].toFloat(), onValueChange = { set(keyTime, it.toInt()) },
                            valueRange = range.first.toFloat()..range.last.toFloat(), steps = range.last - range.first - 1)
                    }
                }
            }
        }
    }
}

internal fun Modifier.choice(selected: Boolean, onSelect: () -> Unit): Modifier =
    clip(ChessUi.selectionShape)
        .background(if (selected) Color(0xFF502403) else ChessSurface)
        .border(if (selected) 2.dp else 1.dp, if (selected) ChessPrimary else ChessOutline, ChessUi.selectionShape)
        .selectable(selected, role = Role.RadioButton, onClick = onSelect)

@Composable
private fun ThemeSample(index: Int) {
    Canvas(Modifier.size(64.dp, 32.dp).clip(ChessUi.selectionShape)) {
        drawRect(if (index == 0) ChessBackground else ChessOnBackground)
        drawLine(when (index) {
            0 -> ChessAccent
            1 -> ChessMutedText
            else -> ChessSurface
        }, Offset(size.width * .42f, size.height * 1.8f), Offset(size.width * 1.4f, 0f), size.height * 1.6f)
    }
}