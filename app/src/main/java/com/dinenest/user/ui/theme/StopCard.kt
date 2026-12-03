package com.dinenest.user.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.dinenest.user.model.Facility
import com.dinenest.user.model.FoodMall

private val OpenGreen = Color(0xFF16A34A)
private val ClosedRed = Color(0xFFDC2626)

// The same card layout as the hotel cards on the Home page (MallCard):
// details on the left, photo that fades into the card and the Open / Closed pill on the right.
@Composable
private fun StopCardShell(
    name: String,
    address: String,
    photoBase64: String,
    open: Boolean,
    modifier: Modifier = Modifier,
    lines: @Composable ColumnScope.() -> Unit
) {
    val photo = rememberFoodImage(photoBase64)
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                lines()
            }

            Box(
                modifier = Modifier
                    .width(150.dp)
                    .fillMaxHeight()
            ) {
                if (photo != null) {
                    Image(
                        bitmap = photo,
                        contentDescription = name,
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
                            name.trim().take(1).uppercase(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }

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
                    color = if (open) OpenGreen else ClosedRed,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        if (open) "Open" else "Closed",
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

// "Label : value" with the value in colour, like the "Rating :" and "Available :" lines on Home.
@Composable
private fun InfoLine(label: String, value: String, valueColor: Color) {
    Text(
        buildAnnotatedString {
            append("$label : ")
            withStyle(SpanStyle(color = valueColor, fontWeight = FontWeight.SemiBold)) {
                append(value)
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

// A stand-alone rest room or EV station (from the "facilities" collection).
@Composable
fun FacilityStopCard(
    item: Facility,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit = {}
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val availableColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val priceColor = if (isDark) Color(0xFFFFC83D) else Color(0xFFD08A00)

    val availableRooms = if (item.roomsAvailable >= 0) item.roomsAvailable else item.totalRooms
    val what = "$availableRooms rooms" + if (item.hasEvCharging) " / EV" else ""

    StopCardShell(
        name = item.name,
        address = item.address,
        photoBase64 = item.photoBase64,
        open = item.available,
        modifier = modifier
            .graphicsLayer(alpha = if (enabled) 1f else 0.42f)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
    ) {
        InfoLine(
            "Price",
            facilityBasePrice(item),
            priceColor
        )
        InfoLine("Available", what, availableColor)
    }
}

private fun facilityBasePrice(item: Facility): String {
    val capacities = item.roomCapacities.ifEmpty {
        listOf(item.capacity.takeIf { it in listOf(2, 4, 8) } ?: 2)
    }.sorted()
    val prices = capacities.flatMap { people ->
        buildList {
            if (item.nonAcRoomEnabled) {
                add(
                    when (people) {
                        2 -> item.nonAcPriceFor2People
                        4 -> item.nonAcPriceFor4People
                        else -> item.nonAcPriceFor8People
                    }
                )
            }
            if (item.acRoomEnabled) {
                add(
                    when (people) {
                        2 -> item.acPriceFor2People
                        4 -> item.acPriceFor4People
                        else -> item.acPriceFor8People
                    }
                )
            }
        }
    }
    return prices.firstOrNull { it > 0.0 }
        ?.let { hourlyRate -> "₹${(hourlyRate * 3).toInt()}" }
        ?: "Rates coming soon"
}

// A hotel that offers a rest room (and maybe EV charging and rooms), from "foodMalls".
@Composable
fun HotelStopCard(mall: FoodMall, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ratingColor = if (isDark) Color(0xFFFFC83D) else Color(0xFFD08A00)
    val availableColor = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    val availableRooms = if (mall.roomsAvailable >= 0) mall.roomsAvailable else mall.totalRooms

    StopCardShell(
        name = mall.name,
        address = mall.address,
        photoBase64 = mall.imageBase64,
        open = mall.isOpen && mall.restroomOpen,
        modifier = modifier.graphicsLayer(alpha = if (enabled) 1f else 0.42f)
    ) {
        InfoLine("Rating", mall.rating.toString(), ratingColor)
        InfoLine("Available", "$availableRooms rooms", availableColor)
    }
}
