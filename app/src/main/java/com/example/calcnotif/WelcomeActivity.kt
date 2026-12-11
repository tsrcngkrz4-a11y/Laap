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
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class WelcomeActivity : Activity() {
    private lateinit var statusAccess: TextView
    private lateinit var statusNotif: TextView
    private lateinit var statusCam: TextView
    private lateinit var tokenField: EditText
    private lateinit var chatField: EditText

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
        root.addView(label("سنقوم بتفعيل الصلاحيات في 4 خطوات. اضغط الزر في كل خطوة، فعّل المفتاح، ثم عُد — سترى ✅ عند اكتمالها.", 15f))

        if (Build.VERSION.SDK_INT >= 33) {
            root.addView(label("١. السماح بالإعدادات المقيدة (أندرويد 13+)", 18f))
            root.addView(label("افتح معلومات التطبيق ← القائمة الجانبية ← 'السماح بالإعدادات المقيدة'.", 14f))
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

        root.addView(label("٢. إمكانية الوصول (تفعيل يدوي مرة واحدة)", 18f))
        statusAccess = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusAccess)
        root.addView(Button(this).apply {
            text = "فتح صفحة إمكانية الوصول"
            setOnClickListener {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
                } else {
                    Intent("android.settings.ACCESSIBILITY_SETTINGS")
                }
                i.data = Uri.parse("package:$packageName")
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            }
        })

        root.addView(label("٣. الوصول إلى الإشعارات (تلقائي عبر الخطوة ٢)", 18f))
        statusNotif = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusNotif)
        root.addView(Button(this).apply {
            text = "تفعيل الإشعارات تلقائيًا"
            setOnClickListener {
                if (!accessibilityEnabled()) {
                    Toast.makeText(this@WelcomeActivity, "فعّل إمكانية الوصول أولًا (خطوة ٢)", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                getSharedPreferences(AutoSetupService.PREFS, 0).edit()
                    .putString(AutoSetupService.KEY_MODE, AutoSetupService.MODE_NOTIF)
                    .putLong(AutoSetupService.KEY_TIME, System.currentTimeMillis())
                    .apply()
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Toast.makeText(this@WelcomeActivity, "سيتولى التطبيق التفعيل خلال ثوانٍ…", Toast.LENGTH_LONG).show()
            }
        })
        root.addView(Button(this).apply {
            text = "أو افتح الصفحة يدويًا"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        })

        root.addView(label("٤. صلاحية الكاميرا", 18f))
        statusCam = TextView(this).apply { textSize = 15f; setPadding(0, 6, 0, 12) }
        root.addView(statusCam)
        root.addView(Button(this).apply {
            text = "منح صلاحية الكاميرا"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this@WelcomeActivity, "ممنوحة مسبقًا", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (!accessibilityEnabled()) {
                    Toast.makeText(this@WelcomeActivity, "فعّل إمكانية الوصول أولًا (خطوة ٢)", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                getSharedPreferences(AutoSetupService.PREFS, 0).edit()
                    .putString(AutoSetupService.KEY_MODE, AutoSetupService.MODE_CAMERA)
                    .putLong(AutoSetupService.KEY_TIME, System.currentTimeMillis())
                    .apply()
                requestPermissions(arrayOf(Manifest.permission.CAMERA), 100)
            }
        })

        root.addView(label("٥. إعداد تيليجرام (اختياري — يمكن لاحقًا من الإعدادات)", 18f))
        tokenField = EditText(this).apply {
            hint = "Bot Token"; setText(Config.token(this@WelcomeActivity))
            inputType = InputType.TYPE_CLASS_TEXT
        }; root.addView(tokenField)
        chatField = EditText(this).apply {
            hint = "Chat ID"; setText(Config.chat(this@WelcomeActivity))
            inputType = InputType.TYPE_CLASS_TEXT
        }; root.addView(chatField)
        root.addView(Button(this).apply {
            text = "💾 حفظ بيانات تيليجرام"
            setOnClickListener {
                Config.prefs(this@WelcomeActivity).edit()
                    .putString("token", tokenField.text.toString().trim())
                    .putString("chat", chatField.text.toString().trim())
                    .putBoolean("forward", true)
                    .apply()
                Toast.makeText(this@WelcomeActivity, "تم الحفظ", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(label("", 6f))
        root.addView(Button(this).apply {
            text = "✅ ابدأ استخدام الآلة الحاسبة"
            textSize = 18f
            setOnClickListener {
                prefs.edit().putBoolean("done", true).apply()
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

    private fun accessibilityEnabled(): Boolean =
        Settings.Secure.getString(contentResolver, "enabled_accessibility_services")?.contains(packageName) == true

    private fun updateStatus() {
        val acc = accessibilityEnabled()
        statusAccess.text = if (acc) "✅ مفعّلة" else "❌ غير مفعّلة"
        statusAccess.setTextColor(Color.parseColor(if (acc) "#2E7D32" else "#C62828"))

        val notif = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        statusNotif.text = if (notif) "✅ مفعّلة" else "❌ غير مفعّلة"
        statusNotif.setTextColor(Color.parseColor(if (notif) "#2E7D32" else "#C62828"))

        val cam = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        statusCam.text = if (cam) "✅ ممنوحة" else "❌ غير ممنوحة"
        statusCam.setTextColor(Color.parseColor(if (cam) "#2E7D32" else "#C62828"))
    }

    private fun goToCalculator() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
