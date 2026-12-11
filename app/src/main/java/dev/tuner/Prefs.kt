package dev.tuner

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Side { LEFT, RIGHT }

enum class ChargeStyle(val label: String) { RING("Ring"), WAVE("Wave"), PULSE("Pulse") }

/** Which volume the keys change when nothing says otherwise. */
enum class KeyStream { AUTO, MEDIA }

data class Settings(
    val volumeEnabled: Boolean = false,
    val volumeSide: Side = Side.RIGHT,
    val volumeKeys: KeyStream = KeyStream.AUTO,
    val volumeTimeoutMs: Int = 3000,
    val edgeEnabled: Boolean = false,
    val edgeSide: Side = Side.LEFT,
    /** 0 = top of the screen, 1 = bottom. */
    val edgePosition: Float = 0.35f,
    val edgeApps: List<String> = emptyList(),
    val accent: Int = Accents.first(),
    val chargeEnabled: Boolean = false,
    val chargeStyle: ChargeStyle = ChargeStyle.RING,
    val chargeDurationMs: Int = 3000,
    val historyDays: Int = 30,
)

val Accents = listOf(
    0xFF7C5CFF.toInt(), // violet
    0xFF22C1EE.toInt(), // cyan
    0xFF3DBE7A.toInt(), // green
    0xFFF2A93B.toInt(), // amber
    0xFFFF5C7A.toInt(), // pink
    0xFFECECEC.toInt(), // white
)

fun Settings.accentColor() = Color(accent)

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
        volumeEnabled = sp.getBoolean("volume_enabled", false),
        volumeSide = Side.valueOf(sp.getString("volume_side", Side.RIGHT.name)!!),
        volumeKeys = KeyStream.valueOf(sp.getString("volume_keys", KeyStream.AUTO.name)!!),
        volumeTimeoutMs = sp.getInt("volume_timeout", 3000),
        edgeEnabled = sp.getBoolean("edge_enabled", false),
        edgeSide = Side.valueOf(sp.getString("edge_side", Side.LEFT.name)!!),
        edgePosition = sp.getFloat("edge_position", 0.35f),
        edgeApps = sp.getString("edge_apps", "")!!.split(',').filter { it.isNotBlank() },
        accent = sp.getInt("accent", Accents.first()),
        chargeEnabled = sp.getBoolean("charge_enabled", false),
        chargeStyle = runCatching { ChargeStyle.valueOf(sp.getString("charge_style", "RING")!!) }.getOrDefault(ChargeStyle.RING),
        chargeDurationMs = sp.getInt("charge_duration", 3000),
        historyDays = sp.getInt("history_days", 30),
    )

    fun update(block: SharedPreferences.Editor.() -> Unit) = sp.edit().apply(block).apply()

    fun setVolumeEnabled(v: Boolean) = update { putBoolean("volume_enabled", v) }
    fun setVolumeSide(v: Side) = update { putString("volume_side", v.name) }
    fun setVolumeKeys(v: KeyStream) = update { putString("volume_keys", v.name) }
    fun setVolumeTimeout(v: Int) = update { putInt("volume_timeout", v) }
    fun setEdgeEnabled(v: Boolean) = update { putBoolean("edge_enabled", v) }
    fun setEdgeSide(v: Side) = update { putString("edge_side", v.name) }
    fun setEdgePosition(v: Float) = update { putFloat("edge_position", v) }
    fun setEdgeApps(v: List<String>) = update { putString("edge_apps", v.joinToString(",")) }
    fun setAccent(v: Int) = update { putInt("accent", v) }
    fun setChargeEnabled(v: Boolean) = update { putBoolean("charge_enabled", v) }
    fun setChargeStyle(v: ChargeStyle) = update { putString("charge_style", v.name) }
    fun setChargeDuration(v: Int) = update { putInt("charge_duration", v) }
    fun setHistoryDays(v: Int) = update { putInt("history_days", v) }
}
