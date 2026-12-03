package com.dinenest.user.data

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

// points are (latitude, longitude). seconds is a realistic travel time (see realisticSeconds).
// estimated = true when no road route could be fetched, so the line is straight and the
// time is a rough guess. note says why.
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
            val meters = route.getDouble("distance")
            return RouteResult(
                points = points,
                seconds = realisticSeconds(meters, route.getDouble("duration")),
                meters = meters,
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
        // roads are longer than a straight line, so add about 30%
        return RouteResult(
            points = listOf(fromLat to fromLng, toLat to toLng),
            seconds = realisticSeconds(meters * 1.3),
            meters = meters,
            estimated = true,
            note = reason
        )
    }

    // The routing server gives free-flow times (no traffic, no signals, no stops), which are
    // far too fast. This turns the road distance into a more realistic travel time using an
    // average speed that depends on the trip length, plus a weekday rush-hour slowdown.
    // The server's own time is kept as a minimum. It is an estimate, not live traffic.
    fun realisticSeconds(meters: Double, freeFlowSeconds: Double = 0.0): Double {
        val km = meters / 1000.0
        val speedMetersPerSecond = averageSpeedKmh(km) / 3.6
        val seconds = meters / speedMetersPerSecond * rushHourFactor(km)
        return maxOf(seconds, freeFlowSeconds)
    }

    // Average speed in km/h for a trip of this length. Change these numbers to tune the ETA.
    private fun averageSpeedKmh(km: Double): Double = when {
        km <= 5.0 -> 16.0
        km <= 20.0 -> 16.0 + (km - 5.0) / 15.0 * 8.0
        km <= 100.0 -> 24.0 + (km - 20.0) / 80.0 * 21.0
        km <= 300.0 -> 45.0 + (km - 100.0) / 200.0 * 10.0
        else -> 55.0
    }

    // Weekday mornings (8 to 11) and evenings (5 to 9) are slower, mostly on short trips.
    private fun rushHourFactor(km: Double): Double {
        val now = Calendar.getInstance()
        val day = now.get(Calendar.DAY_OF_WEEK)
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val weekday = day != Calendar.SATURDAY && day != Calendar.SUNDAY
        val rush = hour in 8..10 || hour in 17..20
        return when {
            !weekday || !rush -> 1.0
            km <= 50.0 -> 1.25
            km <= 100.0 -> 1.10
            else -> 1.0
        }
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