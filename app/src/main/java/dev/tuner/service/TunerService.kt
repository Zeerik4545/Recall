package dev.tuner.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import dev.tuner.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The one service behind every Tuner module. Users turn it on once in Accessibility settings. */
class TunerService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var volume: VolumeModule
        private set
    lateinit var edge: EdgeModule
        private set
    lateinit var caffeine: Caffeine
        private set
    lateinit var charge: ChargeModule
        private set

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            volume.hide()
            edge.close()
            charge.dismiss()
            caffeine.set(false) // Caffeine lasts until the screen goes off
        }
    }

    private var settingsJob: Job? = null

    /**
     * Some phones (ColorOS among them) connect the service more than once, e.g. after an update.
     * Each time, take down whatever an earlier connection built so panels are never doubled up.
     */
    override fun onServiceConnected() {
        Prefs.init(this)
        instance?.takeIf { it !== this }?.shutdown()
        teardownModules()

        volume = VolumeModule(this, scope)
        edge = EdgeModule(this, scope)
        caffeine = Caffeine(this)
        charge = ChargeModule(this, scope)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        settingsJob = scope.launch {
            Prefs.settings.collect { s ->
                edge.apply(s)
                charge.apply(s.chargeEnabled)
                if (s.volumeEnabled) volume.prepare() else volume.destroy()
            }
        }
        instance = this
        _running.value = true
    }

    private fun teardownModules() {
        settingsJob?.cancel()
        settingsJob = null
        if (::volume.isInitialized) {
            runCatching { unregisterReceiver(screenOff) }
            volume.destroy()
            edge.destroy()
            charge.destroy()
            caffeine.set(false)
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!::volume.isInitialized || !Prefs.settings.value.volumeEnabled) return false
        return volume.onKey(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Our own overlays and the system shade aren't "the app in front".
        if (pkg == packageName || pkg == "com.android.systemui" || !::volume.isInitialized) return
        volume.foregroundPackage = pkg
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::edge.isInitialized) edge.onOrientation(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        shutdown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        teardownModules()
        scope.cancel()
        if (instance === this) {
            instance = null
            _running.value = false
        }
    }

    companion object {
        @Volatile
        var instance: TunerService? = null
            private set
        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()
    }
}

/** Keeps the screen on with an invisible 1×1 window, which needs no extra permission. */
class Caffeine(private val service: AccessibilityService) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on.asStateFlow()

    fun set(enabled: Boolean) {
        if (enabled && view == null) {
            val v = View(service)
            wm.addView(
                v,
                WindowManager.LayoutParams(
                    1, 1,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.TRANSPARENT,
                ),
            )
            view = v
        } else if (!enabled) {
            view?.let { runCatching { wm.removeView(it) } }
            view = null
        }
        _on.value = view != null
        TileRefresh.request(service)
    }
}
