package com.wrbycker.os.engine

import android.net.Uri
import com.wrbycker.os.data.WeatherCacheStore
import com.wrbycker.os.domain.model.WeatherCachePayload
import com.wrbycker.os.domain.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Zero-API-key HTTPS weather client backed by Open-Meteo (geocoding + current weather)
 * with DataStore TTL caching and graceful stale-cache / manual fallback when offline.
 */
class OpenMeteoWeatherClient(
    private val cacheStore: WeatherCacheStore? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val fetcher: ((String) -> String?)? = null
) {
    suspend fun fetchForCity(
        city: String,
        forceRefresh: Boolean = false
    ): WeatherSnapshot? = withContext(Dispatchers.IO) {
        val cleanCity = city.trim()
        if (cleanCity.isBlank()) return@withContext null

        val cached = runCatching { cacheStore?.loadWeatherCache() }.getOrNull()
        val sameCity = cached != null && cached.snapshot.city.equals(cleanCity, ignoreCase = true)
        val cacheFresh = sameCity && (clockMs() - cached.fetchedAtEpochMs) < WEATHER_CACHE_TTL_MS
        if (!forceRefresh && cacheFresh) {
            return@withContext cached.snapshot
        }

        val fresh = runCatching {
            val encodedCity = Uri.encode(cleanCity)
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=es&format=json"
            val geoBody = executeHttpsGet(geoUrl) ?: return@runCatching null
            val geoResults = JSONObject(geoBody).optJSONArray("results") ?: return@runCatching null
            if (geoResults.length() == 0) return@runCatching null

            val first = geoResults.getJSONObject(0)
            val resolvedName = first.optString("name", cleanCity)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")

            val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
            val weatherBody = executeHttpsGet(weatherUrl) ?: return@runCatching null
            parseOpenMeteoForecast(weatherBody, resolvedName)
        }.getOrNull()

        if (fresh != null) {
            runCatching { cacheStore?.saveWeatherCache(WeatherCachePayload(clockMs(), fresh)) }
            return@withContext fresh
        }

        // Offline graceful degradation: return stale cached forecast if available
        cached?.snapshot
    }

    private fun executeHttpsGet(url: String): String? {
        require(url.startsWith("https://")) { "Solo se permiten consultas meteorológicas por HTTPS." }
        fetcher?.let { return it(url) }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "wrbycker-os/1.0 (Android; Weather)")
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }

    companion object {
        const val WEATHER_CACHE_TTL_MS = 30L * 60L * 1000L

        fun parseOpenMeteoForecast(json: String, cityName: String): WeatherSnapshot? = runCatching {
            val current = JSONObject(json).getJSONObject("current")
            val temp = current.getDouble("temperature_2m").roundToInt()
            val code = current.optInt("weather_code", 0)
            WeatherSnapshot(
                city = cityName,
                tempCelsius = temp,
                condition = wmoCodeToSpanish(code)
            )
        }.getOrNull()

        fun wmoCodeToSpanish(code: Int): String = when (code) {
            0 -> "Despejado"
            1, 2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Neblina"
            51, 53, 55, 56, 57 -> "Llovizna"
            61, 63, 65, 66, 67 -> "Lluvia"
            71, 73, 75, 77 -> "Nieve"
            80, 81, 82 -> "Chubascos"
            95, 96, 99 -> "Tormenta"
            else -> "Templado"
        }
    }
}
