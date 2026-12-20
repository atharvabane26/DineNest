package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.OrderRepository
import com.dinenest.user.model.Order
import kotlinx.coroutines.delay
import java.util.Locale

private val AcceptGreen = Color(0xFF16A34A)
private val RejectRed = Color(0xFFDC2626)

private fun orderMoney(d: Double): String =
    if (d % 1.0 == 0.0) "₹${d.toLong()}" else "₹" + String.format(Locale.US, "%.2f", d)

private fun customerName(order: Order): String =
    order.userName.ifBlank { order.userEmail.substringBefore("@") }

// The restaurant manager's Orders page: new requests, then orders being prepared.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantOrdersScreen(info: ManagerInfo) {
    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf("") }
    var showingBookings by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Refreshes the ETA countdown
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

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

    val requests = orders.filter { it.status == OrderRepository.REQUESTED }
        .sortedBy { it.createdAt }
    val inProgress = orders
        .filter { it.status == OrderRepository.ACCEPTED || it.status == OrderRepository.READY }
        .sortedBy { it.createdAt }

    // A request nobody answers within 3 minutes is declined automatically
    LaunchedEffect(now, orders) {
        orders.filter { OrderRepository.isExpired(it, now) }.forEach {
            OrderRepository.setStatus(it.id, OrderRepository.REJECTED)
        }
    }

    fun setStatus(order: Order, status: String) {
        actionError = ""
        OrderRepository.setStatus(order.id, status) { err -> if (err != null) actionError = err }
    }

    Scaffold(topBar = { RestaurantHeader() }) { padding ->
        Column(modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            // Two equal columns: food orders and room bookings
            TabRow(selectedTabIndex = if (showingBookings) 1 else 0) {
                Tab(
                    selected = !showingBookings,
                    onClick = { showingBookings = false },
                    text = { Text("Orders") }
                )
                Tab(
                    selected = showingBookings,
                    onClick = { showingBookings = true },
                    text = { Text("Bookings") }
                )
            }
            if (showingBookings) {
                FacilityBookingsScreen(info, embedded = true, modifier = Modifier.weight(1f))
            } else Box(modifier = Modifier.fillMaxSize()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                requests.isEmpty() && inProgress.isEmpty() -> Text(
                    "No active orders yet.",
                    modifier = Modifier.align(Alignment.Center)
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (actionError.isNotEmpty()) {
                        item { Text(actionError, color = MaterialTheme.colorScheme.error) }
                    }
                    if (requests.isNotEmpty()) {
                        item {
                            Text(
                                "Requests (${requests.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(requests, key = { it.id }) { order ->
                            RequestCard(
                                order = order,
                                now = now,
                                onAccept = { setStatus(order, OrderRepository.ACCEPTED) },
                                onReject = { setStatus(order, OrderRepository.REJECTED) }
                            )
                        }
                    }
                    if (inProgress.isNotEmpty()) {
                        item {
                            Text(
                                "In progress (${inProgress.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(inProgress, key = { it.id }) { order ->
                            ProgressCard(
                                order = order,
                                now = now,
                                onToggleItem = { index, checked ->
                                    val updated = order.items.mapIndexed { i, item ->
                                        if (i == index) item.copy(done = checked) else item
                                    }
                                    OrderRepository.setItems(order.id, updated) { err ->
                                        if (err != null) actionError = err
                                    }
                                },
                                onCancelItem = { index ->
                                    OrderRepository.cancelItem(order.id, index) { err ->
                                        if (err != null) actionError = err
                                    }
                                },
                                onReady = { setStatus(order, OrderRepository.READY) },
                                onEnd = { setStatus(order, OrderRepository.COMPLETED) },
                                onDelivered = { setStatus(order, OrderRepository.DELIVERED) }
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

// ETA in minutes, or hours and minutes past 60. Green, and red under 5 minutes.
@Composable
private fun EtaText(etaAt: Long, now: Long) {
    val minutes = ((etaAt - now) / 60_000L).coerceAtLeast(0L)
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val green = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    Text(
        if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = if (minutes < 5) RejectRed else green
    )
}

@Composable
private fun RequestCard(order: Order, now: Long, onAccept: () -> Unit, onReject: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    customerName(order),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                EtaText(order.etaAt, now)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (order.serviceMode == "dine_in") "Dine in • table for ${order.partySize}"
                else "Pick up",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Total ${orderMoney(order.total)} • Paid",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val left = ((order.createdAt + OrderRepository.REQUEST_TIMEOUT_MS - now) / 1000L)
                .coerceAtLeast(0L)
            Text(
                "Auto-declines in ${left / 60}:${(left % 60).toString().padStart(2, '0')}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (left < 30) RejectRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AcceptGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text(if (order.serviceMode == "dine_in") "Confirm reservation" else "Accept") }
                Button(
                    onClick = onReject,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RejectRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("Reject") }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    order: Order,
    now: Long,
    onToggleItem: (Int, Boolean) -> Unit,
    onCancelItem: (Int) -> Unit,
    onReady: () -> Unit,
    onEnd: () -> Unit,
    onDelivered: () -> Unit
) {
    var cancellingIndex by remember(order.id) { mutableStateOf<Int?>(null) }
    val activeItems = order.items.filterNot { it.cancelled }
    val total = activeItems.size
    val done = activeItems.count { it.done }
    val percent = if (total == 0) 0 else done * 100 / total
    val ready = order.status == OrderRepository.READY

    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        customerName(order),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        order.userEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                EtaText(order.etaAt, now)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Order details",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "$percent%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)
            )

            order.items.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!item.cancelled) Checkbox(checked = item.done, onCheckedChange = { onToggleItem(index, it) }, enabled = !ready)
                    Column(Modifier.weight(1f).clickable(enabled = !ready && !item.cancelled) { onToggleItem(index, !item.done) }.padding(start = 8.dp)) {
                        Text("${item.name}  x${item.quantity}", style = MaterialTheme.typography.bodyLarge, textDecoration = if (item.cancelled) TextDecoration.LineThrough else TextDecoration.None)
                        if (item.cancelled) Text("Cancelled • ${orderMoney(item.price * item.quantity * 1.18)} refund", style = MaterialTheme.typography.bodySmall, color = RejectRed)
                    }
                    if (order.status == OrderRepository.ACCEPTED && !item.cancelled) {
                        TextButton(onClick = { cancellingIndex = index }) { Text("Cancel item", color = RejectRed) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (!ready) {
                Button(
                    onClick = onReady,
                    enabled = total > 0 && percent == 100,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AcceptGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Order is Ready") }
            } else {
                    val meters = customerDistanceMeters(order)
                    val near = meters != null && meters <= DELIVERY_RADIUS_METERS
                    Text(
                        "Order is ready",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AcceptGreen
                    )
                    Text(
                        when {
                            meters == null -> "Waiting for the customer's location"
                            near -> "Customer is nearby (${distanceLabel(meters)})"
                            else -> "Customer is ${distanceLabel(meters)} away. " +
                                    "Delivered turns on within ${distanceLabel(DELIVERY_RADIUS_METERS)}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onEnd, modifier = Modifier.weight(1f)) {
                            Text("End")
                        }
                        Button(
                            onClick = onDelivered,
                            enabled = near,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AcceptGreen,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f)
                        ) { Text("Delivered") }
                    }
                }
        }
    }

    val indexToCancel = cancellingIndex
    if (indexToCancel != null) {
        val item = order.items[indexToCancel]
        AlertDialog(
            onDismissRequest = { cancellingIndex = null },
            title = { Text("Cancel ${item.name}?") },
            text = { Text("${item.name} is not available. The amount will be refunded. Sorry for the inconvenience.") },
            confirmButton = {
                TextButton(onClick = { cancellingIndex = null; onCancelItem(indexToCancel) }) { Text("Cancel item") }
            },
            dismissButton = { TextButton(onClick = { cancellingIndex = null }) { Text("Keep item") } }
        )
    }
}

// Delivered works only when the customer is within this distance of the restaurant,
// because the map is not exact. Change the number (in meters) to adjust it.
private const val DELIVERY_RADIUS_METERS = 1500.0

// Distance between the customer's last live location and the hotel, or null if unknown
private fun customerDistanceMeters(order: Order): Double? {
    val hasCustomer = order.userLat != 0.0 || order.userLng != 0.0
    val hasHotel = order.hotelLat != 0.0 || order.hotelLng != 0.0
    if (!hasCustomer || !hasHotel) return null
    val result = FloatArray(1)
    android.location.Location.distanceBetween(
        order.userLat, order.userLng, order.hotelLat, order.hotelLng, result
    )
    return result[0].toDouble()
}

private fun distanceLabel(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m"
    else String.format(Locale.US, "%.1f km", meters / 1000.0)
