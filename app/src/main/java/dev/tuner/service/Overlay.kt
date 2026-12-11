package dev.tuner.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * A window drawn over other apps by the accessibility service. TYPE_ACCESSIBILITY_OVERLAY
 * needs no "draw over other apps" permission and also shows over the lock screen.
 */
class Overlay(
    private val context: Context,
    private val params: WindowManager.LayoutParams,
    private val content: @Composable () -> Unit,
) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var owner: OverlayOwner? = null

    val isShown get() = view != null

    /** Called for touches outside the window, when FLAG_WATCH_OUTSIDE_TOUCH is set. */
    var onOutsideTouch: (() -> Unit)? = null

    fun show() {
        if (view != null) return
        val o = OverlayOwner().also { owner = it }
        val v = ComposeView(context).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent(content)
            setOnTouchListener { _, e ->
                if (e.actionMasked == android.view.MotionEvent.ACTION_OUTSIDE) onOutsideTouch?.invoke()
                false
            }
        }
        o.start()
        wm.addView(v, params)
        view = v
    }

    /** Lets touches through (and stops outside-touch reports) while the content is hidden. */
    fun setTouchable(touchable: Boolean, watchOutside: Boolean = touchable) {
        update {
            flags = if (touchable) flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            flags = if (watchOutside) flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            else flags and WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH.inv()
        }
    }

    fun update(block: WindowManager.LayoutParams.() -> Unit) {
        params.block()
        view?.let { wm.updateViewLayout(it, params) }
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        owner?.stop()
        view = null
        owner = null
    }

    companion object {
        fun params(
            width: Int = WindowManager.LayoutParams.WRAP_CONTENT,
            height: Int = WindowManager.LayoutParams.WRAP_CONTENT,
            flags: Int = 0,
        ) = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }
}

private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    fun start() {
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
