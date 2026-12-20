package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId

data class Facility(
    @DocumentId val id: String = "",
    val name: String = "",
    val type: String = "",
    val address: String = "",
    val details: String = "",
    val price: Double = 0.0,
    val priceUnit: String = "",
    val capacity: Int = 0,
    val available: Boolean = true,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val rating: Double = 0.0,
    val ratingSum: Double = 0.0,
    val ratingCount: Int = 0,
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
    val hasEvCharging: Boolean = false,
    val evPricePerHour: Double = 0.0,
    val dormitoryEnabled: Boolean = false,
    val dormitoryPrice6Hours: Double = 0.0,
    val dormitoryPrice12Hours: Double = 0.0,
    val photoBase64: String = ""
) {
    fun shownRating(): Double = if (ratingCount <= 0) rating
    else Math.round(ratingSum / ratingCount * 10) / 10.0
}
