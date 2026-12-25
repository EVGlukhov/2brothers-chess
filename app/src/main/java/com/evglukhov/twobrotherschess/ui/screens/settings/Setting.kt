package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.ChessPrimary

internal enum class Setting(
    val title: Int,
    val prompt: Int,
    val key: Preference? = null,
    val choices: Int? = null,
) {
    Profile(R.string.settings_profile, R.string.settings_profile_hint),
    Language(R.string.settings_language, R.string.settings_language_hint, Preference.Language, R.array.settings_languages),
    Theme(R.string.settings_theme, R.string.settings_theme_hint, Preference.Theme, R.array.settings_themes),
    System(R.string.settings_system, R.string.settings_theme_hint),
    Notifications(R.string.settings_notifications, R.string.settings_notifications_hint),
    Nearby(R.string.settings_nearby, R.string.nearby_notifications),
    Rotate(R.string.settings_rotate, R.string.settings_rotate_hint, Preference.AutoRotate),
    BoardView(R.string.board_view, R.string.board_view_prompt, Preference.Dimensions, R.array.settings_dimensions),
    Board(R.string.settings_board, R.string.settings_board_hint),
    Orientation(R.string.settings_orientation, R.string.settings_orientation_hint, Preference.Orientation, R.array.settings_views),
    Legal(R.string.settings_legal, R.string.settings_legal_hint, Preference.Legal),
    Coordinates(R.string.settings_coordinates, R.string.settings_coordinates_hint, Preference.Coordinates),
    Animation(R.string.settings_animation, R.string.settings_animation_hint, Preference.Animation, R.array.settings_speeds),
    Confirm(R.string.settings_confirm, R.string.settings_confirm_hint, Preference.Confirm),
    Highlight(R.string.settings_highlight, R.string.settings_highlight_hint, Preference.Highlight),
    Voice(R.string.audio_voice, R.string.local_multiplayer),
    Sound(R.string.settings_sound, R.string.settings_sound_hint, Preference.Sound),
    Vibration(R.string.settings_vibration, R.string.settings_vibration_hint, Preference.Vibration),
    Volume(R.string.settings_volume, R.string.settings_volume_hint, Preference.Volume),
    Time(R.string.settings_time, R.string.pass_time_prompt, Preference.Time, R.array.settings_times),
    Type(R.string.settings_type, R.string.settings_type_hint, Preference.GameType, R.array.settings_types),
    Sync(R.string.settings_sync, R.string.settings_local),
    Privacy(R.string.settings_privacy, R.string.settings_local),
    About(R.string.settings_about, R.string.app_name),
}

internal val groups = listOf(
    R.string.settings_account to listOf(Setting.Profile),
    R.string.settings_general to listOf(Setting.Language, Setting.Theme, Setting.System, Setting.Notifications, Setting.Nearby, Setting.Voice),
    R.string.settings_game_board to listOf(Setting.BoardView, Setting.Board, Setting.Rotate, Setting.Orientation, Setting.Legal, Setting.Coordinates),
    R.string.settings_gameplay to listOf(Setting.Animation, Setting.Confirm, Setting.Highlight),
    R.string.settings_audio to listOf(Setting.Sound, Setting.Vibration, Setting.Volume),
    R.string.settings_defaults to listOf(Setting.Time, Setting.Type),
    R.string.settings_data to listOf(Setting.Sync, Setting.Privacy),
    R.string.settings_about to listOf(Setting.About),
)

@Composable
internal fun SettingIcon(item: Setting, size: Dp = 24.dp) {
    val path = remember(item) {
        val data = when (item) {
            Setting.Voice -> "M8,6a4,4 0,1 1,8,0v5a4,4 0,1 1,-8,0Z M5,11a7,7 0,0 0,14,0 M12,18v4 M9,22h6"
            Setting.Profile -> "M12,3a4,4 0,1 0,0.01,0 M4,21v-2q0,-5 8,-5t8,5v2Z"
            Setting.Language -> "M12,2a10,10 0,1 0,0.01,0 M2,12h20 M12,2c-6,5 -6,15 0,20c6,-5 6,-15 0,-20"
            Setting.Theme -> "M12,22A10,10 0,1 1,22,12Q22,16 17,16H14Q12,16 14,19T12,22 M7,10h.2 M11,6h.2 M16,8h.2 M18,12h.2"
            Setting.System -> "M12,7a5,5 0,1 0,.01,0 M12,1v2 M12,21v2 M1,12h2 M21,12h2 M4,4l1,1 M19,19l1,1 M4,20l1,-1 M19,5l1,-1"
            Setting.Notifications -> "M3,18h18l-2,-4v-4a7,7 0,0 0,-14,0v4Z M10,21q2,2 4,0 M12,2v1"
            Setting.Nearby -> "M6,6l12,12 -6,5V1l6,5L6,18"
            Setting.Rotate -> "M3,10a9,9 0,0 1,17,-2 M20,4v5h-5 M21,14a9,9 0,0 1,-17,2 M4,20v-5h5"
            Setting.BoardView -> "M12,2L22,7V17L12,22L2,17V7Z M2,7L12,12L22,7 M12,12V22"
            Setting.Board -> "M4,21h16 M6,18Q4,10 11,7L8,3L15,4L21,11L18,14L14,12Q12,16 17,18Z M14,8h.1"
            Setting.Orientation -> "M2,12Q12,-3 22,12Q12,27 2,12Z M12,9a3,3 0,1 0,.01,0"
            Setting.Legal -> "M13,1L4,14H11L9,23L20,10H13Z"
            Setting.Coordinates -> "M3,3h7v7H3Z M14,3h7v7h-7Z M3,14h7v7H3Z M14,14h7v7h-7Z"
            Setting.Animation -> "M3,7h17l-4,-4 M21,17H4l4,4"
            Setting.Confirm -> "M12,2a10,10 0,1 0,.01,0 M6,12l4,4 8,-9"
            Setting.Highlight -> "M2,7l10,-5 10,5 -10,5Z M2,12l10,5 10,-5 M2,17l10,5 10,-5"
            Setting.Sound -> "M3,9h4l6,-6v18l-6,-6H3Z M16,9q3,3 0,6 M19,6q6,6 0,12"
            Setting.Vibration -> "M6,3h12v18H6Z M2,7v10 M22,7v10"
            Setting.Volume -> "M3,5h9m4,0h5 M3,12h3m4,0h11 M3,19h11m4,0h3 M14,3a2,2 0,1 0,.01,0 M8,10a2,2 0,1 0,.01,0 M16,17a2,2 0,1 0,.01,0"
            Setting.Time -> "M12,5a8.5,8.5 0,1 0,.01,0 M12,9v5l3,-2 M10,2h4 M12,2v3 M18,7l2,-2"
            Setting.Type -> "M12,2l3,7 7,1 -5,5 1,7 -6,-4 -6,4 1,-7 -5,-5 7,-1Z"
            Setting.Sync -> "M6,19a4,4 0,0 1,-1,-8a7,7 0,0 1,14,-1a4.5,4.5 0,0 1,0,9Z"
            Setting.Privacy -> "M12,2l9,4v5q0,7 -9,11q-9,-4 -9,-11V6Z M8,12l3,3 5,-6"
            Setting.About -> "M12,2a10,10 0,1 0,.01,0 M12,11v6 M12,7v.2"
        }
        PathParser.createPathFromPathData(data).asComposePath()
    }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, ChessPrimary, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}