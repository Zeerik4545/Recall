@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.tuner.ui

import android.app.NotificationManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Shape
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.HistoryMode
import dev.tuner.Prefs
import dev.tuner.history.AppCount
import dev.tuner.history.Entry
import dev.tuner.history.HistoryDb
import dev.tuner.history.HistoryListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------- Shared helpers ----------

internal fun hasListenerAccess(context: Context) =
    context.getSystemService(NotificationManager::class.java)
        .isNotificationListenerAccessGranted(ComponentName(context, HistoryListener::class.java))

private fun openListenerSettings(context: Context) {
    val component = ComponentName(context, HistoryListener::class.java).flattenToString()
    val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
    runCatching { context.startActivity(detail) }
        .onFailure { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
}

@Composable
private fun rememberListenerAccess(): Boolean {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasListenerAccess(context)) }
    LifecycleResumeEffect(Unit) {
        granted = hasListenerAccess(context)
        onPauseOrDispose {}
    }
    return granted
}

private val labels = HashMap<String, String>()

internal fun appLabel(context: Context, pkg: String): String = labels.getOrPut(pkg) {
    runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() } }.getOrDefault(pkg)
}

private fun openApp(context: Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
    if (intent != null) context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    else Toast.makeText(context, "${appLabel(context, pkg)} can't be opened directly", Toast.LENGTH_SHORT).show()
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Notification", text))
    // Android 13+ shows its own confirmation for copied text.
    if (android.os.Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

private fun dayLabel(time: Long): String = when {
    DateUtils.isToday(time) -> "Today"
    DateUtils.isToday(time + 86_400_000L) -> "Yesterday"
    System.currentTimeMillis() - time < 6 * 86_400_000L -> DateFormat.format("EEEE", time).toString()
    else -> DateFormat.format("EEE d MMM", time).toString()
}

private fun timeLabel(context: Context, time: Long) = DateFormat.getTimeFormat(context).format(time)

private fun startOfToday(): Long = java.util.Calendar.getInstance().run {
    set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
    set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    timeInMillis
}

@Composable
private fun AppIcon(pkg: String, size: Int) {
    val icon = appIcon(pkg)
    if (icon != null) Image(icon, null, Modifier.size(size.dp).clip(CircleShape))
    else Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
}

@Composable
internal fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    TextField(
        value, onChange, Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) }, singleLine = true, shape = CircleShape,
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = { if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Rounded.Close, "Clear") } },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** Notifications in a row from the same app and conversation, shown as one card. */
private data class EntryGroup(val entries: List<Entry>) {
    val latest get() = entries.first()
    val pkg get() = latest.pkg
    val title get() = latest.title
}

private fun groupEntries(list: List<Entry>): List<EntryGroup> {
    val out = ArrayList<EntryGroup>()
    var cur = ArrayList<Entry>()
    for (e in list) {
        val prev = cur.lastOrNull()
        val sameRun = prev != null && prev.pkg == e.pkg && prev.title == e.title &&
            prev.time - e.time < 3_600_000L && dayLabel(prev.time) == dayLabel(e.time)
        if (!sameRun && cur.isNotEmpty()) { out += EntryGroup(cur); cur = ArrayList() }
        cur += e
    }
    if (cur.isNotEmpty()) out += EntryGroup(cur)
    return out
}

// ---------- The history feed ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryFeed(
    bottomBar: @Composable () -> Unit,
    openThread: (pkg: String, title: String) -> Unit,
    openSettings: () -> Unit,
) {
    val context = LocalContext.current
    val db = remember { HistoryDb.get(context) }
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val granted = rememberListenerAccess()
    var search by rememberSaveable { mutableStateOf("") }
    var app by rememberSaveable { mutableStateOf<String?>(null) }
    val changes by db.changes.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val apps by produceState(emptyList<AppCount>(), changes) { value = withContext(Dispatchers.IO) { db.apps() } }
    val today by produceState(0, changes) { value = withContext(Dispatchers.IO) { db.countSince(startOfToday()) } }
    val groups by produceState<List<EntryGroup>?>(null, changes, search, app) {
        value = withContext(Dispatchers.IO) { groupEntries(db.query(search, app)) }
    }

    fun delete(g: EntryGroup) {
        val removed = g.entries
        scope.launch {
            withContext(Dispatchers.IO) { db.deleteAll(removed.map { it.id }) }
            val r = snack.showSnackbar(
                if (removed.size == 1) "Notification deleted" else "${removed.size} notifications deleted",
                actionLabel = "Undo", duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) withContext(Dispatchers.IO) { db.add(removed) }
        }
    }

    fun stopSaving(pkg: String) {
        Prefs.setSavesFrom(pkg, false)
        if (app == pkg) app = null
        scope.launch {
            val r = snack.showSnackbar(
                "No longer saving ${appLabel(context, pkg)}", actionLabel = "Undo", duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) Prefs.setSavesFrom(pkg, true)
        }
    }

    val total = apps.sumOf { it.count }
    val listState = rememberLazyListState()
    val showTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 8 } }

    Page(
        "Recall", onBack = null,
        subtitle = when {
            !granted -> "Not saving yet"
            !s.historySaving -> "Paused · $total saved"
            else -> "$today today · $total saved"
        },
        bottomBar = bottomBar, snackbar = snack, state = listState, spacing = SegmentGap,
        actions = { IconButton(onClick = openSettings) { Icon(Icons.Rounded.Settings, "History settings") } },
        floatingActionButton = {
            AnimatedVisibility(showTop, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                SmallFloatingActionButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                    Icon(Icons.Rounded.ArrowUpward, "Back to top")
                }
            }
        },
    ) {
        when {
            !granted -> item { AccessCard() }
            !s.historySaving -> item { PausedCard() }
        }
        item { Box(Modifier.padding(top = 4.dp, bottom = 8.dp)) { SearchField(search, { search = it }, "Search notifications") } }
        if (apps.size > 1) item { Box(Modifier.padding(bottom = 4.dp)) { AppChips(apps, app) { app = it } } }

        val list = groups
        when {
            list == null -> item {
                Box(Modifier.fillMaxWidth().padding(top = 64.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
            }
            list.isEmpty() -> item { EmptyState(search, app, granted) }
            else -> {
                list.groupBy { dayLabel(it.latest.time) }.forEach { (day, inDay) ->
                    stickyHeader(key = "day-$day-${inDay.first().latest.id}") { DayHeader(day) }
                    inDay.forEachIndexed { i, g ->
                        val shape = segmentShape(i, inDay.size)
                        item(key = "g-${g.latest.id}") {
                            SwipeCard(shape, onDelete = { delete(g) }) {
                                GroupCard(
                                    g, shape,
                                    onOpen = { openThread(g.pkg, g.title) },
                                    onDelete = { delete(g) },
                                    onStopSaving = { stopSaving(g.pkg) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppChips(apps: List<AppCount>, selected: String?, onSelect: (String?) -> Unit) {
    val context = LocalContext.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
        item {
            FilterChip(
                selected == null, { onSelect(null) }, label = { Text("All") }, shape = RoundedCornerShape(12.dp),
            )
        }
        items(apps, key = { it.pkg }) { a ->
            FilterChip(
                selected == a.pkg, { onSelect(if (selected == a.pkg) null else a.pkg) },
                label = { Text(appLabel(context, a.pkg), maxLines = 1) },
                leadingIcon = { AppIcon(a.pkg, 18) },
                trailingIcon = {
                    Text("${a.count}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

@Composable
private fun DayHeader(day: String) {
    // Solid background so cards scrolling under the sticky header don't show through.
    Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(start = 8.dp, top = 16.dp, bottom = 8.dp)) {
        Text(day, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SwipeCard(shape: Shape, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) {
            onDelete()
            state.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state,
        backgroundContent = {
            val end = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (end) Alignment.CenterEnd else Alignment.CenterStart,
            ) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.onErrorContainer) }
        },
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupCard(g: EntryGroup, shape: Shape, onOpen: () -> Unit, onDelete: () -> Unit, onStopSaving: () -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    // Show the newest few lines, in the order they arrived.
    val shown = g.entries.take(3).reversed()
    val more = g.entries.size - shown.size
    Box {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = shape, modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.combinedClickable(onClick = onOpen, onLongClick = { menu = true }).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                AppIcon(g.pkg, 40)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).animateContentSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            appLabel(context, g.pkg), Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(timeLabel(context, g.latest.time), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (g.title.isNotBlank()) {
                        Text(
                            g.title, style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    shown.forEach { e ->
                        if (e.text.isNotBlank()) Text(
                            e.text, style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (shown.size == 1) 5 else 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (more > 0) Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text(
                            "+$more more", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(
                { Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                onClick = {
                    menu = false
                    copy(context, (listOf(g.title) + g.entries.reversed().map { it.text }).filter { it.isNotBlank() }.joinToString("\n"))
                },
            )
            DropdownMenuItem(
                { Text("Open ${appLabel(context, g.pkg)}") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
                onClick = { menu = false; openApp(context, g.pkg) },
            )
            DropdownMenuItem(
                { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                onClick = { menu = false; onDelete() },
            )
            DropdownMenuItem(
                { Text("Stop saving this app") }, leadingIcon = { Icon(Icons.Rounded.Block, null) },
                onClick = { menu = false; onStopSaving() },
            )
        }
    }
}

@Composable
private fun EmptyState(search: String, app: String?, granted: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShapeIcon(MaterialShapes.Cookie12Sided, Icons.Rounded.NotificationsActive, 112.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                search.isNotBlank() -> "Nothing matches “$search”"
                app != null -> "Nothing saved from this app"
                granted -> "No notifications yet"
                else -> "Nothing saved yet"
            },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        Text(
            if (granted) "New notifications show up here as they arrive." else "Allow notification access above to start.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AccessCard() {
    val context = LocalContext.current
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(OuterRadius),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShapeIcon(MaterialShapes.Cookie9Sided, Icons.Rounded.NotificationsActive, 52.dp, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            Text("Allow notification access", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text("Recall needs to see notifications to save them. They never leave your phone.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { openListenerSettings(context) }, shapes = ButtonDefaults.shapes()) { Text("Open settings") }
        }
    }
}

@Composable
private fun PausedCard() {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(OuterRadius),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShapeIcon(MaterialShapes.Pill, Icons.Rounded.NotificationsPaused, 40.dp, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary)
            Spacer(Modifier.width(14.dp))
            Text("Saving is paused", Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Button(onClick = { Prefs.setHistorySaving(true) }, shapes = ButtonDefaults.shapes()) { Text("Resume") }
        }
    }
}

// ---------- One conversation ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ThreadScreen(pkg: String, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { HistoryDb.get(context) }
    val changes by db.changes.collectAsStateWithLifecycle()
    val entries by produceState<List<Entry>?>(null, changes) { value = withContext(Dispatchers.IO) { db.thread(pkg, title) } }
    var confirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(entries?.size) {
        val n = entries?.size ?: return@LaunchedEffect
        if (n > 0) listState.scrollToItem(n * 2) // past the header; overshooting just lands at the end
    }

    Page(
        title.ifBlank { appLabel(context, pkg) }, onBack, state = listState, spacing = 0.dp,
        subtitle = appLabel(context, pkg),
        actions = {
            IconButton(onClick = { openApp(context, pkg) }) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Open app") }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete all") }
        },
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(88.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) { AppIcon(pkg, 52) }
                Spacer(Modifier.height(10.dp))
                Text(
                    "${entries?.size ?: 0} saved from ${appLabel(context, pkg)}",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val list = entries.orEmpty()
        list.forEachIndexed { i, e ->
            val prev = list.getOrNull(i - 1)
            val next = list.getOrNull(i + 1)
            val day = dayLabel(e.time)
            val newDay = prev == null || dayLabel(prev.time) != day
            // Messages within a few minutes of each other join into one run of bubbles.
            val first = newDay || e.time - prev!!.time > 5 * 60_000L || sender(prev) != sender(e)
            val last = next == null || dayLabel(next.time) != day || next.time - e.time > 5 * 60_000L || sender(next) != sender(e)
            if (newDay) {
                item(key = "d-${e.id}") {
                    Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = CircleShape) {
                            Text(day, Modifier.padding(horizontal = 14.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLargeEmphasized)
                        }
                    }
                }
            }
            item(key = e.id) {
                Box(Modifier.padding(top = if (first) 10.dp else 2.dp)) { Bubble(e, db, first, last) }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete this conversation?") },
            text = { Text("Removes all ${entries?.size ?: 0} saved notifications here from Recall. The app itself isn't affected.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    Thread { db.deleteThread(pkg, title) }.start()
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

/** Group chats are saved as "Sender: message". */
private fun sender(e: Entry): String? {
    val colon = e.text.indexOf(": ")
    return if (colon in 1..40) e.text.substring(0, colon) else null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(e: Entry, db: HistoryDb, first: Boolean, last: Boolean) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val who = sender(e)
    val body = if (who != null) e.text.substring(who.length + 2) else e.text
    val big = 22.dp
    val small = 6.dp
    Box {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(
                topStart = if (first) big else small, bottomStart = if (last) big else small,
                topEnd = big, bottomEnd = big,
            ),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(
                Modifier.combinedClickable(onClick = {}, onLongClick = { menu = true }).padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                if (who != null && first) Text(who, style = MaterialTheme.typography.labelLargeEmphasized, color = MaterialTheme.colorScheme.primary)
                Text(body.ifBlank { e.title }, style = MaterialTheme.typography.bodyLarge)
                if (last) Text(
                    timeLabel(context, e.time), Modifier.align(Alignment.End).padding(top = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
                )
            }
        }
        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(16.dp)) {
            DropdownMenuItem({ Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; copy(context, e.text) })
            DropdownMenuItem({ Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = {
                menu = false
                Thread { db.delete(e.id) }.start()
            })
        }
    }
}

// ---------- Settings ----------

@Composable
internal fun HistorySettingsScreen(onBack: () -> Unit, chooseApps: () -> Unit) {
    val context = LocalContext.current
    val db = remember { HistoryDb.get(context) }
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val granted = rememberListenerAccess()
    val changes by db.changes.collectAsStateWithLifecycle()
    val total by produceState(0, changes) { value = withContext(Dispatchers.IO) { db.count() } }
    var confirmClear by remember { mutableStateOf(false) }

    Page("Settings", onBack, subtitle = "Notification history") {
        item {
            Group {
                SwitchRow("Save notifications", if (s.historySaving) "New notifications are saved as they arrive" else "Paused: nothing new is saved", s.historySaving, onChange = Prefs::setHistorySaving)
                LinkRow(
                    "Notification access",
                    if (granted) "Allowed" else "Not allowed. Recall can't see notifications yet",
                ) { openListenerSettings(context) }
            }
        }

        item { Section("Apps") }
        item {
            Group {
                ChoiceRow(
                    "Save from",
                    listOf(HistoryMode.ALL_EXCEPT to "All apps", HistoryMode.ONLY to "Chosen apps"),
                    s.historyMode, Prefs::setHistoryMode,
                )
                LinkRow(
                    if (s.historyMode == HistoryMode.ALL_EXCEPT) "Excluded apps" else "Chosen apps",
                    when {
                        s.historyMode == HistoryMode.ALL_EXCEPT && s.historyExcluded.isEmpty() -> "None. Every app is saved"
                        s.historyMode == HistoryMode.ALL_EXCEPT -> "${s.historyExcluded.size} not saved"
                        s.historyIncluded.isEmpty() -> "None yet. Pick the apps to save"
                        else -> "${s.historyIncluded.size} saved"
                    },
                    onClick = chooseApps,
                )
                SwitchRow(
                    "Skip silent notifications", "Low-priority ones that arrive without sound, like promotions and updates",
                    s.historySkipSilent, onChange = Prefs::setHistorySkipSilent,
                )
            }
        }

        item { Section("Storage") }
        item {
            Group {
                ChoiceRow("Keep for", listOf(7 to "7 days", 30 to "30 days", 90 to "90 days", 365 to "1 year"), s.historyDays) {
                    Prefs.setHistoryDays(it)
                    Thread { db.prune(it) }.start()
                }
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$total saved", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { confirmClear = true }, enabled = total > 0) {
                        Text("Clear all", color = if (total > 0) MaterialTheme.colorScheme.error else Color.Unspecified)
                    }
                }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp).padding(top = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
            Text(
                "Everything stays on this phone. Recall has no internet permission, so it couldn't send your notifications anywhere even if it wanted to. " +
                    "Music players, downloads and other ongoing notifications are never saved.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("Deletes all $total saved notifications. This can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmClear = false; Thread { db.clear() }.start() }) { Text("Clear all") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

// ---------- Choosing apps ----------

private data class AppChoice(val pkg: String, val label: String, val saved: Int)

@Composable
internal fun ChooseAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { HistoryDb.get(context) }
    val s by Prefs.settings.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf("") }
    var askDelete by remember { mutableStateOf<AppChoice?>(null) }
    val changes by db.changes.collectAsStateWithLifecycle()

    val apps by produceState<List<AppChoice>?>(null, changes) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val counts = db.apps().associate { it.pkg to it.count }
            val launcher = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName }
            val s0 = Prefs.settings.value
            (launcher + counts.keys + s0.historyExcluded + s0.historyIncluded)
                .distinct()
                .filter { it != context.packageName }
                .map { AppChoice(it, appLabel(context, it), counts[it] ?: 0) }
                .sortedBy { it.label.lowercase() }
        }
    }

    val only = s.historyMode == HistoryMode.ONLY
    Page(if (only) "Chosen apps" else "Excluded apps", onBack, subtitle = if (only) "Only these are saved" else "Everything except these is saved", spacing = SegmentGap) {
        item {
            Text(
                if (only) "Only the apps switched on here are saved." else "Switch an app off to stop saving its notifications.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        item { Box(Modifier.padding(vertical = 10.dp)) { SearchField(search, { search = it }, "Search apps") } }
        val list = apps
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) } }
        } else {
            val shown = list.filter { search.isBlank() || it.label.contains(search.trim(), ignoreCase = true) }
            val (busy, rest) = shown.partition { it.saved > 0 }
            fun section(title: String, rows: List<AppChoice>) {
                if (rows.isEmpty()) return
                item(key = "h-$title") { Section(title) }
                rows.forEachIndexed { i, a ->
                    item(key = a.pkg) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = segmentShape(i, rows.size)) {
                            ChoiceAppRow(a, s.savesFrom(a.pkg)) { on -> toggle(a, on) { askDelete = it } }
                        }
                    }
                }
            }
            section("In your history", busy.sortedByDescending { it.saved })
            section("Other apps", rest)
        }
    }

    askDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { askDelete = null },
            title = { Text("Delete what's saved from ${a.label}?") },
            text = { Text("Recall won't save new ones. You can also delete the ${a.saved} already saved.") },
            confirmButton = { TextButton(onClick = { askDelete = null; Thread { db.clear(a.pkg) }.start() }) { Text("Delete ${a.saved}") } },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text("Keep them") } },
        )
    }
}

private fun toggle(a: AppChoice, on: Boolean, ask: (AppChoice) -> Unit) {
    Prefs.setSavesFrom(a.pkg, on)
    if (!on && a.saved > 0) ask(a)
}

@Composable
private fun ChoiceAppRow(a: AppChoice, saving: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!saving) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(a.pkg, 36)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.saved > 0) Text("${a.saved} saved", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        RecallSwitch(saving, onChange)
    }
}
