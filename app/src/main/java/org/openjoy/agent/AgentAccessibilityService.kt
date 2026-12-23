package org.openjoy.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class AgentAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    fun screenSummary(maxNodes: Int = 120): String {
        val root = rootInActiveWindow ?: return "(no active window; is Accessibility enabled?)"
        val out = StringBuilder()
        var count = 0
        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || count >= maxNodes) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotEmpty() || desc.isNotEmpty() || node.isClickable) {
                val r = Rect(); node.getBoundsInScreen(r)
                out.append("  ".repeat(depth.coerceAtMost(6)))
                    .append(if (text.isNotEmpty()) text else desc)
                    .append(" [").append(r.left).append(',').append(r.top)
                    .append('-').append(r.right).append(',').append(r.bottom).append(']')
                if (node.isClickable) out.append(" clickable")
                if (node.isEditable) out.append(" editable")
                out.append('\n'); count++
            }
            for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1)
        }
        walk(root, 0)
        return if (out.isEmpty()) "(screen has no readable text)" else out.toString()
    }

    private fun gesture(path: Path, durationMs: Long): Boolean {
        val latch = CountDownLatch(1); var ok = false
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val dispatched = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) { ok = true; latch.countDown() }
                override fun onCancelled(g: GestureDescription?) { latch.countDown() }
            }, null)
        if (!dispatched) return false
        latch.await(3, TimeUnit.SECONDS); return ok
    }

    fun tap(x: Int, y: Int): Boolean {
        val p = Path(); p.moveTo(x.toFloat(), y.toFloat()); return gesture(p, 80)
    }
    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int): Boolean {
        val p = Path(); p.moveTo(x1.toFloat(), y1.toFloat()); p.lineTo(x2.toFloat(), y2.toFloat())
        return gesture(p, 350)
    }
    fun typeText(value: String): Boolean {
        val root = rootInActiveWindow ?: return false
        fun find(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isFocused && node.isEditable) return node
            for (i in 0 until node.childCount) find(node.getChild(i))?.let { return it }
            return null
        }
        val target = find(root) ?: return false
        val args = Bundle(); args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
    fun global(action: Int): Boolean = performGlobalAction(action)

    companion object { @Volatile var instance: AgentAccessibilityService? = null }
}
