package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.RestaurantRepository
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.MenuItem

private fun menuPrice(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

// The manager's food menu: add, edit, delete, and switch an item unavailable when the
// raw material is finished (customers do not see unavailable items).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantMenuScreen(info: ManagerInfo, onBack: () -> Unit) {
    var hotel by remember { mutableStateOf<FoodMall?>(null) }
    var items by remember { mutableStateOf<List<MenuItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var actionError by remember { mutableStateOf("") }

    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MenuItem?>(null) }
    var deleting by remember { mutableStateOf<MenuItem?>(null) }

    DisposableEffect(info.hotelId) {
        val hotelReg = RestaurantRepository.listenHotel(info.hotelId) { hotel = it }
        val menuReg = RestaurantRepository.listenMenu(info.hotelId) { list, err ->
            loading = false
            if (err != null) {
                error = err
            } else {
                error = ""
                items = list ?: emptyList()
            }
        }
        onDispose {
            hotelReg.remove()
            menuReg.remove()
        }
    }

    // Sections follow what the restaurant serves (Restaurant settings)
    val serveVeg = hotel?.servesVeg == true
    val serveNonVeg = hotel?.servesNonVeg == true
    val neither = !serveVeg && !serveNonVeg
    val vegAllowed = serveVeg || neither
    val nonVegAllowed = serveNonVeg || neither

    val vegItems = items.filter { it.type == "veg" }.sortedBy { it.name.lowercase() }
    val nonVegItems = items.filter { it.type == "nonveg" }.sortedBy { it.name.lowercase() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Food menu") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Button(
                    onClick = {
                        editing = null
                        showForm = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Add food item") }
            }
            if (loading) item { CircularProgressIndicator() }
            if (error.isNotEmpty()) {
                item { Text(error, color = MaterialTheme.colorScheme.error) }
            }
            if (actionError.isNotEmpty()) {
                item { Text(actionError, color = MaterialTheme.colorScheme.error) }
            }

            if (vegAllowed || vegItems.isNotEmpty()) {
                item { SectionHeader("Veg", vegItems.size) }
                if (vegItems.isEmpty()) item { Text("No items yet.") }
                items(vegItems, key = { it.id }) { item ->
                    MenuRow(
                        item = item,
                        onToggle = { on ->
                            RestaurantRepository.setAvailable(info.hotelId, item.id, on) {
                                actionError = it ?: ""
                            }
                        },
                        onEdit = {
                            editing = item
                            showForm = true
                        },
                        onDelete = { deleting = item }
                    )
                }
            }
            if (nonVegAllowed || nonVegItems.isNotEmpty()) {
                item { SectionHeader("Non-veg", nonVegItems.size) }
                if (nonVegItems.isEmpty()) item { Text("No items yet.") }
                items(nonVegItems, key = { it.id }) { item ->
                    MenuRow(
                        item = item,
                        onToggle = { on ->
                            RestaurantRepository.setAvailable(info.hotelId, item.id, on) {
                                actionError = it ?: ""
                            }
                        },
                        onEdit = {
                            editing = item
                            showForm = true
                        },
                        onDelete = { deleting = item }
                    )
                }
            }
        }
    }

    if (showForm) {
        MenuItemDialog(
            hotelId = info.hotelId,
            initial = editing,
            vegAllowed = vegAllowed,
            nonVegAllowed = nonVegAllowed,
            onDismiss = {
                showForm = false
                editing = null
            }
        )
    }

    val toDelete = deleting
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete food item?") },
            text = { Text("\"${toDelete.name}\" will be removed from the menu.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    RestaurantRepository.deleteMenuItem(info.hotelId, toDelete.id) {
                        actionError = it ?: ""
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text(
        "$title ($count)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun MenuRow(
    item: MenuItem,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "₹${menuPrice(item.price)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = item.available, onCheckedChange = onToggle)
                Text(
                    if (item.available) "Available" else "Unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.available) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun MenuItemDialog(
    hotelId: String,
    initial: MenuItem?,
    vegAllowed: Boolean,
    nonVegAllowed: Boolean,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var priceText by remember {
        mutableStateOf(if (initial != null) menuPrice(initial.price) else "")
    }
    var type by remember {
        mutableStateOf(initial?.type ?: if (vegAllowed) "veg" else "nonveg")
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val editing = initial != null

    fun save() {
        val price = priceText.trim().toDoubleOrNull()
        if (name.trim().length < 2) {
            error = "Enter the food item name."
        } else if (price == null || price <= 0.0) {
            error = "Enter a price in rupees."
        } else {
            error = ""
            saving = true
            RestaurantRepository.saveMenuItem(
                hotelId = hotelId,
                itemId = initial?.id,
                name = name,
                price = price,
                type = type,
                available = initial?.available ?: true
            ) { err ->
                saving = false
                if (err == null) onDismiss() else error = err
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (editing) "Edit food item" else "Add food item") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Food item name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price in ₹") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (vegAllowed && nonVegAllowed) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == "veg",
                            onClick = { type = "veg" },
                            label = { Text("Veg") }
                        )
                        FilterChip(
                            selected = type == "nonveg",
                            onClick = { type = "nonveg" },
                            label = { Text("Non-veg") }
                        )
                    }
                }
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { save() }, enabled = !saving) {
                if (saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (editing) "Save" else "Add")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        }
    )
}