package com.jarvis.app

import android.view.accessibility.AccessibilityNodeInfo
import java.util.LinkedHashSet

object ScreenReader {

    fun readCurrentScreen(): String {
        val root = JarvisAccessibilityService.instance?.rootInActiveWindow
            ?: return "Ekran matnini o'qish uchun Accessibility ruxsatini yoqing"

        val collected = LinkedHashSet<String>()
        collectTexts(root, collected)

        if (collected.isEmpty()) {
            return "Ekranda o'qiladigan matn topilmadi"
        }

        val combined = collected.joinToString(". ")
        return if (combined.length > 500) {
            combined.take(500) + "..."
        } else {
            combined
        }
    }

    private fun collectTexts(node: AccessibilityNodeInfo?, out: LinkedHashSet<String>) {
        if (node == null || out.size >= 25) return
        val raw = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        val candidate = when {
            !raw.isNullOrEmpty() && raw.length > 1 -> raw
            !desc.isNullOrEmpty() && desc.length > 1 -> desc
            else -> null
        }
        if (candidate != null && !candidate.equals("Jarvis", ignoreCase = true)) {
            out.add(candidate)
        }
        for (i in 0 until node.childCount) {
            collectTexts(node.getChild(i), out)
        }
    }
}
