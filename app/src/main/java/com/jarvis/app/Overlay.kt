package com.jarvis.app

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.View
import android.view.WindowManager

object Overlay {
    private var view: View? = null

    fun show(context: Context) {
        if (view != null) return
        if (!Settings.canDrawOverlays(context)) return
        try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val v = View(context)
            val lp = WindowManager.LayoutParams(
                1, 1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(v, lp)
            view = v
        } catch (e: Exception) {
        }
    }
}
