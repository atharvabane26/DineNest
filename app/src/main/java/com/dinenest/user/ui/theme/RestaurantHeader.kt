package com.dinenest.user.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

// Title bar shared by the manager's Orders, Payment and Profile tabs.
// Use it as a Scaffold topBar so the page content starts below it.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantHeader() {
    TopAppBar(title = { Text("DineNest Restaurant", fontWeight = FontWeight.Bold) })
}
