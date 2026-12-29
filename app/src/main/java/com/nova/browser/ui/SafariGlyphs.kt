package com.nova.browser

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SafariGlyph { Grid, Book, Glasses, Clock, Mic }

val WallpaperTop = Color(0xFF8FC3CC)
val WallpaperBottom = Color(0xFF22443F)

@Composable
fun SafariIcon(glyph: SafariGlyph, tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        val line = Stroke(1.8f * s, cap = StrokeCap.Round)
        fun at(x: Float, y: Float) = Offset(x * s, y * s)
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, at(x1, y1), at(x2, y2), 1.8f * s, StrokeCap.Round)
        when (glyph) {
            SafariGlyph.Grid -> for (x in 0..2) for (y in 0..2) drawRoundRect(tint, at(3f + x * 6.5f, 3f + y * 6.5f), Size(5f * s, 5f * s), CornerRadius(1.2f * s))
            SafariGlyph.Book -> {
                drawRoundRect(tint, at(2.5f, 5f), Size(9.5f * s, 14f * s), CornerRadius(2f * s), style = line)
                drawRoundRect(tint, at(12f, 5f), Size(9.5f * s, 14f * s), CornerRadius(2f * s), style = line)
            }
            SafariGlyph.Glasses -> {
                drawCircle(tint, 4f * s, at(6f, 13.5f), style = line)
                drawCircle(tint, 4f * s, at(18f, 13.5f), style = line)
                stroke(10f, 13f, 14f, 13f)
            }
            SafariGlyph.Clock -> {
                drawCircle(tint, 9f * s, at(12f, 12f), style = line)
                stroke(12f, 7f, 12f, 12f)
                stroke(12f, 12f, 8.5f, 12f)
            }
            SafariGlyph.Mic -> {
                drawRoundRect(tint, at(9f, 3f), Size(6f * s, 11f * s), CornerRadius(3f * s), style = line)
                drawArc(tint, 0f, 180f, false, at(5.5f, 5f), Size(13f * s, 13f * s), style = line)
                stroke(12f, 18f, 12f, 21f)
            }
        }
    }
}
