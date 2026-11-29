package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId

// One food item on a hotel's menu: foodMalls/{hotelId}/menu/{itemId}
// The admin app writes these. type is "veg" or "nonveg".
data class MenuItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val price: Double = 0.0,
    val type: String = "veg",
    val available: Boolean = true
)