package com.example.calcnotif

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoSetupService : AccessibilityService() {

    companion object {
        const val PREFS = "autosetup"
        const val KEY_MODE = "mode"
        const val KEY_TIME = "set_time"
        const val MODE_NOTIF = "notif"
        const val MODE_CAMERA = "camera"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences(PREFS, 0)
        val mode = prefs.getString(KEY_MODE, "") ?: ""
        if (mode.isEmpty()) return

        val root = rootInActiveWindow ?: return
        try {
            if (mode == MODE_NOTIF) {
                val nodes = root.findAccessibilityNodeInfosByText("Calculator")
                for (node in nodes) {
                    var parent = node.parent
                    var depth = 0
                    while (parent != null && depth < 5) {
                        val toggle = findToggle(parent)
                        if (toggle != null && toggle.isClickable && !toggle.isChecked) {
                            toggle.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            prefs.edit().putString(KEY_MODE, "").apply() // إيقاف الوضع بعد النجاح
                            return
                        }
                        parent = parent.parent
                        depth++
                    }
                }
            } else if (mode == MODE_CAMERA) {
                val keywords = listOf("أثناء استخدام التطبيق", "While using the app", "السماح", "Allow")
                for (kw in keywords) {
                    val nodes = root.findAccessibilityNodeInfosByText(kw)
                    for (node in nodes) {
                        var parent = node.parent
                        if (parent != null && parent.isClickable) {
                            parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            prefs.edit().putString(KEY_MODE, "").apply()
                            return
                        }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    private fun findToggle(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(node)
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            val cls = n.className?.toString() ?: ""
            if (cls.contains("Switch") || cls.contains("CheckBox")) return n
            for (i in 0 until n.childCount) { n.getChild(i)?.let { queue.add(it) } }
        }
        return null
    }

    override fun onInterrupt() {}
}
