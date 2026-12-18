package com.vansh.smsnetwork

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.telephony.SmsMessage
import android.util.Log

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.SMS_RECEIVED") {
            val bundle = intent.extras ?: return
            try {
                val pdus = bundle.get("pdus") as Array<*>?
                val format = bundle.getString("format")
                pdus?.forEach { pdu ->
                    val sms = SmsMessage.createFromPdu(pdu as ByteArray, format)
                    val body = sms.messageBody ?: ""
                    Log.d("SMS_RECEIVER", "Received: $body")

                    when {
                        body.contains("/ownervanshx on network") -> {
                            Log.d("SMS_RECEIVER", "Command: ON")
                            wakeUpScreen(context)
                            NetworkAccessibilityService.toggleNetwork(context, true)
                        }
                        body.contains("/ownervanshx off network") -> {
                            Log.d("SMS_RECEIVER", "Command: OFF")
                            wakeUpScreen(context)
                            NetworkAccessibilityService.toggleNetwork(context, false)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SMS_RECEIVER", "Error", e)
            }
        }
    }

    private fun wakeUpScreen(context: Context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        @Suppress("DEPRECATION")
        val wakeLock = pm.newWakeLock(
            PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
            "SmsNet:WakeLock"
        )
        wakeLock.acquire(10000)

        @Suppress("DEPRECATION")
        val keyguardLock = km.newKeyguardLock("SmsNet:Keyguard")
        keyguardLock.disableKeyguard()

        val wakeIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
        }
        context.startActivity(wakeIntent)
    }
}
