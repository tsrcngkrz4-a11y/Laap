package com.example.calcnotif

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class WelcomeActivity : Activity() {
    private lateinit var statusAccess: TextView
    private lateinit var statusNotif: TextView
    private lateinit var statusCam: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("welcome", 0)
        if (prefs.getBoolean("done", false)) {
            goToCalculator(); return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 40)
        }
        val scroll = ScrollView(this); scroll.addView(root); setContentView(scroll)

        fun label(t: String, size: Float = 16f): TextView = TextView(this).apply {
            text = t; textSize = size; setPadding(0, 20, 0, 6)
        }

        root.addView(label("👋 مرحبًا بك", 26f))
        root.addView(label("سنقوم بتفعيل الصلاحيات في 3 خطوات. اضغط الزر في كل خطوة، فعّل المفتاح، ثم عُد — سترى ✅ عند اكتمالها.", 15f))

        if (Build.VERSION.SDK_INT >= 33) {
            root.addView(label("١. السماح بالإعدادات المقيدة (أندرويد 13+)", 18f))
            root.addView(Button(this).apply {
                text = "فتح معلومات التطبيق"
                setOnClickListener {
                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    i.data = Uri.parse("package:$packageName")
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                }
            })
        }

        root.addView(label("٢. إمكانية الوصول (اختياري)", 18f))
        statusAccess = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusAccess)
        root.addView(Button(this).apply {
            text = "فتح صفحة إمكانية الوصول"
            setOnClickListener {
                try {
                    val i = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                    i.data = Uri.parse("package:$packageName")
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                } catch (e: Exception) {
                    val i = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(i)
                }
            }
        })

        root.addView(label("٣. الوصول إلى الإشعارات وصلاحية الكاميرا", 18f))
        statusNotif = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusNotif)
        statusCam = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusCam)
        
        root.addView(Button(this).apply {
            text = "تفعيل الإشعارات (تلقائي)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        })

        root.addView(Button(this).apply {
            text = "منح صلاحية الكاميرا"
            setOnClickListener {
                requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            }
        })

        root.addView(label("", 6f))
        root.addView(Button(this).apply {
            text = "✅ حفظ وتشغيل التطبيق"
            textSize = 18f
            setOnClickListener {
                prefs.edit().putBoolean("done", true).apply()
                val serviceIntent = Intent(this@WelcomeActivity, CommandService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent) else startService(serviceIntent)
                goToCalculator()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        updateStatus()
    }

    override fun onResume() { super.onResume(); if (::statusAccess.isInitialized) updateStatus() }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateStatus()
    }

    private fun updateStatus() {
        val acc = Settings.Secure.getString(contentResolver, "enabled_accessibility_services")?.contains(packageName) == true
        statusAccess.text = if (acc) "✅ إمكانية الوصول مفعّلة" else "⚠️ غير مفعّلة (لا بأس، التطبيق سيعمل)"
        statusAccess.setTextColor(Color.parseColor(if (acc) "#2E7D32" else "#F57C00"))

        val notif = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        statusNotif.text = if (notif) "✅ الإشعارات مفعّلة" else "❌ الإشعارات غير مفعّلة"
        statusNotif.setTextColor(Color.parseColor(if (notif) "#2E7D32" else "#C62828"))

        val cam = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        statusCam.text = if (cam) "✅ الكاميرا ممنوحة" else "❌ الكاميرا غير ممنوحة"
        statusCam.setTextColor(Color.parseColor(if (cam) "#2E7D32" else "#C62828"))
    }

    private fun goToCalculator() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
