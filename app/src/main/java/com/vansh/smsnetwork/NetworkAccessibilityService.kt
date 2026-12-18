package com.vansh.smsnetwork

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NetworkAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "NET_A11Y"
        @Volatile
        private var pendingEnable: Boolean? = null

        fun toggleNetwork(context: Context, enable: Boolean) {
            pendingEnable = enable
            Log.d(TAG, "Command received: enable=$enable")
            try {
                val intent = Intent(Settings.ACTION_DATA_USAGE_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Cannot open data settings: ${e.message}")
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var attempts = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Accessibility connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val targetState = pendingEnable ?: return
        val pkg = event.packageName?.toString() ?: return
        if (!pkg.contains("settings")) return

        // Har event pe try mat karo, delay ke saath karo
        handler.postDelayed({
            val root = rootInActiveWindow ?: return@postDelayed
            if (tryToggleMobileData(root, targetState)) {
                Log.d(TAG, "✅ Mobile Data toggled to $targetState")
                pendingEnable = null
                attempts = 0
                handler.postDelayed({
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }, 500)
            } else {
                attempts++
                Log.d(TAG, "Attempt $attempts failed to find switch")
            }
        }, 1000)
    }

    private fun tryToggleMobileData(root: AccessibilityNodeInfo, enable: Boolean): Boolean {
        // 1. Pehle "Mobile data" text wala node dhoondo
        val nodes = root.findAccessibilityNodeInfosByText("Mobile data")
        if (nodes != null && nodes.isNotEmpty()) {
            for (node in nodes) {
                // Is node ke parent ke andar switch dhoondo
                val parent = node.parent
                if (parent != null) {
                    val switchNode = findSwitchInParent(parent)
                    if (switchNode != null) {
                        val current = switchNode.isChecked
                        if (current != enable) {
                            val ok = switchNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                            Log.d(TAG, "Clicked switch (parent) current=$current target=$enable ok=$ok")
                            return ok
                        } else {
                            Log.d(TAG, "Already in desired state: $enable")
                            return true
                        }
                    }
                }

                // Agar parent me switch nahi mila, toh khud node clickable ho sakta hai
                if (node.isClickable) {
                    node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    return true
                }
            }
        }

        // 2. Agar text se nahi mila, toh poore tree me switch dhoondo
        return findSwitchRecursive(root, enable)
    }

    private fun findSwitchInParent(parent: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (i in 0 until parent.childCount) {
            val child = parent.getChild(i) ?: continue
            val cls = child.className?.toString() ?: ""
            if (cls.contains("Switch") || cls.contains("ToggleButton")) {
                return child
            }
            // Nested check
            val nested = findSwitchInParent(child)
            if (nested != null) return nested
        }
        return null
    }

    private fun findSwitchRecursive(node: AccessibilityNodeInfo, enable: Boolean): Boolean {
        val cls = node.className?.toString() ?: ""
        if (cls.contains("Switch") || cls.contains("ToggleButton")) {
            val current = node.isChecked
            if (current != enable) {
                val ok = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d(TAG, "Clicked switch (recursive) current=$current target=$enable ok=$ok")
                return ok
            } else {
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findSwitchRecursive(child, enable)) return true
        }
        return false
    }

    override fun onInterrupt() {
        Log.d(TAG, "Interrupted")
    }
}
