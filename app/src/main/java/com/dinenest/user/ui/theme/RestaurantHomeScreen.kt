package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.dinenest.user.data.ManagerInfo

// The restaurant manager's app: Orders, Payment and Profile tabs.
@Composable
fun RestaurantHomeScreen(info: ManagerInfo, onLogout: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val titles = listOf("Orders", "Payment", "Profile")
    val icons = listOf(Icons.Filled.List, Icons.Filled.DateRange, Icons.Filled.Person)

    Scaffold(
        bottomBar = {
            NavigationBar {
                titles.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icons[index], contentDescription = title) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        val bottom = PaddingValues(bottom = padding.calculateBottomPadding())
        Box(modifier = Modifier.padding(bottom).consumeWindowInsets(bottom)) {
            when (tab) {
                0 -> RestaurantOrdersScreen(info)
                1 -> RestaurantPaymentScreen(info)
                else -> RestaurantProfileScreen(info, onLogout)
            }
        }
    }
}