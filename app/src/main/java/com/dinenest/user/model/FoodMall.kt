package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName

data class FoodMall(
    @DocumentId val id: String = "",
    val name: String = "",
    val address: String = "",
    val rating: Double = 0.0,
    val ratingSum: Double = 0.0,
    val ratingCount: Int = 0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hasRestRooms: Boolean = false,
    val hasEvCharging: Boolean = false,
    @get:PropertyName("isOpen") @set:PropertyName("isOpen")
    var isOpen: Boolean = true,
    val roomPrice: Double = 0.0,
    val roomPriceUnit: String = "",
    val roomCapacity: Int = 0,
    val roomDetails: String = "",
    val restroomOpen: Boolean = true,
    val totalRooms: Int = 0,
    val roomsAvailable: Int = -1,
    val acRoomEnabled: Boolean = true,
    val nonAcRoomEnabled: Boolean = false,
    val roomCapacities: List<Int> = emptyList(),
    val mattressAvailable: Boolean = false,
    val mattressPrice: Double = 0.0,
    val pillowAvailable: Boolean = false,
    val pillowPrice: Double = 0.0,
    val blanketAvailable: Boolean = false,
    val blanketPrice: Double = 0.0,
    val acPriceFor2People: Double = 0.0,
    val acPriceFor4People: Double = 0.0,
    val acPriceFor8People: Double = 0.0,
    val nonAcPriceFor2People: Double = 0.0,
    val nonAcPriceFor4People: Double = 0.0,
    val nonAcPriceFor8People: Double = 0.0,
    val acPricePerHour: Double = 0.0,
    val nonAcPricePerHour: Double = 0.0,
    val restroomPhotoBase64: String = "",
    val servesVeg: Boolean = false,
    val servesNonVeg: Boolean = false,
    val imageBase64: String = "",
    val foodCourtId: String = "",
    val foodCourtName: String = ""
) {
    // The rating customers see: the average of their ratings once there are some,
    // otherwise the starting rating the admin entered.
    fun shownRating(): Double {
        if (ratingCount <= 0) return rating
        return Math.round(ratingSum / ratingCount * 10) / 10.0
    }
}
