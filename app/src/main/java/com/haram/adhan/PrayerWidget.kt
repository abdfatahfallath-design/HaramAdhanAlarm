package com.haram.adhan

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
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
            val views = RemoteViews(context.packageName, R.layout.prayer_widget)

            views.setTextViewText(R.id.w_city, "🕌 $city")

            if (next != null) {
                val t = SimpleDateFormat("hh:mm a", Locale("ar")).format(Date(next.second))
                views.setTextViewText(R.id.w_next, "${next.first}  •  $t")
                val m = ((next.second - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                views.setTextViewText(R.id.w_rem, "متبقي ${m / 60}س و ${m % 60}د")
            } else {
                views.setTextViewText(R.id.w_next, "أذان الحرم المكي")
                views.setTextViewText(R.id.w_rem, "")
            }

            val rawTimings = prefs.getString("cached_timings", null)
            if (rawTimings != null) {
                try {
                    val obj = JSONObject(rawTimings)
                    views.setTextViewText(R.id.w_fajr, "الفجر\n${obj.optString("Fajr").substringBefore(" ")}")
                    views.setTextViewText(R.id.w_dhuhr, "الظهر\n${obj.optString("Dhuhr").substringBefore(" ")}")
                    views.setTextViewText(R.id.w_asr, "العصر\n${obj.optString("Asr").substringBefore(" ")}")
                    views.setTextViewText(R.id.w_maghrib, "المغرب\n${obj.optString("Maghrib").substringBefore(" ")}")
                    views.setTextViewText(R.id.w_isha, "العشاء\n${obj.optString("Isha").substringBefore(" ")}")
                } catch (_: Exception) {}
            }

            val pi = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)

            for (id in ids) mgr.updateAppWidget(id, views)
        }
    }
}
