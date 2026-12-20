package com.dinenest.user.ui.theme

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.hasLocationPermission
import com.dinenest.user.data.rememberLiveLocation
import com.dinenest.user.data.NotificationPrefs
import com.dinenest.user.data.OrderRepository
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.FoodCourt
import com.dinenest.user.model.Order
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

private const val DAY_MS = 24L * 60L * 60L * 1000L

@Composable
fun HomeScreen(
    onMallClick: (FoodMall) -> Unit,
    onFoodCourtClick: (FoodCourt) -> Unit,
    // Kept by the parent so the chosen tab survives opening a food court and coming back
    showingFoodCourts: Boolean,
    onShowingFoodCourtsChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid }

    var malls by remember { mutableStateOf<List<FoodMall>>(emptyList()) }
    var foodCourts by remember { mutableStateOf<List<FoodCourt>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var showNotifications by remember { mutableStateOf(false) }
    val currentLocation by rememberLiveLocation(enabled = hasLocationPermission(context))

    // Thank-you messages: orders the customer has rated (a declined order has no rating)
    var rated by remember { mutableStateOf<List<Order>>(emptyList()) }
    var seen by remember { mutableStateOf(NotificationPrefs.seenIds(context, uid)) }

    DisposableEffect(Unit) {
        val db = FirebaseFirestore.getInstance()
        val registration = db
            .collection("foodMalls")
            .addSnapshotListener { snapshot, e ->
                loading = false
                if (e != null) {
                    error = e.message ?: "Something went wrong"
                    return@addSnapshotListener
                }
                malls = snapshot?.toObjects(FoodMall::class.java) ?: emptyList()
            }
        val courtRegistration = db.collection("foodCourts")
            .addSnapshotListener { snapshot, e ->
                if (e == null) foodCourts = snapshot?.toObjects(FoodCourt::class.java).orEmpty()
            }
        onDispose { registration.remove(); courtRegistration.remove() }
    }

    DisposableEffect(uid) {
        val registration = if (uid != null) {
            OrderRepository.listenForUser(uid) { list, _ ->
                rated = (list ?: emptyList())
                    .filter { it.rated && it.rating > 0 }
                    .sortedByDescending { it.createdAt }
            }
        } else null
        onDispose { registration?.remove() }
    }

    val now = System.currentTimeMillis()
    val unread = rated.filter { it.id !in seen && now - it.createdAt < DAY_MS }

    fun closeNotifications() {
        if (unread.isNotEmpty()) {
            val ids = unread.map { it.id }
            NotificationPrefs.markSeen(context, uid, ids)
            seen = seen + ids
        }
        showNotifications = false
    }

    val text = query.trim()
    val standaloneRestaurants = malls.filter { it.foodCourtId.isBlank() }
    fun distanceFromUser(latitude: Double, longitude: Double): Float? {
        val here = currentLocation ?: return null
        if (latitude == 0.0 || longitude == 0.0) return null
        val result = FloatArray(1)
        Location.distanceBetween(here.latitude, here.longitude, latitude, longitude, result)
        return result[0]
    }

    val visibleRestaurants = standaloneRestaurants.filter {
        text.isEmpty() || it.name.contains(text, ignoreCase = true) || it.address.contains(text, ignoreCase = true)
    }
    val visibleCourts = foodCourts.filter {
        text.isEmpty() || it.name.contains(text, ignoreCase = true) || it.city.contains(text, ignoreCase = true) ||
                it.address.contains(text, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            AppTopBar(
                query = query,
                onQueryChange = { query = it },
                onNotificationClick = { showNotifications = true },
                hasUnread = unread.isNotEmpty()
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            HomeModeTabs(
                showingFoodCourts = showingFoodCourts,
                restaurantCount = standaloneRestaurants.size,
                foodCourtCount = foodCourts.size,
                onSelect = onShowingFoodCourtsChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when {
                    loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    error.isNotEmpty() -> Text(error, Modifier.padding(16.dp))
                    showingFoodCourts && foodCourts.isEmpty() -> Text("No food courts found", Modifier.align(Alignment.Center))
                    !showingFoodCourts && standaloneRestaurants.isEmpty() -> Text("No restaurants found", Modifier.align(Alignment.Center))
                    showingFoodCourts && visibleCourts.isEmpty() -> Text("No food courts match \"$text\"", Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center)
                    !showingFoodCourts && visibleRestaurants.isEmpty() -> Text("No restaurants match \"$text\"", Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center)
                    showingFoodCourts -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(visibleCourts, key = { it.id }) { court ->
                            val courtRestaurants = malls.filter { it.foodCourtId == court.id }
                            val distance = distanceFromUser(court.latitude, court.longitude)?.let(::formatDistance)
                            FoodCourtCard(court, courtRestaurants, distance) {
                                onFoodCourtClick(court)
                            }
                        }
                    }
                    else -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(visibleRestaurants, key = { it.id }) { mall ->
                            MallCard(mall, onClick = { onMallClick(mall) })
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { closeNotifications() },
            title = { Text("Notifications") },
            text = {
                if (unread.isEmpty()) {
                    Text("You have no new notifications.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        unread.forEach {
                            Text("Thank you for choosing ${it.hotelName}. Do visit again!")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { closeNotifications() }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun HomeModeTabs(
    showingFoodCourts: Boolean,
    restaurantCount: Int,
    foodCourtCount: Int,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedColor = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            Triple(false, "Restaurants", restaurantCount),
            Triple(true, "Food courts", foodCourtCount)
        ).forEach { (foodCourts, title, count) ->
            val selected = showingFoodCourts == foodCourts
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelect(foodCourts) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) selectedColor else Color.Transparent,
                border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, outline) else null,
                tonalElevation = if (selected) 1.dp else 0.dp
            ) {
                Box(Modifier.padding(horizontal = 8.dp, vertical = 13.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "$title ($count)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun formatDistance(meters: Float): String =
    if (meters < 1000f) "${meters.toInt()} m" else String.format(java.util.Locale.US, "%.1f km", meters / 1000f)
