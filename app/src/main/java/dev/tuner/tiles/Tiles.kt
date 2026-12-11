package dev.tuner.tiles

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.tuner.R
import dev.tuner.service.TunerService
import dev.tuner.service.Tool
import dev.tuner.service.Tools
import dev.tuner.ui.MainActivity

/** Base for tiles that need the accessibility service; without it they open Tuner to turn it on. */
abstract class TunerTile : TileService() {
    protected val service get() = TunerService.instance

    override fun onStartListening() = refresh()

    override fun onClick() {
        val s = service
        if (s == null) {
            openApp()
            return
        }
        act(s)
        refresh()
    }

    abstract fun act(s: TunerService)
    open fun refresh() {
        val t = qsTile ?: return
        t.state = Tile.STATE_INACTIVE
        t.updateTile()
    }

    protected fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    protected fun collapseShade(s: TunerService) {
        s.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
    }
}

class CaffeineTile : TunerTile() {
    override fun act(s: TunerService) = s.caffeine.set(!s.caffeine.on.value)
    override fun refresh() {
        val t = qsTile ?: return
        val on = service?.caffeine?.on?.value == true
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) "Screen stays on" else "Off"
        t.updateTile()
    }
}

class LockTile : TunerTile() {
    override fun act(s: TunerService) {
        collapseShade(s)
        Tools.run(s, Tool.LOCK)
    }
}

class ScreenshotTile : TunerTile() {
    override fun act(s: TunerService) {
        collapseShade(s)
        Tools.run(s, Tool.SCREENSHOT)
    }
}

/** Works without the accessibility service: ringer mode is a normal app permission. */
class SoundModeTile : TileService() {
    override fun onStartListening() = refresh()

    override fun onClick() {
        Tools.cycleRinger(this)
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        val mode = getSystemService(AudioManager::class.java).ringerMode
        val (label, icon) = when (mode) {
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate" to R.drawable.ic_tile_vibrate
            AudioManager.RINGER_MODE_SILENT -> "Silent" to R.drawable.ic_tile_silent
            else -> "Ring" to R.drawable.ic_tile_sound
        }
        t.state = if (mode == AudioManager.RINGER_MODE_NORMAL) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        t.icon = Icon.createWithResource(this, icon)
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = label
        t.updateTile()
    }
}
