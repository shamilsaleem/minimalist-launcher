package com.minimalist.launcher

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

data class PrayerTime(
    val nameRes: Int,
    val minutesOfDay: Int,
    val hour: Int,
    val minute: Int
)

data class DayPrayerTimes(
    val date: String,
    val prayers: List<PrayerTime>
)

data class AdanTimetable(
    val locationId: String,
    val year: Int,
    val daysByDate: Map<String, DayPrayerTimes>
)

/**
 * Fetches annual Adan timetables from api.azantimes.in and caches the active
 * year's JSON on disk so no repeat network requests are made until the next year.
 */
object AdanRepository {

    private const val CACHE_FILE = "adan_timetable_cache.json"
    private const val MAX_RESPONSE_BYTES = 1024 * 1024 // 1 MiB guard above ~45 KiB annual payloads.
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 10000

    sealed class Result {
        data class Success(val timetable: AdanTimetable) : Result()
        data object Error : Result()
    }

    fun currentYear(now: Calendar = Calendar.getInstance()): Int = now.get(Calendar.YEAR)

    fun formatIsoDate(now: Calendar = Calendar.getInstance()): String =
        String.format(
            Locale.US,
            "%04d-%02d-%02d",
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )

    fun loadCached(context: Context, locationId: String, year: Int): AdanTimetable? {
        val file = cacheFile(context)
        if (!file.exists()) return null
        return try {
            val wrapper = JSONObject(file.readText(Charsets.UTF_8))
            val cachedLocation = wrapper.optString("locationId", "")
            val cachedYear = wrapper.optInt("year", -1)
            if (cachedLocation != locationId || cachedYear != year) return null
            val payload = wrapper.optJSONObject("payload") ?: return null
            parseTimetable(locationId, year, payload)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCache(context: Context) {
        try {
            cacheFile(context).delete()
        } catch (_: Exception) {
            // Ignore cleanup failure.
        }
    }

    fun fetchAndCache(context: Context, locationId: String, year: Int): Result {
        var connection: HttpURLConnection? = null
        return try {
            val encodedLocation = Uri.encode(locationId)
            val url = URL("https://api.azantimes.in/v2/locations/$encodedLocation/timetables/$year.json")
            val opened = url.openConnection() as HttpURLConnection
            connection = opened
            opened.connectTimeout = CONNECT_TIMEOUT_MS
            opened.readTimeout = READ_TIMEOUT_MS
            opened.requestMethod = "GET"
            val code = opened.responseCode
            if (code !in 200..299) {
                return Result.Error
            }
            val body = readBoundedText(opened)
            val payload = JSONObject(body)
            val timetable = parseTimetable(locationId, year, payload) ?: return Result.Error
            writeCache(context, locationId, year, payload)
            Result.Success(timetable)
        } catch (_: Exception) {
            Result.Error
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun writeCache(context: Context, locationId: String, year: Int, payload: JSONObject) {
        val wrapper = JSONObject().apply {
            put("locationId", locationId)
            put("year", year)
            put("payload", payload)
        }
        val target = cacheFile(context)
        val temp = File(target.parentFile, "$CACHE_FILE.tmp")
        temp.writeText(wrapper.toString(), Charsets.UTF_8)
        if (!temp.renameTo(target)) {
            target.writeText(wrapper.toString(), Charsets.UTF_8)
            temp.delete()
        }
    }

    private fun cacheFile(context: Context): File =
        File(context.applicationContext.filesDir, CACHE_FILE)

    private fun readBoundedText(connection: HttpURLConnection): String {
        connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var remaining = MAX_RESPONSE_BYTES
            while (remaining > 0) {
                val read = input.read(buf, 0, minOf(buf.size, remaining))
                if (read <= 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    private fun parseTimetable(locationId: String, year: Int, root: JSONObject): AdanTimetable? {
        val daysArray = root.optJSONArray("days") ?: return null
        if (daysArray.length() == 0) return null
        val days = HashMap<String, DayPrayerTimes>(daysArray.length())
        for (i in 0 until daysArray.length()) {
            val dayObj = daysArray.optJSONObject(i) ?: continue
            val date = dayObj.optString("date", "").trim()
            if (date.isEmpty()) continue
            val fajr = parseTime(R.string.prayer_fajr, dayObj.optString("fajr", "")) ?: return null
            val dhuhr = parseTime(R.string.prayer_dhuhr, dayObj.optString("dhuhr", "")) ?: return null
            val asr = parseTime(R.string.prayer_asr, dayObj.optString("asr", "")) ?: return null
            val maghrib = parseTime(R.string.prayer_maghrib, dayObj.optString("maghrib", "")) ?: return null
            val isha = parseTime(R.string.prayer_isha, dayObj.optString("isha", "")) ?: return null
            days[date] = DayPrayerTimes(date, listOf(fajr, dhuhr, asr, maghrib, isha))
        }
        if (days.isEmpty()) return null
        return AdanTimetable(locationId, year, days)
    }

    private fun parseTime(nameRes: Int, raw: String): PrayerTime? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return PrayerTime(
            nameRes = nameRes,
            minutesOfDay = hour * 60 + minute,
            hour = hour,
            minute = minute
        )
    }
}
