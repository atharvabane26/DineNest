package com.dinenest.user.ui.theme

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dinenest.user.model.FoodCourt
import com.dinenest.user.model.FoodMall
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun FoodCourtCard(
    court: FoodCourt,
    restaurants: List<FoodMall>,
    distanceLabel: String? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val panelTones = listOf(Color(0xFF1B2834), Color(0xFF1A2B1E), Color(0xFF302719))
    val panelColor = panelTones[Math.floorMod(court.name.hashCode(), panelTones.size)]
    val accent = when (panelColor) {
        panelTones[0] -> Color(0xFF68AEFF)
        panelTones[1] -> Color(0xFF54D45F)
        else -> Color(0xFFFFAA00)
    }
    val courtPhoto = rememberFoodImage(court.imageBase64)
    val openCount = restaurants.count { it.isOpen }
    val statusColor = if (openCount > 0) Color(0xFF4CCB5A) else Color(0xFFFFB11B)

    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(if (courtPhoto != null) 150.dp else 112.dp).background(panelColor),
                contentAlignment = Alignment.Center
            ) {
                if (courtPhoto != null) {
                    // The photo the admin added for this food court
                    Image(
                        bitmap = courtPhoto,
                        contentDescription = court.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FoodCourtStoreIcon(accent, Modifier.size(48.dp))
                }
            }
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(court.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val locationText = listOf(court.address, distanceLabel).filterNot { it.isNullOrBlank() }.joinToString(" · ")
                    Text(locationText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                            restaurants.take(3).forEachIndexed { index, restaurant ->
                                val bubbleColor = listOf(Color(0xFF322710), Color(0xFF17331E), Color(0xFF3B2020))[index]
                                Surface(shape = CircleShape, color = bubbleColor, modifier = Modifier.size(28.dp).border(1.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(restaurant.name.trim().take(1).uppercase(), color = listOf(Color(0xFFFFC02E), Color(0xFF55D76A), Color(0xFFFF7777))[index], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (restaurants.size > 3) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(28.dp)) {
                                    Box(contentAlignment = Alignment.Center) { Text("+${restaurants.size - 3}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (restaurants.isEmpty()) "No restaurants yet" else "$openCount of ${restaurants.size} open now",
                            style = MaterialTheme.typography.bodyMedium,
                            color = statusColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun FoodCourtStoreIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        val x = size.width
        val y = size.height
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .2f, y * .36f), androidx.compose.ui.geometry.Offset(x * .8f, y * .36f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .27f, y * .36f), androidx.compose.ui.geometry.Offset(x * .27f, y * .25f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .73f, y * .36f), androidx.compose.ui.geometry.Offset(x * .73f, y * .25f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .27f, y * .25f), androidx.compose.ui.geometry.Offset(x * .73f, y * .25f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .18f, y * .38f), androidx.compose.ui.geometry.Offset(x * .82f, y * .38f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .22f, y * .38f), androidx.compose.ui.geometry.Offset(x * .28f, y * .51f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .28f, y * .51f), androidx.compose.ui.geometry.Offset(x * .39f, y * .51f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .39f, y * .51f), androidx.compose.ui.geometry.Offset(x * .45f, y * .38f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .45f, y * .38f), androidx.compose.ui.geometry.Offset(x * .55f, y * .51f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .55f, y * .51f), androidx.compose.ui.geometry.Offset(x * .66f, y * .51f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .66f, y * .51f), androidx.compose.ui.geometry.Offset(x * .72f, y * .38f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .28f, y * .51f), androidx.compose.ui.geometry.Offset(x * .28f, y * .78f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .72f, y * .51f), androidx.compose.ui.geometry.Offset(x * .72f, y * .78f), stroke.width, cap = StrokeCap.Round)
        drawLine(color, androidx.compose.ui.geometry.Offset(x * .2f, y * .78f), androidx.compose.ui.geometry.Offset(x * .8f, y * .78f), stroke.width, cap = StrokeCap.Round)
        drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(x * .42f, y * .59f), size = androidx.compose.ui.geometry.Size(x * .16f, y * .19f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), style = stroke)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodCourtDetailsScreen(
    court: FoodCourt,
    onBack: () -> Unit,
    onRestaurantClick: (FoodMall) -> Unit
) {
    var restaurants by remember(court.id) { mutableStateOf<List<FoodMall>>(emptyList()) }
    var loading by remember(court.id) { mutableStateOf(true) }
    var error by remember(court.id) { mutableStateOf("") }
    val headerPhoto = rememberFoodImage(court.imageBase64)
    DisposableEffect(court.id) {
        val registration = FirebaseFirestore.getInstance().collection("foodMalls")
            .whereEqualTo("foodCourtId", court.id)
            .addSnapshotListener { snapshot, e ->
                loading = false
                if (e != null) error = e.message ?: "Could not load restaurants."
                else {
                    error = ""
                    restaurants = snapshot?.toObjects(FoodMall::class.java).orEmpty()
                        .sortedBy { it.name.lowercase() }
                }
            }
        onDispose { registration.remove() }
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(court.name) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
        )
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error.isNotEmpty() -> Text(error, Modifier.align(Alignment.Center).padding(20.dp))
                restaurants.isEmpty() -> Text("No restaurants have been added to this food court yet.", Modifier.align(Alignment.Center).padding(24.dp), textAlign = TextAlign.Center)
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (headerPhoto != null) {
                                Image(
                                    bitmap = headerPhoto,
                                    contentDescription = court.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(20.dp))
                                )
                            }
                            Text(court.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(restaurants, key = { it.id }) { restaurant ->
                        MallCard(restaurant) { onRestaurantClick(restaurant) }
                    }
                }
            }
        }
    }
}
