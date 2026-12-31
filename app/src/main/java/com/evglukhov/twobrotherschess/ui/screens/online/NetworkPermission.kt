package com.evglukhov.twobrotherschess.ui.screens.online

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.evglukhov.twobrotherschess.R

private const val LOCAL_NETWORK_API = 37

private enum class Prompt { Explain, Settings }

@Composable
internal fun rememberNetworkAction(): (() -> Unit) -> Unit {
    val activity = requireNotNull(LocalActivity.current)
    val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var prompt by remember { mutableStateOf<Prompt?>(null) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.invoke()
        else if (!activity.shouldShowRequestPermissionRationale(permission)) prompt = Prompt.Settings
        pending = null
    }
    prompt?.let { mode ->
        val dismiss = { prompt = null; pending = null }
        AlertDialog(
            onDismissRequest = dismiss,
            text = { Text(stringResource(R.string.lan_permission)) },
            confirmButton = {
                TextButton(onClick = {
                    prompt = null
                    if (mode == Prompt.Explain) request.launch(permission)
                    else activity.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${activity.packageName}")
                        )
                    )
                }) {
                    Text(stringResource(if (mode == Prompt.Explain) android.R.string.ok else R.string.nav_settings))
                }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } },
        )
    }
    return { action ->
        val granted = Build.VERSION.SDK_INT < LOCAL_NETWORK_API ||
            activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pending = action
            if (activity.shouldShowRequestPermissionRationale(permission)) prompt = Prompt.Explain
            else request.launch(permission)
        }
    }
}
