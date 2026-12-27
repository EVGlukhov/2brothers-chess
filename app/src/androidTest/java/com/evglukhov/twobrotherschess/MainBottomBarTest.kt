package com.evglukhov.twobrotherschess

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.ui.kit.MainBottomBar
import com.evglukhov.twobrotherschess.ui.kit.MainTab
import com.evglukhov.twobrotherschess.ui.theme.TwoBrothersChessTheme
import org.junit.Rule
import org.junit.Test

class MainBottomBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun narrowBarFollowsSelection() {
        val tab = mutableStateOf(MainTab.Play)
        compose.setContent {
            TwoBrothersChessTheme {
                Box(Modifier.requiredWidth(320.dp)) {
                    MainBottomBar(tab.value, { tab.value = MainTab.Home },
                        { tab.value = MainTab.Play }, { tab.value = MainTab.Settings })
                }
            }
        }
        compose.onNodeWithText("Play").assertIsSelected()
        for (label in listOf("Home", "Settings", "Play")) {
            compose.onNodeWithText(label).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
                .performClick().assertIsSelected()
        }
        compose.onNodeWithText("Practice").assertIsNotEnabled()
        compose.onNodeWithText("Stats").assertIsNotEnabled()
    }
}
