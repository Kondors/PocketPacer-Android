package app.pocketpacer.android.data

import android.content.SharedPreferences
import app.pocketpacer.android.plan.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId

data class City(val name: String, val latitude: Double, val longitude: Double) {
    companion object { val Amsterdam = City("Amsterdam", 52.3676, 4.9041) }
}
class WeatherRepository(private val prefs: SharedPreferences) {
    private fun get(url: String): JSONObject {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 10000; connection.readTimeout = 10000
        return try {
            check(connection.responseCode == 200) { "Weather service unavailable." }
            connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally { connection.disconnect() }
    }
    suspend fun search(query: String): List<City> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val results = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=5&language=en&format=json").optJSONArray("results")
        if (results == null) emptyList() else List(results.length()) {
            val o = results.getJSONObject(it)
            City("${o.getString("name")}, ${o.optString("country_code")}", o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }
    suspend fun forecast(city: City, date: LocalDate, hour: Int): Pair<Weather?, Boolean> = withContext(Dispatchers.IO) {
        // Use the device-local workout hour as an instant; send UTC to the weather service.
        val instant = date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant()
        val utcHour = instant.toString().take(13) + ":00"
        val key = "weather:${city.latitude}:${city.longitude}:$utcHour"
        fun parse(o: JSONObject) = Weather(o.getDouble("temp"), o.getDouble("wind"), o.getDouble("rain"), o.getInt("code"), hour, o.getLong("fetched"), city.name)
        val cached = prefs.getString(key, null)?.let { runCatching { parse(JSONObject(it)) }.getOrNull() }
        if (cached != null && System.currentTimeMillis() - cached.fetchedAt < 30 * 60 * 1000) return@withContext cached to true
        try {
            val o = get("https://api.open-meteo.com/v1/forecast?latitude=${city.latitude}&longitude=${city.longitude}&hourly=temperature_2m,precipitation,weather_code,wind_speed_10m&timezone=UTC&forecast_days=2").getJSONObject("hourly")
            val times = o.getJSONArray("time")
            val index = (0 until times.length()).firstOrNull { times.getString(it) == utcHour } ?: return@withContext null to false
            val weather = Weather(o.getJSONArray("temperature_2m").getDouble(index), o.getJSONArray("wind_speed_10m").getDouble(index),
                o.getJSONArray("precipitation").getDouble(index), o.getJSONArray("weather_code").getInt(index), hour, System.currentTimeMillis(), city.name)
            prefs.edit().putString(key, JSONObject().put("temp", weather.temperature).put("wind", weather.wind).put("rain", weather.rain)
                .put("code", weather.code).put("fetched", weather.fetchedAt).toString()).apply()
            weather to false
        } catch (_: Exception) {
            // Expired cache is not used as a current weather input.
            null to false
        }
    }
}
