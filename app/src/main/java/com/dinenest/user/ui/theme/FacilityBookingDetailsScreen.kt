package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import com.dinenest.user.data.SavedRepository
import androidx.compose.foundation.layout.size
import com.dinenest.user.model.Facility
import com.dinenest.user.data.FacilityBookingRepository
import java.util.Locale
import kotlin.math.round

private val BookingBlue = Color(0xFF1186ED)
private val BookingLime = Color(0xFF72BB11)

private data class ExtraOption(val id: String, val label: String, val price: Double)

private fun capacitiesFor(facility: Facility): List<Int> {
    val configured = facility.roomCapacities.filter { it in listOf(2, 4, 8) }.distinct().sorted()
    return configured.ifEmpty {
        listOf(facility.capacity.takeIf { it in listOf(2, 4, 8) } ?: 2)
    }
}

private fun roomPrice(facility: Facility, people: Int, roomType: String): Double = when (roomType) {
    "Non-AC" -> when (people) {
        2 -> facility.nonAcPriceFor2People
        4 -> facility.nonAcPriceFor4People
        else -> facility.nonAcPriceFor8People
    }
    else -> when (people) {
        2 -> facility.acPriceFor2People
        4 -> facility.acPriceFor4People
        else -> facility.acPriceFor8People
    }
}

private fun money(amount: Double): String =
    if (amount % 1.0 == 0.0) "₹${amount.toLong()}"
    else "₹${String.format(Locale.US, "%.2f", amount)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityBookingDetailsScreen(
    facility: Facility,
    hotelRoomBooking: Boolean = false,
    onPaid: (String) -> Unit
) {
    val capacities = remember(facility.id) { capacitiesFor(facility) }
    val roomTypes = remember(facility.id) {
        buildList {
            if (facility.acRoomEnabled) add("AC")
            if (facility.nonAcRoomEnabled) add("Non-AC")
        }
    }
    var selectedPeople by remember(facility.id) {
        mutableIntStateOf(2.takeIf { it in capacities } ?: capacities.first())
    }
    var selectedRoomType by remember(facility.id) {
        mutableStateOf(if (facility.nonAcRoomEnabled) "Non-AC" else roomTypes.firstOrNull().orEmpty())
    }
    var privateRoomSelected by remember(facility.id) { mutableStateOf(true) }
    var selectedDurationHours by remember(facility.id) { mutableIntStateOf(3) }
    var evSelected by remember(facility.id) { mutableStateOf(false) }
    var evDurationHours by remember(facility.id) { mutableIntStateOf(1) }
    var dormitoryHours by remember(facility.id) { mutableIntStateOf(0) }
    val selectedExtras = remember(facility.id) { mutableStateListOf<String>() }
    var showSummary by remember(facility.id) { mutableStateOf(false) }
    var showPayment by remember { mutableStateOf(false) }
    var placingBooking by remember { mutableStateOf(false) }
    var paymentError by remember { mutableStateOf("") }
    val savedIds = rememberSavedIds()
    val isSaved = facility.id in savedIds

    val extras = remember(facility.id) {
        buildList {
            if (facility.mattressAvailable) add(ExtraOption("mattress", "Mattress", facility.mattressPrice))
            if (facility.pillowAvailable) add(ExtraOption("pillow", "Pillow", facility.pillowPrice))
            if (facility.blanketAvailable) add(ExtraOption("blanket", "Blanket", facility.blanketPrice))
        }
    }

    val roomRate = roomPrice(facility, selectedPeople, selectedRoomType)
    val currentRoomPrice = if (privateRoomSelected) roomRate * selectedDurationHours else 0.0
    val evTotal = if (evSelected) facility.evPricePerHour * evDurationHours else 0.0
    val extraTotal = if (privateRoomSelected) extras.filter { it.id in selectedExtras }.sumOf { it.price } else 0.0
    val dormitoryPrice = when (dormitoryHours) {
        6 -> facility.dormitoryPrice6Hours
        12 -> facility.dormitoryPrice12Hours
        else -> 0.0
    }
    val subtotal = currentRoomPrice + extraTotal + evTotal + dormitoryPrice
    val gst = round(subtotal * 0.18 * 100.0) / 100.0
    val finalAmount = subtotal + gst

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Booking details",
                        color = BookingBlue,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                },
                actions = {
                    IconButton(onClick = {
                        if (isSaved) {
                            SavedRepository.unsave(facility.id)
                        } else {
                            SavedRepository.save(
                                facility.id,
                                if (hotelRoomBooking) "hotel_restroom" else if (facility.type == "ev") "ev" else "restroom",
                                facility.name,
                                facility.address
                            )
                        }
                    }) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isSaved) "Remove from saved" else "Save restroom",
                            tint = Color(0xFFE53935)
                        )
                    }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(facility.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(facility.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("Room for how many people?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                capacities.forEach { people ->
                    BookingChoiceButton(
                        label = "${people}P",
                        selected = privateRoomSelected && selectedPeople == people,
                        onClick = {
                            if (privateRoomSelected && selectedPeople == people) {
                                privateRoomSelected = false
                                selectedExtras.clear()
                            } else {
                                selectedPeople = people
                                privateRoomSelected = true
                                dormitoryHours = 0
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (facility.hasEvCharging && !hotelRoomBooking) {
                    BookingChoiceButton(
                        label = "EV",
                        selected = evSelected,
                        onClick = {
                            evSelected = !evSelected
                            if (!evSelected) dormitoryHours = 0
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (privateRoomSelected && roomTypes.isNotEmpty()) {
                Text("Choose room type", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    roomTypes.forEach { roomType ->
                        BookingChoiceButton(
                            label = roomType,
                            selected = selectedRoomType == roomType,
                            onClick = { selectedRoomType = roomType },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else if (privateRoomSelected) {
                Text("Room options are not available yet.", color = MaterialTheme.colorScheme.error)
            }

            if (privateRoomSelected) {
                Text("How many hours?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(3 to "3 hours", 6 to "6 hours", 12 to "12 hours", 24 to "1 day", 48 to "2 day").forEach { (hours, label) ->
                        BookingChoiceButton(
                            label = label,
                            selected = selectedDurationHours == hours,
                            onClick = { selectedDurationHours = hours },
                            modifier = Modifier.weight(1f),
                            compact = true
                        )
                    }
                }
            }

            if (privateRoomSelected && extras.isNotEmpty()) {
                Text("Extras (optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    extras.forEach { extra ->
                        BookingChoiceButton(
                            label = extra.label,
                            selected = extra.id in selectedExtras,
                            onClick = {
                                if (extra.id in selectedExtras) selectedExtras.remove(extra.id)
                                else selectedExtras.add(extra.id)
                            },
                            modifier = Modifier.weight(1f),
                            compact = true
                        )
                    }
                }
            }

            if (evSelected && !hotelRoomBooking) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("EV charging", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Charging price: ${money(facility.evPricePerHour)}/hour")
                        Text("Charging duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            (1..5).forEach { hours ->
                                BookingChoiceButton(
                                    label = if (hours == 1) "1 hour" else "$hours hours",
                                    selected = evDurationHours == hours,
                                    onClick = { evDurationHours = hours },
                                    modifier = Modifier.weight(1f),
                                    compact = true
                                )
                            }
                        }
                        if (facility.dormitoryEnabled) {
                            Text("Dormitory (optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (facility.dormitoryPrice6Hours > 0.0) {
                                    BookingChoiceButton(
                                        label = "6 hours",
                                        selected = dormitoryHours == 6,
                                        onClick = {
                                            if (dormitoryHours == 6) {
                                                dormitoryHours = 0
                                            } else {
                                                dormitoryHours = 6
                                                privateRoomSelected = false
                                                selectedExtras.clear()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        compact = true
                                    )
                                }
                                if (facility.dormitoryPrice12Hours > 0.0) {
                                    BookingChoiceButton(
                                        label = "12 hours",
                                        selected = dormitoryHours == 12,
                                        onClick = {
                                            if (dormitoryHours == 12) {
                                                dormitoryHours = 0
                                            } else {
                                                dormitoryHours = 12
                                                privateRoomSelected = false
                                                selectedExtras.clear()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        compact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { showSummary = true },
                colors = ButtonDefaults.buttonColors(containerColor = BookingLime, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) {
                Text("Show booking details", fontWeight = FontWeight.Bold)
            }

            if (showSummary) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Booking summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (privateRoomSelected) {
                            SummaryLine("$selectedRoomType room • ${selectedPeople}P • ${durationLabel(selectedDurationHours)}", money(currentRoomPrice))
                            extras.filter { it.id in selectedExtras }.forEach {
                                SummaryLine(it.label, money(it.price))
                            }
                        }
                        if (evSelected) SummaryLine("EV charging • ${durationLabel(evDurationHours)}", money(evTotal))
                        if (dormitoryHours > 0) SummaryLine("Dormitory • $dormitoryHours hours", money(dormitoryPrice))
                        HorizontalDivider()
                        SummaryLine("Subtotal", money(subtotal))
                        SummaryLine("GST (18%)", money(gst))
                        SummaryLine("Final amount", money(finalAmount), bold = true)
                    }
                }
                Button(
                    onClick = { showPayment = true },
                    enabled = !placingBooking && (privateRoomSelected || evSelected),
                    colors = ButtonDefaults.buttonColors(containerColor = BookingLime, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) {
                    if (placingBooking) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text("Pay", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPayment) {
        FacilityPaymentDialog(
            amount = money(finalAmount),
            onCancel = { showPayment = false },
            onSuccess = {
                showPayment = false
                placingBooking = true
                paymentError = ""
                FacilityBookingRepository.createPaidBooking(
                    facility = facility,
                    privateRoomSelected = privateRoomSelected,
                    roomType = selectedRoomType,
                    people = selectedPeople,
                    roomDurationHours = selectedDurationHours,
                    extras = extras.filter { it.id in selectedExtras }.map { it.label },
                    hasEvCharging = evSelected,
                    evDurationHours = evDurationHours,
                    dormitoryHours = dormitoryHours,
                    subtotal = subtotal,
                    gst = gst,
                    total = finalAmount,
                    hotelRoomBooking = hotelRoomBooking
                ) { bookingId, error ->
                    placingBooking = false
                    if (error != null) paymentError = error
                    else if (bookingId != null) onPaid(bookingId)
                }
            }
        )
    }

    if (paymentError.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { paymentError = "" },
            title = { Text("Booking not completed") },
            text = { Text(paymentError) },
            confirmButton = { TextButton(onClick = { paymentError = "" }) { Text("OK") } }
        )
    }
}

@Composable
private fun BookingChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = if (compact) 2.dp else 8.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) BookingBlue else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Text(
            label,
            textAlign = TextAlign.Center,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

private fun durationLabel(hours: Int): String = when (hours) {
    24 -> "1 day"
    48 -> "2 days"
    else -> "$hours hours"
}

@Composable
private fun SummaryLine(label: String, amount: String, bold: Boolean = false) {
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
