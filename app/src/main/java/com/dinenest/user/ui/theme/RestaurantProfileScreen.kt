package com.dinenest.user.ui.theme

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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.style.TextAlign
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                info.hotelName.trim().take(1).uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            info.hotelName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Text(info.email, style = MaterialTheme.typography.bodyMedium)
        Text(
            "Restaurant manager",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))

        ProfileRow(
            title = "Restaurant settings",
            subtitle = "Open status, food served and photo",
            onClick = onSettings
        )
        ProfileRow(
            title = "Restroom settings",
            subtitle = "Room inventory, amenities, prices and photo",
            onClick = onRestroomSettings
        )
        ProfileRow(
            title = "Food menu",
            subtitle = "Items, prices and availability",
            onClick = onMenu
        )
        ProfileRow(
            title = "Feedback",
            subtitle = "Ratings and comments from customers",
            onClick = onFeedback
        )
        ProfileRow(title = "Log out", subtitle = null, onClick = onLogout, showArrow = false)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    showArrow: Boolean = true
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (showArrow) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
    }
}
