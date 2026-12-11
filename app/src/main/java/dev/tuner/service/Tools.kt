package dev.tuner.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Tune

enum class Tool(val label: String, val icon: ImageVector) {
    FLASHLIGHT("Flashlight", Icons.Rounded.FlashlightOn),
    SCREENSHOT("Screenshot", Icons.Rounded.Screenshot),
    LOCK("Lock", Icons.Rounded.Lock),
    NOTIFICATIONS("Notifications", Icons.Rounded.Notifications),
    QUICK_SETTINGS("Quick settings", Icons.Rounded.Tune),
    RECENTS("Recents", Icons.Rounded.Apps),
    POWER("Power menu", Icons.Rounded.PowerSettingsNew),
}

object Tools {
    private val main = Handler(Looper.getMainLooper())
    private var torchOn = false
    private var torchCallbackRegistered = false

    fun run(service: AccessibilityService, tool: Tool) {
        when (tool) {
            Tool.FLASHLIGHT -> toggleTorch(service)
            // Give whatever panel or shade is open time to close, so it isn't in the picture.
            Tool.SCREENSHOT -> main.postDelayed({ service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) }, 450)
            Tool.LOCK -> main.postDelayed({ service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }, 150)
            Tool.NOTIFICATIONS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            Tool.QUICK_SETTINGS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            Tool.RECENTS -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            Tool.POWER -> service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
        }
    }

    private fun toggleTorch(context: Context) {
        val cm = context.getSystemService(CameraManager::class.java)
        if (!torchCallbackRegistered) {
            // Track the real state, so turning it on from Quick Settings is noticed too.
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
            }, main)
            torchCallbackRegistered = true
        }
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) {
            toast(context, "No flashlight on this phone")
            return
        }
        try {
            cm.setTorchMode(id, !torchOn)
        } catch (e: Exception) {
            toast(context, "Flashlight is in use by another app")
        }
    }

    /** Normal → vibrate → silent → normal. Silent is skipped without Do Not Disturb access. */
    fun cycleRinger(context: Context): Int {
        val am = context.getSystemService(AudioManager::class.java)
        val canSilence = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        val next = when (am.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (canSilence) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            am.ringerMode = next
        } catch (e: SecurityException) {
            toast(context, "Allow Do Not Disturb access in Recall to use silent mode")
        }
        return am.ringerMode
    }

    private var lastToast = ""
    private var lastToastAt = 0L

    /** At most one of the same message every few seconds, so a dragged slider can't queue dozens. */
    fun toast(context: Context, text: String) {
        val now = android.os.SystemClock.uptimeMillis()
        if (text == lastToast && now - lastToastAt < 4000) return
        lastToast = text
        lastToastAt = now
        main.post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    }
}
