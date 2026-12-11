package dev.tuner.service

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.Prefs
import dev.tuner.Side
import dev.tuner.accentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val COLUMNS = 4

internal val PanelBg = Color(0xF2141418)
internal val TrackBg = Color(0xFF2A2A31)
internal val OnPanel = Color(0xFFEDEDF2)
internal val OnPanelDim = Color(0xFF9A9AA6)

@Composable
fun EdgePanel(m: EdgeModule) {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val left = settings.edgeSide == Side.LEFT
    val accent = settings.accentColor()

    val state = remember { MutableTransitionState(false) }
    LaunchedEffect(m.open) { state.targetState = m.open }

    Box(Modifier.fillMaxSize()) {
        // Dimmed backdrop; tapping it closes the panel.
        AnimatedVisibility(state, enter = fadeIn(tween(160)), exit = fadeOut(tween(140))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(remember { MutableInteractionSource() }, indication = null) { m.close() },
            )
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val panelHeightGuess = 330.dp
            val y = ((maxHeight - panelHeightGuess) * settings.edgePosition).coerceAtLeast(40.dp)
            AnimatedVisibility(
                visibleState = state,
                enter = slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { if (left) -it else it } + fadeIn(tween(160)),
                exit = slideOutHorizontally(tween(150)) { if (left) -it else it } + fadeOut(tween(120)),
                modifier = Modifier
                    .align(if (left) Alignment.TopStart else Alignment.TopEnd)
                    .offset(y = y),
            ) {
                Column(
                    Modifier
                        .padding(horizontal = 12.dp)
                        .width(292.dp)
                        .shadow(20.dp, RoundedCornerShape(28.dp))
                        .clip(RoundedCornerShape(28.dp))
                        .background(PanelBg)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (settings.edgeApps.isEmpty()) {
                        Text(
                            "Pick apps for this panel in Recall → Edge panel.",
                            color = OnPanelDim, fontSize = 13.sp, modifier = Modifier.padding(4.dp),
                        )
                    } else {
                        Grid(settings.edgeApps) { pkg -> AppCell(pkg) { m.launch(pkg) } }
                    }
                    Box(Modifier.height(1.dp).fillMaxWidth().background(TrackBg))
                    Grid(Tool.entries) { t -> ToolCell(t, accent) { m.tool(t) } }
                }
            }
        }
    }
}

@Composable
private fun <T> Grid(items: List<T>, cell: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { Box(Modifier.width(62.dp)) { cell(it) } }
            }
        }
    }
}

@Composable
private fun AppCell(pkg: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { 48.dp.roundToPx() }
    val info by produceState<Pair<String, ImageBitmap?>>(pkg to null, pkg) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString() to pm.getApplicationIcon(ai).toBitmap(px, px).asImageBitmap()
            } catch (e: Exception) {
                pkg to null
            }
        }
    }
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val icon = info.second
        if (icon != null) Image(icon, info.first, Modifier.size(46.dp))
        else Box(Modifier.size(46.dp).clip(CircleShape).background(TrackBg))
        Spacer(Modifier.height(5.dp))
        Text(info.first, color = OnPanel, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ToolCell(t: Tool, accent: Color, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(t.icon, t.label, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(t.label, color = OnPanelDim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
