package dev.tuner.service

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.os.PowerManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tuner.KeyStream
import dev.tuner.Prefs
import dev.tuner.Side
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class Level(val current: Int, val max: Int, val min: Int) {
    val fraction get() = if (max <= min) 0f else (current - min).toFloat() / (max - min)
}

/** The streams the expanded panel shows, in order. */
val PanelStreams = listOf(
    AudioManager.STREAM_MUSIC,
    AudioManager.STREAM_RING,
    AudioManager.STREAM_NOTIFICATION,
    AudioManager.STREAM_ALARM,
    AudioManager.STREAM_VOICE_CALL,
)

/** Replaces the system volume popup with Tuner's own panel. */
class VolumeModule(private val service: AccessibilityService, private val scope: CoroutineScope) {
    private val am = service.getSystemService(AudioManager::class.java)
    private val pm = service.getSystemService(PowerManager::class.java)

    // State the panel draws from.
    var visible by mutableStateOf(false)
        private set
    var expanded by mutableStateOf(false)
    var activeStream by mutableIntStateOf(AudioManager.STREAM_MUSIC)
        private set
    var ringerMode by mutableIntStateOf(am.ringerMode)
        private set
    val levels = mutableStateMapOf<Int, Level>()

    /** The app in front, from window events; volume keys are left alone in camera apps. */
    var foregroundPackage: String? = null

    private var consumingKeys = false
    private var hideJob: Job? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    // Built once and kept attached but hidden, so a key press only has to flip it visible.
    private val overlay = Overlay(service, Overlay.params(flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) {
        VolumePanel(this)
    }.apply { onOutsideTouch = { hide() } }
    private var placedSide: Side? = null

    /** Called when the module is switched on, and again when its settings change. */
    fun prepare() {
        val side = Prefs.settings.value.volumeSide
        if (overlay.isShown && placedSide == side) return
        val dm = service.resources.displayMetrics
        overlay.update {
            gravity = Gravity.TOP or if (side == Side.RIGHT) Gravity.END else Gravity.START
            x = (12 * dm.density).toInt()
            y = (dm.heightPixels * 0.2f).toInt()
        }
        overlay.show()
        placedSide = side
        refresh()
    }

    /**
     * Android holds the key press until this returns (and gives it to the stock panel if we're
     * slow), so decide right away and do the actual work just after.
     */
    fun onKey(event: KeyEvent): Boolean {
        val up = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (!up && event.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return false

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount == 0) consumingKeys = shouldHandle()
            if (!consumingKeys) return false
            main.post {
                if (!visible) {
                    // A fresh press picks the stream; holding the key keeps it.
                    activeStream = pickStream()
                    expanded = false
                }
                adjust(activeStream, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER)
                show()
            }
            return true
        }
        // Swallow the matching key-up only if we swallowed the key-down.
        return consumingKeys.also { if (event.action == KeyEvent.ACTION_UP) consumingKeys = false }
    }

    private fun shouldHandle(): Boolean {
        if (!pm.isInteractive) return false // screen off: let Android do what it normally does
        if (am.mode != AudioManager.MODE_NORMAL) return false // calls, ringing, voice chats
        val pkg = foregroundPackage.orEmpty()
        if ("camera" in pkg.lowercase() || "snapcam" in pkg.lowercase()) return false // shutter key
        return true
    }

    private fun pickStream(): Int = when {
        Prefs.settings.value.volumeKeys == KeyStream.MEDIA -> AudioManager.STREAM_MUSIC
        am.isMusicActive -> AudioManager.STREAM_MUSIC
        else -> AudioManager.STREAM_RING
    }

    fun adjust(stream: Int, direction: Int) {
        try {
            am.adjustStreamVolume(stream, direction, 0)
        } catch (e: SecurityException) {
            // Going below vibrate into silent needs Do Not Disturb access.
        }
        refresh()
    }

    fun set(stream: Int, value: Int) {
        val level = levels[stream]
        val ringLike = stream == AudioManager.STREAM_RING || stream == AudioManager.STREAM_NOTIFICATION
        try {
            if (ringLike && level != null && value <= level.min && !hasDnd()) {
                // Zero ring volume means silent, which needs Do Not Disturb access; vibrate doesn't.
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            } else {
                am.setStreamVolume(stream, value, 0)
            }
        } catch (e: SecurityException) {
            Tools.toast(service, "Allow Do Not Disturb access in Tuner to go silent")
        }
        refresh()
        keepOpen()
    }

    private fun hasDnd() =
        service.getSystemService(android.app.NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun cycleRinger() {
        Tools.cycleRinger(service)
        refresh()
        keepOpen()
    }

    fun toggleExpanded() {
        expanded = !expanded
        refresh()
        keepOpen()
    }

    fun refresh() {
        ringerMode = am.ringerMode
        PanelStreams.forEach {
            levels[it] = Level(am.getStreamVolume(it), am.getStreamMaxVolume(it), am.getStreamMinVolume(it))
        }
    }

    fun show() {
        prepare()
        refresh()
        if (!visible) {
            visible = true
            overlay.setTouchable(true)
        }
        keepOpen()
    }

    /** Restarts the auto-hide timer; called on every touch so the panel stays while in use. */
    fun keepOpen() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(Prefs.settings.value.volumeTimeoutMs.toLong() + if (expanded) 2000 else 0)
            hide()
        }
    }

    fun hide() {
        hideJob?.cancel()
        if (!visible) return
        visible = false
        overlay.setTouchable(false)
    }

    fun destroy() {
        hideJob?.cancel()
        visible = false
        overlay.hide()
        placedSide = null
    }

    companion object {
        fun streamName(stream: Int) = when (stream) {
            AudioManager.STREAM_MUSIC -> "Media"
            AudioManager.STREAM_RING -> "Ring"
            AudioManager.STREAM_NOTIFICATION -> "Alerts"
            AudioManager.STREAM_ALARM -> "Alarm"
            AudioManager.STREAM_VOICE_CALL -> "Calls"
            else -> "Volume"
        }
    }
}
