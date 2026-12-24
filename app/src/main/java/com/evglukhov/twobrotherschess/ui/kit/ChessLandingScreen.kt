package com.evglukhov.twobrotherschess.ui.kit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ChessLandingScreen(
    modifier: Modifier,
    title: String? = null,
    onMenuClick: (() -> Unit)? = null,
    description: @Composable ColumnScope.() -> Unit = {},
    action: @Composable () -> Unit = {},
) {
    Column(
        modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ChessUi.inset, vertical = ChessUi.topInset),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (ChessUi.compact) 16.dp else 24.dp),
    ) {
        ChessTopBar(title, onMenuClick, showMenuIcon = false)
        description()
        action()
    }
}
