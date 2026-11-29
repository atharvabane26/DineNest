package com.dinenest.user.ui.theme

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.ImageUtils
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.RestaurantRepository
import com.dinenest.user.model.FoodMall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun priceString(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

// The manager's restaurant settings: open / closed, food served, photo and rest rooms.
// Changes are saved straight away and the user app updates live.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantSettingsScreen(info: ManagerInfo, onBack: () -> Unit) {
    var hotel by remember { mutableStateOf<FoodMall?>(null) }

    DisposableEffect(info.hotelId) {
        val registration = RestaurantRepository.listenHotel(info.hotelId) { hotel = it }
        onDispose { registration.remove() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Restaurant settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        val current = hotel
        if (current == null) {
            Box(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        } else {
            SettingsContent(info.hotelId, current, Modifier.padding(padding))
        }
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun SettingsContent(hotelId: String, hotel: FoodMall, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var roomsOn by remember { mutableStateOf(hotel.hasRestRooms) }
    var priceText by remember {
        mutableStateOf(if (hotel.roomPrice > 0.0) priceString(hotel.roomPrice) else "")
    }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var photoBusy by remember { mutableStateOf(false) }

    fun report(err: String?, okText: String = "") {
        isError = err != null
        message = err ?: okText
    }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoBusy = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.encodeFromUri(context, uri)
                }
                if (encoded == null) {
                    photoBusy = false
                    report("Could not read that photo. Try another one.")
                } else {
                    RestaurantRepository.updateHotel(hotelId, mapOf("imageBase64" to encoded)) {
                        photoBusy = false
                        report(it, "Photo updated.")
                    }
                }
            }
        }
    }

    val preview = remember(hotel.imageBase64) { ImageUtils.decode(hotel.imageBase64) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SectionTitle("Status")
        SettingRow("Open now", hotel.isOpen) { open ->
            RestaurantRepository.updateHotel(hotelId, mapOf("isOpen" to open)) { report(it) }
        }

        SectionTitle("Food served")
        SettingRow("Veg", hotel.servesVeg) { on ->
            if (!on && !hotel.servesNonVeg) {
                report("Keep at least one of Veg or Non-veg on.")
            } else {
                RestaurantRepository.updateHotel(hotelId, mapOf("servesVeg" to on)) { report(it) }
            }
        }
        SettingRow("Non-veg", hotel.servesNonVeg) { on ->
            if (!on && !hotel.servesVeg) {
                report("Keep at least one of Veg or Non-veg on.")
            } else {
                RestaurantRepository.updateHotel(hotelId, mapOf("servesNonVeg" to on)) { report(it) }
            }
        }

        SectionTitle("Food photo")
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = "Food photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        } else {
            Text(
                "No photo yet. Customers see the first letter of your name instead.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    pickPhoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !photoBusy,
                modifier = Modifier.weight(1f)
            ) {
                if (photoBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (preview != null) "Change photo" else "Choose photo")
                }
            }
            if (preview != null) {
                OutlinedButton(
                    onClick = {
                        RestaurantRepository.removePhoto(hotelId) { report(it, "Photo removed.") }
                    },
                    enabled = !photoBusy
                ) { Text("Remove") }
            }
        }

        SectionTitle("Rest rooms")
        SettingRow("Rest rooms available", roomsOn) { roomsOn = it }
        if (roomsOn) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Price in ₹ (${RestaurantRepository.ROOM_PRICE_UNIT})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Same for every room: ${RestaurantRepository.ROOM_DETAILS}, sleeps up to " +
                        "${RestaurantRepository.ROOM_CAPACITY} persons.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val price = priceText.trim().toDoubleOrNull()
                if (roomsOn && (price == null || price <= 0.0)) {
                    report("Enter the rest room price in rupees.")
                } else {
                    RestaurantRepository.saveRooms(hotelId, roomsOn, price ?: 0.0) {
                        report(it, "Rest room settings saved.")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save rest room settings") }

        if (message.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                message,
                color = if (isError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}