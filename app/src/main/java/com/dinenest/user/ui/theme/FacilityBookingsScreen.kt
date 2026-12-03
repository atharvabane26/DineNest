package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.model.FacilityBooking
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityBookingsScreen(info: ManagerInfo, embedded: Boolean = false, modifier: Modifier = Modifier) {
    var bookings by remember { mutableStateOf<List<FacilityBooking>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf("") }
    var endingId by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

    DisposableEffect(info.managedId()) {
        val registration = FacilityBookingRepository.listenForFacility(
            info.managedId(),
            hotelRoomBooking = !info.isRestroomManager()
        ) { list, err ->
            loading = false
            if (err != null) error = err else {
                error = ""
                bookings = list.orEmpty().sortedByDescending { it.createdAt }
            }
        }
        onDispose { registration.remove() }
    }

    Scaffold(topBar = {
        if (!embedded) CenterAlignedTopAppBar(title = { Text("Bookings", fontWeight = FontWeight.Bold) })
    }) { padding ->
        Box(modifier = modifier.padding(padding).fillMaxSize()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(error, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                bookings.isEmpty() -> Text("No bookings yet.", modifier = Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (actionError.isNotEmpty()) item { Text(actionError, color = MaterialTheme.colorScheme.error) }
                    items(bookings, key = { it.id }) { booking ->
                        FacilityBookingCard(
                            booking = booking,
                            now = now,
                            ending = endingId == booking.id,
                            onEnd = {
                                actionError = ""
                                endingId = booking.id
                                FacilityBookingRepository.endBooking(booking.id) { message ->
                                    endingId = ""
                                    if (message != null) actionError = message
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (actionError.isNotEmpty() && bookings.isEmpty()) {
        AlertDialog(
            onDismissRequest = { actionError = "" },
            title = { Text("Could not end booking") },
            text = { Text(actionError) },
            confirmButton = { TextButton(onClick = { actionError = "" }) { Text("OK") } }
        )
    }
}

@Composable
private fun FacilityBookingCard(
    booking: FacilityBooking,
    now: Long,
    ending: Boolean,
    onEnd: () -> Unit
) {
    val etaMinutes = ((booking.etaAt - now) / 60_000L).coerceAtLeast(0L)
    val eta = when {
        booking.status == "completed" -> "Ended"
        booking.etaAt <= 0L -> "ETA pending"
        etaMinutes >= 60L -> "${etaMinutes / 60}h ${etaMinutes % 60}m"
        else -> "${etaMinutes}m"
    }

    androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                booking.userName.ifBlank { booking.userEmail.substringBefore("@") },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (booking.userEmail.isNotBlank()) {
                Text(booking.userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text("ETA: $eta", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(booking.roomDetails.ifBlank { "EV charging" }, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Paid • ₹${String.format(Locale.US, "%.2f", booking.total)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (booking.status == "accepted") {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onEnd,
                    enabled = !ending,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (ending) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("End")
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text("Booking completed", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
