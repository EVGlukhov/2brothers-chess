package com.evglukhov.twobrotherschess.ui.screens.board

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import com.evglukhov.twobrotherschess.R

@Composable
internal fun WoodenBoard(
    modifier: Modifier,
    flipped: Boolean,
    coordinates: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val walnut = ImageBitmap.imageResource(R.drawable.board_walnut)
    val maple = ImageBitmap.imageResource(R.drawable.board_maple)
    BoxWithConstraints(modifier) {
        val units = if (coordinates) 9.7f else 9f
        val cell = maxWidth / units
        val margin = if (coordinates) cell * .7f else cell * 0f
        val rail = cell / 2
        Column(
            Modifier.fillMaxSize().drawWithCache {
                val step = size.minDimension / units
                val gutter = margin.toPx()
                val side = 9 * step
                val edge = step / 2
                val gold = Color(0xFFFFBD43)
                val frame = Brush.linearGradient(
                    listOf(Color(0xC68A401C), Color(0xB2391406), Color(0xCB602507)),
                    Offset.Zero, Offset(side, side)
                )
                val brass = Brush.linearGradient(
                    listOf(Color(0xFFB26716), gold, Color(0xFFD98B20), Color(0xFFFFCC60)),
                    Offset.Zero, Offset(side, side)
                )
                val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = step * .47f
                    textAlign = Paint.Align.CENTER
                    color = 0xFFFFE3AD.toInt()
                    setShadowLayer(step * .05f, 0f, step * .03f, 0xFF100601.toInt())
                }
                val baseline = -(label.ascent() + label.descent()) / 2
                val pixels = IntSize(side.toInt(), side.toInt())
                val woodSize = IntSize((step * 8).toInt(), (step * 8).toInt())
                val tile = Size(step, step)
                val radius = CornerRadius(step * .12f)
                onDrawBehind {
                    translate(left = gutter) {
                        drawImage(walnut, dstSize = pixels)
                        drawRoundRect(frame, size = Size(side, side), cornerRadius = radius)
                        drawRoundRect(Color(0xFF230C03), size = Size(side, side),
                            cornerRadius = radius, style = Stroke(step * .065f))
                        drawRoundRect(Color(0xFFA85923), Offset(step * .04f, step * .04f),
                            Size(side - step * .08f, side - step * .08f), radius, Stroke(step * .024f))

                        val line = step * .27f
                        val inset = Offset(line, line)
                        val trim = Size(side - 2 * line, side - 2 * line)
                        drawRect(Color(0xFF240A00), inset, trim, style = Stroke(step * .094f))
                        drawRect(brass, inset, trim, style = Stroke(step * .034f))
                        for (i in 0..7) {
                            val center = (i + 1) * step
                            for (v in listOf(line, side - line)) {
                                drawCircle(gold, step * .055f, Offset(center, v))
                                drawCircle(gold, step * .055f, Offset(v, center))
                            }
                            if (coordinates) {
                                val canvas = drawContext.canvas.nativeCanvas
                                canvas.drawText(squareAt(i, 0, flipped).last().toString(),
                                    -gutter / 2, center + baseline, label)
                                canvas.drawText(squareAt(7, i, flipped).first().toString(),
                                    center, side + gutter / 2 + baseline, label)
                            }
                        }
                        val field = Size(8 * step, 8 * step)
                        drawRect(Color(0xFF1F0901), Offset(edge, edge), field, style = Stroke(step * .10f))
                        drawRect(brass, Offset(edge, edge), field, style = Stroke(step * .048f))
                        translate(edge, edge) {
                            drawImage(maple, dstSize = woodSize)
                            drawRect(Color(0x99F7AF54), size = field)
                            for (row in 0..7) for (col in 0..7) {
                                val origin = Offset(col * step, row * step)
                                val dark = (row + col) % 2 == 1
                                if (dark) {
                                    drawImage(walnut,
                                        srcOffset = androidx.compose.ui.unit.IntOffset(col * 64, row * 64),
                                        srcSize = IntSize(64, 64),
                                        dstOffset = androidx.compose.ui.unit.IntOffset(origin.x.toInt(), origin.y.toInt()),
                                        dstSize = IntSize(step.toInt() + 1, step.toInt() + 1))
                                    drawRect(Color(0xAC481500), origin, tile)
                                }
                                drawRect(if (dark) Color(0xCC210800) else Color(0x7AFFDC91),
                                    origin, tile, style = Stroke(step * .027f))
                            }
                        }
                    }
                }
            }.padding(start = margin + rail, top = rail, end = rail, bottom = margin + rail),
            content = content,
        )
    }
}
