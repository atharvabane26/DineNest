package com.dinenest.user.model

import com.google.firebase.firestore.DocumentId

data class FoodCourt(
    @DocumentId val id: String = "",
    val name: String = "",
    val city: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val imageBase64: String = ""
)
