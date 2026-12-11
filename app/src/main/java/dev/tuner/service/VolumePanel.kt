package dev.tuner.service

import android.media.AudioManager
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.Prefs
import dev.tuner.Side
import dev.tuner.accentColor

internal val PanelBg = Color(0xF2141418)
internal val TrackBg = Color(0xFF2A2A31)
internal val OnPanel = Color(0xFFEDEDF2)
internal val OnPanelDim = Color(0xFF9A9AA6)

@Composable
fun VolumePanel(m: VolumeModule) {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val accent = settings.accentColor()
    val right = settings.volumeSide == Side.RIGHT

    // Always composed and laid out; only these two values change, so showing it costs nothing.
    val p by animateFloatAsState(
        if (m.visible) 1f else 0f,
        tween(durationMillis = if (m.visible) 180 else 140, easing = FastOutSlowInEasing),
        label = "panel",
    )

    run {
        Box(
            Modifier
                .graphicsLayer {
                    alpha = p
                    translationX = (1f - p) * (size.width * 0.6f) * (if (right) 1f else -1f)
                }
                .padding(8.dp)
                .shadow(16.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(PanelBg)
                .animateContentSize()
                .padding(10.dp),
        ) {
            val streams = if (m.expanded) PanelStreams else listOf(m.activeStream)
            Row(horizontalArrangement = Arrangement.spacedBy(if (m.expanded) 6.dp else 10.dp), verticalAlignment = Alignment.Bottom) {
                // Expand button sits on the inner side so it doesn't hide under the screen edge.
                if (right) ExpandColumn(m, right)
                streams.forEach { s ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val level = m.levels[s]
                        // The last value this slider asked for, so a drag only calls set() when it changes.
                        var requested by remember(s) { mutableIntStateOf(Int.MIN_VALUE) }
                        VerticalSlider(
                            width = if (m.expanded) 46.dp else 54.dp,
                            fraction = level?.fraction ?: 0f,
                            accent = accent,
                            icon = streamIcon(s, m.ringerMode),
                            onFraction = { f ->
                                level ?: return@VerticalSlider
                                val v = level.min + Math.round(f * (level.max - level.min))
                                if (v != requested && v != level.current) {
                                    requested = v
                                    m.set(s, v)
                                } else {
                                    m.keepOpen()
                                }
                            },
                        )
                        if (m.expanded) Text(VolumeModule.streamName(s), color = OnPanelDim, fontSize = 10.sp, maxLines = 1)
                    }
                }
                if (!right) ExpandColumn(m, right)
            }
        }
    }
}

@Composable
private fun ExpandColumn(m: VolumeModule, right: Boolean) {
    Column(
        Modifier.height(if (m.expanded) 250.dp else 222.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoundButton(ringerIcon(m.ringerMode)) { m.cycleRinger() }
        val pointsOut = right != m.expanded
        RoundButton(if (pointsOut) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight) { m.toggleExpanded() }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(TrackBg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = OnPanel, modifier = Modifier.size(20.dp)) }
}

@Composable
fun VerticalSlider(width: Dp, fraction: Float, accent: Color, icon: ImageVector, onFraction: (Float) -> Unit) {
    val shown by animateFloatAsState(fraction, spring(stiffness = 900f), label = "volume")
    Box(
        Modifier
            .width(width)
            .height(222.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(TrackBg)
            .pointerInput(Unit) {
                fun f(y: Float) = (1f - y / size.height).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onFraction(f(down.position.y))
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull() ?: break
                        if (!c.pressed) break
                        onFraction(f(c.position.y))
                        c.consume()
                    }
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(shown.coerceIn(0f, 1f))
                .background(accent),
        )
        Text(
            "${(fraction * 100).toInt()}",
            color = if (shown > 0.9f) Color.Black.copy(alpha = .7f) else OnPanelDim,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
        )
        Icon(
            icon, null,
            tint = if (shown > 0.08f) Color.Black.copy(alpha = .75f) else OnPanel,
            modifier = Modifier.padding(bottom = 14.dp).size(22.dp),
        )
    }
}

private fun streamIcon(stream: Int, ringer: Int): ImageVector = when (stream) {
    AudioManager.STREAM_MUSIC -> Icons.Rounded.MusicNote
    AudioManager.STREAM_RING -> ringerIcon(ringer)
    AudioManager.STREAM_NOTIFICATION -> Icons.Rounded.Notifications
    AudioManager.STREAM_ALARM -> Icons.Rounded.Alarm
    AudioManager.STREAM_VOICE_CALL -> Icons.Rounded.Call
    else -> Icons.Rounded.VolumeUp
}

private fun ringerIcon(mode: Int): ImageVector = when (mode) {
    AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
    AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
    else -> Icons.Rounded.Notifications
}
