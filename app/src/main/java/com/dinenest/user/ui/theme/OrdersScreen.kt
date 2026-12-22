package com.dinenest.user.ui.theme

import android.content.Context

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.dinenest.user.data.OrderRepository
import com.dinenest.user.data.RouteResult
import com.dinenest.user.data.RouteService
import com.dinenest.user.data.rememberLiveLocation
import com.dinenest.user.model.Order
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BarYellow = Color(0xFFF2A900)
private val EtaGreen = Color(0xFF16A34A)
private val ReadyGreen = Color(0xFF16A34A)
private val PaidGreen = Color(0xFF16A34A)
private val UnpaidRed = Color(0xFFDC2626)
private val StarGold = Color(0xFFF2A900)

private fun money(d: Double): String =
    if (d % 1.0 == 0.0) "₹${d.toLong()}" else "₹" + String.format(Locale.US, "%.2f", d)

// Keeps only the part of the route that is still ahead of the customer. The line starts at
// the customer's dot, so the part already travelled disappears as they move.
private fun remainingRoute(route: List<LatLng>, user: LatLng?): List<LatLng> {
    if (user == null || route.size < 2) return route

    val metersPerLat = 110_540.0
    val metersPerLng = 111_320.0 * Math.cos(Math.toRadians(user.latitude))

    var bestIndex = 0
    var bestT = 0.0
    var bestDistance = Double.MAX_VALUE
    for (i in 0 until route.size - 1) {
        val ax = (route[i].longitude - user.longitude) * metersPerLng
        val ay = (route[i].latitude - user.latitude) * metersPerLat
        val bx = (route[i + 1].longitude - user.longitude) * metersPerLng
        val by = (route[i + 1].latitude - user.latitude) * metersPerLat
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0
        else (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        val px = ax + t * dx
        val py = ay + t * dy
        val distance = px * px + py * py
        if (distance < bestDistance) {
            bestDistance = distance
            bestIndex = i
            bestT = t
        }
    }

    val a = route[bestIndex]
    val b = route[bestIndex + 1]
    val onRoute = LatLng(
        a.latitude + (b.latitude - a.latitude) * bestT,
        a.longitude + (b.longitude - a.longitude) * bestT
    )
    return listOf(user, onRoute) + route.subList(bestIndex + 1, route.size)
}

// The customer's Orders tab: the current order on a map. Blank when there is no order.
@Composable
fun OrdersScreen(locationGranted: Boolean, onRequestLocation: () -> Unit) {
    val uid = remember { FirebaseAuth.getInstance().currentUser?.uid }
    val context = LocalContext.current
    val noticePrefs = remember(context) {
        context.getSharedPreferences("order_notice_dismissals", Context.MODE_PRIVATE)
    }
    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var dismissedCancelledRevision by remember(uid) { mutableIntStateOf(0) }

    DisposableEffect(uid) {
        val registration = if (uid != null) {
            OrderRepository.listenForUser(uid) { list, err ->
                loading = false
                if (err != null) {
                    error = err
                } else {
                    error = ""
                    orders = list ?: emptyList()
                }
            }
        } else {
            loading = false
            null
        }
        onDispose { registration?.remove() }
    }

    // The newest order that has not been rated yet
    val order = remember(orders, dismissedCancelledRevision) {
        orders.filter { candidate ->
            !candidate.rated && !(candidate.status == OrderRepository.CANCELLED &&
                    noticePrefs.getBoolean("cancelled_${candidate.id}", false))
        }.maxByOrNull { it.createdAt }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            error.isNotEmpty() -> Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp)
            )
            order == null -> EmptyOrderContent(locationGranted, onRequestLocation)
            else -> TrackingContent(
                order,
                locationGranted,
                onRequestLocation,
                onCancelledOrderCleared = { dismissedCancelledRevision++ }
            )
        }
    }
}

@Composable
private fun TrackingContent(
    order: Order,
    locationGranted: Boolean,
    onRequestLocation: () -> Unit,
    onCancelledOrderCleared: () -> Unit
) {
    val context = LocalContext.current
    val noticePrefs = remember(context) {
        context.getSharedPreferences("order_notice_dismissals", Context.MODE_PRIVATE)
    }
    val cancelledItemsKey = order.items.filter { it.cancelled }
        .joinToString("|") { "${it.name}:${it.quantity}:${it.cancelReason}" }
    val refundNoticeKey = "refund_${order.id}_${order.refundedAmount.toBits()}_${cancelledItemsKey.hashCode()}"
    val acceptedNoticeKey = "accepted_${order.id}"
    val rejectedNoticeKey = "rejected_${order.id}"
    val cancelledNoticeKey = "cancelled_${order.id}"
    val reservationNoticeKey = "reservation_${order.id}"
    var refundNoticeDismissed by remember(refundNoticeKey) {
        mutableStateOf(noticePrefs.getBoolean(refundNoticeKey, false))
    }
    var acceptedNoticeDismissed by remember(acceptedNoticeKey) {
        mutableStateOf(noticePrefs.getBoolean(acceptedNoticeKey, false))
    }
    var rejectedNoticeDismissed by remember(rejectedNoticeKey) {
        mutableStateOf(noticePrefs.getBoolean(rejectedNoticeKey, false))
    }
    var cancelledNoticeDismissed by remember(cancelledNoticeKey) {
        mutableStateOf(noticePrefs.getBoolean(cancelledNoticeKey, false))
    }
    var reservationNoticeDismissed by remember(reservationNoticeKey) {
        mutableStateOf(noticePrefs.getBoolean(reservationNoticeKey, false))
    }
    val active = order.status == OrderRepository.REQUESTED ||
            order.status == OrderRepository.ACCEPTED ||
            order.status == OrderRepository.READY

    val location by rememberLiveLocation(enabled = locationGranted && active)
    val latestLocation by rememberUpdatedState(location)
    val latestOrder by rememberUpdatedState(order)
    var route by remember { mutableStateOf<RouteResult?>(null) }

    // Every few seconds: decline a request nobody answered within 3 minutes, and refresh the
    // route and ETA (every 45 seconds, or every 15 while there is no road route yet).
    // The ETA and location are also sent to the restaurant.
    LaunchedEffect(order.id) {
        var lastAt = 0L
        while (true) {
            val l = latestLocation
            val o = latestOrder
            val now = System.currentTimeMillis()

            if (OrderRepository.isExpired(o, now)) {
                OrderRepository.setStatus(o.id, OrderRepository.REJECTED)
            }

            val isActive = o.status == OrderRepository.REQUESTED ||
                    o.status == OrderRepository.ACCEPTED ||
                    o.status == OrderRepository.READY
            val wait = if (route?.estimated == true) 15_000L else 45_000L
            if (l != null && isActive && o.hotelLat != 0.0 && now - lastAt > wait) {
                lastAt = now
                val result = RouteService.route(l.latitude, l.longitude, o.hotelLat, o.hotelLng)
                route = result
                OrderRepository.updateLocationEta(
                    o.id,
                    System.currentTimeMillis() + (result.seconds * 1000).toLong(),
                    l.latitude,
                    l.longitude
                )
            }
            delay(2000)
        }
    }

    val userPoint = location?.let { LatLng(it.latitude, it.longitude) }
    val hotelPoint = if (order.hotelLat != 0.0) LatLng(order.hotelLat, order.hotelLng) else null
    val currentRoute = route
    val fullRoute = currentRoute?.points?.map { LatLng(it.first, it.second) } ?: emptyList()
    val routePoints = remainingRoute(fullRoute, userPoint)
    val estimated = currentRoute?.estimated ?: false

    val etaText = when {
        hotelPoint == null -> "Route not available"
        !locationGranted -> "Location is off"
        currentRoute != null ->
            RouteService.etaLabel(currentRoute.seconds) + if (estimated) " (estimated)" else ""
        else -> "Finding your location..."
    }

    val percentDone = if (order.items.isEmpty()) 0f
    else order.items.count { it.done }.toFloat() / order.items.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = BarYellow,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Way to your Hotel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
        ) {
            TrackingMap(
                user = userPoint,
                hotel = hotelPoint,
                route = routePoints,
                estimated = estimated,
                modifier = Modifier.fillMaxSize()
            )

            // The ETA box attached to the map
            Surface(
                color = EtaGreen,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
            ) {
                Text(
                    etaText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            if (!locationGranted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Allow location to see your route",
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onRequestLocation) { Text("Allow") }
                    }
                }
            } else if (estimated) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                ) {
                    Text(
                        "Road route unavailable, showing a straight line",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // The status box and the order details scroll in the lower half of the screen
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OrderStatusBox(
                status = order.status,
                progress = percentDone,
                createdAt = order.createdAt
            )
            OrderDetailsCard(order)
        }
    }

    if (order.status == OrderRepository.DELIVERED || order.status == OrderRepository.COMPLETED) {
        RatingDialog(order.hotelName) { rating, feedback, done ->
            OrderRepository.submitRating(order.id, order.hotelId, rating, feedback, done)
        }
    }
    if (order.status == OrderRepository.ACCEPTED && !acceptedNoticeDismissed) {
        AlertDialog(
            onDismissRequest = {
                acceptedNoticeDismissed = true
                noticePrefs.edit().putBoolean(acceptedNoticeKey, true).apply()
            },
            title = { Text("Order accepted") },
            text = { Text("The restaurant accepted your order and is preparing it.") },
            confirmButton = {
                TextButton(onClick = {
                    acceptedNoticeDismissed = true
                    noticePrefs.edit().putBoolean(acceptedNoticeKey, true).apply()
                }) { Text("OK") }
            }
        )
    }
    if (order.status == OrderRepository.REJECTED && !rejectedNoticeDismissed) {
        AlertDialog(
            onDismissRequest = {
                rejectedNoticeDismissed = true
                noticePrefs.edit().putBoolean(rejectedNoticeKey, true).apply()
                OrderRepository.acknowledge(order.id)
            },
            title = { Text("Order not accepted") },
            text = {
                Text(
                    "The restaurant did not accept your order. " +
                            "The amount will be refunded, and you can order again."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    rejectedNoticeDismissed = true
                    noticePrefs.edit().putBoolean(rejectedNoticeKey, true).apply()
                    OrderRepository.acknowledge(order.id)
                }) { Text("OK") }
            }
        )
    }
    if (order.status == OrderRepository.CANCELLED && !cancelledNoticeDismissed) {
        AlertDialog(
            onDismissRequest = {
                cancelledNoticeDismissed = true
                noticePrefs.edit().putBoolean(cancelledNoticeKey, true).apply()
                onCancelledOrderCleared()
            },
            title = { Text("Order cancelled") },
            text = { Text("All items were unavailable. The full amount will be refunded. Sorry for the inconvenience.") },
            confirmButton = {
                TextButton(onClick = {
                    cancelledNoticeDismissed = true
                    noticePrefs.edit().putBoolean(cancelledNoticeKey, true).apply()
                    onCancelledOrderCleared()
                }) { Text("OK") }
            }
        )
    }
    val cancelledNames = order.items.filter { it.cancelled }.joinToString(", ") { it.name }
    if (order.status != OrderRepository.CANCELLED && order.refundedAmount > 0.0 && !refundNoticeDismissed) {
        AlertDialog(
            onDismissRequest = {
                refundNoticeDismissed = true
                noticePrefs.edit().putBoolean(refundNoticeKey, true).apply()
            },
            title = { Text("Item unavailable") },
            text = { Text("$cancelledNames is not available. The amount has been refunded. Sorry for the inconvenience.") },
            confirmButton = {
                TextButton(onClick = {
                    refundNoticeDismissed = true
                    noticePrefs.edit().putBoolean(refundNoticeKey, true).apply()
                }) { Text("OK") }
            }
        )
    }
    if (order.serviceMode == "dine_in" && order.reservationStatus == "confirmed" && !reservationNoticeDismissed) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                reservationNoticeDismissed = true
                noticePrefs.edit().putBoolean(reservationNoticeKey, true).apply()
            },
            title = { Text("Reservation confirmed") },
            text = { Text("Your reservation for ${order.partySize} people is confirmed. Your table is reserved.") },
            confirmButton = {
                TextButton(onClick = {
                    reservationNoticeDismissed = true
                    noticePrefs.edit().putBoolean(reservationNoticeKey, true).apply()
                }) { Text("Great") }
            }
        )
    }
}

// Hotel, payment status, the food items ordered and the bill (like the restaurant's card).
// An item is ticked once the restaurant has prepared it.
@Composable
private fun OrderDetailsCard(order: Order) {
    val paid = order.paymentStatus == "paid"

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        order.hotelName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        when (order.paymentStatus) {
                            "partially_refunded" -> "Partially refunded"
                            "refunded" -> "Refunded"
                            else -> if (paid) "Payment done" else "Payment pending"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (paid) PaidGreen else UnpaidRed
                    )
                }
                Text(
                    money(order.total),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (paid) PaidGreen else UnpaidRed
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Text("Order details", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            if (order.serviceMode == "dine_in") {
                Text(
                    when (order.reservationStatus) {
                        "confirmed" -> "Reservation confirmed for ${order.partySize} people. Your table is reserved."
                        "cancelled" -> "The dine-in reservation was cancelled."
                        else -> "Dine in • table requested for ${order.partySize} people. Waiting for restaurant confirmation."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (order.reservationStatus == "confirmed") PaidGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            } else {
                Text("Pick up at the restaurant", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            order.items.forEach { item ->
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "${item.name} x${item.quantity}",
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (item.cancelled) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (item.cancelled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            money(item.price * item.quantity),
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = if (item.cancelled) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    if (item.cancelled) {
                        Text(
                            "Cancelled • ${item.cancelReason.ifBlank { "Unavailable" }}. Amount refunded. Sorry for the inconvenience.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            if (order.refundedAmount > 0.0) {
                BillRow("Refund", "−${money(order.refundedAmount)}")
            }
            BillRow("Total", money(order.subtotal))
            BillRow("GST (18%)", money(order.gst))
            BillRow("Final amount", money(order.total), bold = true)
        }
    }
}

@Composable
private fun BillRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium
    else MaterialTheme.typography.bodyMedium
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = style, fontWeight = weight, modifier = Modifier.weight(1f))
        Text(value, style = style, fontWeight = weight)
    }
}

// Yellow box: the water rises as the restaurant prepares the order, and drops keep falling.
// When the order is ready the water is full and the box turns green.
// While the restaurant has not answered, it counts down the 3 minutes.
@Composable
private fun OrderStatusBox(status: String, progress: Float, createdAt: Long) {
    val ready = status == OrderRepository.READY

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(status) {
        while (status == OrderRepository.REQUESTED) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    val secondsLeft =
        ((createdAt + OrderRepository.REQUEST_TIMEOUT_MS - nowMs) / 1000L).coerceAtLeast(0L)

    val text = when (status) {
        OrderRepository.REQUESTED ->
            "Waiting for the restaurant to accept your order  " +
                    "${secondsLeft / 60}:${(secondsLeft % 60).toString().padStart(2, '0')}"
        OrderRepository.READY -> "Your order is ready"
        OrderRepository.CANCELLED -> "Order cancelled • refund issued"
        else -> "Your order is getting ready"
    }
    val target = when {
        ready -> 1f
        status == OrderRepository.REQUESTED -> 0.06f
        else -> progress.coerceIn(0.1f, 1f)
    }
    val fill by animateFloatAsState(target, tween(900), label = "fill")
    val background by animateColorAsState(
        targetValue = if (ready) ReadyGreen else BarYellow,
        animationSpec = tween(700),
        label = "background"
    )

    val transition = rememberInfiniteTransition(label = "water")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "phase"
    )
    val drop by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "drop"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val level = h * (1f - fill)

            val water = Path().apply {
                moveTo(0f, h)
                lineTo(0f, level)
                var x = 0f
                while (x <= w) {
                    lineTo(x, level + sin(x / w * 2f * PI.toFloat() * 1.5f + phase) * 6f)
                    x += 8f
                }
                lineTo(w, h)
                close()
            }
            // A darker tint of the box colour, so the rising water is easy to see
            drawPath(water, Color.Black.copy(alpha = 0.16f))

            if (!ready) {
                listOf(0.2f, 0.5f, 0.8f).forEachIndexed { i, fraction ->
                    val t = (drop + i * 0.33f) % 1f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f * (1f - t)),
                        radius = 5f,
                        center = Offset(w * fraction, t * level.coerceAtLeast(12f))
                    )
                }
            }
        }
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

// A star drawn by hand: only an outline when empty, filled gold when chosen.
@Composable
private fun StarShape(filled: Boolean) {
    Canvas(modifier = Modifier.size(36.dp)) {
        val stroke = 3.dp.toPx()
        val outer = size.minDimension / 2f - stroke
        val inner = outer * 0.45f
        val cx = size.width / 2f
        val cy = size.height / 2f + outer * 0.06f

        val path = Path()
        for (i in 0 until 10) {
            val angle = -PI / 2 + i * PI / 5
            val r = if (i % 2 == 0) outer else inner
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        if (filled) {
            drawPath(path, StarGold)
        } else {
            drawPath(path, StarGold, style = Stroke(width = stroke, join = StrokeJoin.Round))
        }
    }
}

// Shown when the restaurant taps Delivered or End. The customer must rate before it closes.
@Composable
private fun RatingDialog(
    hotelName: String,
    onSubmit: (Int, String, (String?) -> Unit) -> Unit
) {
    var rating by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Rate $hotelName") },
        text = {
            Column {
                Text("How was your experience?", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row {
                    (1..5).forEach { star ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { rating = star }
                                .semantics { contentDescription = "$star star" },
                            contentAlignment = Alignment.Center
                        ) {
                            StarShape(filled = star <= rating)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { if (it.length <= 300) feedback = it },
                    label = { Text("Feedback (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    saving = true
                    onSubmit(rating, feedback) { err ->
                        saving = false
                        if (err != null) error = err
                    }
                },
                enabled = rating > 0 && !saving
            ) { Text("Submit") }
        }
    )
}

// No order yet: the same page, with the customer's own live location and empty cards.
@Composable
private fun EmptyOrderContent(locationGranted: Boolean, onRequestLocation: () -> Unit) {
    val location by rememberLiveLocation(enabled = locationGranted)
    val userPoint = location?.let { LatLng(it.latitude, it.longitude) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = BarYellow,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Way to your Hotel",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
        ) {
            TrackingMap(
                user = userPoint,
                hotel = null,
                route = emptyList(),
                estimated = false,
                modifier = Modifier.fillMaxSize()
            )

            if (!locationGranted) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Allow location to see where you are",
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = onRequestLocation) { Text("Allow") }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(BarYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Food hasn't been ordered yet!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No payment records",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
