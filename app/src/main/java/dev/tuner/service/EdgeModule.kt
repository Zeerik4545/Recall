package dev.tuner.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tuner.Prefs
import dev.tuner.Settings
import dev.tuner.Side
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** A thin handle on the screen edge that opens a panel of apps and tools. */
class EdgeModule(private val service: AccessibilityService, private val scope: CoroutineScope) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val density = service.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    var open by mutableStateOf(false)
        private set

    private var handle: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var closeJob: Job? = null

    private val panel = Overlay(
        service,
        Overlay.params(
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = WindowManager.LayoutParams.MATCH_PARENT,
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        ),
    ) { EdgePanel(this) }

    fun apply(s: Settings) {
        if (!s.edgeEnabled) {
            removeHandle()
            close()
            return
        }
        if (handle == null) addHandle()
        positionHandle(s)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addHandle() {
        val bar = View(service).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(3).toFloat()
                setColor(0x99FFFFFF.toInt())
            }
        }
        val touchArea = FrameLayout(service).apply { addView(bar, FrameLayout.LayoutParams(dp(5), dp(84), Gravity.CENTER_VERTICAL)) }

        var downX = 0f
        var downY = 0f
        var fired = false
        touchArea.setOnTouchListener { v, e ->
            val inward = if (Prefs.settings.value.edgeSide == Side.LEFT) e.rawX - downX else downX - e.rawX
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; fired = false }
                MotionEvent.ACTION_MOVE -> if (!fired && inward > dp(18) && inward > abs(e.rawY - downY)) {
                    fired = true
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    openPanel()
                }
                MotionEvent.ACTION_UP -> if (!fired && abs(e.rawX - downX) < dp(8) && abs(e.rawY - downY) < dp(8)) {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    openPanel()
                }
            }
            true
        }
        val params = WindowManager.LayoutParams(
            dp(22), dp(110),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }
        wm.addView(touchArea, params)
        handle = touchArea
        handleParams = params
    }

    private fun positionHandle(s: Settings) {
        val h = handle ?: return
        val p = handleParams ?: return
        val left = s.edgeSide == Side.LEFT
        p.gravity = Gravity.TOP or if (left) Gravity.START else Gravity.END
        p.x = 0
        p.y = ((service.resources.displayMetrics.heightPixels - p.height) * s.edgePosition).toInt()
        // Keep the visible bar flush with the screen edge.
        (h as FrameLayout).getChildAt(0).layoutParams =
            FrameLayout.LayoutParams(dp(5), dp(84), Gravity.CENTER_VERTICAL or if (left) Gravity.START else Gravity.END)
        wm.updateViewLayout(h, p)
    }

    private fun removeHandle() {
        handle?.let { runCatching { wm.removeView(it) } }
        handle = null
        handleParams = null
    }

    fun openPanel() {
        closeJob?.cancel()
        handle?.visibility = View.INVISIBLE
        panel.show()
        open = true
    }

    fun close() {
        if (!open) return
        open = false
        closeJob = scope.launch {
            delay(300)
            if (!open) {
                panel.hide()
                handle?.visibility = View.VISIBLE
            }
        }
    }

    fun launch(pkg: String) {
        close()
        val intent = service.packageManager.getLaunchIntentForPackage(pkg) ?: return
        service.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
    }

    fun tool(t: Tool) {
        close()
        Tools.run(service, t)
    }

    /** Hidden in landscape, where the edge is usually a game's or video's controls. */
    fun onOrientation(landscape: Boolean) {
        if (landscape) close()
        handle?.visibility = if (landscape || open) View.INVISIBLE else View.VISIBLE
    }

    fun destroy() {
        closeJob?.cancel()
        panel.hide()
        removeHandle()
    }
}
