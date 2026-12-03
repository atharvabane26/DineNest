package com.dinenest.user.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Filled in by the admin app: managers/{uid}
data class ManagerInfo(
    val hotelId: String = "",
    val hotelName: String = "",
    val email: String = "",
    val kind: String = "hotel",
    val facilityId: String = "",
    val facilityName: String = ""
) {
    fun managedId(): String = facilityId.ifBlank { hotelId }
    fun displayName(): String = facilityName.ifBlank { hotelName }
    fun isRestroomManager(): Boolean = kind == "restroom"
}

object RoleRepository {
    // Returns the manager's details, or null when the signed-in account is a normal customer.
    fun checkManager(onResult: (ManagerInfo?) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            onResult(null)
            return
        }
        FirebaseFirestore.getInstance().collection("managers").document(uid).get()
            .addOnSuccessListener { onResult(it.toObject(ManagerInfo::class.java)) }
            .addOnFailureListener { onResult(null) }
    }
}
