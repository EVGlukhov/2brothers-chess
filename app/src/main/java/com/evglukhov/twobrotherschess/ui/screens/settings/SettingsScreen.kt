package com.evglukhov.twobrotherschess.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.*
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun ProvidePlayerSettings(content: @Composable () -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current.applicationContext
    val storage = remember(context) { context.getSharedPreferences(AppPreferences.FILE, Context.MODE_PRIVATE) }
    var preferences by remember { mutableStateOf<AppPreferences?>(null) }
    var version by remember { mutableStateOf("") }
    LaunchedEffect(storage) {
        val (loaded, name) = withContext(Dispatchers.IO) {
            val saved = AppPreferences.read(storage.all)
            val loaded = if (saved.photo != null && !context.avatarFile(saved.photo.id).isFile) {
                val fallback = if (saved[Preference.Avatar] == CUSTOM_PHOTO) INITIALS else saved[Preference.Avatar]
                saved.copy(photo = null).updated(Preference.Avatar, fallback)
            } else saved
            loaded to
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }
        version = name
        preferences = loaded
    }
    val session = preferences?.let { current ->
        PlayerSettings(current, version, { editing = true }) {
            preferences = it
            it.save(storage)
        }
    }
    CompositionLocalProvider(LocalPlayerSettings provides session) { content() }
    if (editing && session != null) {
        SettingsDialog(Setting.Profile, session.prefs, version, { editing = false }) {
            session.save(it)
            editing = false
        }
    }
}

internal class PlayerSettings(
    val prefs: AppPreferences,
    val version: String,
    val editProfile: () -> Unit,
    val save: (AppPreferences) -> Unit,
)

internal val LocalPlayerSettings = compositionLocalOf<PlayerSettings?> { null }

@Composable
internal fun SettingsRoute(modifier: Modifier, onBack: () -> Unit, onNearby: () -> Unit) {
    val session = LocalPlayerSettings.current ?: return
    SettingsScreen(modifier, session.prefs, session.version, onBack, onNearby, session.save)
}

@Composable
internal fun SettingsScreen(
    modifier: Modifier,
    current: AppPreferences,
    version: String,
    onBack: () -> Unit,
    onNearby: () -> Unit,
    onSave: (AppPreferences) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<Setting?>(null) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = 540.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.CenterStart)) { ChessBackButton(onBack) }
            ChessScreenTitle(stringResource(R.string.nav_settings))
        }
        for ((title, items) in groups) {
            Column(Modifier.widthIn(max = 540.dp).fillMaxWidth()) {
                Text(stringResource(title), Modifier.padding(start = 6.dp, top = 16.dp, bottom = 6.dp),
                    color = ChessOnBackground, style = MaterialTheme.typography.titleMedium)
                Column(Modifier.fillMaxWidth().clip(ChessUi.shape).background(ChessSurface.copy(alpha = .88f))
                    .border(1.dp, ChessOutline, ChessUi.shape)) {
                    items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = ChessOutline)
                        SettingsRow(item, current, version, onSave) {
                            if (item == Setting.Nearby) onNearby()
                            else if (item == Setting.System) onSave(current.toggleSystemTheme())
                            else open = item
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
    open?.let { item ->
        SettingsDialog(item, current, version, onDismiss = { open = null }) {
            onSave(it)
            open = null
        }
    }
}

internal fun AppPreferences.toggleSystemTheme(): AppPreferences =
    updated(Preference.Theme, if (this[Preference.Theme] == 2) this[Preference.ManualTheme] else 2)

@Composable
private fun SettingsRow(
    item: Setting,
    prefs: AppPreferences,
    version: String,
    onSave: (AppPreferences) -> Unit,
    onOpen: () -> Unit,
) {
    val key = item.key
    val volume = prefs[Preference.Volume]
    var sliderValue by remember(volume) { mutableIntStateOf(volume) }
    val value = when {
        item == Setting.Time && prefs[Preference.Time] == 3 ->
            stringResource(R.string.settings_custom_time, prefs[Preference.Minutes], prefs[Preference.Increment])
        item == Setting.About -> stringResource(R.string.settings_version, version)
        item == Setting.Volume -> "$sliderValue%"
        item.choices != null && key != null -> stringArrayResource(item.choices)[prefs[key]]
        else -> null
    }
    val subtitle = when (item) {
        Setting.Voice -> stringResource(when {
            prefs[Preference.VoiceEnabled] == 0 -> R.string.settings_disabled
            prefs[Preference.PushToTalk] == 1 -> R.string.voice_push
            else -> R.string.voice_activity
        })
        Setting.Profile -> prefs.playerName.ifBlank { stringResource(item.prompt) }
        Setting.Sync -> stringResource(R.string.settings_sync_hint)
        Setting.Privacy -> stringResource(R.string.settings_privacy_hint)
        Setting.BoardView -> stringResource(R.string.board_view_hint)
        Setting.Board -> stringArrayResource(R.array.settings_styles)[prefs[Preference.BoardStyle]] +
            " · " + stringArrayResource(R.array.settings_sets)[prefs[Preference.PieceSet]]
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (item == Setting.Profile) PlayerAvatar(prefs, 36.dp) else SettingIcon(item)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(item.title), Modifier.weight(1f), color = ChessOnBackground,
                    style = MaterialTheme.typography.titleMedium)
                if (value != null) Text(value, Modifier.widthIn(max = 122.dp), color = ChessMutedText,
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (subtitle != null) Text(subtitle, color = ChessMutedText, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item == Setting.Volume) {
                VolumeSlider(sliderValue, { sliderValue = it }) {
                    onSave(prefs.updated(Preference.Volume, sliderValue))
                }
            }
        }
        when {
            item == Setting.System -> GoldSwitch(prefs[Preference.Theme] == 2) { onSave(prefs.toggleSystemTheme()) }
            item.choices == null && key != null && item != Setting.Volume ->
                GoldSwitch(prefs[key] == 1) { onSave(prefs.updated(key, if (it) 1 else 0)) }
            item != Setting.Volume -> LobbySymbol(LobbyIcon.Next, ChessOnBackground, Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun GoldSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    Switch(checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(
        checkedTrackColor = ChessPrimary, checkedThumbColor = Color.White,
        uncheckedTrackColor = ChessOutline, uncheckedThumbColor = ChessOnBackground,
        uncheckedBorderColor = Color.Transparent,
    ))
}

@Composable
internal fun VolumeSlider(value: Int, onChange: (Int) -> Unit, onFinish: (() -> Unit)? = null) {
    SettingsSlider(
        value = value.toFloat(), onValueChange = { onChange(it.roundToInt()) }, valueRange = 0f..100f,
        onValueChangeFinished = onFinish,
        colors = SliderDefaults.colors(thumbColor = ChessOnBackground, inactiveTrackColor = ChessOutline),
    )
}

@Composable
@Suppress("FunctionNaming") // Unit-returning composables use PascalCase.
internal fun SettingsSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
) {
    val state = remember(valueRange, steps) {
        SliderState(value, steps, valueRange)
    }
    SideEffect { state.value = value }
    Slider(
        state = state,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
    )
}
