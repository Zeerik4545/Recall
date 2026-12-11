@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.height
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
        item { Group { SwitchRow("Play when plugged in", "Tap it to close it early", s.chargeEnabled, running, onChange = Prefs::setChargeEnabled) } }
        item {
            FilledTonalButton(
                onClick = { TunerService.instance?.charge?.play(force = true) },
                enabled = running, modifier = Modifier.fillMaxWidth().height(56.dp),
                shapes = ButtonDefaults.shapes(),
            ) { Text("Preview", style = MaterialTheme.typography.titleMedium) }
        }
        item { Section("Look") }
        item {
            Group {
                ChoiceRow("Style", ChargeStyle.entries.map { it to it.label }, s.chargeStyle, onSelect = Prefs::setChargeStyle)
                ChoiceRow("Show for", listOf(2000 to "2 s", 3000 to "3 s", 5000 to "5 s"), s.chargeDurationMs, onSelect = Prefs::setChargeDuration)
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

