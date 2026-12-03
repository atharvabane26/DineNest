package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId

// facilityBookings/{bookingId}. Written by the customer booking flow.
data class FacilityBooking(
    @DocumentId val id: String = "",
    val facilityId: String = "",
    val bookingType: String = "facility",
    val facilityName: String = "",
    val facilityLat: Double = 0.0,
    val facilityLng: Double = 0.0,
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val etaAt: Long = 0L,
    val createdAt: Long = 0L,
    val roomDetails: String = "",
    val roomType: String = "",
    val people: Int = 0,
    val roomDurationHours: Int = 0,
    val extras: List<String> = emptyList(),
    val hasEvCharging: Boolean = false,
    val evDurationHours: Int = 0,
    val dormitoryHours: Int = 0,
    val roomCounted: Boolean = false,
    val userLat: Double = 0.0,
    val userLng: Double = 0.0,
    val subtotal: Double = 0.0,
    val gst: Double = 0.0,
    val total: Double = 0.0,
    val paymentStatus: String = "",
    val status: String = "accepted",
    val rated: Boolean = false,
    val rating: Int = 0,
    val feedback: String = ""
)
