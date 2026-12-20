package com.dinenest.user.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

// Title bar shared by the restroom manager's Booking, Payment and Profile tabs.
// Same look as RestaurantHeader so both manager apps feel the same.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityHeader() {
    TopAppBar(title = { Text("DineNest Restroom", fontWeight = FontWeight.Bold) })
}
