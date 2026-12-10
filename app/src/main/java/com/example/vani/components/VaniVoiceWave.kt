package com.example.vani.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.vani.theme.VaniTheme
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Siri-style voice wave (Home mic + listening overlay).
 *
 * Performance notes (why it no longer lags):
 *  - brushes, strokes, x positions and the edge falloff are computed ONCE per size (drawWithCache)
 *  - Path objects are reused every frame (rewind) instead of created
 *  - the frame clock is only read in the draw phase, so nothing recomposes or re-measures
 *  - the offscreen layer is used only in dark mode (needed for the glow blending)
 *
 * @param level   0..1, how active the wave is (0 = flat line)
 * @param speed   1f = normal speed
 * @param layers  how many wave layers to draw (1..4). Fewer = lighter.
 */
@Composable
fun VaniVoiceWave(
    modifier: Modifier = Modifier,
    level: Float = 1f,
    speed: Float = 1f,
    layers: Int = 4,
) {
    val c = VaniTheme.colors
    val dark = c.isDark

    // seconds since the wave appeared, ticks every frame
    val time = produceState(0f) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                value += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }

    val smoothLevel = animateFloatAsState(level.coerceIn(0f, 1f), tween(400), label = "waveLevel")

    val specs = remember(dark, c.primary, c.primaryLight, layers) {
        val blue = Color(0xFF4F8BFF)
        val pink = Color(0xFFD16BFF)
        val cyan = Color(0xFF4FD8FF)
        listOf(
            // main bright wave first, so it is kept when fewer layers are asked for
            WaveLayer(1.9f, 0.80f, 0.8f, 1.1f, 1.0f, 1.00f, listOf(c.primaryLight, c.primary, c.primaryLight), 0.22f, true),
            WaveLayer(1.6f, 0.55f, 0.0f, 0.9f, 0.0f, 0.85f, listOf(blue, c.primary, pink), 0.16f, false),
            WaveLayer(2.3f, -0.70f, 1.7f, 1.3f, 2.1f, 0.70f, listOf(pink, c.primaryLight, blue), 0.14f, false),
            WaveLayer(3.1f, 0.95f, 3.3f, 1.7f, 4.0f, 0.55f, listOf(cyan, blue, c.primaryLight), 0.12f, false),
        ).take(layers.coerceIn(1, 4)).reversed() // draw back layers first, main on top
    }

    val layerModifier = if (dark) {
        Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    } else Modifier

    Spacer(
        modifier
            .then(layerModifier)
            .drawWithCache {
                // ----- everything here runs only when the size changes -----
                val w = size.width
                val mid = size.height / 2f
                val maxAmp = size.height / 2f * 0.92f
                val step = 3.dp.toPx()
                val count = (w / step).toInt() + 1

                val xs = FloatArray(count + 1) { i -> (i * step).coerceAtMost(w) }
                val falloff = FloatArray(count + 1) { i -> attenuation(xs[i] / w) }
                val nxs = FloatArray(count + 1) { i -> xs[i] / w }
                val ys = FloatArray(count + 1)

                val top = Path()
                val bottom = Path()
                val ribbon = Path()

                val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
                val glowStroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val edgeStroke = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val thinStroke = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val coreStroke = Stroke(0.9.dp.toPx(), cap = StrokeCap.Round)
                val glowAlpha = if (dark) 0.22f else 0.12f

                val baseline = Brush.horizontalGradient(
                    listOf(Color.Transparent, c.primary.copy(alpha = 0.35f), Color.Transparent)
                )
                val core = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.85f else 0.6f), Color.Transparent)
                )
                val edges = specs.map {
                    Brush.horizontalGradient(listOf(Color.Transparent) + it.colors + listOf(Color.Transparent))
                }
                val fills = specs.map { layer ->
                    Brush.horizontalGradient(
                        listOf(Color.Transparent) +
                                layer.colors.map { it.copy(alpha = layer.fillAlpha) } +
                                listOf(Color.Transparent)
                    )
                }
                val twoPi = 2f * PI.toFloat()

                onDrawBehind {
                    // ----- per frame: only math + reused paths -----
                    val t = time.value * speed
                    val lvl = smoothLevel.value

                    drawLine(baseline, Offset(0f, mid), Offset(w, mid), strokeWidth = 1.dp.toPx())
                    if (lvl < 0.01f) return@onDrawBehind

                    specs.forEachIndexed { index, layer ->
                        val breathing = 0.5f + 0.5f * sin(t * layer.modSpeed + layer.modOffset)
                        val amp = maxAmp * lvl * layer.ampScale * (0.25f + 0.75f * breathing)
                        if (amp < 0.5f) return@forEachIndexed

                        val shift = -t * layer.speed * twoPi + layer.phase
                        for (i in 0..count) {
                            ys[i] = amp * falloff[i] * sin(nxs[i] * layer.freq * twoPi + shift)
                        }

                        top.rewind(); bottom.rewind(); ribbon.rewind()
                        top.moveTo(xs[0], mid - ys[0])
                        bottom.moveTo(xs[0], mid + ys[0])
                        ribbon.moveTo(xs[0], mid - ys[0])
                        for (i in 1..count) {
                            top.lineTo(xs[i], mid - ys[i])
                            bottom.lineTo(xs[i], mid + ys[i])
                            ribbon.lineTo(xs[i], mid - ys[i])
                        }
                        for (i in count downTo 0) ribbon.lineTo(xs[i], mid + ys[i])
                        ribbon.close()

                        val edge = edges[index]

                        drawPath(ribbon, fills[index], blendMode = blend)

                        // glow only on the main wave (glow is the most expensive part)
                        if (layer.main) {
                            drawPath(top, edge, alpha = glowAlpha, style = glowStroke, blendMode = blend)
                            drawPath(bottom, edge, alpha = glowAlpha, style = glowStroke, blendMode = blend)
                        }
                        drawPath(top, edge, alpha = 0.95f, style = edgeStroke, blendMode = blend)
                        drawPath(bottom, edge, alpha = 0.55f, style = thinStroke, blendMode = blend)
                        if (layer.main) {
                            drawPath(top, core, style = coreStroke, blendMode = blend)
                        }
                    }
                }
            }
    )
}

private class WaveLayer(
    val freq: Float,        // how many waves across the width
    val speed: Float,       // travel speed (negative = other direction)
    val phase: Float,       // start offset
    val modSpeed: Float,    // how fast it swells/shrinks
    val modOffset: Float,   // swell timing offset
    val ampScale: Float,    // max height of this layer
    val colors: List<Color>,
    val fillAlpha: Float,
    val main: Boolean,      // main wave gets glow + white core
)

/** Siri falloff: full height in the middle, flat at both ends. */
private fun attenuation(nx: Float): Float {
    val x = nx * 4f - 2f
    val k = 4f
    return (k / (k + x.pow(4))).pow(k)
}