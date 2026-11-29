package com.dinenest.user.data

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// points are (latitude, longitude). estimated = true when no road route could be fetched,
// so the line is straight and the time is a rough guess. note says why.
data class RouteResult(
    val points: List<Pair<Double, Double>>,
    val seconds: Double,
    val meters: Double,
    val estimated: Boolean,
    val note: String = ""
)

object RouteService {
    // Free routing servers (OpenStreetMap data). The second is tried if the first fails.
    private val SERVERS = listOf(
        "https://router.project-osrm.org/route/v1/driving",
        "https://routing.openstreetmap.de/routed-car/route/v1/driving"
    )

    suspend fun route(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): RouteResult = withContext(Dispatchers.IO) {
        var lastError = "no connection"
        for (server in SERVERS) {
            try {
                return@withContext fetch(server, fromLat, fromLng, toLat, toLng)
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
            }
        }
        estimate(fromLat, fromLng, toLat, toLng, lastError)
    }

    private fun fetch(
        server: String,
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): RouteResult {
        val url = URL(
            "$server/$fromLng,$fromLat;$toLng,$toLat" +
                    "?overview=full&geometries=geojson&alternatives=false"
        )
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 7000
            connection.readTimeout = 9000
            connection.setRequestProperty("User-Agent", "DineNest-CollegeProject/1.0")
            connection.setRequestProperty("Accept", "application/json")

            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val text = connection.inputStream.bufferedReader().use { it.readText() }

            val json = JSONObject(text)
            val status = json.optString("code")
            if (status != "Ok") throw IllegalStateException(status.ifBlank { "no route" })

            val route = json.getJSONArray("routes").getJSONObject(0)
            val coordinates = route.getJSONObject("geometry").getJSONArray("coordinates")
            if (coordinates.length() < 2) throw IllegalStateException("empty route")
            val points = (0 until coordinates.length()).map { i ->
                val c = coordinates.getJSONArray(i)
                c.getDouble(1) to c.getDouble(0)
            }
            return RouteResult(
                points = points,
                seconds = route.getDouble("duration"),
                meters = route.getDouble("distance"),
                estimated = false
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun estimate(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double,
        reason: String
    ): RouteResult {
        val out = FloatArray(1)
        Location.distanceBetween(fromLat, fromLng, toLat, toLng, out)
        val meters = out[0].toDouble()
        // roads are longer than a straight line; about 35 km/h on average
        return RouteResult(
            points = listOf(fromLat to fromLng, toLat to toLng),
            seconds = meters * 1.3 / 9.7,
            meters = meters,
            estimated = true,
            note = reason
        )
    }

    fun etaLabel(seconds: Double): String {
        val minutes = Math.ceil(seconds / 60.0).toInt()
        return when {
            minutes <= 1 -> "Arriving now"
            minutes >= 60 -> "${minutes / 60} hr ${minutes % 60} min away"
            else -> "$minutes min away"
        }
    }
}