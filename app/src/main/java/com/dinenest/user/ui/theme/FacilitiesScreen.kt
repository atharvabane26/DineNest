package com.dinenest.user.ui.theme

import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dinenest.user.model.Facility
import com.dinenest.user.model.FacilityBooking
import com.dinenest.user.model.FoodMall
import com.dinenest.user.data.FacilityBookingRepository
import com.dinenest.user.data.rememberLiveLocation
import com.dinenest.user.data.toRestroomFacility
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Colours from the design sketch. All text on the header and hero cards is white.
private val HeaderGreen = Color(0x00000000)
private val NearbyBlue = Color(0xFF1186ED)
private val RestroomGreen = Color(0xFF2AC018)
private val RestroomHotelPink = Color(0xFFED1186)

private enum class FacilityFilter(val label: String, val type: String?) {
    ALL("All", null),
    NEARBY("Nearby location", null),
    RESTROOM("Restroom", "restroom"),
    HOTEL("Restroom + Hotel", null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilitiesScreen(
    locationGranted: Boolean,
    onRequestLocation: () -> Unit,
    hotelToBook: FoodMall? = null,
    onHotelBookingOpened: () -> Unit = {},
    facilityToBook: Facility? = null,
    hotelFacilityToBook: Boolean = false,
    onFacilityBookingOpened: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current

    var all by remember { mutableStateOf<List<Facility>>(emptyList()) }
    var malls by remember { mutableStateOf<List<FoodMall>>(emptyList()) }
    var loadingFacilities by remember { mutableStateOf(true) }
    var loadingMalls by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(FacilityFilter.ALL) }
    var searchFocused by remember { mutableStateOf(false) }
    var selectedFacility by remember { mutableStateOf<Facility?>(null) }
    var selectedHotelRoomBooking by remember { mutableStateOf(false) }
    var trackedBookingId by remember { mutableStateOf("") }
    var showTracking by remember { mutableStateOf(false) }
    var userBookings by remember { mutableStateOf<List<FacilityBooking>>(emptyList()) }
    val userId = remember { FirebaseAuth.getInstance().currentUser?.uid }

    DisposableEffect(Unit) {
        val db = FirebaseFirestore.getInstance()
        val facilitiesReg = db.collection("facilities")
            .addSnapshotListener { snapshot, e ->
                loadingFacilities = false
                if (e != null) {
                    error = e.message ?: "Something went wrong"
                    return@addSnapshotListener
                }
                all = snapshot?.toObjects(Facility::class.java) ?: emptyList()
            }
        val mallsReg = db.collection("foodMalls")
            .addSnapshotListener { snapshot, e ->
                loadingMalls = false
                if (e != null) {
                    error = e.message ?: "Something went wrong"
                    return@addSnapshotListener
                }
                malls = snapshot?.toObjects(FoodMall::class.java) ?: emptyList()
            }
        onDispose {
            facilitiesReg.remove()
            mallsReg.remove()
        }
    }

    DisposableEffect(userId) {
        val registration = userId?.let { uid ->
            FacilityBookingRepository.listenForUser(uid) { list, _ ->
                val currentBookings = list.orEmpty()
                userBookings = currentBookings
                val needsRating = currentBookings
                    .filter { it.status == "completed" && !it.rated }
                    .maxByOrNull { it.createdAt }
                if (needsRating != null) {
                    trackedBookingId = needsRating.id
                    showTracking = true
                }
            }
        }
        onDispose { registration?.remove() }
    }

    BackHandler(enabled = showTracking || selectedFacility != null || searchFocused) {
        when {
            showTracking -> {
                showTracking = false
                filter = FacilityFilter.ALL
                query = ""
            }
            selectedFacility != null -> {
                selectedFacility = null
                selectedHotelRoomBooking = false
            }
            else -> focusManager.clearFocus()
        }
    }

    val activeBooking = userBookings.filter { FacilityBookingRepository.isBlocking(it) }
        .maxByOrNull { it.createdAt }

    LaunchedEffect(hotelToBook?.id) {
        val hotel = hotelToBook
        if (hotel != null) {
            selectedFacility = hotel.toRestroomFacility()
            selectedHotelRoomBooking = true
            filter = FacilityFilter.HOTEL
            onHotelBookingOpened()
        }
    }

    LaunchedEffect(facilityToBook?.id, hotelFacilityToBook) {
        facilityToBook?.let { facility ->
            val currentBooking = activeBooking
            if (currentBooking != null) {
                trackedBookingId = currentBooking.id
                showTracking = true
            } else {
                selectedFacility = facility
                selectedHotelRoomBooking = hotelFacilityToBook
            }
            onFacilityBookingOpened()
        }
    }

    if (showTracking && trackedBookingId.isNotBlank()) {
        FacilityTrackingScreen(
            bookingId = trackedBookingId,
            locationGranted = locationGranted,
            onRequestLocation = onRequestLocation,
            onBack = {
                showTracking = false
                filter = FacilityFilter.ALL
                query = ""
            }
        )
        return
    }

    val selected = selectedFacility
    if (selected != null) {
        FacilityBookingDetailsScreen(selected, hotelRoomBooking = selectedHotelRoomBooking) { bookingId ->
            trackedBookingId = bookingId
            selectedFacility = null
            selectedHotelRoomBooking = false
            showTracking = true
        }
        return
    }

    val loading = loadingFacilities || loadingMalls
    val restrooms = all.filter { it.type == "restroom" }
    val stops = all.filter { it.type != "ev" }
    val hotels = malls.filter { it.hasRestRooms }

    val text = query.trim()
    val currentLocation by rememberLiveLocation(enabled = locationGranted)
    val nearbyCandidates = restrooms.filter { facility ->
        (text.isEmpty() || facility.name.contains(text, ignoreCase = true) ||
                facility.address.contains(text, ignoreCase = true) ||
                facility.details.contains(text, ignoreCase = true)) &&
                facility.latitude != 0.0 && facility.longitude != 0.0
    }
    val nearestRestroom = when {
        activeBooking != null -> restrooms.firstOrNull { it.id == activeBooking.facilityId }
        currentLocation != null -> nearbyCandidates.minByOrNull { distanceMeters(currentLocation!!, it) }
        else -> null
    }
    val nearbyStat = when {
        activeBooking != null && nearestRestroom != null -> "Your booked restroom: ${nearestRestroom.name}"
        !locationGranted -> "Tap to allow location and find the nearest restroom"
        currentLocation == null -> "Finding your location..."
        nearestRestroom == null -> "No nearby restroom locations found"
        else -> "Nearest restroom: ${nearestRestroom.name}"
    }

    val matchingFacilities = when (filter) {
        FacilityFilter.HOTEL -> emptyList()
        FacilityFilter.NEARBY -> listOfNotNull(nearestRestroom)
        else -> stops.filter { facility ->
            (filter.type == null || facility.type == filter.type) &&
                    (text.isEmpty() ||
                            facility.name.contains(text, ignoreCase = true) ||
                            facility.address.contains(text, ignoreCase = true) ||
                            facility.details.contains(text, ignoreCase = true))
        }
    }
    val visibleFacilities = if (activeBooking == null) matchingFacilities else
        matchingFacilities.sortedByDescending { it.id == activeBooking.facilityId }

    // Hotel restroom details and the 12-hour price are read from foodMalls.
    val visibleHotels = when (filter) {
        FacilityFilter.NEARBY, FacilityFilter.RESTROOM -> emptyList()
        FacilityFilter.ALL, FacilityFilter.HOTEL -> hotels.filter { hotel ->
            text.isEmpty() ||
                    hotel.name.contains(text, ignoreCase = true) ||
                    hotel.address.contains(text, ignoreCase = true) ||
                    hotel.roomDetails.contains(text, ignoreCase = true)
        }
    }

    val total = visibleFacilities.size + visibleHotels.size

    val heading = when (filter) {
        FacilityFilter.ALL -> "All stops ($total)"
        FacilityFilter.NEARBY -> "Nearest restroom ($total)"
        FacilityFilter.RESTROOM -> "Restroom ($total)"
        FacilityFilter.HOTEL -> "Restroom + Hotel ($total)"
    }

    val cheapestRest = restrooms.minByOrNull { it.price }
    val cheapestHotelRestroom = hotels.filter { it.roomPrice > 0.0 }.minByOrNull { it.roomPrice }
    val restStat = when {
        cheapestHotelRestroom != null ->
            "${hotels.size} hotel restroom(s) • From ₹${cheapestHotelRestroom.roomPrice.toInt()} / 12 hours"
        cheapestRest != null ->
            "${restrooms.size} rest room(s) • From ₹${cheapestRest.price.toInt()} ${cheapestRest.priceUnit}"
        else -> "No rest rooms added yet"
    }

    val cheapestHotel = hotels
        .filter { it.roomPrice > 0.0 }
        .minByOrNull { it.roomPrice }
    val hotelStat = when {
        hotels.isEmpty() -> "No hotels with rooms yet"
        cheapestHotel == null -> "${hotels.size} hotel(s) • Room rates coming soon"
        else -> "${hotels.size} hotel(s) • From ₹${cheapestHotel.roomPrice.toInt()} / 12 hours"
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Restroom and EV",
                        fontWeight = FontWeight.Bold,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = HeaderGreen,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            // Search bar and filter buttons (pinned at the top)
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search rest rooms and hotels") },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { searchFocused = it.isFocused }
                )

                if (searchFocused || filter != FacilityFilter.ALL) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FacilityFilter.values().forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }

            // Hero cards and the list
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    error.isNotEmpty() -> Text(error, Modifier.padding(16.dp))
                    else -> LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    HeroCard(
                                        title = "Nearby Location",
                                        stat = nearbyStat,
                                        container = NearbyBlue,
                                        selected = filter == FacilityFilter.NEARBY,
                                        onClick = {
                                            filter = FacilityFilter.NEARBY
                                            if (!locationGranted) onRequestLocation()
                                        }
                                    )
                                }
                                item {
                                    HeroCard(
                                        title = "Restroom",
                                        stat = restStat,
                                        container = RestroomGreen,
                                        selected = filter == FacilityFilter.RESTROOM,
                                        onClick = {
                                            filter = if (filter == FacilityFilter.RESTROOM)
                                                FacilityFilter.ALL else FacilityFilter.RESTROOM
                                        }
                                    )
                                }
                                item {
                                    HeroCard(
                                        title = "Restroom + Hotel",
                                        stat = hotelStat,
                                        container = RestroomHotelPink,
                                        selected = filter == FacilityFilter.HOTEL,
                                        onClick = {
                                            filter = if (filter == FacilityFilter.HOTEL)
                                                FacilityFilter.ALL else FacilityFilter.HOTEL
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                heading,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        if (total == 0) {
                            item {
                                Text(
                                    when {
                                        filter != FacilityFilter.NEARBY -> "Nothing found"
                                        !locationGranted -> "Allow location access to find the nearest restroom."
                                        currentLocation == null -> "Getting your location..."
                                        else -> "No restroom locations are available nearby."
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            items(visibleFacilities, key = { "f_${it.id}" }) { facility ->
                                FacilityStopCard(
                                    item = facility,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    enabled = activeBooking == null || activeBooking.facilityId == facility.id,
                                    onClick = {
                                        if (activeBooking != null) {
                                            trackedBookingId = activeBooking.id
                                            showTracking = true
                                        } else {
                                            selectedHotelRoomBooking = false
                                            selectedFacility = facility
                                        }
                                    }
                                )
                            }
                            items(visibleHotels, key = { "h_${it.id}" }) { hotel ->
                                HotelStopCard(
                                    mall = hotel,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    enabled = activeBooking == null || activeBooking.facilityId == hotel.id,
                                    onClick = {
                                        if (activeBooking != null) {
                                            trackedBookingId = activeBooking.id
                                            showTracking = true
                                        } else {
                                            selectedHotelRoomBooking = true
                                            selectedFacility = hotel.toRestroomFacility()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

}

private fun distanceMeters(location: Location, facility: Facility): Double {
    val result = FloatArray(1)
    Location.distanceBetween(location.latitude, location.longitude, facility.latitude, facility.longitude, result)
    return result[0].toDouble()
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeroCard(
    title: String,
    stat: String,
    container: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = Color.White),
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onBackground) else null,
        modifier = Modifier
            .width(260.dp)
            .height(110.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                stat,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2
            )
        }
    }
}

internal fun priceUnitLabel(unit: String): String {
    val trimmed = unit.trim()
    val cleaned = if (trimmed.startsWith("per ", ignoreCase = true)) {
        trimmed.substring(4).trim()
    } else {
        trimmed
    }
    return if (cleaned.isEmpty()) "" else "/ $cleaned"
}
