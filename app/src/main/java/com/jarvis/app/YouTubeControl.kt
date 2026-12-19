package com.jarvis.app

import android.content.Context
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * YouTube qidiruv natijalaridan N-videoni boshlaydi (Accessibility orqali bosadi).
 * Til va ilova versiyasiga bog'liq bo'lmasligi uchun matnga emas, element o'lchamiga qaraydi:
 * natijadagi video kartasi ekran kengligiga yaqin va ancha baland bosiladigan element.
 */
object YouTubeControl {

    private const val YOUTUBE = "com.google.android.youtube"

    fun playResult(context: Context, index: Int): String {
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility yoqilmagan. Sozlamalardan Assistant01 ni yoqing"
        val root = svc.rootInActiveWindow ?: return "Ekranni o'qib bo'lmadi"
        if (root.packageName?.toString() != YOUTUBE) return "YouTube ochiq emas. Avval yutubdan qidiring"

        val m = context.resources.displayMetrics
        val w = m.widthPixels
        val h = m.heightPixels

        val found = ArrayList<Pair<Rect, AccessibilityNodeInfo>>()
        collect(root, w, h, found)

        // Ichma-ich (karta va uning rasmi) bir xil joydagi elementlarni bitta deb hisoblaymiz
        val items = ArrayList<Pair<Rect, AccessibilityNodeInfo>>()
        for (f in found.sortedBy { it.first.top }) {
            if (items.isEmpty() || f.first.top - items.last().first.top > h / 20) items.add(f)
        }

        val label = if (index == 1) "Videoni" else "$index-videoni"
        val target = items.getOrNull(index - 1)
        if (target != null) {
            if (!clickNode(target.second)) {
                svc.tap(target.first.exactCenterX(), target.first.exactCenterY())
            }
            return "$label boshlayapman"
        }

        // Element topilmasa, birinchi video odatda ekranning yuqori uchdan bir qismida turadi
        if (index == 1) {
            svc.tap(w * 0.5f, h * 0.30f)
            return "Birinchi videoni bosib ko'rdim"
        }
        return "$index-videoni topa olmadim"
    }

    private fun collect(
        node: AccessibilityNodeInfo?,
        w: Int,
        h: Int,
        out: MutableList<Pair<Rect, AccessibilityNodeInfo>>
    ) {
        if (node == null) return
        if (node.isClickable && node.isVisibleToUser) {
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() >= w * 0.85 && r.height() >= h * 0.2 && r.height() <= h * 0.6 &&
                r.top >= h * 0.1 && r.bottom <= h
            ) {
                out.add(Pair(r, node))
            }
        }
        for (i in 0 until node.childCount) {
            collect(node.getChild(i), w, h, out)
        }
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        while (cur != null) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            cur = cur.parent
        }
        return false
    }
}
