package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        var instance: JarvisAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun goBack() {
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    fun swipeUp() {
        swipe(0.5f, 0.75f, 0.5f, 0.25f)
    }

    fun swipeDown() {
        swipe(0.5f, 0.25f, 0.5f, 0.75f)
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        val metrics = resources.displayMetrics
        val path = Path()
        path.moveTo(metrics.widthPixels * x1, metrics.heightPixels * y1)
        path.lineTo(metrics.widthPixels * x2, metrics.heightPixels * y2)
        val stroke = GestureDescription.StrokeDescription(path, 0, 300)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }
}
