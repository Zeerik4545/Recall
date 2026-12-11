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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Button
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
import dev.tuner.KeyStream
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

private enum class Screen { HOME, VOLUME, EDGE, TILES, PICK_APPS, CHARGE, HISTORY }

@Composable
fun TunerApp() {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    BackHandler(screen != Screen.HOME) {
        screen = if (screen == Screen.PICK_APPS) Screen.EDGE else Screen.HOME
    }
    when (screen) {
        Screen.HOME -> HomeScreen { screen = it }
        Screen.VOLUME -> VolumeScreen { screen = Screen.HOME }
        Screen.EDGE -> EdgeScreen(onBack = { screen = Screen.HOME }, onPick = { screen = Screen.PICK_APPS })
        Screen.TILES -> TilesScreen { screen = Screen.HOME }
        Screen.PICK_APPS -> PickAppsScreen { screen = Screen.EDGE }
        Screen.CHARGE -> ChargeScreen { screen = Screen.HOME }
        Screen.HISTORY -> HistoryScreen { screen = Screen.HOME }
    }
}

// ---------- Shared pieces ----------

@Composable
internal fun Page(title: String, onBack: (() -> Unit)?, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold, fontSize = if (onBack == null) 30.sp else 22.sp) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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

// ---------- Home ----------

@Composable
private fun HomeScreen(go: (Screen) -> Unit) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    var dndGranted by remember { mutableStateOf(hasDnd(context)) }
    LifecycleResumeEffect(Unit) {
        dndGranted = hasDnd(context)
        onPauseOrDispose {}
    }

    Page("Tuner", onBack = null) {
        item {
            Text(
                "Make your phone yours.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
            )
        }
        if (!running) item { ServiceCard(context) }

        item { Section("Modules") }
        item {
            ModuleCard(
                Icons.Rounded.VolumeUp, "Volume panel", "Your own volume slider in place of the stock one",
                checked = settings.volumeEnabled, enabled = running,
                onCheck = Prefs::setVolumeEnabled, onOpen = { go(Screen.VOLUME) },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.TouchApp, "Edge panel", "Swipe from the edge for apps and tools",
                checked = settings.edgeEnabled, enabled = running,
                onCheck = Prefs::setEdgeEnabled, onOpen = { go(Screen.EDGE) },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.BatteryChargingFull, "Charging animation", "Plays when you plug in, ${settings.chargeStyle.label.lowercase()} style",
                checked = settings.chargeEnabled, enabled = running,
                onCheck = Prefs::setChargeEnabled, onOpen = { go(Screen.CHARGE) },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.History, "Notification history", "Every notification, including deleted messages",
                checked = null, enabled = true, onCheck = {}, onOpen = { go(Screen.HISTORY) },
            )
        }
        item {
            ModuleCard(
                Icons.Rounded.GridView, "Quick tiles", "Caffeine, lock, screenshot and sound mode",
                checked = null, enabled = true, onCheck = {}, onOpen = { go(Screen.TILES) },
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
                                "Android only lets apps with Do Not Disturb access switch the phone to silent. Without it, Tuner switches between ring and vibrate.",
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
                "The volume and edge panels draw over other apps through Android's Accessibility settings. " +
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

// ---------- Volume ----------

@Composable
private fun VolumeScreen(onBack: () -> Unit) {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    Page("Volume panel", onBack) {
        if (!running) item { NeedsService() }
        item {
            Group { SwitchRow("Use Tuner's volume panel", "Volume keys show this panel instead of the stock one", s.volumeEnabled, running, Prefs::setVolumeEnabled) }
        }
        item {
            FilledTonalButton(
                onClick = { TunerService.instance?.volume?.show() },
                enabled = running, modifier = Modifier.fillMaxWidth(),
            ) { Text("Preview") }
        }
        item { Section("Layout") }
        item {
            Group {
                ChoiceRow("Side", listOf(Side.LEFT to "Left", Side.RIGHT to "Right"), s.volumeSide, Prefs::setVolumeSide)
                ChoiceRow(
                    "Volume keys change",
                    listOf(KeyStream.AUTO to "Auto", KeyStream.MEDIA to "Media"),
                    s.volumeKeys, Prefs::setVolumeKeys,
                )
                Text(
                    if (s.volumeKeys == KeyStream.AUTO) "Media volume while something is playing, ring volume otherwise."
                    else "Always media volume, like most music players expect.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
                ChoiceRow("Hide after", listOf(2000 to "2 s", 3000 to "3 s", 5000 to "5 s"), s.volumeTimeoutMs, Prefs::setVolumeTimeout)
            }
        }
        item {
            Text(
                "During calls, and in camera apps where the volume keys take photos, the keys work as usual. " +
                    "With the screen off they control music the normal way.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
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
