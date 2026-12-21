package com.uzumakimods.glassplayer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalGlass = compositionLocalOf { 0.12f }

/** Liquid-glass surface: translucent gradient fill, specular edge, soft top highlight. */
@Composable
fun Modifier.glass(shape: Shape, boost: Float = 0f): Modifier {
    val s = LocalGlass.current + boost
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = (s + 0.06f).coerceIn(0f, 0.6f)),
                    Color.White.copy(alpha = (s * 0.55f).coerceIn(0f, 0.6f))
                )
            )
        )
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(0.65f), Color.White.copy(0.06f), Color.White.copy(0.32f))
            ),
            shape
        )
}

@Composable
fun Backdrop(song: Song?, accent: Color, useArt: Boolean) {
    val ctx = LocalContext.current
    val art by produceState<ImageBitmap?>(null, song?.id, song?.albumId, useArt) {
        value = if (song != null && useArt) Art.load(ctx, song) else null
    }
    val t = rememberInfiniteTransition(label = "aurora")
    val p by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "p"
    )
    Box(Modifier.fillMaxSize().background(Color(0xFF06060A))) {
        Crossfade(targetState = art, label = "art") { b ->
            if (b != null) {
                Image(
                    bitmap = b,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = 1.4f; scaleY = 1.4f }
                        .blur(60.dp, BlurredEdgeTreatment.Unbounded)
                        .alpha(0.6f)
                )
            }
        }
        Canvas(Modifier.fillMaxSize().blur(70.dp, BlurredEdgeTreatment.Unbounded)) {
            val w = size.width
            val h = size.height
            drawCircle(accent.copy(0.42f), w * 0.6f, Offset(w * (0.2f + 0.5f * p), h * (0.15f + 0.1f * p)))
            drawCircle(Color(0xFF3B5BFF).copy(0.30f), w * 0.55f, Offset(w * (0.9f - 0.5f * p), h * (0.6f + 0.2f * p)))
            drawCircle(Color(0xFFB04DFF).copy(0.25f), w * 0.5f, Offset(w * (0.3f + 0.3f * p), h * (0.9f - 0.15f * p)))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(0.25f), Color.Black.copy(0.6f)))
            )
        )
    }
}

@Composable
fun ArtImage(song: Song?, modifier: Modifier, accent: Color, corner: Dp = 16.dp) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, song?.id, song?.albumId) {
        value = if (song == null) null else Art.load(ctx, song)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(Brush.linearGradient(listOf(accent.copy(0.55f), Color(0xFF1B1B2A)))),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(bitmap = b, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(0.7f))
        }
    }
}
