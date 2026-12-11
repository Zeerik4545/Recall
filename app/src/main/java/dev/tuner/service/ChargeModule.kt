package dev.tuner.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tuner.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Plays a short full-screen animation whenever a charger is plugged in. */
class ChargeModule(private val service: TunerService, private val scope: CoroutineScope) {
    private val battery = service.getSystemService(BatteryManager::class.java)
    private val power = service.getSystemService(PowerManager::class.java)

    var level by mutableIntStateOf(0)
        private set
    var watts by mutableFloatStateOf(0f)
        private set

    /** Flips false to play the exit animation before the window goes. */
    var visible by mutableStateOf(false)
        private set

    private var job: Job? = null
    private val overlay = Overlay(
        service,
        Overlay.params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT),
    ) { ChargeAnimation(this) }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> if (Prefs.settings.value.chargeEnabled) play()
                Intent.ACTION_POWER_DISCONNECTED -> dismiss()
            }
        }
    }
    private var registered = false

    fun apply(enabled: Boolean) {
        if (enabled && !registered) {
            service.registerReceiver(receiver, IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            })
            registered = true
        } else if (!enabled && registered) {
            runCatching { service.unregisterReceiver(receiver) }
            registered = false
            dismiss()
        }
    }

    /** Shows the animation. [force] is for the Preview button, which plays even if not charging. */
    fun play(force: Boolean = false) {
        // Plugging in usually wakes the screen; give ColorOS a moment, and skip it if it stayed off.
        job?.cancel()
        job = scope.launch {
            delay(if (force) 0 else 250)
            if (!force && !power.isInteractive) return@launch
            level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            watts = 0f
            overlay.show()
            visible = true
            val end = System.currentTimeMillis() + Prefs.settings.value.chargeDurationMs
            // The charger takes a second or two to ramp up, so keep sampling while we're on screen.
            while (isActive && System.currentTimeMillis() < end) {
                readWatts()?.let { watts = it }
                delay(400)
            }
            dismiss()
        }
    }

    fun dismiss() {
        if (!overlay.isShown) return
        job?.cancel()
        visible = false
        job = scope.launch {
            delay(320)
            overlay.hide()
        }
    }

    fun destroy() {
        apply(false)
        job?.cancel()
        overlay.hide()
    }

    /**
     * Android says current_now is in microamps, but some phones (older OnePlus among them) report
     * milliamps. Anything that doesn't come out as a believable charging power is dropped.
     */
    private fun readWatts(): Float? {
        val raw = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Int.MIN_VALUE || raw == 0) return null
        val amps = if (abs(raw) < 20_000) abs(raw) / 1000f else abs(raw) / 1_000_000f
        val mv = service.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        if (mv <= 0) return null
        val w = amps * mv / 1000f
        return w.takeIf { it in 1f..150f }
    }
}
