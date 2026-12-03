package com.dinenest.user.data

import com.dinenest.user.model.Facility
import com.dinenest.user.model.FacilityBooking
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

object FacilityManagerRepository {
    private val db get() = FirebaseFirestore.getInstance()

    private fun friendly(e: Exception): String = when (e) {
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied. The Firestore rules must allow this facility manager to update their listing."
            else -> e.message ?: "Something went wrong. Please try again."
        }
        else -> e.message ?: "Something went wrong. Please try again."
    }

    fun listenFacility(facilityId: String, onChange: (Facility?) -> Unit): ListenerRegistration =
        db.collection("facilities").document(facilityId).addSnapshotListener { snapshot, _ ->
            onChange(snapshot?.toObject(Facility::class.java))
        }

    fun updateFacility(
        facilityId: String,
        fields: Map<String, Any>,
        onResult: (String?) -> Unit = {}
    ) {
        db.collection("facilities").document(facilityId).update(fields)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun listenBookings(
        facilityId: String,
        onChange: (List<FacilityBooking>?, String?) -> Unit
    ): ListenerRegistration =
        db.collection("facilityBookings")
            .whereEqualTo("facilityId", facilityId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    onChange(null, friendly(e))
                    return@addSnapshotListener
                }
                onChange(snapshot?.toObjects(FacilityBooking::class.java) ?: emptyList(), null)
            }
}
