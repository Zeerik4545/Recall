@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.tuner.ui

import android.app.NotificationManager
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.toShape
import androidx.graphics.shapes.RoundedPolygon
import dev.tuner.WALLPAPER_ACCENT
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.Accents
import dev.tuner.Prefs
import dev.tuner.R
import dev.tuner.Side
import dev.tuner.service.TunerService
import dev.tuner.tiles.CaffeineTile
import dev.tuner.tiles.LockTile
import dev.tuner.tiles.ScreenshotTile
import dev.tuner.tiles.SoundModeTile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A place in the app. Saved as a plain string so it survives rotation and process death. */
private data class Route(val name: String, val a: String = "", val b: String = "") {
    fun save() = listOf(name, a, b).joinToString("\u0001")

    companion object {
        fun load(s: String) = s.split("\u0001").let { Route(it[0], it.getOrElse(1) { "" }, it.getOrElse(2) { "" }) }
    }
}

@Composable
fun TunerApp() {
    var saved by rememberSaveable { mutableStateOf(arrayListOf(Route("history").save())) }
    val stack = saved.map(Route::load)
    val route = stack.last()
    fun go(r: Route) { saved = ArrayList(saved + r.save()) }
    // Each screen keeps its own saved state (filters, scroll position) while it's in the stack,
    // so coming back from a conversation lands exactly where you left the feed.
    val holder = rememberSaveableStateHolder()
    fun back() {
        if (saved.size > 1) {
            holder.removeState(saved.last())
            saved = ArrayList(saved.dropLast(1))
        }
    }
    fun tab(name: String) { saved = arrayListOf(Route(name).save()) }

    BackHandler(stack.size > 1) { back() }
    // Going back from Extras lands on History, like most apps with tabs.
    BackHandler(stack.size == 1 && route.name != "history") { tab("history") }

    holder.SaveableStateProvider(route.save()) { Screen(route, ::go, ::back, ::tab) }
}

@Composable
private fun Screen(route: Route, go: (Route) -> Unit, back: () -> Unit, tab: (String) -> Unit) {
    when (route.name) {
        "history" -> HistoryFeed(
            toolbar = { onSearch -> RecallToolbar("history", { tab(it) }, onSearch) },
            openThread = { pkg, title -> go(Route("thread", pkg, title)) },
            openSettings = { go(Route("history_settings")) },
        )
        "thread" -> ThreadScreen(route.a, route.b, back)
        "history_settings" -> HistorySettingsScreen(back) { go(Route("choose_apps")) }
        "choose_apps" -> ChooseAppsScreen(back)
        "extras" -> ExtrasScreen({ RecallToolbar("extras", { t -> tab(t) }, { tab("history") }) }) { go(Route(it)) }
        "edge" -> EdgeScreen(onBack = back, onPick = { go(Route("pick_apps")) })
        "pick_apps" -> PickAppsScreen(back)
        "tiles" -> TilesScreen(back)
        "charge" -> ChargeScreen(back)
        else -> tab("history")
    }
}

@Composable
internal fun rememberServiceRunning(): Boolean {
    val running by TunerService.running.collectAsStateWithLifecycle()
    return running
}

// ---------- Extras ----------

@Composable
private fun ExtrasScreen(toolbar: @Composable () -> Unit, open: (String) -> Unit) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    var dndGranted by remember { mutableStateOf(hasDnd(context)) }
    LifecycleResumeEffect(Unit) {
        dndGranted = hasDnd(context)
        onPauseOrDispose {}
    }

    Page("Extras", onBack = null, subtitle = "More for your phone", bottomOverlay = { toolbar() }) {
        if (!running) item { ServiceCard(context) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModuleTile(
                    Modifier.weight(1f), Tone.PRIMARY, MaterialShapes.Cookie9Sided, Icons.Rounded.BatteryChargingFull,
                    "Charging", settings.chargeStyle.label + " animation",
                    checked = settings.chargeEnabled, enabled = running, onCheck = Prefs::setChargeEnabled, onOpen = { open("charge") },
                )
                ModuleTile(
                    Modifier.weight(1f), Tone.TERTIARY, MaterialShapes.Clover4Leaf, Icons.Rounded.TouchApp,
                    "Edge panel", "Apps and tools",
                    checked = settings.edgeEnabled, enabled = running, onCheck = Prefs::setEdgeEnabled, onOpen = { open("edge") },
                )
            }
        }
        item {
            val source = remember { MutableInteractionSource() }
            Surface(
                onClick = { open("tiles") }, interactionSource = source,
                color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(36.dp),
                modifier = Modifier.fillMaxWidth().pressScale(source),
            ) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    ShapeIcon(MaterialShapes.Sunny, Icons.Rounded.GridView, 60.dp, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary)
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Quick tiles", style = MaterialTheme.typography.titleLargeEmphasized)
                        Text("Caffeine, lock, screenshot, sound mode", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                }
            }
        }

        item { Section("Colour") }
        item { Group { AccentPicker(settings.accent) } }

        if (!dndGranted) {
            item { Section("Optional") }
            item {
                Group {
                    LinkRow(
                        "Allow silent mode", icon = RowIcon(Icons.Rounded.DoNotDisturbOn, Tone.SECONDARY), subtitle =
                        "Lets the Sound mode tile switch the phone to silent. Without it, the tile switches between ring and vibrate.",
                    ) { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
                }
            }
        }
    }
}

@Composable
private fun AccentPicker(current: Int) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Accent", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Accents.forEach { c ->
                val sel = c == current
                val wallpaper = c == WALLPAPER_ACCENT
                val swatch = if (wallpaper) dynamicDarkColorScheme(LocalContext.current).primary else Color(c)
                // The chosen swatch morphs from a circle into a cookie.
                val size by animateDpAsState(if (sel) 48.dp else 38.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "swatch")
                val shape = rememberMorphShape(MaterialShapes.Circle, MaterialShapes.Cookie9Sided, sel)
                Box(
                    Modifier
                        .size(size)
                        .clip(shape)
                        .background(swatch)
                        .clickable { Prefs.setAccent(c) },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        sel -> Icon(Icons.Rounded.Check, null, tint = Color.Black.copy(alpha = 0.8f))
                        wallpaper -> Icon(Icons.Rounded.Wallpaper, "Wallpaper colours", tint = Color.Black.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Text(
            if (current == WALLPAPER_ACCENT) "Matching your wallpaper, like Google's apps." else "A fixed colour, whatever the wallpaper.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun hasDnd(context: Context) =
    context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

@Composable
private fun ServiceCard(context: Context) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(OuterRadius), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShapeIcon(MaterialShapes.Gem, Icons.Rounded.TouchApp, 52.dp, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            Text("Turn on Recall's helper", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "The edge panel, charging animation and some tiles draw over other apps through Android's Accessibility settings. " +
                    "Recall doesn't read what's on your screen or what you type. History works without this.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "In the list, open Recall (it may be under “Downloaded apps” or “Installed apps”) and switch it on.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = { openAccessibility(context) }, shapes = ButtonDefaults.shapes()) { Text("Open Accessibility settings") }
        }
    }
}

private fun openAccessibility(context: Context) {
    val component = ComponentName(context, TunerService::class.java).flattenToString()
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        .putExtra(":settings:fragment_args_key", component)
        .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", component) })
    context.startActivity(intent)
}

@Composable
private fun ModuleTile(
    modifier: Modifier, tone: Tone, shape: RoundedPolygon, icon: ImageVector, title: String, subtitle: String,
    checked: Boolean, enabled: Boolean, onCheck: (Boolean) -> Unit, onOpen: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen, interactionSource = source,
        color = tone.container(), contentColor = tone.onContainer(), shape = RoundedCornerShape(36.dp),
        modifier = modifier.pressScale(source),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                ShapeIcon(shape, icon, 60.dp, tone.strong(), MaterialTheme.colorScheme.surface)
                Spacer(Modifier.weight(1f))
                RecallSwitch(checked, onCheck, enabled)
            }
            Spacer(Modifier.height(28.dp))
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ModuleRow(
    shape: RoundedPolygon, icon: ImageVector, title: String, subtitle: String,
    checked: Boolean?, enabled: Boolean, onCheck: (Boolean) -> Unit, onOpen: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        ShapeIcon(shape, icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (checked != null) RecallSwitch(checked, onCheck, enabled)
        else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun NeedsService() {
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(OuterRadius), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Needs Recall's helper turned on in Accessibility.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(onClick = { openAccessibility(context) }, shapes = ButtonDefaults.shapes()) { Text("Open") }
        }
    }
}

// ---------- Edge ----------

@Composable
private fun EdgeScreen(onBack: () -> Unit, onPick: () -> Unit) {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    var position by remember { mutableFloatStateOf(s.edgePosition) }
    Page("Edge panel", onBack) {
        if (!running) item { NeedsService() }
        item { Group { SwitchRow("Show the edge handle", "Swipe in from it, or tap it, to open the panel", s.edgeEnabled, running, onChange = Prefs::setEdgeEnabled) } }
        item {
            FilledTonalButton(onClick = { TunerService.instance?.edge?.openPanel() }, enabled = running && s.edgeEnabled, modifier = Modifier.fillMaxWidth().height(56.dp), shapes = ButtonDefaults.shapes()) {
                Text("Open the panel")
            }
        }
        item { Section("Handle") }
        item {
            Group {
                ChoiceRow("Side", listOf(Side.LEFT to "Left", Side.RIGHT to "Right"), s.edgeSide, onSelect = Prefs::setEdgeSide)
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text("Height on screen", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = position,
                        onValueChange = { position = it; Prefs.setEdgePosition(it) },
                        valueRange = 0.05f..0.85f,
                    )
                }
            }
        }
        item { Section("Apps (${s.edgeApps.size} of 8)") }
        item {
            Group {
                s.edgeApps.forEach { pkg ->
                    AppRow(pkg, trailing = {
                        IconButton(onClick = { Prefs.setEdgeApps(s.edgeApps - pkg) }) { Icon(Icons.Rounded.Close, "Remove") }
                    })
                }
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = s.edgeApps.size < 8, onClick = onPick).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Text("Add apps", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item {
            Text(
                "Tools in the panel: flashlight, screenshot, lock, notifications, quick settings, recents and the power menu. " +
                    "The handle hides in landscape so it doesn't get in the way of games and videos.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

private data class AppEntry(val pkg: String, val label: String)

@Composable
internal fun appIcon(pkg: String): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(112, 112).asImageBitmap() }.getOrNull()
        }
    }
    return icon
}

@Composable
private fun AppRow(pkg: String, label: String? = null, trailing: @Composable () -> Unit) {
    val context = LocalContext.current
    val name = label ?: remember(pkg) {
        runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() } }.getOrDefault(pkg)
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val icon = appIcon(pkg)
        if (icon != null) Image(icon, null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}

@Composable
private fun PickAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcher, 0)
                .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .filter { it.pkg != context.packageName }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }
    Page("Add apps", onBack) {
        val list = apps
        if (list == null) {
            item { Text("Loading apps…", Modifier.padding(16.dp)) }
        } else {
            items(list, key = { it.pkg }) { app ->
                val chosen = app.pkg in s.edgeApps
                val full = s.edgeApps.size >= 8
                Surface(
                    color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        if (chosen) Prefs.setEdgeApps(s.edgeApps - app.pkg)
                        else if (!full) Prefs.setEdgeApps(s.edgeApps + app.pkg)
                    },
                ) {
                    AppRow(app.pkg, app.label) {
                        if (chosen) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
                    }
                }
            }
        }
    }
}

// ---------- Tiles ----------

private data class TileInfo(val cls: Class<*>, val title: String, val desc: String, val icon: ImageVector, val iconRes: Int, val needsService: Boolean)

private val tileList = listOf(
    TileInfo(CaffeineTile::class.java, "Caffeine", "Keeps the screen on until you switch it off or lock the phone.", Icons.Rounded.Coffee, R.drawable.ic_tile_caffeine, true),
    TileInfo(LockTile::class.java, "Lock screen", "Locks the phone without reaching for the power key.", Icons.Rounded.Lock, R.drawable.ic_tile_lock, true),
    TileInfo(ScreenshotTile::class.java, "Screenshot", "Closes the shade and takes a screenshot of what's behind it.", Icons.Rounded.Screenshot, R.drawable.ic_tile_screenshot, true),
    TileInfo(SoundModeTile::class.java, "Sound mode", "Cycles ring, vibrate and silent with one tap.", Icons.Rounded.VolumeUp, R.drawable.ic_tile_sound, false),
)

@Composable
private fun TilesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val running = rememberServiceRunning()
    val shapes = listOf(MaterialShapes.Cookie6Sided, MaterialShapes.Pill, MaterialShapes.Clover8Leaf, MaterialShapes.Sunny)
    Page("Quick tiles", onBack, subtitle = "For your Quick Settings panel") {
        item {
            Text(
                "Tap Add, or edit the Quick Settings panel and drag them in.",
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        item {
            Group {
                tileList.forEachIndexed { i, t ->
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        ShapeIcon(shapes[i % shapes.size], t.icon)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                t.desc + if (t.needsService && !running) " Needs Recall's helper on in Accessibility." else "",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (Build.VERSION.SDK_INT >= 33) {
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(onClick = { requestAddTile(context, t) }, shapes = ButtonDefaults.shapes()) { Text("Add") }
                        }
                    }
                }
            }
        }
    }
}

private fun requestAddTile(context: Context, t: TileInfo) {
    if (Build.VERSION.SDK_INT < 33) return
    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
        ComponentName(context, t.cls), t.title, Icon.createWithResource(context, t.iconRes),
        context.mainExecutor,
    ) {}
}
