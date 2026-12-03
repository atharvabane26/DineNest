package com.dinenest.user.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.data.RouteResult
import com.dinenest.user.data.RouteService
import com.dinenest.user.data.rememberLiveLocation
import com.dinenest.user.model.FacilityBooking
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import java.util.Locale

private val RestroomRouteBlue = Color(0xFF1186ED)
private val RestroomEtaGreen = Color(0xFF16A34A)
private val RestroomStarGold = Color(0xFFF2A900)

@Composable
fun FacilityTrackingScreen(
    bookingId: String,
    locationGranted: Boolean,
    onRequestLocation: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var booking by remember(bookingId) { mutableStateOf<FacilityBooking?>(null) }
    var loading by remember(bookingId) { mutableStateOf(true) }
    var error by remember(bookingId) { mutableStateOf("") }

    DisposableEffect(bookingId) {
        val registration = FacilityBookingRepository.listenBooking(bookingId) { value, message ->
            loading = false
            if (message != null) error = message else {
                error = ""
                booking = value
            }
        }
        onDispose { registration.remove() }
    }

    val current = booking
    val location by rememberLiveLocation(
        enabled = locationGranted && current?.status == "accepted" && current.bookingType != "hotel_room"
    )
    val latestLocation by rememberUpdatedState(location)
    val latestBooking by rememberUpdatedState(current)
    var route by remember { mutableStateOf<RouteResult?>(null) }
    val latestRoute by rememberUpdatedState(route)

    LaunchedEffect(bookingId, locationGranted) {
        var lastAt = 0L
        while (true) {
            val activeBooking = latestBooking
            val userLocation = latestLocation
            val now = System.currentTimeMillis()
            val oldRoute = latestRoute
            val wait = if (oldRoute?.estimated == true) 15_000L else 45_000L
            if (activeBooking?.status == "accepted" && activeBooking.bookingType != "hotel_room" && userLocation != null &&
                activeBooking.facilityLat != 0.0 && now - lastAt > wait
            ) {
                lastAt = now
                val result = RouteService.route(
                    userLocation.latitude,
                    userLocation.longitude,
                    activeBooking.facilityLat,
                    activeBooking.facilityLng
                )
                route = result
                FacilityBookingRepository.updateLocationEta(
                    bookingId,
                    System.currentTimeMillis() + (result.seconds * 1000.0).toLong(),
                    userLocation.latitude,
                    userLocation.longitude
                )
            }
            delay(2000)
        }
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (error.isNotEmpty() || current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(error.ifBlank { "Booking details are unavailable." }, color = MaterialTheme.colorScheme.error)
        }
        return
    }

    val userPoint = location?.let { LatLng(it.latitude, it.longitude) }
    val restroomPoint = if (current.facilityLat != 0.0) LatLng(current.facilityLat, current.facilityLng) else null
    val routePoints = route?.points?.map { LatLng(it.first, it.second) }.orEmpty()
    val etaText = when {
        current.bookingType == "hotel_room" && current.status == "accepted" -> "Room booked"
        current.status == "completed" -> "Booking ended"
        restroomPoint == null -> "Restroom location unavailable"
        !locationGranted -> "Location is off"
        route != null -> RouteService.etaLabel(route!!.seconds) + if (route!!.estimated) " (estimated)" else ""
        else -> "Finding your location..."
    }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = RestroomRouteBlue,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (current.bookingType == "hotel_room") {
                    if (current.status == "completed") "Room booking ended" else "Room booked"
                } else "Way to your Restroom",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        if (current.bookingType != "hotel_room") Box(
            modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp))
        ) {
            TrackingMap(
                user = userPoint,
                hotel = restroomPoint,
                route = routePoints,
                estimated = route?.estimated ?: false,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = RestroomEtaGreen,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(etaText, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            if (!locationGranted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp)) {
                        Text("Allow location to see your route", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onRequestLocation) { Text("Allow") }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Payment summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(current.facilityName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (current.roomDetails.isNotBlank()) Text(current.roomDetails, style = MaterialTheme.typography.bodySmall)
                TrackingSummaryLine("Subtotal", money(current.subtotal))
                TrackingSummaryLine("GST (18%)", money(current.gst))
                TrackingSummaryLine("Paid", money(current.total), bold = true)
                if (current.status == "completed") {
                    Text("Booking ended by the manager", color = RestroomEtaGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (current.status == "completed" && !current.rated) {
        FacilityRatingDialog(current.facilityName) { rating, feedback, done ->
            FacilityBookingRepository.submitRating(current.id, rating, feedback, done)
        }
    }
}

private fun money(value: Double): String = if (value % 1.0 == 0.0) {
    "₹${value.toLong()}"
} else "₹${String.format(Locale.US, "%.2f", value)}"

@Composable
private fun TrackingSummaryLine(label: String, amount: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            amount,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun FacilityRatingDialog(
    facilityName: String,
    onSubmit: (Int, String, (String?) -> Unit) -> Unit
) {
    var rating by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Rate $facilityName") },
        text = {
            Column {
                Text("How was your experience?", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        Text(
                            if (star <= rating) "★" else "☆",
                            color = RestroomStarGold,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.size(40.dp).clickable { rating = star }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { if (it.length <= 300) feedback = it },
                    label = { Text("Feedback (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    saving = true
                    onSubmit(rating, feedback) { message ->
                        saving = false
                        if (message != null) error = message
                    }
                },
                enabled = rating > 0 && !saving
            ) { Text(if (saving) "Submitting…" else "Submit") }
        }
    )
}
