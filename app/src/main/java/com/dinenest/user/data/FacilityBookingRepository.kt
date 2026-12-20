package com.dinenest.user.data

import com.dinenest.user.model.Facility
import com.dinenest.user.model.FacilityBooking
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

object FacilityBookingRepository {
    private const val DEFAULT_ETA_MINUTES = 15
    private val db get() = FirebaseFirestore.getInstance()
    private val bookings get() = db.collection("facilityBookings")

    private fun friendly(error: Exception): String = when (error) {
        is FirebaseFirestoreException -> when (error.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied. Publish the updated facility booking rules in Firebase."
            else -> error.message ?: "Something went wrong. Please try again."
        }
        else -> error.message ?: "Something went wrong. Please try again."
    }

    fun createPaidBooking(
        facility: Facility,
        privateRoomSelected: Boolean,
        roomType: String,
        people: Int,
        roomDurationHours: Int,
        extras: List<String>,
        hasEvCharging: Boolean,
        evDurationHours: Int,
        dormitoryHours: Int,
        subtotal: Double,
        gst: Double,
        total: Double,
        hotelRoomBooking: Boolean = false,
        onResult: (String?, String?) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onResult(null, "Please log in again.")
            return
        }

        val uid = user.uid
        val bookingRef = bookings.document()
        val facilityCollection = if (hotelRoomBooking) "foodMalls" else "facilities"
        val facilityRef = db.collection(facilityCollection).document(facility.id)
        val activeRef = db.collection("activeFacilityBookings").document(uid)
        val roomCounted = privateRoomSelected || dormitoryHours > 0
        val now = System.currentTimeMillis()
        val userName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email.orEmpty().substringBefore("@")

        val roomDetails = buildList {
            if (privateRoomSelected) {
                val roomLabel = if (hotelRoomBooking) "Hotel room" else "Private restroom"
                add("$roomLabel • $roomType • ${people}P • ${durationLabel(roomDurationHours)}")
                if (extras.isNotEmpty()) add("Extras: ${extras.joinToString(", ")}")
            }
            if (hasEvCharging) add("EV charging • ${durationLabel(evDurationHours)}")
            if (dormitoryHours > 0) add("Dormitory • $dormitoryHours hours")
        }.joinToString(" | ")

        val bookingData = hashMapOf<String, Any>(
            "facilityId" to facility.id,
            "bookingType" to if (hotelRoomBooking) "hotel_room" else "facility",
            "facilityName" to facility.name,
            "facilityLat" to facility.latitude,
            "facilityLng" to facility.longitude,
            "userId" to uid,
            "userName" to userName,
            "userEmail" to user.email.orEmpty(),
            "etaAt" to now + DEFAULT_ETA_MINUTES * 60_000L,
            "createdAt" to now,
            "roomDetails" to roomDetails,
            "roomType" to if (privateRoomSelected) roomType else "",
            "people" to if (privateRoomSelected) people else 0,
            "roomDurationHours" to if (privateRoomSelected) roomDurationHours else 0,
            "extras" to if (privateRoomSelected) extras else emptyList<String>(),
            "hasEvCharging" to hasEvCharging,
            "evDurationHours" to if (hasEvCharging) evDurationHours else 0,
            "dormitoryHours" to dormitoryHours,
            "roomCounted" to roomCounted,
            "subtotal" to subtotal,
            "gst" to gst,
            "total" to total,
            "paymentStatus" to "paid",
            "status" to "accepted",
            "rated" to false
        )

        db.runTransaction { transaction ->
            if (transaction.get(activeRef).exists()) {
                throw IllegalStateException("You already have an active restroom booking. Finish and rate it before booking again.")
            }

            val facilitySnapshot = transaction.get(facilityRef)
            if (!facilitySnapshot.exists()) throw IllegalStateException("This restroom listing is no longer available.")
            val isOpen = if (hotelRoomBooking) {
                facilitySnapshot.getBoolean("restroomOpen") != false
            } else {
                facilitySnapshot.getBoolean("available") != false
            }
            if (!isOpen) {
                throw IllegalStateException("This restroom is currently closed.")
            }
            if (hotelRoomBooking && facilitySnapshot.getBoolean("hasRestRooms") != true) {
                throw IllegalStateException("This hotel is no longer offering restroom rooms.")
            }
            if (roomCounted) {
                val totalRooms = (facilitySnapshot.getLong("totalRooms") ?: 0L).toInt()
                val storedAvailable = (facilitySnapshot.getLong("roomsAvailable") ?: -1L).toInt()
                val available = if (storedAvailable >= 0) storedAvailable else totalRooms
                if (available <= 0) throw IllegalStateException("No rooms are currently available.")
                transaction.update(facilityRef, "roomsAvailable", available - 1)
            }

            transaction.set(bookingRef, bookingData)
            transaction.set(
                activeRef,
                mapOf(
                    "userId" to uid,
                    "facilityId" to facility.id,
                    "bookingId" to bookingRef.id,
                    "createdAt" to now
                )
            )
            bookingRef.id
        }.addOnSuccessListener { onResult(it, null) }
            .addOnFailureListener { onResult(null, friendly(it)) }
    }

    fun listenForUser(userId: String, onChange: (List<FacilityBooking>?, String?) -> Unit): ListenerRegistration =
        bookings.whereEqualTo("userId", userId).addSnapshotListener { snapshot, error ->
            if (error != null) onChange(null, friendly(error))
            else onChange(snapshot?.toObjects(FacilityBooking::class.java) ?: emptyList(), null)
        }

    fun listenBooking(bookingId: String, onChange: (FacilityBooking?, String?) -> Unit): ListenerRegistration =
        bookings.document(bookingId).addSnapshotListener { snapshot, error ->
            if (error != null) onChange(null, friendly(error))
            else onChange(snapshot?.toObject(FacilityBooking::class.java), null)
        }

    fun listenForFacility(
        facilityId: String,
        hotelRoomBooking: Boolean = false,
        onChange: (List<FacilityBooking>?, String?) -> Unit
    ): ListenerRegistration = bookings.whereEqualTo("facilityId", facilityId)
        .whereEqualTo("bookingType", if (hotelRoomBooking) "hotel_room" else "facility")
        .addSnapshotListener { snapshot, error ->
            if (error != null) onChange(null, friendly(error))
            else onChange(snapshot?.toObjects(FacilityBooking::class.java) ?: emptyList(), null)
        }

    fun updateLocationEta(bookingId: String, etaAt: Long, lat: Double, lng: Double) {
        bookings.document(bookingId).update(
            mapOf("etaAt" to etaAt, "userLat" to lat, "userLng" to lng)
        )
    }

    fun endBooking(bookingId: String, onResult: (String?) -> Unit = {}) {
        val bookingRef = bookings.document(bookingId)
        db.runTransaction { transaction ->
            val bookingSnapshot = transaction.get(bookingRef)
            if (!bookingSnapshot.exists()) throw IllegalStateException("This booking no longer exists.")
            if (bookingSnapshot.getString("status") != "accepted") {
                throw IllegalStateException("This booking has already ended.")
            }

            if (bookingSnapshot.getBoolean("roomCounted") == true) {
                val facilityId = bookingSnapshot.getString("facilityId").orEmpty()
                val collection = if (bookingSnapshot.getString("bookingType") == "hotel_room") "foodMalls" else "facilities"
                val facilityRef = db.collection(collection).document(facilityId)
                val facilitySnapshot = transaction.get(facilityRef)
                if (facilitySnapshot.exists()) {
                    val totalRooms = (facilitySnapshot.getLong("totalRooms") ?: 0L).toInt()
                    val storedAvailable = (facilitySnapshot.getLong("roomsAvailable") ?: -1L).toInt()
                    val available = if (storedAvailable >= 0) storedAvailable else totalRooms
                    transaction.update(facilityRef, "roomsAvailable", (available + 1).coerceAtMost(totalRooms))
                }
            }

            transaction.update(bookingRef, mapOf("status" to "completed", "endedAt" to System.currentTimeMillis()))
            true
        }.addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun submitRating(
        bookingId: String,
        rating: Int,
        feedback: String,
        onResult: (String?) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onResult("Please log in again.")
            return
        }
        val bookingRef = bookings.document(bookingId)
        val activeRef = db.collection("activeFacilityBookings").document(user.uid)
        db.runTransaction { transaction ->
            val booking = transaction.get(bookingRef)
            if (!booking.exists()) throw IllegalStateException("This booking no longer exists.")
            if (booking.getBoolean("rated") == true) return@runTransaction false
            val facilityId = booking.getString("facilityId").orEmpty()
            val collection = if (booking.getString("bookingType") == "hotel_room") "foodMalls" else "facilities"
            if (facilityId.isNotEmpty()) {
                transaction.update(db.collection(collection).document(facilityId), mapOf(
                    "ratingSum" to com.google.firebase.firestore.FieldValue.increment(rating.toLong()),
                    "ratingCount" to com.google.firebase.firestore.FieldValue.increment(1L)
                ))
            }
            transaction.update(bookingRef, mapOf("rating" to rating, "feedback" to feedback.trim(), "rated" to true))
            transaction.delete(activeRef)
            true
        }.addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun isBlocking(booking: FacilityBooking): Boolean =
        booking.status == "accepted" || (booking.status == "completed" && !booking.rated)

    private fun durationLabel(hours: Int): String = when (hours) {
        24 -> "1 day"
        48 -> "2 days"
        else -> "$hours hours"
    }
}
