package com.evglukhov.twobrotherschess.ui.screens.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.kit.ChessUi
import com.evglukhov.twobrotherschess.ui.theme.*
import kotlinx.coroutines.*

@Composable
internal fun PhotoEditor(photo: ProfilePhoto?, onChange: (ProfilePhoto?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val change by rememberUpdatedState(onChange)
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            loading = true
            error = 0
            var pending: ProfilePhoto? = null
            try {
                withContext(Dispatchers.IO) { pending = importPhoto(context, uri) }
                change(pending)
                pending = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: PhotoTooLarge) {
                error = R.string.profile_large
            } catch (_: Exception) {
                error = R.string.profile_invalid
            } finally {
                loading = false
                pending?.let { withContext(NonCancellable + Dispatchers.IO) { context.avatarFile(it.id).delete() } }
            }
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().clip(ChessUi.shape).background(ChessSurfaceVariant)
                .border(1.dp, ChessAccent, ChessUi.shape)
                .clickable(enabled = !loading) { picker.launch(arrayOf("image/jpeg", "image/png", "image/webp")) }
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(28.dp))
            else Text("+", style = MaterialTheme.typography.headlineMedium, color = ChessPrimary)
            Text(stringResource(R.string.profile_upload), color = ChessOnBackground,
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(stringResource(R.string.profile_formats), color = ChessMutedText,
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
        if (error != 0) Text(stringResource(error), color = MaterialTheme.colorScheme.error)
        if (photo != null) {
            val removeLabel = stringResource(R.string.profile_remove)
            val bitmap = rememberPhoto(photo.id)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(photo.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, color = ChessOnBackground)
                Text(Formatter.formatShortFileSize(context, photo.bytes.toLong()), color = ChessMutedText)
                IconButton(onClick = { change(null) }) {
                    Text("×", color = ChessOnBackground, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = removeLabel })
                }
            }
            if (bitmap != null) {
                var current by remember(photo.id) { mutableStateOf(photo) }
                fun transform(dx: Float, dy: Float, scale: Float) {
                    current = current.transform(bitmap.width, bitmap.height, dx, dy, scale)
                    change(current)
                }
                CroppedPhoto(bitmap, current, Modifier.size(186.dp).clip(CircleShape)
                    .border(2.dp, ChessPrimary, CircleShape)
                    .pointerInput(bitmap) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            transform(pan.x / size.width, pan.y / size.height, zoom)
                        }
                    })
                SettingsSlider(current.zoom, { transform(0f, 0f, it / current.zoom) }, valueRange = 1f..5f)
                Text(stringResource(R.string.profile_crop), color = ChessMutedText,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
    }
}