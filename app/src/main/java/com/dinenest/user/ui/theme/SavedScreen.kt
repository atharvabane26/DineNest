package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.SavedRepository
import com.dinenest.user.data.toRestroomFacility
import com.dinenest.user.model.Facility
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.SavedItem
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun rememberSavedIds(): Set<String> {
    var ids by remember { mutableStateOf<Set<String>>(emptySet()) }
    DisposableEffect(Unit) {
        val registration = SavedRepository.listen { list -> ids = list.map { it.id }.toSet() }
        onDispose { registration?.remove() }
    }
    return ids
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    onBack: () -> Unit,
    onMallClick: (FoodMall) -> Unit,
    onFacilityClick: (Facility, Boolean) -> Unit
) {
    var saved by remember { mutableStateOf<List<SavedItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val registration = SavedRepository.listen { list ->
            saved = list
            loading = false
        }
        if (registration == null) loading = false
        onDispose { registration?.remove() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                saved.isEmpty() -> Text(
                    "Nothing saved yet.\nTap the heart on a restaurant or restroom.",
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(saved, key = { "saved_${it.id}" }) { item ->
                        SavedCard(item, onMallClick, onFacilityClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCard(
    item: SavedItem,
    onMallClick: (FoodMall) -> Unit,
    onFacilityClick: (Facility, Boolean) -> Unit
) {
    var mall by remember(item.id, item.type) { mutableStateOf<FoodMall?>(null) }
    var facility by remember(item.id, item.type) { mutableStateOf<Facility?>(null) }
    var loading by remember(item.id, item.type) { mutableStateOf(true) }

    DisposableEffect(item.id, item.type) {
        val db = FirebaseFirestore.getInstance()
        val isHotelRestroom = item.type == "hotel_restroom"
        val collection = if (item.type == "mall" || isHotelRestroom) "foodMalls" else "facilities"
        val registration = db.collection(collection).document(item.id)
            .addSnapshotListener { snapshot, _ ->
                loading = false
                if (isHotelRestroom || item.type == "mall") {
                    mall = snapshot?.toObject(FoodMall::class.java)
                } else {
                    facility = snapshot?.toObject(Facility::class.java)
                }
            }
        onDispose { registration.remove() }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            mall != null && item.type == "hotel_restroom" -> HotelStopCard(
                mall = mall!!,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { onFacilityClick(mall!!.toRestroomFacility(), true) }
            )
            mall != null -> MallCard(
                mall = mall!!,
                onClick = { onMallClick(mall!!) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            facility != null -> FacilityStopCard(
                item = facility!!,
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = { onFacilityClick(facility!!, false) }
            )
            loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(16.dp)
            )
            else -> Text(
                "${item.name} is no longer available",
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(
            onClick = { SavedRepository.unsave(item.id) },
            modifier = Modifier.align(Alignment.End).padding(end = 16.dp)
        ) { Text("Remove from saved") }
    }
}
