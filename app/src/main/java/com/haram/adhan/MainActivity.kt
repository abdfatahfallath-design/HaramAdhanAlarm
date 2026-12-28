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
