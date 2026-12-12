// ابحث عن زر "تفعيل الإشعارات تلقائيًا" في الكود القديم، واستبدل الحدث الخاص به بهذا:
setOnClickListener {
    // فتح صفحة الإشعارات
    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    Toast.makeText(this@WelcomeActivity, "انتظر ثانية.. جاري التفعيل التلقائي", Toast.LENGTH_SHORT).show()
}
