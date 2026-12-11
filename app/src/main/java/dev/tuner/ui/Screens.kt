@file:OptIn(ExperimentalMaterial3Api::class)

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
    fun back() { if (saved.size > 1) saved = ArrayList(saved.dropLast(1)) }
    fun tab(name: String) { saved = arrayListOf(Route(name).save()) }

    BackHandler(stack.size > 1) { back() }
    // Going back from Extras lands on History, like most apps with tabs.
    BackHandler(stack.size == 1 && route.name != "history") { tab("history") }

    val nav: @Composable () -> Unit = { TunerNavBar(route.name) { tab(it) } }
    when (route.name) {
        "history" -> HistoryFeed(
            bottomBar = nav,
            openThread = { pkg, title -> go(Route("thread", pkg, title)) },
            openSettings = { go(Route("history_settings")) },
        )
        "thread" -> ThreadScreen(route.a, route.b, ::back)
        "history_settings" -> HistorySettingsScreen(::back) { go(Route("choose_apps")) }
        "choose_apps" -> ChooseAppsScreen(::back)
        "extras" -> ExtrasScreen(nav) { go(Route(it)) }
        "edge" -> EdgeScreen(onBack = ::back, onPick = { go(Route("pick_apps")) })
        "pick_apps" -> PickAppsScreen(::back)
        "tiles" -> TilesScreen(::back)
        "charge" -> ChargeScreen(::back)
        else -> tab("history")
    }
}

@Composable
private fun TunerNavBar(current: String, onSelect: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        NavigationBarItem(
            current == "history", { onSelect("history") },
            icon = { Icon(Icons.Rounded.History, null) }, label = { Text("History") },
        )
        NavigationBarItem(
            current == "extras", { onSelect("extras") },
            icon = { Icon(Icons.Rounded.Tune, null) }, label = { Text("Extras") },
        )
    }
}

// ---------- Shared pieces ----------

@Composable
internal fun Page(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbar: SnackbarHostState? = null,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = actions,
                scrollBehavior = scroll,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
internal fun Section(title: String) {
    Text(
        title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp),
    )
}

@Composable
internal fun Group(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) { content() }
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked, onChange, enabled = enabled)
    }
}

@Composable
internal fun <T> ChoiceRow(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label) }
            }
        }
    }
}

@Composable
internal fun rememberServiceRunning(): Boolean {
    val running by TunerService.running.collectAsStateWithLifecycle()
    return running
}

// ---------- Extras ----------

@Composable
private fun ExtrasScreen(bottomBar: @Composable () -> Unit, open: (String) -> Unit) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    var dndGranted by remember { mutableStateOf(hasDnd(context)) }
    LifecycleResumeEffect(Unit) {
        dndGranted = hasDnd(context)
        onPauseOrDispose {}
    }

    Page("Extras", onBack = null, bottomBar = bottomBar) {
        if (!running) item { ServiceCard(context) }
        item {
            ModuleCard(
                Icons.Rounded.BatteryChargingFull, "Charging animation", "Plays when you plug in, ${settings.chargeStyle.label.lowercase()} style",
                checked = settings.chargeEnabled, enabled = running,
                onCheck = Prefs::setChargeEnabled, onOpen = { open("charge") },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.TouchApp, "Edge panel", "Swipe from the edge for apps and tools",
                checked = settings.edgeEnabled, enabled = running,
                onCheck = Prefs::setEdgeEnabled, onOpen = { open("edge") },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.GridView, "Quick tiles", "Caffeine, lock, screenshot and sound mode",
                checked = null, enabled = true, onCheck = {}, onOpen = { open("tiles") },
            )
        }

        item { Section("Style") }
        item {
            Group {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Accent colour", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Accents.forEach { c ->
                            val sel = c == settings.accent
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(c))
                                    .border(if (sel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { Prefs.setAccent(c) },
                                contentAlignment = Alignment.Center,
                            ) { if (sel) Icon(Icons.Rounded.Check, null, tint = Color.Black) }
                        }
                    }
                }
            }
        }

        if (!dndGranted) {
            item { Section("Optional") }
            item {
                Group {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.DoNotDisturbOn, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Allow silent mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Lets the Sound mode tile switch the phone to silent. Without it, the tile switches between ring and vibrate.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun hasDnd(context: Context) =
    context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

@Composable
private fun ServiceCard(context: Context) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Turn on Tuner", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                "The edge panel, charging animation and some tiles draw over other apps through Android's Accessibility settings. " +
                    "Tuner doesn't read what's on your screen or what you type.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "In the list, open Tuner (it may be under “Downloaded apps” or “Installed apps”) and switch it on.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = { openAccessibility(context) }) { Text("Open Accessibility settings") }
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
private fun ModuleCard(
    icon: ImageVector, title: String, subtitle: String,
    checked: Boolean?, enabled: Boolean, onCheck: (Boolean) -> Unit, onOpen: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(), onClick = onOpen,
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            if (checked != null) Switch(checked, onCheck, enabled = enabled)
            else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }
}

@Composable
internal fun NeedsService() {
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Turn on Tuner in Accessibility first.", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { openAccessibility(context) }) { Text("Open") }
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
        item { Group { SwitchRow("Show the edge handle", "Swipe in from it, or tap it, to open the panel", s.edgeEnabled, running, Prefs::setEdgeEnabled) } }
        item {
            FilledTonalButton(onClick = { TunerService.instance?.edge?.openPanel() }, enabled = running && s.edgeEnabled, modifier = Modifier.fillMaxWidth()) {
                Text("Open the panel")
            }
        }
        item { Section("Handle") }
        item {
            Group {
                ChoiceRow("Side", listOf(Side.LEFT to "Left", Side.RIGHT to "Right"), s.edgeSide, Prefs::setEdgeSide)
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
    Page("Quick tiles", onBack) {
        item {
            Text(
                "Add these to your Quick Settings: tap Add, or edit the Quick Settings panel and drag them in.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        items(tileList) { t ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            t.desc + if (t.needsService && !running) " Needs Tuner turned on in Accessibility." else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = { requestAddTile(context, t) }) { Text("Add") }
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
