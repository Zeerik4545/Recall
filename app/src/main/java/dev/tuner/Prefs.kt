package dev.tuner

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Side { LEFT, RIGHT }

/** Which apps notification history saves from. */
enum class HistoryMode { ALL_EXCEPT, ONLY }

enum class ChargeStyle(val label: String) { RING("Ring"), WAVE("Wave"), PULSE("Pulse") }


data class Settings(
    val edgeEnabled: Boolean = false,
    val edgeSide: Side = Side.LEFT,
    /** 0 = top of the screen, 1 = bottom. */
    val edgePosition: Float = 0.35f,
    val edgeApps: List<String> = emptyList(),
    val accent: Int = WALLPAPER_ACCENT,
    val chargeEnabled: Boolean = false,
    val chargeStyle: ChargeStyle = ChargeStyle.RING,
    val chargeDurationMs: Int = 3000,
    val historyDays: Int = 365,
    val historySaving: Boolean = true,
    val historyMode: HistoryMode = HistoryMode.ALL_EXCEPT,
    /** Apps not saved in ALL_EXCEPT mode. */
    val historyExcluded: Set<String> = emptySet(),
    /** The only apps saved in ONLY mode. Kept separately so switching modes loses neither list. */
    val historyIncluded: Set<String> = emptySet(),
    val historySkipSilent: Boolean = false,
) {
    fun savesFrom(pkg: String) = when (historyMode) {
        HistoryMode.ALL_EXCEPT -> pkg !in historyExcluded
        HistoryMode.ONLY -> pkg in historyIncluded
    }
}

/** Accent value meaning "take the colour from the wallpaper" (Material You). */
const val WALLPAPER_ACCENT = 0

val Accents = listOf(
    WALLPAPER_ACCENT,
    0xFF7C5CFF.toInt(), // violet
    0xFF22C1EE.toInt(), // cyan
    0xFF3DBE7A.toInt(), // green
    0xFFF2A93B.toInt(), // amber
    0xFFFF5C7A.toInt(), // pink
    0xFF8AA4B8.toInt(), // slate
)

/** The accent as a colour; the wallpaper option resolves to the system's Material You primary. */
@androidx.compose.runtime.Composable
fun Settings.accentColor(): Color =
    if (accent == WALLPAPER_ACCENT) androidx.compose.material3.dynamicDarkColorScheme(androidx.compose.ui.platform.LocalContext.current).primary
    else Color(accent)

/** Settings shared by the app screens, the accessibility service and the tiles (all one process). */
object Prefs {
    private lateinit var sp: SharedPreferences
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    // Kept as a field: SharedPreferences only holds listeners weakly.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _settings.value = read() }

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences("tuner", Context.MODE_PRIVATE)
        sp.registerOnSharedPreferenceChangeListener(listener)
        _settings.value = read()
    }

    private fun read() = Settings(
        edgeEnabled = sp.getBoolean("edge_enabled", false),
        edgeSide = Side.valueOf(sp.getString("edge_side", Side.LEFT.name)!!),
        edgePosition = sp.getFloat("edge_position", 0.35f),
        edgeApps = sp.getString("edge_apps", "")!!.split(',').filter { it.isNotBlank() },
        accent = sp.getInt("accent", WALLPAPER_ACCENT),
        chargeEnabled = sp.getBoolean("charge_enabled", false),
        chargeStyle = runCatching { ChargeStyle.valueOf(sp.getString("charge_style", "RING")!!) }.getOrDefault(ChargeStyle.RING),
        chargeDurationMs = sp.getInt("charge_duration", 3000),
        historyDays = sp.getInt("history_days", 365),
        historySaving = sp.getBoolean("history_saving", true),
        historyMode = runCatching { HistoryMode.valueOf(sp.getString("history_mode", "ALL_EXCEPT")!!) }.getOrDefault(HistoryMode.ALL_EXCEPT),
        // System UI and Android itself mostly post battery and USB notices, so they start excluded.
        historyExcluded = sp.getStringSet("history_excluded", null)?.toSet() ?: setOf("android", "com.android.systemui"),
        historyIncluded = sp.getStringSet("history_included", null)?.toSet() ?: emptySet(),
        historySkipSilent = sp.getBoolean("history_skip_silent", false),
    )

    fun update(block: SharedPreferences.Editor.() -> Unit) = sp.edit().apply(block).apply()

    fun setEdgeEnabled(v: Boolean) = update { putBoolean("edge_enabled", v) }
    fun setEdgeSide(v: Side) = update { putString("edge_side", v.name) }
    fun setEdgePosition(v: Float) = update { putFloat("edge_position", v) }
    fun setEdgeApps(v: List<String>) = update { putString("edge_apps", v.joinToString(",")) }
    fun setAccent(v: Int) = update { putInt("accent", v) }
    fun setChargeEnabled(v: Boolean) = update { putBoolean("charge_enabled", v) }
    fun setChargeStyle(v: ChargeStyle) = update { putString("charge_style", v.name) }
    fun setChargeDuration(v: Int) = update { putInt("charge_duration", v) }
    fun setHistoryDays(v: Int) = update { putInt("history_days", v) }
    fun setHistorySaving(v: Boolean) = update { putBoolean("history_saving", v) }
    fun setHistoryMode(v: HistoryMode) = update { putString("history_mode", v.name) }
    fun setHistorySkipSilent(v: Boolean) = update { putBoolean("history_skip_silent", v) }

    /** Turns saving from one app on or off, in whichever mode is active. */
    fun setSavesFrom(pkg: String, save: Boolean) {
        val s = settings.value
        when (s.historyMode) {
            HistoryMode.ALL_EXCEPT -> update {
                putStringSet("history_excluded", if (save) s.historyExcluded - pkg else s.historyExcluded + pkg)
            }
            HistoryMode.ONLY -> update {
                putStringSet("history_included", if (save) s.historyIncluded + pkg else s.historyIncluded - pkg)
            }
        }
    }
}
