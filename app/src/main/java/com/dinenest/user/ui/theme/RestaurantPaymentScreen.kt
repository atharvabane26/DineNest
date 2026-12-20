package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.OrderRepository
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.model.FacilityBooking
import com.dinenest.user.model.Order
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private val MONTH_NAMES = Month.values().map { it.getDisplayName(TextStyle.FULL, Locale.ENGLISH) }

// Money is received once the manager accepts the order (rejected orders are refunded).
private val RECEIVED_STATUSES = setOf(
    OrderRepository.ACCEPTED,
    OrderRepository.READY,
    OrderRepository.DELIVERED,
    OrderRepository.COMPLETED,
    OrderRepository.CANCELLED
)

private fun payMoney(d: Double): String =
    if (d % 1.0 == 0.0) "₹${d.toLong()}" else "₹" + String.format(Locale.US, "%.2f", d)

private fun timeOf(millis: Long): LocalDateTime =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()

private fun payerName(order: Order): String =
    order.userName.ifBlank { order.userEmail.substringBefore("@") }

private data class HotelPayment(
    val id: String,
    val payer: String,
    val email: String,
    val createdAt: Long,
    val total: Double,
    val details: String,
    val refundedAmount: Double = 0.0
)

// Payment history for the restaurant manager (like the Google Pay history).
@Composable
fun RestaurantPaymentScreen(info: ManagerInfo) {
    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var roomBookings by remember { mutableStateOf<List<FacilityBooking>>(emptyList()) }
    var ordersLoading by remember { mutableStateOf(true) }
    var bookingsLoading by remember { mutableStateOf(true) }
    var orderError by remember { mutableStateOf("") }
    var bookingError by remember { mutableStateOf("") }

    val today = remember { LocalDate.now() }
    var month by remember { mutableIntStateOf(today.monthValue) }
    var year by remember { mutableIntStateOf(today.year) }
    var query by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    DisposableEffect(info.hotelId) {
        val registration = OrderRepository.listenForHotel(info.hotelId) { list, err ->
            ordersLoading = false
            if (err != null) {
                orderError = err
            } else {
                orderError = ""
                orders = list ?: emptyList()
            }
        }
        onDispose { registration.remove() }
    }

    DisposableEffect(info.hotelId) {
        val registration = FacilityBookingRepository.listenForFacility(
            info.hotelId,
            hotelRoomBooking = true
        ) { list, err ->
            bookingsLoading = false
            if (err != null) bookingError = err else {
                bookingError = ""
                roomBookings = list.orEmpty()
            }
        }
        onDispose { registration.remove() }
    }

    val receivedOrders = orders.filter { it.status in RECEIVED_STATUSES }
    val receivedBookings = roomBookings.filter { it.paymentStatus.equals("paid", ignoreCase = true) }
    val received = receivedOrders.map {
        HotelPayment(it.id, payerName(it), it.userEmail, it.createdAt, it.total, "Food order", it.refundedAmount)
    } + receivedBookings.map {
        HotelPayment(
            it.id,
            it.userName.ifBlank { it.userEmail.substringBefore("@") },
            it.userEmail,
            it.createdAt,
            it.total,
            it.roomDetails.ifBlank { "Restroom room booking" },
            0.0
        )
    }

    // If this month has no payments yet, open the latest month that has some
    var jumped by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(received) {
        if (!jumped && received.isNotEmpty()) {
            jumped = true
            val hasThisMonth = received.any {
                val t = timeOf(it.createdAt)
                t.year == year && t.monthValue == month
            }
            if (!hasThisMonth) {
                val latest = timeOf(received.maxOf { it.createdAt })
                year = latest.year
                month = latest.monthValue
            }
        }
    }
    val years = (received.map { timeOf(it.createdAt).year } + today.year)
        .distinct().sortedDescending()
    val inPeriod = received.filter {
        val t = timeOf(it.createdAt)
        t.year == year && t.monthValue == month
    }
    val total = inPeriod.sumOf { it.total }
    val text = query.trim()
    val visible = inPeriod
        .filter {
            text.isEmpty() || it.payer.contains(text, ignoreCase = true) ||
                    it.email.contains(text, ignoreCase = true) || it.details.contains(text, ignoreCase = true)
        }
        .sortedByDescending { it.createdAt }
    val loading = ordersLoading || bookingsLoading
    val error = orderError

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val green = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    Scaffold(topBar = { RestaurantHeader() }) { padding ->
    Column(modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
        // Totals at the top: the chosen month, and everything received so far
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Total received",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    PickerButton(MONTH_NAMES[month - 1].take(3), MONTH_NAMES) { month = it + 1 }
                    PickerButton(year.toString(), years.map { it.toString() }) { year = years[it] }
                }
                Text(
                    if (loading) "…" else payMoney(total),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = green
                )
                Text(
                    if (loading) "Loading payments" else "${inPeriod.size} payment(s) this month",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Row {
                    Text(
                        "All time (${received.size} payments)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (loading) "…" else payMoney(received.sumOf { it.total }),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search customer name") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                unfocusedIndicatorColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                visible.isEmpty() -> Text(
                    when {
                        bookingError.isNotEmpty() -> "Room booking payments unavailable: $bookingError"
                        text.isEmpty() -> "No payments in ${MONTH_NAMES[month - 1]} $year."
                        else -> "No payments match \"$text\"."
                    },
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                else -> LazyColumn {
                    if (bookingError.isNotEmpty()) {
                        item {
                            Text(
                                "Room booking payments unavailable: $bookingError",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                    items(visible, key = { it.id }) { payment -> PaymentRow(payment, green) }
                }
            }
        }
    }
    }
}

@Composable
private fun PickerButton(label: String, options: List<String>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { index, text ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        open = false
                        onPick(index)
                    }
                )
            }
        }
    }
}

@Composable
private fun PaymentRow(payment: HotelPayment, green: Color) {
    val time = timeOf(payment.createdAt)
    val date = "${time.dayOfMonth} " + time.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    val name = payment.payer

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                name.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                "$date • ${payment.details}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (payment.refundedAmount > 0.0) {
                Text("Refund issued: −${payMoney(payment.refundedAmount)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        Text(
            "+" + payMoney(payment.total),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = green
        )
      }
    }
}
