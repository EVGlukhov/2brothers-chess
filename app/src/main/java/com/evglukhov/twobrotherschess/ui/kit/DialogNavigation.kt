package com.evglukhov.twobrotherschess.ui.kit

import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

@Composable
internal fun HideDialogNavigationBars() {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return

    // On older Android versions the focused dialog owns the system UI flags.
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        fun hideNavigation() {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        }

        hideNavigation()
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
            if (focused) hideNavigation()
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
        }
    }
}
