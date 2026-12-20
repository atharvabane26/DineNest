package com.dinenest.user.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dinenest.user.data.SavedRepository
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.MenuItem
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import java.util.Locale

private val VegColor = Color(0xFF16A34A)
private val NonVegColor = Color(0xFFB3261E)
private val CartYellow = Color(0xFFCC8A00)
private val PayGreen = Color(0xFF16A34A)
private val CountRed = Color(0xFFDC2626)

private const val GST_RATE = 0.18
private const val MAX_QUANTITY = 20

private fun rupees(d: Double): String =
    if (d % 1.0 == 0.0) "₹${d.toLong()}" else "₹" + String.format(Locale.US, "%.2f", d)

// The hotel's page opened from Home: food menu (Veg / Non-veg), the cart and the payment.
// Room details and room booking live in the Rest & EV tab (Hotel + Room).
// onPaid is called after the payment dialog succeeds (the app then opens the Orders tab).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MallDetailsScreen(
    mall: FoodMall,
    onBack: () -> Unit,
    onPaid: () -> Unit,
    onBookRoom: () -> Unit
) {
    val savedIds = rememberSavedIds()
    val saved = mall.id in savedIds
    var liveMall by remember(mall.id) { mutableStateOf(mall) }

    var items by remember { mutableStateOf<List<MenuItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    // item id -> quantity. Only items with at least 1 are kept.
    val cart = remember { mutableStateMapOf<String, Int>() }

    // "veg" (default) or "nonveg" = show only that type, null = nothing selected -> show all.
    // Only used when the hotel has both types; tap the selected button again to clear it.
    var typeFilter by remember { mutableStateOf<String?>("veg") }
    var showCart by remember { mutableStateOf(false) }
    var showPayment by remember { mutableStateOf(false) }
    var showServiceMode by remember { mutableStateOf(false) }
    var serviceMode by remember { mutableStateOf("pickup") }
    var partySize by remember { mutableIntStateOf(0) }
    var orderError by remember { mutableStateOf("") }

    // The customer can have only one order in progress at a time
    var activeHotel by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        val registration = if (uid != null) {
            com.dinenest.user.data.OrderRepository.listenForUser(uid) { list, _ ->
                activeHotel = list
                    ?.firstOrNull { com.dinenest.user.data.OrderRepository.isBlocking(it) }
                    ?.hotelName
            }
        } else null
        onDispose { registration?.remove() }
    }

    DisposableEffect(mall.id) {
        val db = FirebaseFirestore.getInstance()
        val mallRegistration = db.collection("foodMalls").document(mall.id)
            .addSnapshotListener { snapshot, _ ->
                snapshot?.toObject(FoodMall::class.java)?.let { liveMall = it }
            }
        val menuRegistration = db
            .collection("foodMalls").document(mall.id).collection("menu")
            .addSnapshotListener { snapshot, e ->
                loading = false
                if (e != null) {
                    error = e.message ?: "Could not load the menu."
                    return@addSnapshotListener
                }
                error = ""
                items = snapshot?.toObjects(MenuItem::class.java) ?: emptyList()
            }
        onDispose {
            mallRegistration.remove()
            menuRegistration.remove()
        }
    }

    val menu = items.filter { it.available }
    val vegItems = menu.filter { it.type == "veg" }.sortedBy { it.name.lowercase() }
    val nonVegItems = menu.filter { it.type == "nonveg" }.sortedBy { it.name.lowercase() }
    // Buttons only appear when the hotel actually has both veg and non-veg items.
    val hasBoth = vegItems.isNotEmpty() && nonVegItems.isNotEmpty()
    val shownItems = when {
        !hasBoth -> vegItems + nonVegItems
        typeFilter == "veg" -> vegItems
        typeFilter == "nonveg" -> nonVegItems
        else -> vegItems + nonVegItems
    }

    fun quantityOf(id: String): Int = cart[id] ?: 0

    fun add(item: MenuItem) {
        val current = quantityOf(item.id)
        if (current < MAX_QUANTITY) cart[item.id] = current + 1
    }

    fun remove(item: MenuItem) {
        val next = quantityOf(item.id) - 1
        if (next <= 0) cart.remove(item.id) else cart[item.id] = next
    }

    val lines = menu.filter { quantityOf(it.id) > 0 }
    val itemCount = lines.sumOf { quantityOf(it.id) }
    val subtotal = lines.sumOf { it.price * quantityOf(it.id) }
    val gst = Math.round(subtotal * GST_RATE * 100) / 100.0
    val total = Math.round((subtotal + gst) * 100) / 100.0

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val headingColor = if (isDark) Color(0xFFFFC83D) else Color(0xFFD08A00)

    Scaffold(
        topBar = {
            DetailsHeader(
                name = mall.name,
                address = mall.address,
                rating = liveMall.shownRating(),
                saved = saved,
                onBack = onBack,
                onToggleSave = {
                    if (saved) {
                        SavedRepository.unsave(mall.id)
                    } else {
                        SavedRepository.save(mall.id, "mall", mall.name, mall.address)
                    }
                }
            )
        },
        bottomBar = {
            CartBar(count = itemCount, subtotal = subtotal, onOpen = { showCart = true })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Order your food",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = headingColor,
                        modifier = Modifier.weight(1f)
                    )
                    if (mall.hasRestRooms) {
                        Button(
                            onClick = onBookRoom,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CartYellow,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) { Text("Book Room", fontWeight = FontWeight.Bold) }
                    }
                }
            }

            when {
                loading -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                }
                error.isNotEmpty() -> item { Text(error) }
                vegItems.isEmpty() && nonVegItems.isEmpty() -> item {
                    Text("The menu for this hotel has not been added yet.")
                }
                else -> {
                    if (hasBoth) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = typeFilter == "veg",
                                    onClick = {
                                        typeFilter = if (typeFilter == "veg") null else "veg"
                                    },
                                    label = { Text("Veg") },
                                    leadingIcon = { FoodTypeMark(VegColor) }
                                )
                                FilterChip(
                                    selected = typeFilter == "nonveg",
                                    onClick = {
                                        typeFilter = if (typeFilter == "nonveg") null else "nonveg"
                                    },
                                    label = { Text("Non-veg") },
                                    leadingIcon = { FoodTypeMark(NonVegColor) }
                                )
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                shownItems.forEachIndexed { index, item ->
                                    if (index > 0) HorizontalDivider()
                                    FoodRow(
                                        item = item,
                                        quantity = quantityOf(item.id),
                                        onPlus = { add(item) },
                                        onMinus = { remove(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCart) {
        CartSheet(
            lines = lines,
            quantityOf = ::quantityOf,
            subtotal = subtotal,
            gst = gst,
            total = total,
            onDismiss = { showCart = false },
            onPay = {
                val busyAt = activeHotel
                if (busyAt != null) {
                    orderError = "You already have an order in progress at $busyAt. " +
                            "You can order again once it is finished."
                } else {
                    showServiceMode = true
                }
            }
        )
    }

    if (showServiceMode) {
        ServiceModeDialog(
            onCancel = { showServiceMode = false },
            onContinue = { mode, people ->
                serviceMode = mode
                partySize = people
                showServiceMode = false
                showPayment = true
            }
        )
    }

    if (showPayment) {
        PaymentDialog(
            amount = rupees(total),
            onCancel = { showPayment = false },
            onSuccess = {
                showPayment = false
                com.dinenest.user.data.OrderRepository.placeOrder(
                    mall = mall,
                    lines = lines.map { it to quantityOf(it.id) },
                    subtotal = subtotal,
                    gst = gst,
                    total = total,
                    serviceMode = serviceMode,
                    partySize = partySize
                ) { err ->
                    if (err == null) {
                        showCart = false
                        onPaid()
                    } else {
                        orderError = err
                    }
                }
            }
        )
    }

    if (orderError.isNotEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { orderError = "" },
            title = { Text("Order not placed") },
            text = { Text(orderError) },
            confirmButton = {
                TextButton(onClick = { orderError = "" }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun ServiceModeDialog(onCancel: () -> Unit, onContinue: (String, Int) -> Unit) {
    var mode by remember { mutableStateOf("pickup") }
    var peopleCount by remember { mutableIntStateOf(2) }
    val accent = Color(0xFF2F91FF)
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.96f).widthIn(max = 560.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("How are you getting your order?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("You can change this later.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ServiceModeCard(Modifier.weight(1f), "Pick up", "Ready in about 15 min", "pickup", mode == "pickup", accent) { mode = "pickup" }
                            ServiceModeCard(Modifier.weight(1f), "Dine in", "Eat at the restaurant", "dine_in", mode == "dine_in", accent) { mode = "dine_in" }
                        }
                        if (mode == "dine_in") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("How many people?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("Reserve a table for up to 10", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { if (peopleCount > 1) peopleCount-- }) {
                                        Text("−", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(peopleCount.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 24.dp), textAlign = TextAlign.Center)
                                    IconButton(onClick = { if (peopleCount < 10) peopleCount++ }) {
                                        Text("+", style = MaterialTheme.typography.titleLarge, color = if (peopleCount < 10) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Back to cart", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            onContinue(mode, if (mode == "dine_in") peopleCount else 0)
                        },
                        shape = RoundedCornerShape(50)
                    ) { Text("Continue", modifier = Modifier.padding(horizontal = 14.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ServiceModeCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    mode: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val outline = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
    val background = if (selected) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
    Column(
        modifier = modifier.heightIn(min = 112.dp).clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(if (selected) 2.dp else 1.dp, outline, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ServiceModeIcon(mode, if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (selected) Surface(shape = CircleShape, color = accent, modifier = Modifier.size(22.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("✓", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ServiceModeIcon(mode: String, color: Color) {
    Canvas(Modifier.size(26.dp)) {
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        if (mode == "pickup") {
            drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(size.width * .2f, size.height * .35f), size = androidx.compose.ui.geometry.Size(size.width * .6f, size.height * .56f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()), style = stroke)
            drawArc(color, 180f, 180f, false, topLeft = androidx.compose.ui.geometry.Offset(size.width * .34f, size.height * .08f), size = androidx.compose.ui.geometry.Size(size.width * .32f, size.height * .52f), style = stroke)
        } else {
            drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(size.width * .24f, size.height * .08f), size = androidx.compose.ui.geometry.Size(size.width * .52f, size.height * .46f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = stroke)
            drawLine(color, androidx.compose.ui.geometry.Offset(size.width * .16f, size.height * .62f), androidx.compose.ui.geometry.Offset(size.width * .84f, size.height * .62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, androidx.compose.ui.geometry.Offset(size.width * .28f, size.height * .62f), androidx.compose.ui.geometry.Offset(size.width * .22f, size.height * .9f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * .62f), androidx.compose.ui.geometry.Offset(size.width * .78f, size.height * .9f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun DetailsHeader(
    name: String,
    address: String,
    rating: Double,
    saved: Boolean,
    onBack: () -> Unit,
    onToggleSave: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Rating : ${String.format(Locale.US, "%.1f", rating)} ★",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (saved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (saved) "Remove from saved" else "Save hotel",
                        tint = if (saved) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun FoodTypeMark(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
    }
}

// Name and price on the first line, the  + 0 -  stepper below it on the right.
// The price turns green once the item is in the cart.
@Composable
private fun FoodRow(item: MenuItem, quantity: Int, onPlus: () -> Unit, onMinus: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val priceGreen = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FoodTypeMark(if (item.type == "nonveg") NonVegColor else VegColor)
            Spacer(Modifier.width(10.dp))
            Text(
                item.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                rupees(item.price),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (quantity > 0) priceGreen else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            QuantityStepper(quantity = quantity, onPlus = onPlus, onMinus = onMinus)
        }
    }
}

// + 0 -  The number cell turns red (with white text) when the quantity is above 0.
@Composable
private fun QuantityStepper(quantity: Int, onPlus: () -> Unit, onMinus: () -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, line, RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperCell("+", enabled = true, onClick = onPlus)
        Box(Modifier.width(1.dp).height(36.dp).background(line))
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(36.dp)
                .background(if (quantity > 0) CountRed else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                quantity.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (quantity > 0) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
        Box(Modifier.width(1.dp).height(36.dp).background(line))
        StepperCell("-", enabled = quantity > 0, onClick = onMinus)
    }
}

@Composable
private fun StepperCell(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 36.dp)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) color else color.copy(alpha = 0.3f)
        )
    }
}

// The yellow bar at the bottom. It is tall on purpose, so a swipe up starts well above
// the phone's own home gesture area. Tap it, or swipe it up, to open the cart.
@Composable
private fun CartBar(count: Int, subtotal: Double, onOpen: () -> Unit) {
    Surface(
        color = CartYellow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    if (dragAmount < -8f) {
                        change.consume()
                        onOpen()
                    }
                }
            }
            .clickable { onOpen() }
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 24.dp, top = 14.dp, end = 24.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(5.dp)
                    .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Your Cart",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (count > 0) "$count item(s) • ${rupees(subtotal)}" else "No items yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Swipe up to see your bill",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

// The cart that slides up: yellow, with only the items, their prices, the bill and the
// green Pay button. Quantities are changed on the menu itself.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartSheet(
    lines: List<MenuItem>,
    quantityOf: (String) -> Int,
    subtotal: Double,
    gst: Double,
    total: Double,
    onDismiss: () -> Unit,
    onPay: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CartYellow,
        contentColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.7f)) }
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text(
                "Your Cart",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(12.dp))

            if (lines.isEmpty()) {
                Text(
                    "Your cart is empty. Close this and add food items from the menu.",
                    color = Color.White
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    lines.forEach { item ->
                        val quantity = quantityOf(item.id)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${item.name}  x $quantity",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                rupees(item.price * quantity),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.35f))
                    }
                }

                Spacer(Modifier.height(12.dp))
                SummaryRow("Total", rupees(subtotal))
                SummaryRow("GST (18%)", rupees(gst))
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                SummaryRow("Final amount", rupees(total), bold = true)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onPay,
                enabled = lines.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PayGreen,
                    contentColor = Color.White,
                    disabledContainerColor = PayGreen.copy(alpha = 0.4f),
                    disabledContentColor = Color.White.copy(alpha = 0.8f)
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    "Pay ${rupees(total)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    val style = if (bold) MaterialTheme.typography.titleMedium
    else MaterialTheme.typography.bodyLarge
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            style = style,
            fontWeight = weight,
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = style, fontWeight = weight, color = Color.White)
    }
}

// A pretend third-party payment app ("Fast Bay"). No real payment happens here:
// it shows the amount, waits a moment after Pay is tapped, then reports success.
@Composable
private fun PaymentDialog(amount: String, onCancel: () -> Unit, onSuccess: () -> Unit) {
    var processing by remember { mutableStateOf(false) }

    LaunchedEffect(processing) {
        if (processing) {
            delay(1500)
            onSuccess()
        }
    }

    Dialog(
        onDismissRequest = { if (!processing) onCancel() },
        properties = DialogProperties(
            dismissOnBackPress = !processing,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Third-party payment app",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Fast Bay",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Test mode: no real money is charged",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                HorizontalDivider()
                Spacer(Modifier.height(20.dp))
                Text(
                    "Amount to pay",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    amount,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF0B3),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Once the payment is done, the order will not get cancelled.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF7A5200),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { processing = true },
                    enabled = !processing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PayGreen,
                        contentColor = Color.White,
                        disabledContainerColor = PayGreen.copy(alpha = 0.6f),
                        disabledContentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (processing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            "Pay $amount",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (!processing) {
                    TextButton(onClick = onCancel) { Text("Cancel") }
                }
            }
        }
    }
}
