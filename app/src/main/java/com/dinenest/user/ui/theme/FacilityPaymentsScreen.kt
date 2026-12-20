package com.dinenest.user.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.model.FacilityBooking
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private val FacilityPayMonths = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

private fun paymentDate(booking: FacilityBooking): LocalDate =
    Instant.ofEpochMilli(booking.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()

private fun customerName(booking: FacilityBooking): String =
    booking.userName.ifBlank { booking.userEmail.substringBefore("@") }

private fun payMoney(amount: Double): String = if (amount % 1.0 == 0.0) {
    "₹${amount.toLong()}"
} else "₹${String.format(Locale.US, "%.2f", amount)}"

@Composable
fun FacilityPaymentsScreen(info: ManagerInfo) {
    var bookings by remember { mutableStateOf<List<FacilityBooking>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    val today = remember { LocalDate.now() }
    var month by remember { mutableIntStateOf(today.monthValue) }
    var year by remember { mutableIntStateOf(today.year) }
    var query by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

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

    val paid = bookings.filter { it.paymentStatus.equals("paid", ignoreCase = true) }
    var jumped by remember { mutableStateOf(false) }
    LaunchedEffect(paid) {
        if (!jumped && paid.isNotEmpty()) {
            jumped = true
            val hasThisMonth = paid.any { paymentDate(it).year == year && paymentDate(it).monthValue == month }
            if (!hasThisMonth) {
                val latest = paymentDate(paid.maxBy { it.createdAt })
                year = latest.year
                month = latest.monthValue
            }
        }
    }

    val years = (paid.map { paymentDate(it).year } + today.year).distinct().sortedDescending()
    val inPeriod = paid.filter { paymentDate(it).year == year && paymentDate(it).monthValue == month }
    val text = query.trim()
    val visible = inPeriod.filter {
        text.isEmpty() || customerName(it).contains(text, ignoreCase = true) ||
                it.userEmail.contains(text, ignoreCase = true)
    }.sortedByDescending { it.createdAt }
    val total = inPeriod.sumOf { it.total }
    val receivedColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color(0xFF4ADE80)
    } else Color(0xFF15803D)

    val allTimeTotal = paid.sumOf { it.total }

    Scaffold(topBar = { FacilityHeader() }) { padding ->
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
                    PaymentPickerButton(FacilityPayMonths[month - 1].take(3), FacilityPayMonths) { month = it + 1 }
                    PaymentPickerButton(year.toString(), years.map { it.toString() }) { year = years[it] }
                }
                Text(
                    if (loading) "…" else payMoney(total),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = receivedColor
                )
                Text(
                    if (loading) "Loading payments" else "${inPeriod.size} payment(s) this month",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                Row {
                    Text(
                        "All time (${paid.size} payments)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (loading) "…" else payMoney(allTimeTotal),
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
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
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
        Spacer(Modifier.size(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(error, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
                visible.isEmpty() -> Text(
                    if (text.isEmpty()) "No payments in ${FacilityPayMonths[month - 1]} $year."
                    else "No payments match \"$text\".",
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center
                )
                else -> LazyColumn {
                    items(visible, key = { it.id }) { booking -> PaymentRow(booking, receivedColor) }
                }
            }
        }
    }
    }
}

@Composable
private fun PaymentPickerButton(label: String, options: List<String>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = { open = false; onPick(index) }
                )
            }
        }
    }
}

@Composable
private fun PaymentRow(booking: FacilityBooking, green: Color) {
    val date = paymentDate(booking)
    val dateLabel = "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}"
    val name = customerName(booking)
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
                modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text("$dateLabel • Room booking", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text("+${payMoney(booking.total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = green)
        }
    }
}
