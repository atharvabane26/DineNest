package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.model.FacilityBooking
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FacilityFeedbackGold = Color(0xFFF2A900)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityFeedbackScreen(info: ManagerInfo, onBack: () -> Unit) {
    var bookings by remember { mutableStateOf<List<FacilityBooking>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    DisposableEffect(info.managedId()) {
        val registration = FacilityBookingRepository.listenForFacility(info.managedId()) { list, message ->
            loading = false
            if (message != null) error = message else {
                error = ""
                bookings = list.orEmpty()
            }
        }
        onDispose { registration.remove() }
    }

    val ratings = bookings.filter { it.rated && it.rating in 1..5 }.sortedByDescending { it.createdAt }
    val average = if (ratings.isEmpty()) 0.0 else ratings.sumOf { it.rating }.toDouble() / ratings.size
    // Save the manager's real totals to the facility so the user side shows the same rating.
    LaunchedEffect(loading, ratings.size, ratings.sumOf { it.rating }) {
        if (!loading && error.isEmpty() && info.managedId().isNotEmpty()) {
            FirebaseFirestore.getInstance().collection("facilities").document(info.managedId())
                .update(
                    mapOf(
                        "ratingSum" to ratings.sumOf { it.rating }.toDouble(),
                        "ratingCount" to ratings.size
                    )
                )
                .addOnSuccessListener { android.util.Log.d("RatingSync", "facility saved ${ratings.size} ratings") }
                .addOnFailureListener { android.util.Log.e("RatingSync", "facility failed: ${it.message}") }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Feedback") },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
        )
    }) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(error, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                ratings.isEmpty() -> Text(
                    "No ratings yet. Customers can rate after their booking ends.",
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(String.format(Locale.US, "%.1f", average), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                                    FeedbackStars(average.toInt())
                                    Text("${ratings.size} rating(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(20.dp))
                                Column(Modifier.weight(1f)) {
                                    (5 downTo 1).forEach { star ->
                                        val count = ratings.count { it.rating == star }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("$star", modifier = Modifier.width(14.dp), style = MaterialTheme.typography.bodySmall)
                                            LinearProgressIndicator(
                                                progress = { count.toFloat() / ratings.size },
                                                color = FacilityFeedbackGold,
                                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                                            )
                                            Text("$count", modifier = Modifier.width(24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(ratings, key = { it.id }) { booking ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        booking.userName.ifBlank { booking.userEmail.substringBefore("@") },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val date = Instant.ofEpochMilli(booking.createdAt)
                                        .atZone(ZoneId.systemDefault())
                                        .toLocalDate()
                                        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
                                    Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FeedbackStars(booking.rating)
                                if (booking.roomDetails.isNotBlank()) {
                                    Text(booking.roomDetails, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(4.dp))
                                }
                                Text(
                                    booking.feedback.ifBlank { "No comment" },
                                    color = if (booking.feedback.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackStars(rating: Int) {
    Row {
        (1..5).forEach { star ->
            Text(if (star <= rating) "★" else "☆", color = FacilityFeedbackGold)
        }
    }
}
