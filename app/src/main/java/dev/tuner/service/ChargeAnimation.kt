package dev.tuner.service

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.ChargeStyle
import dev.tuner.Prefs
import dev.tuner.accentColor
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ChargeAnimation(m: ChargeModule) {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val accent = settings.accentColor()

    // Fade the whole thing in and out.
    val shown by animateFloatAsState(if (m.visible) 1f else 0f, tween(if (m.visible) 260 else 300), label = "shown")
    // The fill sweeps from empty up to the real level, and the number counts with it.
    val fill = remember { Animatable(0f) }
    LaunchedEffect(m.level) {
        fill.snapTo(0f)
        fill.animateTo(m.level / 100f, tween(1100, easing = FastOutSlowInEasing))
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown }
            .background(Color.Black.copy(alpha = 0.9f))
            .clickable(remember { MutableInteractionSource() }, indication = null) { m.dismiss() },
        contentAlignment = Alignment.Center,
    ) {
        val scale = 0.85f + 0.15f * shown
        Box(Modifier.size(280.dp).graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) {
            when (settings.chargeStyle) {
                ChargeStyle.RING -> RingArt(fill.value, accent)
                ChargeStyle.WAVE -> WaveArt(fill.value, accent)
                ChargeStyle.PULSE -> PulseArt(accent)
            }
            Readout(fill.value, m.watts, accent, onFill = settings.chargeStyle == ChargeStyle.WAVE)
        }
    }
}

@Composable
private fun Readout(fraction: Float, watts: Float, accent: Color, onFill: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${(fraction * 100).roundToInt()}", color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light)
            Text("%", color = Color.White.copy(alpha = 0.7f), fontSize = 24.sp, modifier = Modifier.graphicsLayer { translationY = -22f })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Bolt, null, tint = if (onFill) Color.White else accent, modifier = Modifier.size(18.dp))
            Text(
                if (watts > 0f) "Charging · ${watts.roundToInt()} W" else "Charging",
                color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp,
            )
        }
    }
}

/** A thick arc that sweeps round to the battery level, with a soft glow under it. */
@Composable
private fun RingArt(fraction: Float, accent: Color) {
    val spin = rememberInfiniteTransition(label = "ring")
    val glow by spin.animateFloat(0.35f, 0.7f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "glow")
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 18.dp.toPx()
        val inset = stroke / 2 + 12.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        drawArc(Color.White.copy(alpha = 0.08f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
        // Glow: the same arc, wider and faint.
        drawArc(
            accent.copy(alpha = glow * 0.35f), -90f, 360f * fraction, false, topLeft, arcSize,
            style = Stroke(stroke * 2.4f, cap = StrokeCap.Round),
        )
        drawArc(
            Brush.sweepGradient(listOf(accent.copy(alpha = 0.6f), accent, accent.copy(alpha = 0.6f))),
            -90f, 360f * fraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** A circle filling with liquid up to the battery level, with two waves rolling across the top. */
@Composable
private fun WaveArt(fraction: Float, accent: Color) {
    val t = rememberInfiniteTransition(label = "wave")
    val phase by t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "phase")
    Canvas(Modifier.fillMaxSize()) {
        val r = min(size.width, size.height) / 2 - 8.dp.toPx()
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(Color.White.copy(alpha = 0.08f), r, c)
        val clip = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
        val level = c.y + r - 2 * r * fraction
        val amp = 10.dp.toPx() * (if (fraction in 0.02f..0.98f) 1f else 0.3f)
        clipPath(clip) {
            drawWave(level, amp, phase + 1.4f, accent.copy(alpha = 0.45f))
            drawWave(level, amp, phase, accent)
        }
        drawCircle(accent.copy(alpha = 0.5f), r, c, style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.drawWave(level: Float, amp: Float, phase: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        val step = 6f
        while (x <= size.width) {
            lineTo(x, level + amp * sin(x / size.width * 2 * PI.toFloat() * 1.3f + phase))
            x += step
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

/** Rings that keep rippling outwards from the middle. */
@Composable
private fun PulseArt(accent: Color) {
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "p")
    Canvas(Modifier.fillMaxSize()) {
        val maxR = min(size.width, size.height) / 2
        val c = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 3) {
            val f = (p + i / 3f) % 1f
            drawCircle(accent.copy(alpha = (1f - f) * 0.55f), maxR * (0.45f + 0.55f * f), c, style = Stroke(3.dp.toPx()))
        }
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent), c, maxR * 0.6f), maxR * 0.6f, c)
    }
}
