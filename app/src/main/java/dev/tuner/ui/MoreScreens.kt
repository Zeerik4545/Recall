package dev.tuner.ui

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tuner.ChargeStyle
import dev.tuner.Prefs
import dev.tuner.history.AppCount
import dev.tuner.history.Entry
import dev.tuner.history.HistoryDb
import dev.tuner.history.HistoryListener
import dev.tuner.service.TunerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------- Charging animation ----------

@Composable
internal fun ChargeScreen(onBack: () -> Unit) {
    val s by Prefs.settings.collectAsStateWithLifecycle()
    val running = rememberServiceRunning()
    Page("Charging animation", onBack) {
        if (!running) item { NeedsService() }
        item { Group { SwitchRow("Play when plugged in", "Tap it to close it early", s.chargeEnabled, running, Prefs::setChargeEnabled) } }
        item {
            FilledTonalButton(
                onClick = { TunerService.instance?.charge?.play(force = true) },
                enabled = running, modifier = Modifier.fillMaxWidth(),
            ) { Text("Preview") }
        }
        item { Section("Look") }
        item {
            Group {
                ChoiceRow("Style", ChargeStyle.entries.map { it to it.label }, s.chargeStyle, Prefs::setChargeStyle)
                ChoiceRow("Show for", listOf(2000 to "2 s", 3000 to "3 s", 5000 to "5 s"), s.chargeDurationMs, Prefs::setChargeDuration)
            }
        }
        item {
            Text(
                "It uses your accent colour. The wattage is what Android reports and can lag a second behind the charger.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

// ---------- Notification history ----------

private fun hasListenerAccess(context: Context) =
    context.getSystemService(NotificationManager::class.java)
        .isNotificationListenerAccessGranted(ComponentName(context, HistoryListener::class.java))

@Composable
internal fun HistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { HistoryDb.get(context) }
    val s by Prefs.settings.collectAsStateWithLifecycle()
    var granted by remember { mutableStateOf(hasListenerAccess(context)) }
    LifecycleResumeEffect(Unit) {
        granted = hasListenerAccess(context)
        onPauseOrDispose {}
    }
    var search by rememberSaveable { mutableStateOf("") }
    var app by rememberSaveable { mutableStateOf<String?>(null) }
    val changes by db.changes.collectAsStateWithLifecycle()

    val apps by produceState(emptyList<AppCount>(), changes) { value = withContext(Dispatchers.IO) { db.apps() } }
    val entries by produceState<List<Entry>?>(null, changes, search, app) {
        value = withContext(Dispatchers.IO) { db.query(search, app) }
    }

    Page("Notification history", onBack) {
        if (!granted) item { AccessCard(context) }

        item {
            OutlinedTextField(
                search, { search = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Search") }, singleLine = true, shape = RoundedCornerShape(20.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
            )
        }
        if (apps.size > 1) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                item { FilterChip(app == null, { app = null }, label = { Text("All") }) }
                items(apps, key = { it.pkg }) { a ->
                    FilterChip(
                        app == a.pkg, { app = if (app == a.pkg) null else a.pkg },
                        label = { Text("${appLabel(context, a.pkg)} · ${a.count}") },
                        leadingIcon = { appIcon(a.pkg)?.let { Image(it, null, Modifier.size(18.dp)) } },
                    )
                }
            }
        }

        val list = entries
        when {
            list == null -> {}
            list.isEmpty() -> item {
                Text(
                    when {
                        search.isNotBlank() -> "Nothing matches “$search”."
                        granted -> "New notifications will show up here as they arrive."
                        else -> "Allow notification access to start saving them."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 24.dp),
                )
            }
            else -> {
                var lastDay = ""
                list.forEach { e ->
                    val day = dayLabel(e.time)
                    if (day != lastDay) {
                        lastDay = day
                        item(key = "day-$day") { Section(day) }
                    }
                    item(key = e.id) { EntryRow(e, db) }
                }
            }
        }

        item { Section("Settings") }
        item {
            Group {
                ChoiceRow("Keep for", listOf(7 to "7 days", 30 to "30 days", 90 to "90 days"), s.historyDays) {
                    Prefs.setHistoryDays(it)
                    Thread { db.prune(it) }.start()
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                    if (app != null) TextButton(onClick = { db.clear(app); app = null }) { Text("Clear ${appLabel(context, app!!)}") }
                    TextButton(onClick = { db.clear() }) { Text("Clear all") }
                }
            }
        }
        item {
            Text(
                "Saved only on this phone. Tap an entry to open its app, long-press to copy it. " +
                    "Media players, downloads and other ongoing notifications are skipped.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun AccessCard(context: Context) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsActive, null)
                Spacer(Modifier.width(12.dp))
                Text("Allow notification access", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Tuner needs to see notifications to save them. They never leave your phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = {
                val component = ComponentName(context, HistoryListener::class.java).flattenToString()
                val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
                runCatching { context.startActivity(detail) }
                    .onFailure { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }) { Text("Open settings") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntryRow(e: Entry, db: HistoryDb) {
    val context = LocalContext.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .combinedClickable(
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage(e.pkg)?.let {
                            context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    onLongClick = {
                        val text = listOf(e.title, e.text).filter { it.isNotBlank() }.joinToString("\n")
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Notification", text))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                    },
                )
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            val icon = appIcon(e.pkg)
            if (icon != null) Image(icon, null, Modifier.size(36.dp)) else Spacer(Modifier.size(36.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        appLabel(context, e.pkg), Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1,
                    )
                    Text(
                        " · " + DateFormat.getTimeFormat(context).format(e.time),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (e.title.isNotBlank()) Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (e.text.isNotBlank()) Text(e.text, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { Thread { db.delete(e.id) }.start() }) {
                Icon(Icons.Rounded.Close, "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private val labels = HashMap<String, String>()

private fun appLabel(context: Context, pkg: String): String = labels.getOrPut(pkg) {
    runCatching { context.packageManager.run { getApplicationLabel(getApplicationInfo(pkg, 0)).toString() } }.getOrDefault(pkg)
}

private fun dayLabel(time: Long): String = when {
    DateUtils.isToday(time) -> "Today"
    DateUtils.isToday(time + 86_400_000L) -> "Yesterday"
    else -> DateFormat.format("EEEE d MMMM", time).toString()
}
