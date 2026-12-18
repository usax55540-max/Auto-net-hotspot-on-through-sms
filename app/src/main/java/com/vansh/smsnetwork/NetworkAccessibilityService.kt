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
            
            // Settings ka Data Usage page kholo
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

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Accessibility connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val targetState = pendingEnable ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            return
        }

        val pkg = event.packageName?.toString() ?: return
        if (!pkg.contains("settings") && !pkg.contains("systemui")) return

        // Thoda delay de taaki page load ho jaye
        Handler(Looper.getMainLooper()).postDelayed({
            if (pendingEnable == null) return@postDelayed
            val root = rootInActiveWindow ?: return@postDelayed
            val clicked = findAndClickSwitch(root, targetState)
            if (clicked) {
                Log.d(TAG, "Switch toggled successfully to $targetState")
                pendingEnable = null
                // Wapas aa jao
                Handler(Looper.getMainLooper()).postDelayed({
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }, 500)
            }
        }, 1500) // 1.5 sec wait for settings UI
    }

    private fun findAndClickSwitch(node: AccessibilityNodeInfo?, enable: Boolean): Boolean {
        if (node == null) return false

        val cls = node.className?.toString() ?: ""
        val text = node.text?.toString()?.lowercase() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase() ?: ""

        // Switch / ToggleButton dhoondo jiska text/desc mobile data se related ho
        val isSwitch = cls.contains("Switch") || cls.contains("ToggleButton")
        val isDataRelated = text.contains("mobile data") ||
                text.contains("cellular") ||
                text.contains("data") ||
                contentDesc.contains("mobile data") ||
                contentDesc.contains("cellular") ||
                contentDesc.contains("data")

        if (isSwitch && (isDataRelated || node.isCheckable)) {
            val current = node.isChecked
            if (current != enable) {
                val action = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d(TAG, "Clicked switch '$text' current=$current target=$enable success=$action")
                return action
            } else {
                Log.d(TAG, "Switch already in desired state: $enable")
                return true
            }
        }

        // Children me recursive search
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClickSwitch(child, enable)) {
                child.recycle()
                return true
            }
            child.recycle()
        }
        return false
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility interrupted")
    }
}
