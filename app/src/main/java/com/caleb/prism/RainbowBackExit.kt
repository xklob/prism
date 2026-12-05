package com.caleb.prism

import android.app.Activity
import android.os.Build
import android.view.KeyEvent
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi

/**
 * Lets Back leave the hidden effect before any panel or popup handles it.
 *
 * From Android 16, apps that target it get Back through a platform callback only: the Back key and onBackPressed are
 * no longer delivered. Earlier versions send the Back key, which [onKeyEvent] takes.
 */
class RainbowBackExit(private val activity: Activity, private val onExit: () -> Unit) {
    private var active = false
    private var registered: Any? = null
    private var keyHeld = false

    fun setActive(value: Boolean) {
        active = value
        if (Build.VERSION.SDK_INT < 33) return
        val current = registered
        if (value && current == null) registered = Api33.register(activity, onExit)
        else if (!value && current != null) { Api33.unregister(activity, current); registered = null }
    }

    /** Call first in dispatchKeyEvent. Returns true when it used the event. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return false
        if (event.action == KeyEvent.ACTION_DOWN && active) { keyHeld = true; return true }
        if (event.action == KeyEvent.ACTION_UP && keyHeld) {
            keyHeld = false
            if (active && !event.isCanceled) onExit()
            return true
        }
        return false
    }

    @RequiresApi(33)
    private object Api33 {
        fun register(activity: Activity, onExit: () -> Unit): Any {
            val callback = OnBackInvokedCallback { onExit() }
            activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
            return callback
        }

        fun unregister(activity: Activity, callback: Any) {
            activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback as OnBackInvokedCallback)
        }
    }
}
