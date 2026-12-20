package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.ManagerInfo

private enum class ManagerPage { HOME, SETTINGS, RESTROOM_SETTINGS, MENU, FEEDBACK }

// The manager's Profile tab: simple, with rows that open the restaurant controls.
@Composable
fun RestaurantProfileScreen(info: ManagerInfo, onLogout: () -> Unit) {
    var page by remember { mutableStateOf(ManagerPage.HOME) }
    BackHandler(enabled = page != ManagerPage.HOME) { page = ManagerPage.HOME }

    when (page) {
        ManagerPage.HOME -> ProfileHome(
            info = info,
            onSettings = { page = ManagerPage.SETTINGS },
            onRestroomSettings = { page = ManagerPage.RESTROOM_SETTINGS },
            onMenu = { page = ManagerPage.MENU },
            onFeedback = { page = ManagerPage.FEEDBACK },
            onLogout = onLogout
        )
        ManagerPage.SETTINGS -> RestaurantSettingsScreen(info) { page = ManagerPage.HOME }
        ManagerPage.RESTROOM_SETTINGS -> FacilityManagerSettingsScreen(info) { page = ManagerPage.HOME }
        ManagerPage.MENU -> RestaurantMenuScreen(info) { page = ManagerPage.HOME }
        ManagerPage.FEEDBACK -> RestaurantFeedbackScreen(info) { page = ManagerPage.HOME }
    }
}

@Composable
private fun ProfileHome(
    info: ManagerInfo,
    onSettings: () -> Unit,
    onRestroomSettings: () -> Unit,
    onMenu: () -> Unit,
    onFeedback: () -> Unit,
    onLogout: () -> Unit
) {
    Scaffold(topBar = { RestaurantHeader() }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Who is signed in
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            info.hotelName.trim().take(1).uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            info.hotelName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(info.email, style = MaterialTheme.typography.bodyMedium)
                        Text("Restaurant manager", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Restaurant controls, grouped in one card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                ProfileRow(Icons.Filled.Settings, "Restaurant settings", "Open status, food served and photo", onSettings)
                HorizontalDivider()
                ProfileRow(Icons.Filled.Home, "Restroom settings", "Room inventory, amenities, prices and photo", onRestroomSettings)
                HorizontalDivider()
                ProfileRow(Icons.Filled.List, "Food menu", "Items, prices and availability", onMenu)
                HorizontalDivider()
                ProfileRow(Icons.Filled.Star, "Feedback", "Ratings and comments from customers", onFeedback)
            }

            OutlinedButton(
                onClick = onLogout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Log out")
            }
        }
    }
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
