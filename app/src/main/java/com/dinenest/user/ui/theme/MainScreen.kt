package com.dinenest.user.ui.theme

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.dinenest.user.data.hasLocationPermission
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.FoodCourt
import com.dinenest.user.model.Facility

// initialTab: 0 = Home, 1 = Orders, 2 = Rest & EV, 3 = Profile
@Composable
fun MainScreen(
    onMallClick: (FoodMall) -> Unit,
    onFoodCourtClick: (FoodCourt) -> Unit,
    showingFoodCourts: Boolean,
    onShowingFoodCourtsChange: (Boolean) -> Unit,
    hotelToBook: FoodMall?,
    onHotelBookingOpened: () -> Unit,
    onSavedMallClick: (FoodMall) -> Unit = onMallClick,
    onLogout: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    initialTab: Int = 0
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(initialTab) }
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    var savedFacilityToBook by remember { mutableStateOf<Facility?>(null) }
    var savedHotelFacilityToBook by remember { mutableStateOf(false) }

    val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { locationGranted = hasLocationPermission(context) }

    // Ask for the live location as soon as the customer's main screen opens
    LaunchedEffect(Unit) {
        if (!locationGranted) permissionLauncher.launch(permissions)
    }

    val titles = listOf("Home", "Orders", "Rest & EV", "Profile")
    val icons = listOf(
        Icons.Filled.Home,
        Icons.Filled.List,
        Icons.Filled.Place,
        Icons.Filled.Person
    )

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
        Box(modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            when (tab) {
                0 -> HomeScreen(
                    onMallClick = onMallClick,
                    onFoodCourtClick = onFoodCourtClick,
                    showingFoodCourts = showingFoodCourts,
                    onShowingFoodCourtsChange = onShowingFoodCourtsChange
                )
                1 -> OrdersScreen(
                    locationGranted = locationGranted,
                    onRequestLocation = { permissionLauncher.launch(permissions) }
                )
                2 -> FacilitiesScreen(
                    locationGranted = locationGranted,
                    onRequestLocation = { permissionLauncher.launch(permissions) },
                    hotelToBook = hotelToBook,
                    onHotelBookingOpened = onHotelBookingOpened,
                    facilityToBook = savedFacilityToBook,
                    hotelFacilityToBook = savedHotelFacilityToBook,
                    onFacilityBookingOpened = { savedFacilityToBook = null }
                )
                else -> ProfileScreen(
                    darkMode = darkMode,
                    onDarkModeChange = onDarkModeChange,
                    onLogout = onLogout,
                    onSavedMallClick = onSavedMallClick,
                    onSavedFacilityClick = { facility, isHotel ->
                        savedFacilityToBook = facility
                        savedHotelFacilityToBook = isHotel
                        tab = 2
                    }
                )
            }
        }
    }
}
