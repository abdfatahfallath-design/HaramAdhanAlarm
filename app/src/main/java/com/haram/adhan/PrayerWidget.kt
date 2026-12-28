package com.haram.adhan

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.graphics.Color
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class PrayerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, PrayerWidget::class.java))
            if (ids.isEmpty()) return

            val prefs = context.getSharedPreferences("adhan_prefs", 0)
            val city = prefs.getString("city_ar", "مكة المكرمة") ?: "مكة المكرمة"
            val next = PrayerScheduler.scheduleNextPrayer(context)
            val views = RemoteViews(context.packageName, android.R.layout.simple_list_item_2)

            views.setInt(android.R.id.text1, "setBackgroundColor", Color.parseColor("#E60F172A"))
            views.setInt(android.R.id.text2, "setBackgroundColor", Color.parseColor("#E60F172A"))
            views.setTextColor(android.R.id.text1, Color.parseColor("#FBBF24"))
            views.setTextColor(android.R.id.text2, Color.WHITE)

            if (next != null) {
                val t = SimpleDateFormat("hh:mm a", Locale("ar")).format(Date(next.second))
                val m = ((next.second - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                views.setTextViewText(android.R.id.text1, "🕌 $city • ${next.first} ($t) — متبقي ${m / 60}س و ${m % 60}د")
            } else {
                views.setTextViewText(android.R.id.text1, "🕌 أذان الحرم المكي • $city")
            }

            val raw = prefs.getString("cached_timings", null)
            if (raw != null) {
                try {
                    val o = JSONObject(raw)
                    val f = o.optString("Fajr").substringBefore(" ")
                    val d = o.optString("Dhuhr").substringBefore(" ")
                    val a = o.optString("Asr").substringBefore(" ")
                    val mg = o.optString("Maghrib").substringBefore(" ")
                    val i = o.optString("Isha").substringBefore(" ")
                    views.setTextViewText(android.R.id.text2, "الفجر $f | الظهر $d | العصر $a | المغرب $mg | العشاء $i")
                } catch (_: Exception) {}
            }

            val pi = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(android.R.id.text1, pi)
            views.setOnClickPendingIntent(android.R.id.text2, pi)
            for (id in ids) mgr.updateAppWidget(id, views)
        }
    }
}
