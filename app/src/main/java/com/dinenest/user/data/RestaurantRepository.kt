package com.dinenest.user.data

import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.MenuItem
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

// Everything the restaurant manager can change about their own hotel.
object RestaurantRepository {
    // Fixed room details, the same for every hotel (same values as the admin app used)
    const val ROOM_DETAILS = "AC room • Double Bed • Wi-Fi"
    const val ROOM_PRICE_UNIT = "per 12 hours"
    const val ROOM_CAPACITY = 5

    private val db get() = FirebaseFirestore.getInstance()
    private fun hotel(id: String): DocumentReference = db.collection("foodMalls").document(id)
    private fun menu(id: String): CollectionReference = hotel(id).collection("menu")

    private fun friendly(e: Exception): String = when {
        e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Publish the Firestore rules in the Firebase console."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    fun listenHotel(hotelId: String, onChange: (FoodMall?) -> Unit): ListenerRegistration =
        hotel(hotelId).addSnapshotListener { snapshot, _ ->
            onChange(snapshot?.toObject(FoodMall::class.java))
        }

    // onResult(null) = success, otherwise an error message
    fun updateHotel(
        hotelId: String,
        fields: Map<String, Any>,
        onResult: (String?) -> Unit = {}
    ) {
        hotel(hotelId).update(fields)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun removePhoto(hotelId: String, onResult: (String?) -> Unit = {}) =
        updateHotel(hotelId, mapOf("imageBase64" to FieldValue.delete()), onResult)

    // Turns rest rooms on (with the price) or off (removes the room details).
    fun saveRooms(hotelId: String, enabled: Boolean, price: Double, onResult: (String?) -> Unit) {
        val fields: Map<String, Any> = if (enabled) {
            mapOf(
                "hasRestRooms" to true,
                "roomPrice" to price,
                "roomDetails" to ROOM_DETAILS,
                "roomPriceUnit" to ROOM_PRICE_UNIT,
                "roomCapacity" to ROOM_CAPACITY
            )
        } else {
            mapOf(
                "hasRestRooms" to false,
                "roomPrice" to FieldValue.delete(),
                "roomDetails" to FieldValue.delete(),
                "roomPriceUnit" to FieldValue.delete(),
                "roomCapacity" to FieldValue.delete()
            )
        }
        updateHotel(hotelId, fields, onResult)
    }

    // ---------- Food menu ----------

    fun listenMenu(
        hotelId: String,
        onChange: (List<MenuItem>?, String?) -> Unit
    ): ListenerRegistration =
        menu(hotelId).addSnapshotListener { snapshot, e ->
            if (e != null) {
                onChange(null, friendly(e))
                return@addSnapshotListener
            }
            onChange(snapshot?.toObjects(MenuItem::class.java) ?: emptyList(), null)
        }

    // itemId = null adds a new item, otherwise that item is updated.
    fun saveMenuItem(
        hotelId: String,
        itemId: String?,
        name: String,
        price: Double,
        type: String,
        available: Boolean,
        onResult: (String?) -> Unit
    ) {
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "price" to price,
            "type" to type,
            "available" to available
        )
        if (itemId == null) {
            menu(hotelId).add(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        } else {
            menu(hotelId).document(itemId).update(data)
                .addOnSuccessListener { onResult(null) }
                .addOnFailureListener { onResult(friendly(it)) }
        }
    }

    fun setAvailable(hotelId: String, itemId: String, available: Boolean, onResult: (String?) -> Unit) {
        menu(hotelId).document(itemId).update("available", available)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun deleteMenuItem(hotelId: String, itemId: String, onResult: (String?) -> Unit) {
        menu(hotelId).document(itemId).delete()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}