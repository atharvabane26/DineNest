package com.dinenest.user.ui.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dinenest.user.data.OfflineMap
import com.dinenest.user.data.OfflineStatus
import java.util.Locale

// Settings section: save the Mumbai map on the phone so it works without internet.
@Composable
fun OfflineMapSection() {
    val context = LocalContext.current
    var status by remember { mutableStateOf<OfflineStatus>(OfflineStatus.Checking) }

    LaunchedEffect(Unit) {
        OfflineMap.check(context) { status = it }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Offline map (Mumbai)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Saves the Mumbai map on your phone, so the map still loads without internet " +
                    "or if the online map is down. Download it once while on Wi-Fi.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(12.dp))

        when (val s = status) {
            OfflineStatus.Checking -> Text("Checking...")

            OfflineStatus.NotDownloaded -> Button(
                onClick = { OfflineMap.download(context) { status = it } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Download Mumbai map") }

            is OfflineStatus.Downloading -> {
                LinearProgressIndicator(
                    progress = { s.percent / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text("Downloading... ${s.percent}%", style = MaterialTheme.typography.bodyMedium)
            }

            is OfflineStatus.Downloaded -> {
                Text(
                    "Downloaded (" + String.format(Locale.US, "%.0f", s.megabytes) +
                            " MB). The Mumbai map now works offline.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { OfflineMap.remove(context) { status = it } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Remove offline map") }
            }

            is OfflineStatus.Failed -> {
                Text(
                    s.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { OfflineMap.download(context) { status = it } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Try again") }
            }
        }
    }
}