package com.rupnath.nevia

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// मौसम (Open-Meteo), अपनी जगह, YouTube search, आस-पास की खोज और रास्ता
object NeviaOutside {
    private val main = Handler(Looper.getMainLooper())

    // command: weather here | weather <शहर> | whereami | youtube <शब्द> | nearby <क्या> | route <जगह>
    fun run(context: Context, command: String, onResult: (String) -> Unit) {
        val app = context.applicationContext
        val text = command.trim()
        val lower = text.lowercase()
        Thread {
            val answer = try {
                when {
                    lower == "weather here" -> hereWeather(app)
                    lower.startsWith("weather ") -> cityWeather(text.substring(8).trim())
                    lower == "whereami" -> whereAmI(app)
                    lower.startsWith("youtube ") -> open(
                        app, "https://www.youtube.com/results?search_query=", text.substring(8)
                    )
                    lower.startsWith("nearby ") -> open(
                        app, "https://www.google.com/maps/search/?api=1&query=", text.substring(7)
                    )
                    lower.startsWith("route ") -> open(
                        app, "https://www.google.com/maps/dir/?api=1&destination=", text.substring(6)
                    )
                    else -> "यह command नहीं पहचानी गई"
                }
            } catch (e: Exception) {
                "काम नहीं हुआ। Internet check कीजिए"
            }
            main.post { onResult(answer) }
        }.start()
    }

    private fun open(context: Context, base: String, words: String): String {
        val url = base + URLEncoder.encode(words.trim(), "UTF-8")
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "खोलने को कह दिया है"
    }

    private fun allowed(context: Context) =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    // 10 मिनट से ताज़ा location हो तो वही, वरना नई माँगो
    private fun location(context: Context): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = manager.getProviders(true)
        val last = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 600_000) return last

        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { it in providers } ?: return null
        val latch = CountDownLatch(1)
        var found: Location? = null
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                found = location
                latch.countDown()
            }

            @Deprecated("पुराने Android के लिए")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        latch.await(10, TimeUnit.SECONDS)
        manager.removeUpdates(listener)
        return found
    }

    private fun placeName(context: Context, at: Location): String =
        try {
            val list = Geocoder(context, Locale("hi", "IN"))
                .getFromLocation(at.latitude, at.longitude, 1)
            val a = list?.firstOrNull()
            listOfNotNull(a?.subLocality, a?.locality, a?.adminArea).distinct().joinToString(", ")
        } catch (e: Exception) {
            ""
        }

    private fun problem(context: Context): String? {
        if (!allowed(context)) {
            return "Location की अनुमति नहीं है। Phone Settings में NEVIA को अनुमति दीजिए, या शहर का नाम बताइए"
        }
        return null
    }

    private fun whereAmI(context: Context): String {
        problem(context)?.let { return it }
        val at = location(context) ?: return "Location नहीं मिली। Phone की location (GPS) चालू कीजिए"
        val name = placeName(context, at)
        return "आप ${name.ifEmpty { "इस जगह" }} पर हैं (${at.latitude}, ${at.longitude})"
    }

    private fun hereWeather(context: Context): String {
        problem(context)?.let { return it }
        val at = location(context)
            ?: return "Location नहीं मिली। GPS चालू कीजिए या शहर का नाम बताइए"
        val name = placeName(context, at).ifEmpty { "आपकी जगह" }
        return forecast(at.latitude, at.longitude, name)
    }

    private fun cityWeather(city: String): String {
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=1&name=" +
            URLEncoder.encode(city, "UTF-8")
        val place = JSONObject(read(url)).optJSONArray("results")?.optJSONObject(0)
            ?: return "\"$city\" नाम का शहर नहीं मिला"
        val name = place.optString("name") + ", " + place.optString("admin1")
        return forecast(place.getDouble("latitude"), place.getDouble("longitude"), name)
    }

    private fun forecast(lat: Double, lon: Double, name: String): String {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
            "weather_code,wind_speed_10m,wind_direction_10m" +
            "&hourly=temperature_2m,precipitation_probability&forecast_hours=12" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min," +
            "precipitation_probability_max,sunrise,sunset,uv_index_max&timezone=auto"
        val data = JSONObject(read(url))
        return "$name का मौसम (Weather data by Open-Meteo.com). Celsius, km/h. " +
            "weather_code is the WMO code, say it in words. Answer only what was asked.\n" +
            "current=${data.optJSONObject("current")}\n" +
            "next_12_hours=${data.optJSONObject("hourly")}\n" +
            "next_7_days=${data.optJSONObject("daily")}"
    }

    private fun read(url: String): String {
        val connection = URL(url).openConnection()
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        return connection.getInputStream().bufferedReader().use { it.readText() }
    }
}
