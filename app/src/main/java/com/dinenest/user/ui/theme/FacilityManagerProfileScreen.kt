package com.dinenest.user.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.background
import com.dinenest.user.data.ManagerInfo

private enum class FacilityManagerPage { HOME, SETTINGS, FEEDBACK }

@Composable
fun FacilityManagerProfileScreen(info: ManagerInfo, onLogout: () -> Unit) {
    var page by remember { mutableStateOf(FacilityManagerPage.HOME) }
    BackHandler(enabled = page != FacilityManagerPage.HOME) { page = FacilityManagerPage.HOME }
    when (page) {
        FacilityManagerPage.HOME -> FacilityProfileHome(
            info = info,
            onSettings = { page = FacilityManagerPage.SETTINGS },
            onLogout = onLogout,
            onFeedback = { page = FacilityManagerPage.FEEDBACK }
        )
        FacilityManagerPage.SETTINGS -> FacilityManagerSettingsScreen(info) {
            page = FacilityManagerPage.HOME
        }
        FacilityManagerPage.FEEDBACK -> FacilityFeedbackScreen(info) {
            page = FacilityManagerPage.HOME
        }
    }
}

@Composable
private fun FacilityProfileHome(
    info: ManagerInfo,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    onFeedback: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.size(96.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                info.displayName().trim().take(1).uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            info.displayName(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Text(info.email, style = MaterialTheme.typography.bodyMedium)
        Text("Restroom manager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
        FacilityProfileRow(
            title = "Room and facility settings",
            subtitle = "Availability, inventory, room prices, EV and photo",
            onClick = onSettings
        )
        FacilityProfileRow(title = "Feedback", subtitle = "Customer ratings and comments", onClick = onFeedback)
        FacilityProfileRow(title = "Log out", subtitle = "", onClick = onLogout)
    }
}

@Composable
private fun FacilityProfileRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onClick() }
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
    }
}
