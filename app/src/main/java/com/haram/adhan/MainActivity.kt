package com.haram.adhan

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.*
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import org.json.*
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

object MakkahRegions {
    val cities = listOf(
        Triple("مكة المكرمة", 21.4225, 39.8262), Triple("جدة", 21.4858, 39.1925),
        Triple("الطائف", 21.2854, 40.4262), Triple("القنفذة", 19.1281, 41.0787),
        Triple("الليث", 20.1489, 40.2683), Triple("رابغ", 22.7986, 39.0349),
        Triple("الجموم", 21.6169, 39.6981), Triple("خليص", 22.1539, 39.3211),
        Triple("الكامل", 22.2736, 39.7764), Triple("الخرمة", 21.9089, 42.0339),
        Triple("رنية", 21.2581, 42.8617), Triple("تربة", 21.2144, 41.6331),
        Triple("المويه", 22.4333, 41.7500), Triple("ميسان", 20.7333, 40.8167),
        Triple("أضم", 20.4719, 40.8586), Triple("العرضيات", 19.2833, 41.6667),
        Triple("بحرة", 21.4017, 39.4511)
    )
}

class MainActivity : AppCompatActivity() {
    private lateinit var titleTv: TextView; private lateinit var hijriTv: TextView; private lateinit var cdTv: TextView; private lateinit var npTv: TextView; private lateinit var box: LinearLayout; private lateinit var stTv: TextView
    private lateinit var scroll: ScrollView; private lateinit var card: LinearLayout; private lateinit var sCard: LinearLayout; private lateinit var sw1: Switch; private lateinit var sw2: Switch; private lateinit var sp: Spinner; private lateinit var citySp: Spinner
    private val h = Handler(Looper.getMainLooper()); private var nextMs = 0L

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        if (Build.VERSION.SDK_INT >= 31 && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        val prefs = getSharedPreferences("adhan_prefs", 0)

        scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#0B1120")) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(44, 64, 44, 64) }
        titleTv = TextView(this).apply { text = "أذان الحرم المكي"; textSize = 26f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }
        hijriTv = TextView(this).apply { text = "منطقة مكة المكرمة"; textSize = 14f; setTextColor(Color.parseColor("#94A3B8")); gravity = Gravity.CENTER; setPadding(0, 8, 0, 20) }

        citySp = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, MakkahRegions.cities.map { "📍  محافظة / مدينة: ${it.first}" })
            setSelection(prefs.getInt("city_index", 0)); background = bg("#1E293B", 20f); setPadding(24, 12, 24, 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 0, 0, 20) }
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (v as? TextView)?.apply { setTextColor(Color.parseColor("#38BDF8")); gravity = Gravity.CENTER; textSize = 16f }
                    val c = MakkahRegions.cities[pos]
                    prefs.edit().putInt("city_index", pos).putString("city_ar", c.first).putFloat("lat", c.second.toFloat()).putFloat("lng", c.third.toFloat()).apply()
                    loadTimes()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg("#1E293B", 28f); setPadding(32, 28, 32, 28) }
        npTv = TextView(this).apply { text = "جاري جلب المواقيت..."; textSize = 17f; setTextColor(Color.parseColor("#34D399")); gravity = Gravity.CENTER }
        cdTv = TextView(this).apply { text = "--:--:--"; textSize = 44f; setTextColor(Color.parseColor("#FBBF24")); typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setPadding(0, 8, 0, 0) }
        card.addView(npTv); card.addView(cdTv)
        val hint = TextView(this).apply { text = "اضغط على أي صلاة لتفعيل أو إيقاف أذانها:"; textSize = 13f; setTextColor(Color.parseColor("#94A3B8")); setPadding(8, 28, 8, 12) }
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg("#1E293B", 28f); setPadding(32, 16, 32, 16) }
        sCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg("#1E293B", 28f); setPadding(32, 24, 32, 24); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 28, 0, 0) } }
        sw1 = Switch(this).apply { text = "تنبيه قبل الأذان بـ 10 دقائق"; textSize = 16f; setTextColor(Color.WHITE); isChecked = prefs.getBoolean("pre_alarm", false); setPadding(0, 12, 0, 20); setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("pre_alarm", c).apply(); loadTimes() } }
        sw2 = Switch(this).apply { text = "منبه الإقامة (بعد الأذان بـ 15 دقيقة)"; textSize = 16f; setTextColor(Color.WHITE); isChecked = prefs.getBoolean("iqama_alarm", false); setPadding(0, 12, 0, 20); setOnCheckedChangeListener { _, c -> prefs.edit().putBoolean("iqama_alarm", c).apply(); loadTimes() } }
        sp = Spinner(this).apply { setBackgroundColor(Color.parseColor("#334155")) }
        sCard.addView(sw1); sCard.addView(sw2); sCard.addView(sp)
        stTv = TextView(this).apply { text = "جاري مزامنة التحديثات..."; textSize = 13f; setTextColor(Color.parseColor("#34D399")); gravity = Gravity.CENTER; setPadding(0, 24, 0, 20) }

        val b1 = Button(this).apply { text = "تجربة صوت الأذان المختار الآن"; background = bg("#10B981", 20f); setTextColor(Color.BLACK); typeface = Typeface.DEFAULT_BOLD; setOnClickListener { val i = Intent(this@MainActivity, AdhanService::class.java).apply { putExtra("PRAYER_NAME", "التجربة") }; if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i) } }
        val bTestAlarm = Button(this).apply {
            text = "اختبار جدولة المنبه (بعد 5 ثواني)"
            background = bg("#3B82F6", 20f); setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 16, 0, 0) }
            setOnClickListener {
                PrayerScheduler.testAlarm(this@MainActivity)
                Toast.makeText(this@MainActivity, "تم ضبط منبه تجريبي بعد 5 ثواني! اقفل الشاشة وجرب", Toast.LENGTH_LONG).show()
            }
        }
        val b2 = Button(this).apply { text = "إيقاف الصوت"; background = bg("#EF4444", 20f); setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 16, 0, 0) }; setOnClickListener { startService(Intent(this@MainActivity, AdhanService::class.java).apply { action = "STOP_ADHAN" }) } }

        root.addView(titleTv); root.addView(hijriTv); root.addView(citySp); root.addView(card); root.addView(hint); root.addView(box); root.addView(sCard); root.addView(stTv); root.addView(b1); root.addView(bTestAlarm); root.addView(b2)
        scroll.addView(root); setContentView(scroll)

        syncRemoteConfig(); loadTimes()
        val si = Intent(this, StatusService::class.java); if (Build.VERSION.SDK_INT >= 26) startForegroundService(si) else startService(si)
        h.post(object : Runnable { override fun run() { if (nextMs > 0) { val d = nextMs - System.currentTimeMillis(); if (d > 0) cdTv.text = String.format(Locale.US, "%02d:%02d:%02d", d/3600000, (d%3600000)/60000, (d%60000)/1000) else loadTimes() }; h.postDelayed(this, 1000) } })
    }

    override fun onResume() {
        super.onResume()
        PrayerScheduler.scheduleNextPrayer(this)
    }

    private fun bg(c: String, r: Float) = GradientDrawable().apply { try { setColor(Color.parseColor(c)) } catch (_: Exception) { setColor(Color.parseColor("#1E293B")) }; cornerRadius = r }

    private fun syncRemoteConfig() {
        val prefs = getSharedPreferences("adhan_prefs", 0)
        val cfgUrl = listOf("ht", "tps://raw.githubuser", "content.", "com/abdfatahfallath-design/HaramAdhanAlarm/main/app_config.json").joinToString("")
        thread {
            try { prefs.edit().putString("remote_cfg", URL(cfgUrl).readText()).apply() } catch (_: Exception) {}
            runOnUiThread { applyConfig(prefs.getString("remote_cfg", null)) }
        }
    }    private fun applyConfig(raw: String?) {
        val prefs = getSharedPreferences("adhan_prefs", 0)
        val namesList = mutableListOf<String>(); val urlsList = mutableListOf<String>()
        val baseAudio = listOf("ht", "tps://www.", "islam", "can.", "com/audio/adhan/").joinToString("")
        if (raw != null) {
            try {
                val obj = JSONObject(raw)
                titleTv.text = obj.optString("title", "أذان الحرم المكي")
                try { scroll.setBackgroundColor(Color.parseColor(obj.optString("bg_color", "#0B1120"))) } catch (_: Exception) {}
                val cColor = obj.optString("card_color", "#1E293B")
                card.background = bg(cColor, 28f); box.background = bg(cColor, 28f); sCard.background = bg(cColor, 28f)
                try { cdTv.setTextColor(Color.parseColor(obj.optString("timer_color", "#FBBF24"))) } catch (_: Exception) {}
                try { npTv.setTextColor(Color.parseColor(obj.optString("accent_color", "#34D399"))) } catch (_: Exception) {}
                val preM = obj.optInt("pre_minutes", 10); val iqM = obj.optInt("iqama_minutes", 15)
                prefs.edit().putInt("pre_min", preM).putInt("iqama_min", iqM).apply()
                sw1.text = "تنبيه قبل الأذان بـ $preM دقائق"; sw2.text = "منبه الإقامة (بعد الأذان بـ $iqM دقيقة)"
                val imgUrl = obj.optString("bg_image_url", "")
                if (imgUrl.startsWith("http")) thread { try { BitmapFactory.decodeStream(URL(imgUrl).openStream())?.let { bmp -> runOnUiThread { scroll.background = BitmapDrawable(resources, bmp) } } } catch (_: Exception) {} }
                val arr = obj.optJSONArray("muezzins")
                if (arr != null) for (i in 0 until arr.length()) { val m = arr.getJSONObject(i); namesList.add(m.optString("name", "مؤذن ${i+1}")); val u = m.optString("url", ""); val f = m.optString("file", "azan1.mp3"); urlsList.add(if (u.startsWith("http")) u else baseAudio + f) }
            } catch (_: Exception) {}
        }
        if (namesList.isEmpty()) { namesList.addAll(listOf("أذان الحرم المكي (الشيخ علي ملا)", "أذان الحرم المكي (صوت 2)", "أذان الحرم المكي (صوت 3)")); urlsList.addAll(listOf(baseAudio + "azan1.mp3", baseAudio + "azan2.mp3", baseAudio + "azan3.mp3")) }
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, namesList)
        sp.setSelection(prefs.getInt("muezzin_index", 0).coerceIn(0, namesList.size - 1))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { (v as? TextView)?.setTextColor(Color.WHITE); prefs.edit().putInt("muezzin_index", pos).apply(); dlAudio(urlsList[pos]) }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        dlAudio(urlsList[sp.selectedItemPosition])
    }

    private fun dlAudio(url: String) {
        stTv.text = "جاري حفظ الصوت المختار للعمل بدون نت..."
        thread {
            try { val f = File(filesDir, "adhan_haram.mp3"); URL(url).openStream().use { inp -> f.outputStream().use { out -> inp.copyTo(out) } }; runOnUiThread { stTv.text = "تم تحديث الصوت وحفظه بدون إنترنت ✓" } }
            catch (_: Exception) { runOnUiThread { stTv.text = "جاهز للعمل من الذاكرة المحلية ✓" } }
        }
    }

    private fun loadTimes() {
        val prefs = getSharedPreferences("adhan_prefs", 0)
        thread {
            val data = PrayerScheduler.fetch(this)
            runOnUiThread {
                if (data != null) {
                    hijriTv.text = data.second; val nxt = PrayerScheduler.scheduleNextPrayer(this); PrayerWidget.updateAll(this); box.removeAllViews()
                    for ((k, ar) in listOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء")) {
                        val en = prefs.getBoolean("enabled_$k", true)
                        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(20, 22, 20, 22); if (nxt?.first == ar) background = bg("#0F3D3E", 18f); setOnClickListener { prefs.edit().putBoolean("enabled_$k", !en).apply(); loadTimes() } }
                        row.addView(TextView(this).apply { text = data.first.optString(k).substringBefore(" "); textSize = 19f; setTextColor(if (en) Color.parseColor("#38BDF8") else Color.parseColor("#64748B")); typeface = Typeface.DEFAULT_BOLD })
                        row.addView(TextView(this).apply { text = if (en) "🔔  $ar" else "🔕  $ar (موقوف)"; textSize = 18f; setTextColor(if (en) Color.WHITE else Color.parseColor("#64748B")); gravity = Gravity.END; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
                        box.addView(row)
                    }
                    if (nxt != null) { npTv.text = "المتبقي على أذان ${nxt.first}"; nextMs = nxt.second } else { npTv.text = "جميع الصلوات موقوفة"; nextMs = 0L; cdTv.text = "--:--:--" }
                } else npTv.text = "تعذر جلب المواقيت"
            }
        }
    }
}

object PrayerScheduler {
    fun fetch(ctx: Context): Pair<JSONObject, String>? {
        val prefs = ctx.getSharedPreferences("adhan_prefs", 0)
        val cityAr = prefs.getString("city_ar", "مكة المكرمة") ?: "مكة المكرمة"
        val lat = prefs.getFloat("lat", 21.4225f); val lng = prefs.getFloat("lng", 39.8262f)
        val url = listOf("ht", "tps://api.", "aladhan.", "com/v1/timings?latitude=$lat&longitude=$lng&method=4").joinToString("")
        return try {
            val d = JSONObject(URL(url).readText()).getJSONObject("data"); val t = d.getJSONObject("timings"); val hj = d.getJSONObject("date").getJSONObject("hijri")
            val hs = "$cityAr  •  " + hj.getString("day") + " " + hj.getJSONObject("month").getString("ar") + " " + hj.getString("year") + " هـ"
            prefs.edit().putString("cached_timings", t.toString()).putString("cached_hijri", hs).apply(); t to hs
        } catch (_: Exception) { prefs.getString("cached_timings", null)?.let { JSONObject(it) to (prefs.getString("cached_hijri", cityAr) ?: cityAr) } }
    }

    fun scheduleNextPrayer(ctx: Context): Pair<String, Long>? {
        val prefs = ctx.getSharedPreferences("adhan_prefs", 0); val t = JSONObject(prefs.getString("cached_timings", null) ?: return null)
        val list = listOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء")
        val now = System.currentTimeMillis(); val sdf = SimpleDateFormat("HH:mm", Locale.US)
        var name: String? = null; var time = 0L
        for (day in 0..1) {
            for ((k, ar) in list) {
                if (!prefs.getBoolean("enabled_$k", true)) continue
                val p = sdf.parse(t.optString(k).substringBefore(" ")) ?: continue
                val c = Calendar.getInstance().apply { if (day == 1) add(Calendar.DAY_OF_YEAR, 1); val pc = Calendar.getInstance().apply { this.time = p }; set(Calendar.HOUR_OF_DAY, pc.get(Calendar.HOUR_OF_DAY)); set(Calendar.MINUTE, pc.get(Calendar.MINUTE)); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                if (c.timeInMillis > now + 2000) { name = ar; time = c.timeInMillis; break }
            }
            if (name != null) break
        }
        if (name == null) return null
        val preMs = prefs.getInt("pre_min", 10) * 60000L; val iqMs = prefs.getInt("iqama_min", 15) * 60000L
        alarm(ctx, 202, time, name)
        if (prefs.getBoolean("pre_alarm", false) && time - preMs > now) alarm(ctx, 203, time - preMs, "الاستعداد لـ $name")
        if (prefs.getBoolean("iqama_alarm", false)) alarm(ctx, 204, time + iqMs, "إقامة $name")
        return name to time
    }

    fun testAlarm(ctx: Context) {
        alarm(ctx, 205, System.currentTimeMillis() + 5000L, "التجربة المجدولة")
    }

    private fun alarm(ctx: Context, code: Int, at: Long, n: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(ctx, code, Intent(ctx, AdhanReceiver::class.java).apply { putExtra("PRAYER_NAME", n) }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val showIntent = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent), pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: Exception) {
            Toast.makeText(ctx, "فشل ضبط المنبه: تأكد من تفعيل إذن المنبهات للتطبيق", Toast.LENGTH_LONG).show()
        }
    }
}

