package com.evglukhov.twobrotherschess.ui.screens

import androidx.core.net.toUri
import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.data.bluetooth.GameAlerts
import com.evglukhov.twobrotherschess.ui.kit.*

@Composable
internal fun NearbySettings(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val alerts = remember { GameAlerts(context) }
    var checked by remember { mutableStateOf(alerts.enabled && alerts.allowed()) }
    var error by remember { mutableIntStateOf(0) }
    fun enable() {
        checked = alerts.start()
        error = if (checked) 0 else R.string.nearby_unavailable
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        enable()
    }
    val background = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enable()
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (alerts.permissions.all(alerts::granted) && alerts.needsBackgroundLocation) {
            error = R.string.nearby_location
        } else enable()
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChessBackButton(onBack)
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground)
        ChessCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(stringResource(R.string.nearby_notifications), Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium)
                Switch(checked, onCheckedChange = { value ->
                    if (value) permissions.launch(alerts.permissions.toTypedArray())
                    else {
                        alerts.stop()
                        checked = false
                        error = 0
                    }
                })
            }
            ChessBodyText(stringResource(R.string.nearby_description))
            if (error != 0) {
                ChessBodyText(stringResource(error))
                TextButton(onClick = {
                    if (error == R.string.nearby_location && android.os.Build.VERSION.SDK_INT == 29) {
                        background.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    } else {
                        settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            ("package:" + context.packageName).toUri()))
                    }
                }) { Text(stringResource(R.string.nav_settings)) }
            }
        }
    }
}
