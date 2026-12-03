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
    val servesVeg: Boolean = false,
    val servesNonVeg: Boolean = false,
    val imageBase64: String = ""
) {
    // The rating customers see: the average of their ratings once there are some,
    // otherwise the starting rating the admin entered.
    fun shownRating(): Double {
        if (ratingCount <= 0) return rating
        return Math.round(ratingSum / ratingCount * 10) / 10.0
    }
}