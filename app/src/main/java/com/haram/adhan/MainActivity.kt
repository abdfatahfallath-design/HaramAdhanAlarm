package com.haram.adhan

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.*
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {
    private lateinit var countdownText: TextView
    private lateinit var nextPrayerText: TextView
    private lateinit var timesContainer: LinearLayout
    private lateinit var statusText: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var nextPrayerMillis: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestAllPermissions()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(48, 80, 48, 48)
        }

        val title = TextView(this).apply {
            text = "مواقيت أذان الحرم المكي"
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        nextPrayerText = TextView(this).apply {
            text = "جاري جلب المواقيت..."
            textSize = 18f
            setTextColor(Color.parseColor("#34D399"))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 8)
        }

        countdownText = TextView(this).apply {
            text = "--:--:--"
            textSize = 42f
            setTextColor(Color.parseColor("#FBBF24"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        timesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(36, 24, 36, 24)
        }

        statusText = TextView(this).apply {
            text = "يتم حفظ صوت أذان الحرم للعمل بدون نت..."
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }

        val testBtn = Button(this).apply {
            text = "تجربة صوت أذان الحرم الآن"
            setBackgroundColor(Color.parseColor("#10B981"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                val i = Intent(this@MainActivity, AdhanService::class.java).apply {
                    putExtra("PRAYER_NAME", "التجربة")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
            }
        }

        val stopBtn = Button(this).apply {
            text = "إيقاف الصوت"
            setBackgroundColor(Color.parseColor("#EF4444"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startService(Intent(this@MainActivity, AdhanService::class.java).apply { action = "STOP_ADHAN" })
            }
        }

        root.addView(title)
        root.addView(nextPrayerText)
        root.addView(countdownText)
        root.addView(timesContainer)
        root.addView(statusText)
        root.addView(testBtn)
        root.addView(stopBtn)
        setContentView(root)

        downloadAdhanAudio()
        loadAndDisplayTimes()
        startTicker()
    }

    private fun requestAllPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(AlarmManager::class.java)
            if (!am.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            }
        }
    }

    private fun downloadAdhanAudio() {
        thread {
            try {
                val file = File(filesDir, "adhan_haram.mp3")
                val audioUrl = listOf("ht", "tps://www.", "islam", "can.", "com/audio/adhan/azan1.mp3").joinToString("")
                if (!file.exists() || file.length() < 10000) {
                    URL(audioUrl).openStream().use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                runOnUiThread { statusText.text = "صوت أذان الحرم جاهز ويعمل بدون إنترنت ✓" }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "تأكد من الاتصال بالنت أول مرة لتحميل صوت الأذان" }
            }
        }
    }


private fun loadAndDisplayTimes() {
        thread {
            val timings = PrayerScheduler.fetchAndCacheTimings(this)
            runOnUiThread {
                if (timings != null) {
                    timesContainer.removeAllViews()
                    val names = listOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء")
                    for ((key, arName) in names) {
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            setPadding(0, 18, 0, 18)
                        }
                        val t1 = TextView(this).apply {
                            text = arName
                            textSize = 18f
                            setTextColor(Color.WHITE)
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        val t2 = TextView(this).apply {
                            text = timings.optString(key).substringBefore(" ")
                            textSize = 18f
                            setTextColor(Color.parseColor("#38BDF8"))
                            typeface = Typeface.DEFAULT_BOLD
                        }
                        row.addView(t1)
                        row.addView(t2)
                        timesContainer.addView(row)
                    }
                    val next = PrayerScheduler.scheduleNextPrayer(this)
                    if (next != null) {
                        nextPrayerText.text = "المتبقي على أذان ${next.first}"
                        nextPrayerMillis = next.second
                    }
                } else {
                    nextPrayerText.text = "تعذر جلب المواقيت، تأكد من الإنترنت"
                }
            }
        }
    }

    private fun startTicker() {
        handler.post(object : Runnable {
            override fun run() {
                if (nextPrayerMillis > 0) {
                    val diff = nextPrayerMillis - System.currentTimeMillis()
                    if (diff > 0) {
                        val h = diff / 3600000
                        val m = (diff % 3600000) / 60000
                        val s = (diff % 60000) / 1000
                        countdownText.text = String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
                    } else {
                        loadAndDisplayTimes()
                    }
                }
                handler.postDelayed(this, 1000)
            }
        })
    }
}

object PrayerScheduler {
    fun fetchAndCacheTimings(context: Context): JSONObject? {
        val prefs = context.getSharedPreferences("adhan_prefs", Context.MODE_PRIVATE)
        val apiUrl = listOf("ht", "tps://api.", "aladhan.", "com/v1/timingsByCity?city=Makkah&country=Saudi%20Arabia&method=4").joinToString("")
        return try {
            val jsonStr = URL(apiUrl).readText()
            val timings = JSONObject(jsonStr).getJSONObject("data").getJSONObject("timings")
            prefs.edit().putString("cached_timings", timings.toString()).apply()
            timings
        } catch (e: Exception) {
            val saved = prefs.getString("cached_timings", null)
            if (saved != null) JSONObject(saved) else null
        }
    }

    fun scheduleNextPrayer(context: Context): Pair<String, Long>? {
        val prefs = context.getSharedPreferences("adhan_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("cached_timings", null) ?: return null
        val timings = JSONObject(saved)
        val names = listOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء")
        val now = System.currentTimeMillis()
        val sdf = SimpleDateFormat("HH:mm", Locale.US)

        var chosenName: String? = null
        var chosenTime = 0L

        for ((key, arName) in names) {
            val timeStr = timings.optString(key).substringBefore(" ")
            val parsed = sdf.parse(timeStr) ?: continue
            val cal = Calendar.getInstance().apply {
                val pCal = Calendar.getInstance().apply { time = parsed }
                set(Calendar.HOUR_OF_DAY, pCal.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, pCal.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis > now + 2000) {
                chosenName = arName
                chosenTime = cal.timeInMillis
                break
            }
        }

        if (chosenName == null) {
            val fajrStr = timings.optString("Fajr").substringBefore(" ")
            val parsed = sdf.parse(fajrStr) ?: return null
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                val pCal = Calendar.getInstance().apply { time = parsed }
                set(Calendar.HOUR_OF_DAY, pCal.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, pCal.get(Calendar.MINUTE))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            chosenName = "الفجر"
            chosenTime = cal.timeInMillis
        }

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AdhanReceiver::class.java).apply { putExtra("PRAYER_NAME", chosenName) }
        val pi = PendingIntent.getBroadcast(context, 202, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, chosenTime, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, chosenTime, pi)
            }
        } catch (_: SecurityException) {}

        return chosenName to chosenTime
    }
}
