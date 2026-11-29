package com.dinenest.user.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
fun MallDetailsScreen(mall: FoodMall, onBack: () -> Unit, onPaid: () -> Unit) {
    val savedIds = rememberSavedIds()
    val saved = mall.id in savedIds

    var items by remember { mutableStateOf<List<MenuItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    // item id -> quantity. Only items with at least 1 are kept.
    val cart = remember { mutableStateMapOf<String, Int>() }

    // null = nothing chosen yet (Veg opens by default), "" = all closed
    var openSection by remember { mutableStateOf<String?>(null) }
    var showCart by remember { mutableStateOf(false) }
    var showPayment by remember { mutableStateOf(false) }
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
        val registration = FirebaseFirestore.getInstance()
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
        onDispose { registration.remove() }
    }

    val menu = items.filter { it.available }
    val vegItems = menu.filter { it.type == "veg" }.sortedBy { it.name.lowercase() }
    val nonVegItems = menu.filter { it.type == "nonveg" }.sortedBy { it.name.lowercase() }
    val defaultSection = if (vegItems.isNotEmpty()) "veg" else "nonveg"
    val activeSection = openSection ?: defaultSection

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
                Text(
                    "Order your food",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = headingColor
                )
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
                    if (vegItems.isNotEmpty()) {
                        item {
                            MenuSectionCard(
                                title = "Veg",
                                markColor = VegColor,
                                list = vegItems,
                                expanded = activeSection == "veg",
                                onToggle = {
                                    openSection = if (activeSection == "veg") "" else "veg"
                                },
                                quantityOf = ::quantityOf,
                                onPlus = ::add,
                                onMinus = ::remove
                            )
                        }
                    }
                    if (nonVegItems.isNotEmpty()) {
                        item {
                            MenuSectionCard(
                                title = "Non-veg",
                                markColor = NonVegColor,
                                list = nonVegItems,
                                expanded = activeSection == "nonveg",
                                onToggle = {
                                    openSection = if (activeSection == "nonveg") "" else "nonveg"
                                },
                                quantityOf = ::quantityOf,
                                onPlus = ::add,
                                onMinus = ::remove
                            )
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
                    showPayment = true
                }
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
                    total = total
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
private fun DetailsHeader(
    name: String,
    address: String,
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

// One dropdown section (Veg or Non-veg). Tapping the header opens or closes it.
@Composable
private fun MenuSectionCard(
    title: String,
    markColor: Color,
    list: List<MenuItem>,
    expanded: Boolean,
    onToggle: () -> Unit,
    quantityOf: (String) -> Int,
    onPlus: (MenuItem) -> Unit,
    onMinus: (MenuItem) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FoodTypeMark(markColor)
                Spacer(Modifier.width(10.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${list.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    list.forEach { item ->
                        HorizontalDivider()
                        FoodRow(
                            item = item,
                            quantity = quantityOf(item.id),
                            onPlus = { onPlus(item) },
                            onMinus = { onMinus(item) }
                        )
                    }
                }
            }
        }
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