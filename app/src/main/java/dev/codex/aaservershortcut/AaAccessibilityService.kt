package dev.codex.aaservershortcut

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

class AaAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var activeMode: String? = null
    private var menuClickedAt = 0L
    private var menuAttempted = false
    private var pollScheduled = false
    private var completed = false
    private var activeTimestamp = 0L

    override fun onServiceConnected() { reset() }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val mode = ToggleState.mode
        if (mode == null) { reset(); return }
        val timestamp = ToggleState.armedAt
        if (!ToggleState.isFresh(mode, timestamp)) { ToggleState.clear(mode, timestamp); reset(); return }
        if (activeMode != mode || activeTimestamp != timestamp) { reset(); activeMode = mode; activeTimestamp = timestamp }
        if (event?.packageName?.toString() != "com.google.android.projection.gearhead" || completed) return
        processCurrentWindow(mode)
    }

    private fun processCurrentWindow(mode: String) {
        val root = rootInActiveWindow ?: return
        try {
            if (!menuAttempted) {
                val more = findNode(root, "More options")
                if (more != null) {
                    try { menuAttempted = clickNodeOrParent(more) } finally { more.recycle() }
                    if (menuAttempted) {
                        android.util.Log.d(TAG, "Opened Android Auto overflow menu (mode=$mode)")
                        menuClickedAt = System.currentTimeMillis(); schedulePoll(mode); return
                    }
                } else {
                    // If the overflow is already open, proceed directly to its menu entry.
                    menuAttempted = true
                    menuClickedAt = System.currentTimeMillis()
                }
            }
            if (tryMenuAction(root, mode)) return
            if (mode == Flow.MODE_ON && hasNode(root, "Stop head unit server")) { complete(); return }
            if (mode == Flow.MODE_OFF && hasNode(root, "Start head unit server")) complete()
            else if (System.currentTimeMillis() - menuClickedAt < 3_000L) schedulePoll(mode)
        } finally { root.recycle() }
    }

    private fun schedulePoll(mode: String) {
        if (pollScheduled) return
        pollScheduled = true
        handler.postDelayed({ pollMenu(mode) }, 300)
    }

    private fun pollMenu(mode: String) {
        pollScheduled = false
        if (completed || ToggleState.mode != mode || ToggleState.armedAt != activeTimestamp) return
        if (!ToggleState.isFresh(mode, activeTimestamp)) { ToggleState.clear(mode, activeTimestamp); reset(); return }
        val root = rootInActiveWindow
        if (root != null) {
            try {
                if (tryMenuAction(root, mode)) return
                if (mode == Flow.MODE_ON && hasNode(root, "Stop head unit server")) { complete(); return }
                if (mode == Flow.MODE_OFF && hasNode(root, "Start head unit server")) { complete(); return }
            } finally { root.recycle() }
        }
        if (System.currentTimeMillis() - menuClickedAt < 3_000L) schedulePoll(mode)
        else {
            completed = true
            ToggleState.clear(mode, activeTimestamp)
            android.util.Log.w(TAG, "Head unit server menu entry not found within 3 seconds (mode=$mode)")
        }
    }

    private fun tryMenuAction(root: AccessibilityNodeInfo, mode: String): Boolean {
        val desired = if (mode == Flow.MODE_ON) "Start head unit server" else "Stop head unit server"
        val node = findNode(root, desired) ?: return false
        val clicked = try { clickNodeOrParent(node) } finally { node.recycle() }
        if (clicked) {
            android.util.Log.i(TAG, "Clicked '$desired'")
            complete()
        }
        return clicked
    }

    private fun findNode(root: AccessibilityNodeInfo, label: String): AccessibilityNodeInfo? {
        if (matches(root, label)) return AccessibilityNodeInfo.obtain(root)
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        for (index in 0 until root.childCount) root.getChild(index)?.let(pending::addLast)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (matches(node, label)) {
                while (pending.isNotEmpty()) pending.removeFirst().recycle()
                return node
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(pending::addLast)
            node.recycle()
        }
        return null
    }

    private fun matches(node: AccessibilityNodeInfo, label: String): Boolean =
        node.text?.toString()?.contains(label, ignoreCase = true) == true ||
            node.contentDescription?.toString()?.contains(label, ignoreCase = true) == true

    private fun hasNode(root: AccessibilityNodeInfo, label: String): Boolean {
        val node = findNode(root, label) ?: return false
        node.recycle()
        return true
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var ownsCurrent = false
        try {
            while (current != null) {
                if (current.isClickable) return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                val parent = current.parent
                if (ownsCurrent) current.recycle()
                current = parent
                ownsCurrent = true
            }
            return false
        } catch (_: Throwable) { return false }
        finally { if (ownsCurrent) current?.recycle() }
    }

    private fun complete() {
        if (completed) return
        completed = true
        val completedMode = activeMode ?: return
        val completedTimestamp = activeTimestamp
        handler.removeCallbacksAndMessages(null)
        pollScheduled = false
        handler.postDelayed({
            ToggleState.clear(completedMode, completedTimestamp)
            performGlobalAction(GLOBAL_ACTION_HOME)
        }, 400)
    }

    private fun reset() {
        activeMode = null; activeTimestamp = 0L; menuClickedAt = 0L; menuAttempted = false; completed = false; pollScheduled = false
        handler.removeCallbacksAndMessages(null)
    }
    override fun onInterrupt() { reset() }

    companion object { private const val TAG = "AaAccessibility" }
}
