package com.vansh.smsnetwork

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val SMS_PERMISSION_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Screen wake up + lock screen pe dikhne ke liye
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val statusText = findViewById<TextView>(R.id.statusText)
        val btnSms = findViewById<Button>(R.id.btnSmsPermission)
        val btnAccess = findViewById<Button>(R.id.btnAccessibility)

        btnSms.setOnClickListener {
            ActivityCompat.requestPermissions(this, arrayOf(
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.READ_SMS
            ), SMS_PERMISSION_CODE)
        }

        btnAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(this, "Enable 'SMS Network Controller' accessibility service", Toast.LENGTH_LONG).show()
        }

        updateStatus(statusText)
    }

    private fun updateStatus(statusText: TextView) {
        val smsGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        val accessEnabled = isAccessibilityServiceEnabled()
        statusText.text = "SMS Permission: ${if (smsGranted) "✅" else "❌"}\nAccessibility Service: ${if (accessEnabled) "✅" else "❌"}"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val service = "${packageName}/${NetworkAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return enabled?.contains(service) == true
    }

    override fun onResume() {
        super.onResume()
        updateStatus(findViewById(R.id.statusText))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateStatus(findViewById(R.id.statusText))
    }
}
