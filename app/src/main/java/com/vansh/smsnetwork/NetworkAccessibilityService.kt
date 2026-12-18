package com.vansh.smsnetwork

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NetworkAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "NET_A11Y"
        @Volatile
        private var pendingAction: Boolean? = null

        fun toggleNetwork(context: Context, enable: Boolean) {
            pendingAction = enable
            val intent = Intent(context, NetworkAccessibilityService::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startService(intent)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val action = pendingAction ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val source = event.source ?: return
        val packageName = event.packageName?.toString() ?: return

        if (packageName != "com.android.settings") return

        Log.d(TAG, "Settings window detected, looking for toggle...")
        findAndClickToggle(source, action)
    }

    private fun findAndClickToggle(node: AccessibilityNodeInfo?, enable: Boolean) {
        if (node == null) return

        // Toggle button dhoondo (class name ToggleButton ya Switch)
        val className = node.className?.toString() ?: ""
        if (className.contains("ToggleButton") || className.contains("Switch")) {
            val isChecked = node.isChecked
            if (isChecked != enable) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d(TAG, "Toggled to: $enable")
                pendingAction = null
                performGlobalAction(GLOBAL_ACTION_BACK)
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
        }

        // Recursively search children
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                findAndClickToggle(child, enable)
                child.recycle()
            }
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
    }
}
