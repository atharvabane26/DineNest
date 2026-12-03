package com.dinenest.user.ui.theme

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.OrderRepository
import com.dinenest.user.model.Order
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val FeedbackGold = Color(0xFFF2A900)

// The manager's Feedback page: the ratings customers gave the hotel and their comments.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantFeedbackScreen(info: ManagerInfo, onBack: () -> Unit) {
    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    DisposableEffect(info.hotelId) {
        val registration = OrderRepository.listenForHotel(info.hotelId) { list, err ->
            loading = false
            if (err != null) {
                error = err
            } else {
                error = ""
                orders = list ?: emptyList()
            }
        }
        onDispose { registration.remove() }
    }

    // Orders the customer has rated (a declined order has no rating)
    val ratings = orders
        .filter { it.rated && it.rating > 0 }
        .sortedByDescending { it.createdAt }
    val average = if (ratings.isEmpty()) 0.0
    else ratings.sumOf { it.rating }.toDouble() / ratings.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Feedback") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                ratings.isEmpty() -> Text(
                    "No ratings yet.\nCustomers can rate after their order is delivered.",
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { SummaryCard(average, ratings) }
                    items(ratings, key = { it.id }) { order -> FeedbackCard(order) }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(average: Double, ratings: List<Order>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    String.format(Locale.US, "%.1f", average),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                RatingStars(Math.round(average).toInt(), 18.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${ratings.size} rating(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                (5 downTo 1).forEach { star ->
                    val count = ratings.count { it.rating == star }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$star",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(14.dp)
                        )
                        LinearProgressIndicator(
                            progress = { count.toFloat() / ratings.size },
                            color = FeedbackGold,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        Text(
                            "$count",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(order: Order) {
    val name = order.userName.ifBlank { order.userEmail.substringBefore("@") }
    val date = Instant.ofEpochMilli(order.createdAt)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            RatingStars(order.rating, 20.dp)
            Spacer(Modifier.height(8.dp))
            if (order.feedback.isBlank()) {
                Text(
                    "No comment",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(order.feedback, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// Five stars in a row: gold and filled up to the rating, outlines for the rest.
@Composable
private fun RatingStars(rating: Int, starSize: Dp) {
    Row {
        (1..5).forEach { index ->
            Canvas(modifier = Modifier.size(starSize)) {
                val stroke = this.size.minDimension * 0.08f
                val outer = this.size.minDimension / 2f - stroke
                val inner = outer * 0.45f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f + outer * 0.06f

                val path = Path()
                for (i in 0 until 10) {
                    val angle = -PI / 2 + i * PI / 5
                    val r = if (i % 2 == 0) outer else inner
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()

                if (index <= rating) {
                    drawPath(path, FeedbackGold)
                } else {
                    drawPath(
                        path,
                        FeedbackGold,
                        style = Stroke(width = stroke, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}