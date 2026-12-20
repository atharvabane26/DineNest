package com.dinenest.user.ui.theme

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.dinenest.user.model.FoodMall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val VegGreen = Color(0xFF16A34A)
private val NonVegRed = Color(0xFFB3261E)
private val ClosedRed = Color(0xFFDC2626)

// Decodes the photo stored in Firestore (a Base64 text) without blocking the screen.
@Composable
internal fun rememberFoodImage(base64: String): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, base64) {
        value = if (base64.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                try {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } catch (e: Exception) {
                    null
                }
            }
        }
    }
    return image
}

// The small square with a dot: green for veg, red for non-veg.
@Composable
private fun DietMark(color: Color, label: String) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
    }
}

@Composable
fun MallCard(mall: FoodMall, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ratingColor = if (isDark) Color(0xFFFFC83D) else Color(0xFFD08A00)
    val restRoomColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val statusColor = if (mall.isOpen) VegGreen else ClosedRed
    val photo = rememberFoodImage(mall.imageBase64)

    // The fade starts from exactly the card's own colour, so the photo blends in smoothly.
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .clickable { onClick() }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {

            // Left: name, address, rating, facilities
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        mall.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (mall.servesVeg) {
                        Spacer(Modifier.width(6.dp))
                        DietMark(VegGreen, "Veg")
                    }
                    if (mall.servesNonVeg) {
                        Spacer(Modifier.width(6.dp))
                        DietMark(NonVegRed, "Non-veg")
                    }
                }
                Text(
                    mall.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    buildAnnotatedString {
                        append("Rating : ")
                        withStyle(SpanStyle(color = ratingColor, fontWeight = FontWeight.Bold)) {
                            append(String.format(java.util.Locale.US, "%.1f", mall.shownRating()))
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                if (mall.hasRestRooms) {
                    Text(
                        buildAnnotatedString {
                            append("Available : ")
                            withStyle(
                                SpanStyle(color = restRoomColor, fontWeight = FontWeight.SemiBold)
                            ) {
                                append("Rest Room")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Right: food photo that fades into the card, and the Open / Closed pill
            Box(
                modifier = Modifier
                    .width(150.dp)
                    .fillMaxHeight()
            ) {
                if (photo != null) {
                    Image(
                        bitmap = photo,
                        contentDescription = mall.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            mall.name.trim().take(1).uppercase(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }

                // The fade: solid card colour on the left, see-through on the right
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(80.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(cardColor, cardColor.copy(alpha = 0f))
                            )
                        )
                )

                Surface(
                    color = statusColor,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        if (mall.isOpen) "Open" else "Closed",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
