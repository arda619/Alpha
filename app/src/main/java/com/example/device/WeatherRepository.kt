package com.example.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class WeatherInfo(
    val locationName: String,
    val temperatureC: Int,
    val feelsLikeC: Int,
    val humidityPercent: Int,
    val windKmh: Int,
    val highC: Int,
    val lowC: Int,
    val conditionText: String,
    val wmoCode: Int,
    val isDay: Boolean,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    fun toSpokenSummary(): String {
        return "$locationName için hava şu an $conditionText, sıcaklık $temperatureC derece, " +
            "hissedilen $feelsLikeC derece. En yüksek $highC, en düşük $lowC derece. " +
            "Nem yüzde $humidityPercent ve rüzgar saatte $windKmh kilometre."
    }
}

class WeatherRepository(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val fusedLocationClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    suspend fun getWeather(cityQuery: String? = null): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        try {
            val (lat, lon, resolvedCity) = if (!cityQuery.isNullOrBlank()) {
                geocodeCity(cityQuery.trim())
                    ?: return@withContext Result.failure(IOException("'$cityQuery' şehri bulunamadı."))
            } else {
                if (!hasLocationPermission()) {
                    return@withContext Result.failure(
                        SecurityException("Güncel konumunuzun hava durumu için konum izni gerekiyor.")
                    )
                }
                val location = getCurrentDeviceLocation()
                    ?: return@withContext Result.failure(
                        IOException("Cihaz konumu alınamadı. Konum servisinin açık olduğundan emin olun.")
                    )
                val city = reverseGeocodeCity(location.latitude, location.longitude) ?: "Güncel Konumunuz"
                Triple(location.latitude, location.longitude, city)
            }

            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=auto"

            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Hava durumu servisi hatası (${response.code})."))
                }
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val daily = json.getJSONObject("daily")
                val maxArr = daily.optJSONArray("temperature_2m_max")
                val minArr = daily.optJSONArray("temperature_2m_min")

                val temp = current.getDouble("temperature_2m").roundToInt()
                val feelsLike = current.getDouble("apparent_temperature").roundToInt()
                val humidity = current.getInt("relative_humidity_2m")
                val wind = current.getDouble("wind_speed_10m").roundToInt()
                val wmoCode = current.getInt("weather_code")
                val isDay = current.optInt("is_day", 1) == 1
                val high = maxArr?.optDouble(0, temp.toDouble())?.roundToInt() ?: temp
                val low = minArr?.optDouble(0, temp.toDouble())?.roundToInt() ?: temp

                Result.success(
                    WeatherInfo(
                        locationName = resolvedCity,
                        temperatureC = temp,
                        feelsLikeC = feelsLike,
                        humidityPercent = humidity,
                        windKmh = wind,
                        highC = high,
                        lowC = low,
                        conditionText = describeWmoCode(wmoCode),
                        wmoCode = wmoCode,
                        isDay = isDay
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getQuickLocationLabel(): String? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) return@withContext null
        val loc = getCurrentDeviceLocation() ?: return@withContext null
        reverseGeocodeCity(loc.latitude, loc.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getCurrentDeviceLocation(): Location? {
        if (!hasLocationPermission()) return null

        val fused = withTimeoutOrNull(7_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            if (cont.isActive) cont.resume(loc)
                        } else {
                            fusedLocationClient.lastLocation
                                .addOnSuccessListener { last -> if (cont.isActive) cont.resume(last) }
                                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
        if (fused != null) return fused

        // Fallback to Android LocationManager
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
            if (candidate != null && (best == null || candidate.time > best.time)) {
                best = candidate
            }
        }
        return best
    }

    private fun geocodeCity(city: String): Triple<Double, Double, String>? {
        val encoded = URLEncoder.encode(city, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=tr&format=json"
        val request = Request.Builder().url(url).get().build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val json = JSONObject(response.body?.string().orEmpty())
            val results = json.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val name = first.optString("name", city)
            val admin1 = first.optString("admin1", "")
            val label = if (admin1.isNotBlank() && !admin1.equals(name, ignoreCase = true)) "$name, $admin1" else name
            return Triple(lat, lon, label)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocodeCity(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale("tr", "TR"))
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { addresses ->
                            val addr = addresses.firstOrNull()
                            val label = listOfNotNull(addr?.subAdminArea, addr?.locality, addr?.adminArea)
                                .distinct()
                                .take(2)
                                .joinToString(", ")
                                .ifBlank { null }
                            if (cont.isActive) cont.resume(label)
                        }
                    }
                }
            } else {
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                val addr = addresses?.firstOrNull()
                listOfNotNull(addr?.subAdminArea, addr?.locality, addr?.adminArea)
                    .distinct()
                    .take(2)
                    .joinToString(", ")
                    .ifBlank { null }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Açık ve güneşli"
        1 -> "Çoğunlukla açık"
        2 -> "Parçalı bulutlu"
        3 -> "Çok bulutlu"
        45, 48 -> "Sisli"
        51, 53, 55 -> "Hafif çiseleyen yağmur"
        56, 57 -> "Dondurucu çiseleme"
        61 -> "Hafif yağmurlu"
        63 -> "Yağmurlu"
        65 -> "Şiddetli yağmurlu"
        66, 67 -> "Dondurucu yağmur"
        71 -> "Hafif kar yağışlı"
        73 -> "Kar yağışlı"
        75 -> "Yoğun kar yağışlı"
        77 -> "Kar taneli"
        80, 81, 82 -> "Sağanak yağışlı"
        85, 86 -> "Kar sağanağı"
        95 -> "Gök gürültülü fırtına"
        96, 99 -> "Dolu ve gök gürültülü fırtına"
        else -> "Değişken hava"
    }
}
