package com.dinenest.user.ui.theme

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.dinenest.user.data.ImageUtils
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.dinenest.user.data.FacilityManagerRepository
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.RestaurantRepository
import com.dinenest.user.data.toRestroomFacility
import com.dinenest.user.model.Facility

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityManagerSettingsScreen(info: ManagerInfo, onBack: () -> Unit) {
    var facility by remember { mutableStateOf<Facility?>(null) }
    var hotelRestroomsEnabled by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    DisposableEffect(info.managedId()) {
        val registration = if (info.isRestroomManager()) {
            FacilityManagerRepository.listenFacility(info.managedId()) {
                facility = it
                loading = false
            }
        } else {
            RestaurantRepository.listenHotel(info.hotelId) { hotel ->
                facility = hotel?.toRestroomFacility()
                hotelRestroomsEnabled = hotel?.hasRestRooms == true
                loading = false
            }
        }
        onDispose { registration.remove() }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Room and facility settings") },
            navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
        )
    }) { padding ->
        when {
            loading -> Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            facility == null -> Text(
                error.ifBlank { "Could not load this restroom listing." },
                modifier = Modifier.padding(padding).padding(16.dp),
                color = MaterialTheme.colorScheme.error
            )
            else -> FacilitySettingsContent(
                info.managedId(),
                facility!!,
                Modifier.padding(padding),
                error,
                hotelMode = !info.isRestroomManager(),
                hotelRestroomsEnabled = hotelRestroomsEnabled,
                onHotelRestroomsChange = { enabled ->
                    hotelRestroomsEnabled = enabled
                    RestaurantRepository.updateHotel(info.hotelId, mapOf("hasRestRooms" to enabled)) {
                        error = it ?: if (enabled) "Hotel restroom rooms enabled." else "Hotel restroom rooms disabled."
                    }
                },
                onError = { error = it }
            )
        }
    }
}

@Composable
private fun FacilitySettingsContent(
    facilityId: String,
    facility: Facility,
    modifier: Modifier,
    outerError: String,
    hotelMode: Boolean,
    hotelRestroomsEnabled: Boolean,
    onHotelRestroomsChange: (Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val capacities = remember(facilityId) {
        mutableStateListOf<Int>().apply {
            addAll(
                facility.roomCapacities.ifEmpty {
                    listOf(facility.capacity.takeIf { it in listOf(2, 4, 8) } ?: 2)
                }
            )
        }
    }
    var acOn by remember(facilityId) { mutableStateOf(facility.acRoomEnabled) }
    var nonAcOn by remember(facilityId) { mutableStateOf(facility.nonAcRoomEnabled) }
    var mattressOn by remember(facilityId) { mutableStateOf(facility.mattressAvailable) }
    var pillowOn by remember(facilityId) { mutableStateOf(facility.pillowAvailable) }
    var blanketOn by remember(facilityId) { mutableStateOf(facility.blanketAvailable) }
    var evOn by remember(facilityId) { mutableStateOf(facility.hasEvCharging) }
    var dormOn by remember(facilityId) { mutableStateOf(facility.dormitoryEnabled) }
    var acPrice2 by remember(facilityId) {
        mutableStateOf(priceText(facility.acPriceFor2People.takeIf { it > 0.0 } ?: facility.acPricePerHour))
    }
    var acPrice4 by remember(facilityId) {
        mutableStateOf(priceText(facility.acPriceFor4People.takeIf { it > 0.0 } ?: facility.acPricePerHour))
    }
    var acPrice8 by remember(facilityId) {
        mutableStateOf(priceText(facility.acPriceFor8People.takeIf { it > 0.0 } ?: facility.acPricePerHour))
    }
    var nonAcPrice2 by remember(facilityId) {
        mutableStateOf(priceText(facility.nonAcPriceFor2People.takeIf { it > 0.0 } ?: facility.nonAcPricePerHour))
    }
    var nonAcPrice4 by remember(facilityId) {
        mutableStateOf(priceText(facility.nonAcPriceFor4People.takeIf { it > 0.0 } ?: facility.nonAcPricePerHour))
    }
    var nonAcPrice8 by remember(facilityId) {
        mutableStateOf(priceText(facility.nonAcPriceFor8People.takeIf { it > 0.0 } ?: facility.nonAcPricePerHour))
    }
    var mattressPrice by remember(facilityId) { mutableStateOf(priceText(facility.mattressPrice)) }
    var pillowPrice by remember(facilityId) { mutableStateOf(priceText(facility.pillowPrice)) }
    var blanketPrice by remember(facilityId) { mutableStateOf(priceText(facility.blanketPrice)) }
    var evPrice by remember(facilityId) { mutableStateOf(priceText(facility.evPricePerHour)) }
    var dorm6Price by remember(facilityId) { mutableStateOf(priceText(facility.dormitoryPrice6Hours)) }
    var dorm12Price by remember(facilityId) { mutableStateOf(priceText(facility.dormitoryPrice12Hours)) }
    var saving by remember { mutableStateOf(false) }
    var inventorySaving by remember { mutableStateOf(false) }
    var totalRoomsText by remember(facilityId, facility.totalRooms) {
        mutableStateOf(facility.totalRooms.toString())
    }
    var roomsAvailable by remember(facilityId, facility.totalRooms, facility.roomsAvailable) {
        mutableStateOf(if (facility.roomsAvailable >= 0) facility.roomsAvailable else facility.totalRooms)
    }

    fun report(err: String?, success: String = "") {
        onError(err ?: success)
    }
    fun update(field: String, value: Any, success: String = "") {
        if (hotelMode) {
            val storedField = if (field == "available") "restroomOpen" else field
            RestaurantRepository.updateHotel(facilityId, mapOf(storedField to value)) { report(it, success) }
        } else {
            FacilityManagerRepository.updateFacility(facilityId, mapOf(field to value)) { report(it, success) }
        }
    }
    fun acPriceFor(people: Int): String = when (people) {
        2 -> acPrice2
        4 -> acPrice4
        else -> acPrice8
    }
    fun setAcPriceFor(people: Int, value: String) {
        when (people) {
            2 -> acPrice2 = value
            4 -> acPrice4 = value
            else -> acPrice8 = value
        }
    }
    fun nonAcPriceFor(people: Int): String = when (people) {
        2 -> nonAcPrice2
        4 -> nonAcPrice4
        else -> nonAcPrice8
    }
    fun setNonAcPriceFor(people: Int, value: String) {
        when (people) {
            2 -> nonAcPrice2 = value
            4 -> nonAcPrice4 = value
            else -> nonAcPrice8 = value
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("${facility.name} • ${facility.address}", style = MaterialTheme.typography.titleMedium)
        if (hotelMode) {
            FacilitySectionTitle("Restroom listing")
            FacilitySwitchRow("Offer restroom rooms", hotelRestroomsEnabled, onHotelRestroomsChange)
        }
        FacilitySectionTitle("Status")
        FacilitySwitchRow("Open for bookings", facility.available) { open ->
            update("available", open, if (open) "Restroom opened." else "Restroom closed.")
        }

        FacilitySectionTitle("Room inventory")
        OutlinedTextField(
            value = totalRoomsText,
            onValueChange = { totalRoomsText = it.filter(Char::isDigit) },
            label = { Text("Total number of rooms") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Text("Set the total rooms here, then adjust how many are currently available.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val total = totalRoomsText.toIntOrNull()
                if (total == null || total < 0) {
                    report("Enter a valid total room count.")
                } else {
                    val available = if (total > facility.totalRooms) {
                        (roomsAvailable + total - facility.totalRooms).coerceIn(0, total)
                    } else {
                        roomsAvailable.coerceIn(0, total)
                    }
                    roomsAvailable = available
                    inventorySaving = true
                    val onSaved: (String?) -> Unit = { err ->
                        inventorySaving = false
                        report(err, "Room inventory saved.")
                    }
                    val inventory = mapOf("totalRooms" to total, "roomsAvailable" to available)
                    if (hotelMode) RestaurantRepository.updateHotel(facilityId, inventory, onSaved)
                    else FacilityManagerRepository.updateFacility(facilityId, inventory, onSaved)
                }
            },
            enabled = !inventorySaving,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (inventorySaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text("Save room inventory")
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    val next = (roomsAvailable - 1).coerceAtLeast(0)
                    roomsAvailable = next
                    update("roomsAvailable", next, "Available room count updated.")
                },
                enabled = !inventorySaving && facility.totalRooms > 0 && roomsAvailable > 0,
                modifier = Modifier.weight(1f)
            ) { Text("−") }
            Text("$roomsAvailable / ${facility.totalRooms}", style = MaterialTheme.typography.titleLarge)
            OutlinedButton(
                onClick = {
                    val next = (roomsAvailable + 1).coerceAtMost(facility.totalRooms)
                    roomsAvailable = next
                    update("roomsAvailable", next, "Available room count updated.")
                },
                enabled = !inventorySaving && facility.totalRooms > 0 && roomsAvailable < facility.totalRooms,
                modifier = Modifier.weight(1f)
            ) { Text("+") }
        }
        if (facility.totalRooms <= 0) {
            Text("Save a total room count above zero to enable the availability counter.", style = MaterialTheme.typography.bodySmall)
        }

        FacilitySectionTitle("Room options")
        FacilitySwitchRow("AC room", acOn) { acOn = it }
        FacilitySwitchRow("Non-AC room", nonAcOn) { nonAcOn = it }

        Text("Room for", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 4, 8).forEach { people ->
                FilterChip(
                    selected = people in capacities,
                    onClick = {
                        if (people in capacities) capacities.remove(people) else capacities.add(people)
                    },
                    label = { Text("$people people") }
                )
            }
        }
        Text(
            "Set a separate hourly base price for each selected room size. Add-on prices are added to the bill.",
            style = MaterialTheme.typography.bodySmall
        )
        capacities.sorted().forEach { people ->
            if (acOn) {
                FacilityPriceField("AC room for $people people (₹ / hour)", acPriceFor(people)) {
                    setAcPriceFor(people, it)
                }
            }
            if (nonAcOn) {
                FacilityPriceField("Non-AC room for $people people (₹ / hour)", nonAcPriceFor(people)) {
                    setNonAcPriceFor(people, it)
                }
            }
        }

        FacilitySectionTitle("Extras")
        FacilitySwitchRow("Mattress", mattressOn) { mattressOn = it }
        if (mattressOn) FacilityPriceField("Mattress add-on price (₹)", mattressPrice) { mattressPrice = it }
        FacilitySwitchRow("Pillow", pillowOn) { pillowOn = it }
        if (pillowOn) FacilityPriceField("Pillow add-on price (₹)", pillowPrice) { pillowPrice = it }
        FacilitySwitchRow("Blanket", blanketOn) { blanketOn = it }
        if (blanketOn) FacilityPriceField("Blanket add-on price (₹)", blanketPrice) { blanketPrice = it }

        if (!hotelMode) {
            FacilitySectionTitle("EV and dormitory")
            FacilitySwitchRow("EV charging available", evOn) { evOn = it }
            if (evOn) {
                FacilityPriceField("EV charging price per hour (₹)", evPrice) { evPrice = it }
                FacilitySwitchRow("Dormitory available", dormOn) { dormOn = it }
                if (dormOn) {
                    FacilityPriceField("Dormitory price for 6 hours (₹)", dorm6Price) { dorm6Price = it }
                    FacilityPriceField("Dormitory price for 12 hours (₹)", dorm12Price) { dorm12Price = it }
                }
            }
        }

        if (outerError.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                outerError,
                color = if (outerError.contains("Permission denied")) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        }
        FacilitySectionTitle("Restroom photo")
        RestroomPhotoSection(
            facilityId = facilityId,
            photoBase64 = facility.photoBase64,
            hotelMode = hotelMode,
            onResult = { err, ok -> report(err, ok) }
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                val acRates = mapOf(2 to acPrice2, 4 to acPrice4, 8 to acPrice8)
                    .mapValues { it.value.toDoubleOrNull() }
                val nonAcRates = mapOf(2 to nonAcPrice2, 4 to nonAcPrice4, 8 to nonAcPrice8)
                    .mapValues { it.value.toDoubleOrNull() }
                val mattress = mattressPrice.toDoubleOrNull()
                val pillow = pillowPrice.toDoubleOrNull()
                val blanket = blanketPrice.toDoubleOrNull()
                val ev = evPrice.toDoubleOrNull()
                val dorm6 = dorm6Price.toDoubleOrNull()
                val dorm12 = dorm12Price.toDoubleOrNull()
                val valid = capacities.all { people ->
                    (!acOn || (acRates[people] ?: 0.0) > 0.0) &&
                            (!nonAcOn || (nonAcRates[people] ?: 0.0) > 0.0)
                } &&
                        (!mattressOn || mattress != null && mattress >= 0.0) &&
                        (!pillowOn || pillow != null && pillow >= 0.0) &&
                        (!blanketOn || blanket != null && blanket >= 0.0) &&
                        (!evOn || ev != null && ev > 0.0) &&
                        (!evOn || !dormOn || dorm6 != null && dorm6 > 0.0 && dorm12 != null && dorm12 > 0.0) &&
                        capacities.isNotEmpty() && (acOn || nonAcOn)
                if (!valid) {
                    report("Enter an hourly price for every selected AC or Non-AC room size, and choose at least one room capacity.")
                } else {
                    saving = true
                    val baseRates = capacities.flatMap { people ->
                        buildList {
                            if (acOn) add(acRates[people]!!)
                            if (nonAcOn) add(nonAcRates[people]!!)
                        }
                    }
                    val basePrice = baseRates.minOrNull() ?: facility.price
                    val details = buildList {
                        if (acOn) add("AC")
                        if (nonAcOn) add("Non-AC")
                        add("${capacities.sorted().joinToString("/")} people")
                        if (mattressOn) add("Mattress")
                        if (pillowOn) add("Pillow")
                        if (blanketOn) add("Blanket")
                        if (evOn) add("EV charging")
                        if (evOn && dormOn) add("Dormitory")
                    }.joinToString(" • ")
                    val fields = mapOf<String, Any>(
                        "acRoomEnabled" to acOn,
                        "nonAcRoomEnabled" to nonAcOn,
                        "roomCapacities" to capacities.sorted(),
                        "mattressAvailable" to mattressOn,
                        "mattressPrice" to (mattress ?: 0.0),
                        "pillowAvailable" to pillowOn,
                        "pillowPrice" to (pillow ?: 0.0),
                        "blanketAvailable" to blanketOn,
                        "blanketPrice" to (blanket ?: 0.0),
                        "acPriceFor2People" to (if (acOn && 2 in capacities) acRates[2]!! else 0.0),
                        "acPriceFor4People" to (if (acOn && 4 in capacities) acRates[4]!! else 0.0),
                        "acPriceFor8People" to (if (acOn && 8 in capacities) acRates[8]!! else 0.0),
                        "nonAcPriceFor2People" to (if (nonAcOn && 2 in capacities) nonAcRates[2]!! else 0.0),
                        "nonAcPriceFor4People" to (if (nonAcOn && 4 in capacities) nonAcRates[4]!! else 0.0),
                        "nonAcPriceFor8People" to (if (nonAcOn && 8 in capacities) nonAcRates[8]!! else 0.0),
                        "acPricePerHour" to if (acOn) capacities.mapNotNull { acRates[it] }.minOrNull()!! else 0.0,
                        "nonAcPricePerHour" to if (nonAcOn) capacities.mapNotNull { nonAcRates[it] }.minOrNull()!! else 0.0,
                        "hasEvCharging" to evOn,
                        "evPricePerHour" to (ev ?: 0.0),
                        "dormitoryEnabled" to (evOn && dormOn),
                        "dormitoryPrice6Hours" to (dorm6 ?: 0.0),
                        "dormitoryPrice12Hours" to (dorm12 ?: 0.0),
                        "capacity" to (capacities.maxOrNull() ?: facility.capacity),
                        "price" to basePrice,
                        "priceUnit" to "per hour",
                        "details" to details
                    )
                    val storedFields = if (hotelMode) fields.toMutableMap().apply {
                        remove("hasEvCharging")
                        remove("evPricePerHour")
                        remove("dormitoryEnabled")
                        remove("dormitoryPrice6Hours")
                        remove("dormitoryPrice12Hours")
                        this["roomPrice"] = remove("price") ?: facility.price
                        this["roomPriceUnit"] = remove("priceUnit") ?: "per hour"
                        this["roomDetails"] = remove("details") ?: facility.details
                        this["roomCapacity"] = remove("capacity") ?: facility.capacity
                        remove("available")
                        remove("photoBase64")
                    } else fields
                    val onSaved: (String?) -> Unit = { err ->
                        saving = false
                        report(err, "Room and facility settings saved.")
                    }
                    if (hotelMode) RestaurantRepository.updateHotel(facilityId, storedFields, onSaved)
                    else FacilityManagerRepository.updateFacility(facilityId, storedFields, onSaved)
                }
            },
            enabled = !saving,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text("Save settings")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FacilitySectionTitle(title: String) {
    Spacer(Modifier.height(18.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun FacilitySwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun FacilityPriceField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun priceText(value: Double): String =
    if (value == 0.0) "" else if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

// Lets the manager add, change or remove the restroom photo. Until one is added,
// customers see a sample restroom picture.
@Composable
private fun RestroomPhotoSection(
    facilityId: String,
    photoBase64: String,
    hotelMode: Boolean,
    onResult: (String?, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val field = if (hotelMode) "restroomPhotoBase64" else "photoBase64"

    fun save(value: Any, okText: String) {
        val done: (String?) -> Unit = { err ->
            busy = false
            onResult(err, okText)
        }
        if (hotelMode) RestaurantRepository.updateHotel(facilityId, mapOf(field to value), done)
        else FacilityManagerRepository.updateFacility(facilityId, mapOf(field to value), done)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) { ImageUtils.encodeFromUri(context, uri) }
                if (encoded == null) {
                    busy = false
                    onResult("Could not read that photo. Try another one.", "")
                } else save(encoded, "Restroom photo updated.")
            }
        }
    }

    val preview = remember(photoBase64) { ImageUtils.decode(photoBase64) }
    if (preview != null) {
        Image(
            bitmap = preview,
            contentDescription = "Restroom photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp))
        )
    } else {
        Text(
            "No photo yet. Customers see a sample restroom picture.",
            style = MaterialTheme.typography.bodySmall
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !busy,
            modifier = Modifier.weight(1f)
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text(if (preview != null) "Change photo" else "Choose photo")
        }
        if (preview != null) {
            OutlinedButton(
                onClick = {
                    busy = true
                    save(if (hotelMode) FieldValue.delete() else "", "Photo removed.")
                },
                enabled = !busy
            ) { Text("Remove") }
        }
    }
}
