package com.evglukhov.twobrotherschess.ui.screens.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.core.graphics.PathParser

// All silhouettes use the same 48-unit view box and baseline.
private fun path(data: String) = PathParser.createPathFromPathData(data).asComposePath()

private val silhouettes by lazy {
    mapOf(
        'p' to path("M13 38 Q13 33 19 29 L19 26 Q13 25 17 20 L19 19 A8 8 0 1 1 29 19 L31 20 Q35 25 29 26 L29 29 Q35 33 35 38Z"),
        'r' to path("M10 38 L15 32 L15 19 L10 15 V6 H17 V11 H21 V6 H27 V11 H31 V6 H38 V15 L33 19 V32 L38 38Z"),
        'n' to path("M10 38 Q10 31 18 26 L24 20 L17 21 L12 25 L6 21 L13 10 L17 9 L17 3 L24 7 Q39 9 37 31 L39 38Z"),
        'b' to path("M10 38 Q13 34 19 32 L19 28 Q12 26 15 18 Q16 14 22 9 A3 3 0 1 1 26 9 Q37 18 33 24 L29 28 V32 Q35 34 38 38Z"),
        'q' to path("M10 38 Q17 32 14 26 L6 12 L17 20 L15 7 L22 18 L24 4 L27 18 L33 7 L31 20 L42 12 L34 26 Q31 32 38 38Z"),
        'k' to path("M10 38 Q15 34 14 28 Q3 17 12 14 Q18 12 23 19 L21 10 H17 V6 H21 V2 H27 V6 H31 V10 H27 L25 19 Q30 12 36 14 Q45 17 34 28 Q33 34 38 38Z"),
    )
}

private val details by lazy {
    mapOf(
        'p' to path("M18 25 H30"),
        'r' to path("M12 16 H36 M16 20 H32 M15 32 H33"),
        'n' to path("M17 14 L19 13 M26 12 Q34 17 32 29 M10 20 L11 19"),
        'b' to path("M19 27 H29 M19 31 H29 M20 13 L25 20"),
        'q' to path("M14 26 Q24 23 34 26 M15 30 Q24 27 33 30"),
        'k' to path("M14 28 Q24 24 34 28 M15 32 Q24 28 33 32 M24 19 V25"),
    )
}

private val base by lazy { path("M11 37 H37 Q41 38 41 43 H7 Q7 38 11 37Z") }

@Composable
internal fun PieceArt(piece: Char) {
    val type = piece.lowercaseChar()
    val white = piece.isUpperCase()
    val ink = Color(0xFF241308)
    val cream = Color(0xFFFFE6B9)
    val fill = remember(white) {
        Brush.linearGradient(
            if (white) listOf(Color.White, cream, Color(0xFFC78945))
            else listOf(Color(0xFF81573A), Color(0xFF2C1A13), Color(0xFF100B08)),
            Offset(8f, 4f), Offset(36f, 44f),
        )
    }
    Canvas(Modifier.fillMaxSize(.94f)) {
        scale(size.minDimension / 48, pivot = Offset.Zero) {
            val edge = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val body = silhouettes.getValue(type)
            drawPath(body, fill)
            drawPath(body, if (white) ink else cream, style = edge)
            drawPath(details.getValue(type), if (white) ink else cream, style = edge)
            drawPath(base, fill)
            drawPath(base, if (white) ink else cream, style = edge)
        }
    }
}