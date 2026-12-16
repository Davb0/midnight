/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One drifting blob: where it rests, how far and how fast it wanders, and how much it breathes. */
private class FlowBlob(
    val x: Float,
    val y: Float,
    val radius: Float,
    val driftX: Float,
    val driftY: Float,
    val periodMs: Float,
    val phase: Float,
    val alpha: Float,
)

// Positions are fractions of the player size, tuned to the Midnight player mockup.
private val FlowBlobs =
    listOf(
        FlowBlob(x = 0.42f, y = 0.24f, radius = 0.62f, driftX = 0.26f, driftY = 0.16f, periodMs = 22_000f, phase = 0f, alpha = 1f),
        FlowBlob(x = 0.88f, y = 0.62f, radius = 0.5f, driftX = 0.34f, driftY = 0.12f, periodMs = 18_000f, phase = 1.7f, alpha = 0.78f),
        FlowBlob(x = 0.36f, y = 0.88f, radius = 0.56f, driftX = 0.22f, driftY = 0.15f, periodMs = 26_000f, phase = 3.1f, alpha = 0.88f),
        FlowBlob(x = 0.96f, y = 0.2f, radius = 0.36f, driftX = 0.16f, driftY = 0.2f, periodMs = 15_000f, phase = 4.4f, alpha = 0.55f),
    )

private val FlowBaseDark = Color(0xFF07070A)
private val FlowBaseLight = Color(0xFFF2F2F5)

/**
 * Four colors around the artwork's hue: a deep base, a bright neighbour on each side and a light accent.
 * Grey artwork keeps its low chroma so black and white covers stay calm.
 */
internal fun flowPalette(
    seed: Color,
    light: Boolean,
): List<Color> {
    val hct = Hct.fromInt(seed.toArgb())
    val chroma = max(hct.chroma, 6.0)

    fun tone(
        hueShift: Double,
        chromaScale: Double,
        tone: Double,
    ) = Color(Hct.from((hct.hue + hueShift + 360.0) % 360.0, min(chroma * chromaScale, 84.0), tone).toInt())

    return if (light) {
        listOf(tone(0.0, 1.1, 78.0), tone(38.0, 1.4, 84.0), tone(-38.0, 1.1, 74.0), tone(76.0, 1.2, 88.0))
    } else {
        listOf(tone(0.0, 1.2, 34.0), tone(38.0, 1.6, 62.0), tone(-38.0, 1.3, 40.0), tone(76.0, 1.4, 70.0))
    }
}

/**
 * Soft color blobs that drift and breathe behind the player, like the Midnight design.
 * [timeMs] is read only while drawing, so a running clock redraws without recomposing.
 */
@Composable
internal fun FlowBlobsCanvas(
    seed: Color,
    light: Boolean,
    timeMs: () -> Long,
    modifier: Modifier = Modifier,
) {
    val target = remember(seed, light) { flowPalette(seed, light) }
    val colors: List<State<Color>> =
        target.mapIndexed { index, color ->
            animateColorAsState(color, tween(1200), label = "flowBlob$index")
        }
    val base = if (light) FlowBaseLight else FlowBaseDark
    val scrim = if (light) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.22f)
    Canvas(modifier) {
        drawRect(base)
        val t = timeMs().toFloat()
        val unit = max(size.width * 0.85f, size.height * 0.38f)
        FlowBlobs.forEachIndexed { index, blob ->
            val angle = (2f * PI.toFloat() * t / blob.periodMs) + blob.phase
            val center =
                Offset(
                    x = size.width * blob.x + size.width * blob.driftX * sin(angle),
                    y = size.height * blob.y + size.height * blob.driftY * cos(angle * 0.8f),
                )
            val radius = unit * blob.radius * (1f + 0.12f * sin(angle * 1.3f))
            val color = colors[index].value.copy(alpha = blob.alpha)
            translate(center.x, center.y) {
                rotate(degrees = angle * 57.3f * 0.35f, pivot = Offset.Zero) {
                    scale(scaleX = 1f + 0.18f * sin(angle * 0.9f), scaleY = 1f + 0.18f * cos(angle * 1.1f), pivot = Offset.Zero) {
                        drawCircle(
                            brush =
                                Brush.radialGradient(
                                    0f to color,
                                    0.45f to color.copy(alpha = color.alpha * 0.7f),
                                    1f to color.copy(alpha = 0f),
                                    center = Offset.Zero,
                                    radius = radius,
                                ),
                            radius = radius,
                            center = Offset.Zero,
                        )
                    }
                }
            }
        }
        drawRect(scrim)
    }
}
