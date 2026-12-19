package com.vansh.smsnetwork;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.telephony.SmsMessage;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class AutoNet extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 100, 40, 40);

        TextView info = new TextView(this);
        info.setText("Auto Net\n\n"
                + "1) Accessibility ON karo (Auto Net).\n"
                + "2) Battery: No restrictions.\n"
                + "3) MIUI me Autostart ON.\n\n"
                + "SMS Commands:\n"
                + "/ownervanshx on network\n"
                + "/ownervanshx off network");
        root.addView(info);

        Button btn = new Button(this);
        btn.setText("Open Accessibility Settings");
        btn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(btn);

        setContentView(root);
    }

    public static class SmsReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("android.provider.Telephony.SMS_RECEIVED".equals(intent.getAction())) {
                Bundle bundle = intent.getExtras();
                if (bundle == null) return;
                try {
                    Object[] pdus = (Object[]) bundle.get("pdus");
                    String format = bundle.getString("format");
                    if (pdus == null) return;

                    for (Object pdu : pdus) {
                        SmsMessage sms = SmsMessage.createFromPdu((byte[]) pdu, format);
                        String body = sms.getMessageBody();

                        if (body.contains("/ownervanshx on network")) {
                            Toast.makeText(context, "SMS Command ON received", Toast.LENGTH_SHORT).show();
                            wakeUpScreen(context);
                            Service.triggerAction(true);
                        } else if (body.contains("/ownervanshx off network")) {
                            Toast.makeText(context, "SMS Command OFF received", Toast.LENGTH_SHORT).show();
                            wakeUpScreen(context);
                            Service.triggerAction(false);
                        }
                    }
                } catch (Exception e) {
                    Log.e("AUTO_NET", "SMS error", e);
                }
            }
        }

        private void wakeUpScreen(Context context) {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                PowerManager.WakeLock wl = pm.newWakeLock(
                        PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                        "AutoNet:WakeLock");
                wl.acquire(10000);
            }
            Intent wakeIntent = new Intent(context, AutoNet.class);
            wakeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            context.startActivity(wakeIntent);
        }
    }

    public static class Service extends AccessibilityService {

        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean busy = false;
        private static Boolean pendingAction = null;

        public static void triggerAction(boolean enable) {
            pendingAction = enable;
        }

        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (pendingAction != null && !busy) {
                    boolean enable = pendingAction;
                    pendingAction = null;
                    busy = true;

                    if (enable) {
                        toggleTile("mobile data", () -> handler.postDelayed(() -> {
                            toggleTile("hotspot", () -> busy = false);
                        }, 3000));
                    } else {
                        toggleTile("hotspot", () -> handler.postDelayed(() -> {
                            toggleTile("mobile data", () -> busy = false);
                        }, 3000));
                    }
                }
                handler.postDelayed(this, 2000);
            }
        };

        @Override
        protected void onServiceConnected() {
            handler.postDelayed(tick, 2000);
        }

        @Override
        public void onAccessibilityEvent(AccessibilityEvent event) {}

        @Override
        public void onInterrupt() {}

        @Override
        public void onDestroy() {
            handler.removeCallbacks(tick);
            super.onDestroy();
        }

        private void toggleTile(String keyword, Runnable done) {
            performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
            handler.postDelayed(() -> {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root != null) {
                    boolean clicked = clickContaining(root, keyword.toLowerCase());
                    if (!clicked) {
                        // Try alternative keywords
                        if (keyword.equals("mobile data")) {
                            clicked = clickContaining(root, "data");
                        } else if (keyword.equals("hotspot")) {
                            clicked = clickContaining(root, "hotspot") || clickContaining(root, "tether");
                        }
                    }
                    if (!clicked) {
                        Toast.makeText(Service.this, "Tile not found: " + keyword, Toast.LENGTH_SHORT).show();
                    }
                }
                handler.postDelayed(() -> {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                    handler.postDelayed(done, 1000);
                }, 1500);
            }, 1500);
        }

        private boolean clickContaining(AccessibilityNodeInfo node, String word) {
            if (node == null) return false;

            CharSequence t = node.getText();
            CharSequence d = node.getContentDescription();
            boolean match = (t != null && t.toString().toLowerCase().contains(word))
                    || (d != null && d.toString().toLowerCase().contains(word));

            if (match) {
                AccessibilityNodeInfo c = node;
                while (c != null && !c.isClickable()) c = c.getParent();
                if (c != null) {
                    boolean ok = c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                    Log.d("AUTO_NET", "Clicked tile '$word' -> $ok");
                    return ok;
                }
            }

            for (int i = 0; i < node.getChildCount(); i++) {
                if (clickContaining(node.getChild(i), word)) return true;
            }
            return false;
        }
    }
}
