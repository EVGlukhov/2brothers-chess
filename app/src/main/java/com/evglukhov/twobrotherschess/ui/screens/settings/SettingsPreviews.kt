package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.evglukhov.twobrotherschess.ui.theme.ChessBackground
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme

@Preview(device = "spec:width=360dp,height=1000dp,dpi=160")
@Composable
private fun ProfilePreview() {
    TwoBrothersChessTheme {
        SettingsPanel(Setting.Profile, AppPreferences(playerName = "Alex Glukhov"), "1.0", {}, {})
    }
}

@Preview(device = "spec:width=360dp,height=1100dp,dpi=160")
@Composable
private fun PortraitPreview() {
    TwoBrothersChessTheme {
        SettingsPanel(Setting.Profile, AppPreferences(playerName = "Alex").updated(Preference.Avatar, PORTRAITS), "1.0", {}, {})
    }
}

@Preview(device = "spec:width=340dp,height=900dp,dpi=160")
@Composable
private fun CustomPhotoPreview() {
    TwoBrothersChessTheme {
        SettingsPanel(Setting.Profile, AppPreferences().updated(Preference.Avatar, CUSTOM_PHOTO), "1.0", {}, {})
    }
}

@Preview(device = "spec:width=360dp,height=660dp,dpi=160")
@Composable
private fun BoardViewPreview() {
    TwoBrothersChessTheme {
        SettingsPanel(Setting.BoardView, AppPreferences().updated(Preference.Dimensions, 1), "1.0", {}, {})
    }
}

@Preview(widthDp = 390, heightDp = 850, device = "spec:width=390dp,height=850dp,dpi=160")
@Composable
private fun SettingsPreview() {
    TwoBrothersChessTheme {
        SettingsScreen(Modifier.background(ChessBackground), AppPreferences(), "1.0", {}, {}, {})
    }
}

@Preview(device = "spec:width=340dp,height=720dp,dpi=160")
@Composable
private fun BoardOptionsPreview() {
    TwoBrothersChessTheme { SettingsPanel(Setting.Board, AppPreferences(), "1.0", {}, {}) }
}

@Preview(device = "spec:width=340dp,height=520dp,dpi=160")
@Composable
private fun ThemeOptionsPreview() {
    TwoBrothersChessTheme { SettingsPanel(Setting.Theme, AppPreferences(), "1.0", {}, {}) }
}