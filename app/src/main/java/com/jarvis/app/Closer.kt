package com.jarvis.app

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper

object Closer {
    private val skip = setOf("yop", "yoping", "yopish", "zakroy", "zakry", "close", "ber", "qil")

    fun close(context: Context, text: String): String {
        val service = JarvisAccessibilityService.instance ?: return "Maxsus imkoniyatlar yoqilmagan"
        val words = text.split(" ").filter { it.isNotBlank() && it !in skip }
        val key = CommandRunner.norm(words.joinToString(""))
        var target: String? = null
        var title = "Ilova"
        if (key.length >= 3) {
            var bestLen = 0
            for (a in CommandRunner.installedApps(context)) {
                if (a.key.length >= 3 && key.contains(a.key) && a.key.length > bestLen) {
                    target = a.pkg
                    title = a.title
                    bestLen = a.key.length
                }
            }
        }
        if (target == null) target = service.foregroundPackage
        val pkg = target ?: return "Qaysi ilovani yopishni bilmadim"
        if (pkg == context.packageName) return "Jarvis'ni yopmayman"
        service.goHome()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                am.killBackgroundProcesses(pkg)
            } catch (e: Exception) {
            }
        }, 900)
        return title + " yopildi"
    }
}
