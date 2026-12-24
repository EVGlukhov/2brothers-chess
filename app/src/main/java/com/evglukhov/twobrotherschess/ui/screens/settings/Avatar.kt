package com.evglukhov.twobrotherschess.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.evglukhov.twobrotherschess.R
import com.evglukhov.twobrotherschess.ui.theme.*

internal const val INITIALS = -1
internal const val PORTRAITS = 16
internal const val CUSTOM_PHOTO = 40
internal const val NAME_LIMIT = 20

internal fun String.takePlayerName(): String =
    if (codePointCount(0, length) <= NAME_LIMIT) this else substring(0, offsetByCodePoints(0, NAME_LIMIT))

internal fun initials(name: String): String {
    val words = name.splitToSequence(Regex("[\\s\\p{Z}]+")).filter(String::isNotEmpty).toList()
    return buildString {
        if (words.isNotEmpty()) appendCodePoint(Character.toUpperCase(words.first().codePointAt(0)))
        if (words.size > 1) appendCodePoint(Character.toUpperCase(words.last().codePointAt(0)))
    }
}

// Centres of the tiles on the original 1536 × 1024 artwork.
private val symbolX = intArrayOf(226, 309, 391, 474)
private val symbolY = intArrayOf(558, 623, 689, 756)
private val portraitX = intArrayOf(618, 708, 798, 888, 978, 1068)
private val portraitY = intArrayOf(557, 627, 698, 770)

@Composable
internal fun PresetAvatar(index: Int, modifier: Modifier, sheet: ImageBitmap = ImageBitmap.imageResource(R.drawable.profile_atlas)) {
    val symbol = index < PORTRAITS
    val position = if (symbol) index else index - PORTRAITS
    val columns = if (symbol) symbolX else portraitX
    val rows = if (symbol) symbolY else portraitY
    val radius = if (symbol) 25 else 30
    val start = IntOffset(columns[position % columns.size] - radius, rows[position / columns.size] - radius)
    Canvas(modifier) {
        drawImage(sheet, start, IntSize(radius * 2, radius * 2),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
    }
}

@Composable
internal fun PlayerAvatar(prefs: AppPreferences, diameter: Dp) {
    val index = prefs[Preference.Avatar]
    val photo = if (index == CUSTOM_PHOTO) prefs.photo else null
    val bitmap = rememberPhoto(photo?.id)
    Box(
        Modifier.size(diameter).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF995114), ChessSurfaceVariant)))
            .border(1.dp, ChessAccent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            index in 0 until CUSTOM_PHOTO -> PresetAvatar(index, Modifier.fillMaxSize())
            photo != null && bitmap != null -> CroppedPhoto(bitmap, photo, Modifier.fillMaxSize())
            else -> {
                val letters = initials(prefs.playerName)
                if (letters.isEmpty()) SettingIcon(Setting.Profile, diameter * .58f)
                else Text(letters, color = ChessOnBackground, fontWeight = FontWeight.Bold,
                    fontSize = (diameter.value * .39f).sp, lineHeight = (diameter.value * .48f).sp, maxLines = 1)
            }
        }
    }
}