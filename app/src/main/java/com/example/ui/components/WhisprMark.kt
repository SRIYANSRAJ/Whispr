package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprAccentDeep
import com.example.ui.theme.WhisprInk

/** The Whispr logo: a gradient disc with five soft waveform bars. */
@Composable
fun WhisprMark(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(WhisprAccent, WhisprAccentDeep))
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.5f)) {
            val bars = listOf(0.30f, 0.62f, 0.95f, 0.62f, 0.30f)
            val barW = this.size.width / 9f
            val step = this.size.width / 5f
            bars.forEachIndexed { idx, frac ->
                val bh = this.size.height * frac
                val x = idx * step + (step - barW) / 2f
                val y = (this.size.height - bh) / 2f
                drawRoundRect(
                    color = WhisprInk,
                    topLeft = Offset(x, y),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}
