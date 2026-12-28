package com.haram.adhan

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.widget.*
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
            val city = context.getSharedPreferences("adhan_prefs", 0).getString("city_ar", "مكة المكرمة") ?: "مكة المكرمة"
            val next = PrayerScheduler.scheduleNextPrayer(context)
            val views = RemoteViews(context.packageName, android.R.layout.simple_list_item_2)
            views.setTextColor(android.R.id.text1, Color.parseColor("#FBBF24"))
            views.setTextColor(android.R.id.text2, Color.WHITE)
            if (next != null) {
                val t = SimpleDateFormat("hh:mm a", Locale("ar")).format(Date(next.second))
                views.setTextViewText(android.R.id.text1, "🕌 $city • ${next.first} ($t)")
                val m = ((next.second - System.currentTimeMillis()) / 60000).coerceAtLeast(0)
                views.setTextViewText(android.R.id.text2, "متبقي ${m / 60} ساعة و ${m % 60} دقيقة")
            } else {
                views.setTextViewText(android.R.id.text1, "أذان الحرم • $city")
            }
            val pi = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(android.R.id.text1, pi)
            for (id in ids) mgr.updateAppWidget(id, views)
        }
    }
}
