package com.example.calcnotif

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AutoSetupService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        try {
            // البحث عن تطبيقنا "Calculator" في صفحة إعدادات الإشعارات
            val nodes = root.findAccessibilityNodeInfosByText("Calculator")
            for (node in nodes) {
                var parent = node.parent
                var depth = 0
                while (parent != null && depth < 5) {
                    // البحث عن المفتاح (Switch) المجاور
                    val toggle = findToggle(parent)
                    if (toggle != null && toggle.isClickable && !toggle.isChecked) {
                        toggle.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return
                    }
                    parent = parent.parent
                    depth++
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
            for (i in 0 until n.childCount) {
                n.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    override fun onInterrupt() {}
}
