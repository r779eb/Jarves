package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

object Closer {

    private fun norm(s: String): String {
        return s.lowercase(Locale.ROOT)
            .replace("'", "")
            .replace("’", "")
            .replace("`", "")
            .trim()
    }

    private fun installedApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveList.mapNotNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim()
            val pkg = info.activityInfo?.packageName?.trim()
            if (!label.isNullOrEmpty() && !pkg.isNullOrEmpty()) {
                label to pkg
            } else {
                null
            }
        }
    }

    fun findInstalledApp(context: Context, spokenText: String): Pair<String, String>? {
        val spoken = norm(spokenText)
        return installedApps(context)
            .filter { (label, _) -> norm(label).length >= 3 && spoken.contains(norm(label)) }
            .maxByOrNull { (label, _) -> norm(label).length }
    }

    fun closeApp(context: Context, rawTarget: String): String {
        val targetNorm = norm(rawTarget)
        if (targetNorm.isEmpty()) {
            return "Qaysi ilovani yopay?"
        }

        val matched = installedApps(context).firstOrNull { (label, pkg) ->
            norm(label).contains(targetNorm) || targetNorm.contains(norm(label)) ||
                pkg.lowercase(Locale.ROOT).contains(targetNorm)
        }

        val pkg = matched?.second
        val displayName = matched?.first ?: rawTarget.trim()

        if (pkg != null) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkg")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)

            val handler = Handler(Looper.getMainLooper())
            handler.postDelayed({
                clickButtonByKeywords(listOf("majburiy", "to'xtat", "toxtat", "force stop", "остановить"))
            }, 900L)
            handler.postDelayed({
                clickButtonByKeywords(listOf("ok", "ha", "to'xtat", "toxtat", "force stop", "остановить"))
            }, 1600L)

            return "$displayName yopilyapti"
        }

        val settingsIntent = Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(settingsIntent)
        return "$displayName topilmadi"
    }

    private fun clickButtonByKeywords(keywords: List<String>) {
        val root = JarvisAccessibilityService.instance?.rootInActiveWindow ?: return
        val node = findClickableByText(root, keywords) ?: return
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable) {
                current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return
            }
            current = current.parent
        }
    }

    private fun findClickableByText(node: AccessibilityNodeInfo?, keywords: List<String>): AccessibilityNodeInfo? {
        if (node == null) return null
        val text = norm(node.text?.toString() ?: "")
        val desc = norm(node.contentDescription?.toString() ?: "")
        if (keywords.any { text.contains(it) || desc.contains(it) }) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findClickableByText(node.getChild(i), keywords)
            if (found != null) return found
        }
        return null
    }
}
