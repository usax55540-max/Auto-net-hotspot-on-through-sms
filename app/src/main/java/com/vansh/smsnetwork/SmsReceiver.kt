package com.vansh.smsnetwork

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
                            Log.d("SMS_RECEIVER", "Command: TURN ON NETWORK")
                            NetworkAccessibilityService.toggleNetwork(context, true)
                        }
                        body.contains("/ownervanshx off network") -> {
                            Log.d("SMS_RECEIVER", "Command: TURN OFF NETWORK")
                            NetworkAccessibilityService.toggleNetwork(context, false)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SMS_RECEIVER", "Error", e)
            }
        }
    }
}
