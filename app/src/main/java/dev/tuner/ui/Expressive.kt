@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package dev.tuner.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.History as HistoryOutlined
import androidx.compose.material.icons.outlined.Tune as TuneOutlined
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon

// The Expressive look used throughout: big flexible app bars, lists split into rounded segments
// with small gaps (as in Android 16's Settings), connected button groups and shape-morphed icons.

internal val OuterRadius = 28.dp
internal val InnerRadius = 6.dp
internal val SegmentGap = 2.dp

/** Shape for item [index] of [count] in a segmented list: big outer corners, small inner ones. */
internal fun segmentShape(index: Int, count: Int): Shape = RoundedCornerShape(
    topStart = if (index == 0) OuterRadius else InnerRadius,
    topEnd = if (index == 0) OuterRadius else InnerRadius,
    bottomStart = if (index == count - 1) OuterRadius else InnerRadius,
    bottomEnd = if (index == count - 1) OuterRadius else InnerRadius,
)

@Composable
internal fun Page(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** Floats over the bottom of the list (the floating toolbar); the list gets room to scroll past it. */
    bottomOverlay: (@Composable BoxScope.() -> Unit)? = null,
    floatingActionButton: @Composable () -> Unit = {},
    snackbar: SnackbarHostState? = null,
    state: LazyListState = rememberLazyListState(),
    spacing: Dp = 12.dp,
    content: LazyListScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(fontFamily = MaterialTheme.typography.displaySmallEmphasized.fontFamily, fontWeight = FontWeight(750))) },
                subtitle = if (subtitle != null) { { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) } } else null,
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = actions,
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + if (bottomOverlay != null) 120.dp else 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
    bottomOverlay?.let {
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)) { it() }
    }
    }
}

/**
 * The Expressive floating toolbar: tabs on a pill that floats over the content, with a vibrant
 * FAB for the main action (search).
 */
@Composable
internal fun RecallToolbar(current: String, onSelect: (String) -> Unit, onSearch: () -> Unit) {
    HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = {
            FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search") }
        },
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
    ) {
        ToolbarTab(current == "history", Icons.Rounded.History, Icons.Outlined.HistoryOutlined, "History") { onSelect("history") }
        ToolbarTab(current == "extras", Icons.Rounded.Tune, Icons.Outlined.TuneOutlined, "Extras") { onSelect("extras") }
    }
}

@Composable
private fun ToolbarTab(selected: Boolean, on: ImageVector, off: ImageVector, label: String, onClick: () -> Unit) {
    val width by animateDpAsState(if (selected) 112.dp else 48.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tab")
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.height(48.dp).width(width),
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(if (selected) on else off, label)
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun Section(title: String) {
    Text(
        title, style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 2.dp),
    )
}

/**
 * A segmented group: each child gets its own rounded tile with a small gap between, and the
 * group's outer corners are rounded more. Children just lay themselves out; the tiles are drawn here.
 */
@Composable
internal fun Group(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val color = MaterialTheme.colorScheme.surfaceContainer
    var bands by remember { mutableStateOf(emptyList<Pair<Int, Int>>()) }
    Layout(
        content,
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OuterRadius))
            .drawBehind {
                val r = CornerRadius(InnerRadius.toPx())
                bands.forEach { (top, bottom) ->
                    drawRoundRect(color, Offset(0f, top.toFloat()), Size(size.width, (bottom - top).toFloat()), r)
                }
            },
    ) { measurables, constraints ->
        val gap = SegmentGap.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }.filter { it.height > 0 }
        val height = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            val placed = ArrayList<Pair<Int, Int>>()
            placeables.forEach {
                it.place(0, y)
                placed += y to y + it.height
                y += it.height + gap
            }
            if (placed != bands) bands = placed
        }
    }
}

/** An icon inside one of Material's expressive shapes (cookie, clover, sunny…). */
@Composable
internal fun ShapeIcon(
    shape: RoundedPolygon,
    icon: ImageVector,
    size: Dp = 48.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(Modifier.size(size).clip(shape.toShape()).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = content, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
internal fun RecallSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked, onChange, enabled = enabled,
        thumbContent = if (checked) {
            { Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
        } else null,
    )
}

@Composable
internal fun SwitchRow(
    title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true,
    icon: RowIcon? = null, onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = if (icon != null) 16.dp else 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.Draw()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.width(16.dp))
        RecallSwitch(checked, onChange, enabled)
    }
}

@Composable
internal fun LinkRow(title: String, subtitle: String?, icon: RowIcon? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = if (icon != null) 16.dp else 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.Draw()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A connected button group: one choice from a few, with the expressive press-and-morph buttons. */
@Composable
internal fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, icon: RowIcon? = null, onSelect: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.Draw()
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = if (icon == null) 4.dp else 0.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
            options.forEachIndexed { i, (value, label) ->
                val on = value == selected
                ToggleButton(
                    checked = on,
                    onCheckedChange = { onSelect(value) },
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    colors = ToggleButtonDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    if (on && options.size <= 3) {
                        Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}


// ---------- Colour and shape helpers ----------

/** Which tonal colour family a shape icon uses. */
internal enum class Tone { PRIMARY, SECONDARY, TERTIARY }

@Composable
internal fun Tone.container() = when (this) {
    Tone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
    Tone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
    Tone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
}

@Composable
internal fun Tone.onContainer() = when (this) {
    Tone.PRIMARY -> MaterialTheme.colorScheme.onPrimaryContainer
    Tone.SECONDARY -> MaterialTheme.colorScheme.onSecondaryContainer
    Tone.TERTIARY -> MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
internal fun Tone.strong() = when (this) {
    Tone.PRIMARY -> MaterialTheme.colorScheme.primary
    Tone.SECONDARY -> MaterialTheme.colorScheme.secondary
    Tone.TERTIARY -> MaterialTheme.colorScheme.tertiary
}

/**
 * A small tinted icon at the start of a settings row. Settings favour restraint, so every row
 * uses the same circle; the colour family groups related rows.
 */
internal class RowIcon(val icon: ImageVector, val tone: Tone) {
    @Composable
    fun Draw() {
        ShapeIcon(MaterialShapes.Circle, icon, 40.dp, tone.container(), tone.onContainer())
        Spacer(Modifier.width(16.dp))
    }
}

/** A shape that morphs between two Material shapes as [progress] goes from 0 to 1. */
internal class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress, Path())
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

/** Morphs from [from] to [to] with a springy expressive animation whenever [selected] flips. */
@Composable
internal fun rememberMorphShape(from: RoundedPolygon, to: RoundedPolygon, selected: Boolean): Shape {
    val morph = remember(from, to) { Morph(from, to) }
    val p by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "morph")
    return MorphShape(morph, p)
}

/**
 * True when the user has turned animations off (Developer options or Accessibility "Remove
 * animations"). Decorative motion stops; state changes happen immediately.
 */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember {
        android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Squishes slightly while pressed, then springs back. */
@Composable
internal fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    if (rememberReducedMotion()) return this
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}

/** A blob that slowly morphs through Material's shapes, for empty states. Still when motion is reduced. */
@Composable
internal fun MorphingBlob(icon: ImageVector, size: Dp) {
    if (rememberReducedMotion()) {
        ShapeIcon(MaterialShapes.Cookie9Sided, icon, size)
        return
    }
    val shapes = remember {
        listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst, MaterialShapes.Puffy)
    }
    val morphs = remember { shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) } }
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "blob")
    val phase by t.animateFloat(
        0f, shapes.size.toFloat(),
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(shapes.size * 1600, easing = androidx.compose.animation.core.LinearEasing)),
        label = "phase",
    )
    val angle by t.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(12_000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "angle",
    )
    val i = phase.toInt().coerceIn(0, morphs.lastIndex)
    // Hold each shape, then snap through the morph with an ease so it feels springy rather than linear.
    val f = (phase - i)
    val p = androidx.compose.animation.core.FastOutSlowInEasing.transform(((f - 0.55f) / 0.45f).coerceIn(0f, 1f))
    Box(
        Modifier.size(size).graphicsLayer { rotationZ = angle }.clip(MorphShape(morphs[i], p)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(size * 0.4f).graphicsLayer { rotationZ = -angle })
    }
}
