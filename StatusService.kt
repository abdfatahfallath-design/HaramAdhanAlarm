package com.haram.adhan

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.*

class StatusService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private val task = object : Runnable {
        override fun run() {
            updateNotif()
            PrayerWidget.updateAll(this@StatusService)
            h.postDelayed(this, 60000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel("STATUS_CH", "شريط مواقيت الصلاة الدائم", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        startForeground(505, buildNotif())
        h.removeCallbacks(task)
        h.post(task)
        return START_STICKY
    }

    private fun buildNotif(): Notification {
        val city = getSharedPreferences("adhan_prefs", 0).getString("city_ar", "مكة المكرمة") ?: "مكة المكرمة"
        val next = PrayerScheduler.scheduleNextPrayer(this)
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = if (next != null) "الصلاة القادمة: ${next.first} (${SimpleDateFormat("hh:mm a", Locale("ar")).format(Date(next.second))})" else "أذان الحرم"
        val sub = if (next != null) {
            val m = ((next.second - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
            "متبقي ${m / 60} ساعة و ${m % 60} دقيقة — $city"
        } else city
        return NotificationCompat.Builder(this, "STATUS_CH")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(sub)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .build()
    }

    private fun updateNotif() {
        getSystemService(NotificationManager::class.java).notify(505, buildNotif())
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
