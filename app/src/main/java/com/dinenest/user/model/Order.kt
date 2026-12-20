package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId

// One food item inside an order. done = the manager has ticked it as prepared.
data class OrderItem(
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Int = 0,
    val done: Boolean = false,
    val cancelled: Boolean = false,
    val cancelReason: String = ""
)

// orders/{orderId}. status: requested, accepted, ready, delivered, completed or rejected.
// createdAt and etaAt are times in milliseconds. userLat / userLng is the customer's
// last live location. rated = the customer has finished rating (or dismissed a rejection).
data class Order(
    @DocumentId val id: String = "",
    val kind: String = "food",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val hotelId: String = "",
    val hotelName: String = "",
    val hotelLat: Double = 0.0,
    val hotelLng: Double = 0.0,
    val serviceMode: String = "pickup",
    val partySize: Int = 0,
    val reservationStatus: String = "",
    val userLat: Double = 0.0,
    val userLng: Double = 0.0,
    val items: List<OrderItem> = emptyList(),
    val subtotal: Double = 0.0,
    val gst: Double = 0.0,
    val total: Double = 0.0,
    val refundedAmount: Double = 0.0,
    val paymentStatus: String = "",
    val status: String = "requested",
    val createdAt: Long = 0L,
    val etaAt: Long = 0L,
    val rated: Boolean = false,
    val rating: Int = 0,
    val feedback: String = ""
)
