package app.waynephone.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM }

data class Weather(val temp: Int, val sky: Sky, val words: String)

data class Place(val name: String, val lat: Double, val lon: Double)

/**
 * Current temperature and a one- or two-word forecast from Open-Meteo (free, no account).
 * The town is picked in Setup, so no location permission is needed.
 */
object WeatherRepo {

    /** Null if offline or the reply can't be read. Call off the main thread. */
    fun load(place: Place): Weather? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}" +
            "&current=temperature_2m,weather_code&hourly=precipitation_probability" +
            "&forecast_hours=6&temperature_unit=fahrenheit&timezone=auto"
        val body = get(url) ?: return null
        return runCatching {
            val json = JSONObject(body)
            val current = json.getJSONObject("current")
            val code = current.getInt("weather_code")
            val sky = sky(code)
            val probs = json.getJSONObject("hourly").getJSONArray("precipitation_probability")
            val rainSoon = (0 until probs.length()).any { probs.optInt(it, 0) >= 50 }
            val words = when {
                sky == Sky.RAIN || sky == Sky.SNOW || sky == Sky.STORM -> describe(sky)
                rainSoon -> "Rain later"
                else -> describe(sky)
            }
            Weather(current.getDouble("temperature_2m").roundToInt(), sky, words)
        }.getOrNull()
    }

    /** Towns matching [query], for the Setup search. */
    fun search(query: String): List<Place> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val body = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=en&format=json") ?: return emptyList()
        return runCatching {
            val arr = JSONObject(body).optJSONArray("results") ?: return emptyList()
            (0 until arr.length()).map { arr.getJSONObject(it) }.map { o ->
                val area = listOfNotNull(o.optString("admin1").takeIf { it.isNotBlank() }, o.optString("country_code").takeIf { it.isNotBlank() })
                Place(
                    name = (listOf(o.getString("name")) + area).joinToString(", "),
                    lat = o.getDouble("latitude"),
                    lon = o.getDouble("longitude"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun sky(code: Int) = when (code) {
        0, 1 -> Sky.CLEAR
        2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        in 51..67, in 80..82 -> Sky.RAIN
        else -> Sky.CLOUDY
    }

    private fun describe(s: Sky) = when (s) {
        Sky.CLEAR -> "Sunny"
        Sky.PARTLY -> "Some clouds"
        Sky.CLOUDY -> "Cloudy"
        Sky.FOG -> "Foggy"
        Sky.RAIN -> "Rain"
        Sky.SNOW -> "Snow"
        Sky.STORM -> "Storms"
    }

    private fun get(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    // The last reading, so the header isn't blank after a restart or while offline.
    private fun p(c: Context) = c.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun cached(c: Context): Weather? = runCatching {
        val o = JSONObject(p(c).getString("last", null) ?: return null)
        Weather(o.getInt("temp"), Sky.valueOf(o.getString("sky")), o.getString("words"))
    }.getOrNull()

    fun save(c: Context, w: Weather) {
        p(c).edit().putString("last", JSONObject().put("temp", w.temp).put("sky", w.sky.name).put("words", w.words).toString()).apply()
    }

    fun clearCache(c: Context) {
        p(c).edit().clear().apply()
    }
}
