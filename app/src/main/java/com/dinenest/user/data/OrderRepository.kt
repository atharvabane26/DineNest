package com.dinenest.user.data

import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.MenuItem
import com.dinenest.user.model.Order
import com.dinenest.user.model.OrderItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

object OrderRepository {
    // Starting arrival time until the first live ETA arrives
    const val DEFAULT_ETA_MINUTES = 15

    // A request nobody answers within this time is declined automatically
    const val REQUEST_TIMEOUT_MS = 180_000L

    const val REQUESTED = "requested"
    const val ACCEPTED = "accepted"
    const val READY = "ready"
    const val DELIVERED = "delivered"
    const val COMPLETED = "completed"
    const val REJECTED = "rejected"
    const val CANCELLED = "cancelled"

    private val orders get() = FirebaseFirestore.getInstance().collection("orders")

    private fun friendly(e: Exception): String = when {
        e is FirebaseFirestoreException &&
                e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Permission denied. Publish the updated Firestore rules (the orders part) " +
                    "in the Firebase console."
        else -> e.message ?: "Something went wrong. Please try again."
    }

    fun isExpired(order: Order, now: Long): Boolean =
        order.status == REQUESTED && now - order.createdAt >= REQUEST_TIMEOUT_MS

    // An order that stops the customer from ordering again: still in progress, or delivered
    // but not rated yet. A rejected order does not block.
    fun isBlocking(order: Order): Boolean =
        order.status == REQUESTED || order.status == ACCEPTED || order.status == READY ||
                ((order.status == DELIVERED || order.status == COMPLETED) && !order.rated)

    // Customer side: saves a paid food order for the hotel (only one order at a time).
    fun placeOrder(
        mall: FoodMall,
        lines: List<Pair<MenuItem, Int>>,
        subtotal: Double,
        gst: Double,
        total: Double,
        serviceMode: String = "pickup",
        partySize: Int = 0,
        onResult: (String?) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onResult("Please log in again.")
            return
        }

        orders.whereEqualTo("userId", user.uid).get()
            .addOnSuccessListener { snapshot ->
                val busy = snapshot.toObjects(Order::class.java).firstOrNull { isBlocking(it) }
                if (busy != null) {
                    onResult(
                        "You already have an order in progress at ${busy.hotelName}. " +
                                "You can order again once it is finished."
                    )
                    return@addOnSuccessListener
                }

                val now = System.currentTimeMillis()
                val name = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email.orEmpty().substringBefore("@")

                val data = hashMapOf<String, Any>(
                    "kind" to "food",
                    "userId" to user.uid,
                    "userName" to name,
                    "userEmail" to user.email.orEmpty(),
                    "hotelId" to mall.id,
                    "hotelName" to mall.name,
                    "hotelLat" to mall.latitude,
                    "hotelLng" to mall.longitude,
                    "serviceMode" to serviceMode,
                    "partySize" to partySize,
                    "reservationStatus" to if (serviceMode == "dine_in") "requested" else "",
                    "items" to lines.map { (item, quantity) ->
                        hashMapOf<String, Any>(
                            "name" to item.name,
                            "price" to item.price,
                            "quantity" to quantity,
                            "done" to false,
                            "cancelled" to false,
                            "cancelReason" to ""
                        )
                    },
                    "subtotal" to subtotal,
                    "gst" to gst,
                    "total" to total,
                    "refundedAmount" to 0.0,
                    "paymentStatus" to "paid",
                    "status" to REQUESTED,
                    "createdAt" to now,
                    "etaAt" to now + DEFAULT_ETA_MINUTES * 60_000L,
                    "rated" to false
                )
                orders.add(data)
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult(friendly(it)) }
            }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // Restaurant side: live list of one hotel's orders. onChange(orders, errorMessage).
    fun listenForHotel(
        hotelId: String,
        onChange: (List<Order>?, String?) -> Unit
    ): ListenerRegistration =
        orders.whereEqualTo("hotelId", hotelId).addSnapshotListener { snapshot, e ->
            if (e != null) {
                onChange(null, friendly(e))
                return@addSnapshotListener
            }
            onChange(snapshot?.toObjects(Order::class.java) ?: emptyList(), null)
        }

    // Customer side: live list of the customer's own orders.
    fun listenForUser(
        userId: String,
        onChange: (List<Order>?, String?) -> Unit
    ): ListenerRegistration =
        orders.whereEqualTo("userId", userId).addSnapshotListener { snapshot, e ->
            if (e != null) {
                onChange(null, friendly(e))
                return@addSnapshotListener
            }
            onChange(snapshot?.toObjects(Order::class.java) ?: emptyList(), null)
        }

    fun setStatus(orderId: String, status: String, onResult: (String?) -> Unit = {}) {
        val ref = orders.document(orderId)
        FirebaseFirestore.getInstance().runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            if (!snapshot.exists()) throw IllegalStateException("Order not found.")
            val fields = mutableMapOf<String, Any>("status" to status)
            if (snapshot.getString("serviceMode") == "dine_in") {
                if (status == ACCEPTED) fields["reservationStatus"] = "confirmed"
                if (status == REJECTED || status == CANCELLED) fields["reservationStatus"] = "cancelled"
            }
            transaction.update(ref, fields)
            null
        }.addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // Saves the item checkmarks (the manager ticks an item when it is prepared).
    fun setItems(orderId: String, items: List<OrderItem>, onResult: (String?) -> Unit = {}) {
        val data = items.map {
            hashMapOf<String, Any>(
                "name" to it.name,
                "price" to it.price,
                "quantity" to it.quantity,
                "done" to it.done,
                "cancelled" to it.cancelled,
                "cancelReason" to it.cancelReason
            )
        }
        orders.document(orderId).update("items", data)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    fun cancelItem(orderId: String, itemIndex: Int, onResult: (String?) -> Unit = {}) {
        val ref = orders.document(orderId)
        FirebaseFirestore.getInstance().runTransaction { transaction ->
            val snapshot = transaction.get(ref)
            val order = snapshot.toObject(Order::class.java)
                ?: throw IllegalStateException("Order not found.")
            if (order.status != ACCEPTED) throw IllegalStateException(
                "Items can only be cancelled after the order is accepted and before preparation is completed."
            )
            if (itemIndex !in order.items.indices) throw IllegalStateException("This item is no longer on the order.")
            val item = order.items[itemIndex]
            if (item.cancelled) throw IllegalStateException("This item has already been cancelled.")
            val items = order.items.toMutableList().also {
                it[itemIndex] = item.copy(cancelled = true, cancelReason = "Unavailable", done = false)
            }
            val subtotal = items.filterNot { it.cancelled }.sumOf { it.price * it.quantity }
            val gst = Math.round(subtotal * 0.18 * 100) / 100.0
            val total = Math.round((subtotal + gst) * 100) / 100.0
            val refund = Math.round((order.total - total).coerceAtLeast(0.0) * 100) / 100.0
            val refundedAmount = Math.round((order.refundedAmount + refund) * 100) / 100.0
            val paymentStatus = when {
                total <= 0.0 -> "refunded"
                refundedAmount > 0.0 -> "partially_refunded"
                else -> order.paymentStatus
            }
            transaction.update(ref, mapOf(
                "items" to items.map { mapOf(
                    "name" to it.name, "price" to it.price, "quantity" to it.quantity,
                    "done" to it.done, "cancelled" to it.cancelled, "cancelReason" to it.cancelReason
                ) },
                "subtotal" to subtotal,
                "gst" to gst,
                "total" to total,
                "refundedAmount" to refundedAmount,
                "paymentStatus" to paymentStatus,
                "status" to if (items.all { it.cancelled }) CANCELLED else order.status,
                "reservationStatus" to if (items.all { it.cancelled } && order.serviceMode == "dine_in") "cancelled" else order.reservationStatus
            ))
            null
        }.addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // Customer side: the live ETA and where the customer is now.
    fun updateLocationEta(orderId: String, etaAt: Long, lat: Double, lng: Double) {
        orders.document(orderId).update(
            mapOf("etaAt" to etaAt, "userLat" to lat, "userLng" to lng)
        )
    }

    // Customer side: the rating after the order is delivered or ended.
    fun submitRating(
        orderId: String,
        hotelId: String,
        rating: Int,
        feedback: String,
        onResult: (String?) -> Unit
    ) {
        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()
        batch.update(
            orders.document(orderId),
            mapOf("rating" to rating, "feedback" to feedback.trim(), "rated" to true)
        )
        if (hotelId.isNotEmpty()) {
            batch.update(
                db.collection("foodMalls").document(hotelId),
                mapOf(
                    "ratingSum" to com.google.firebase.firestore.FieldValue.increment(rating.toLong()),
                    "ratingCount" to com.google.firebase.firestore.FieldValue.increment(1L)
                )
            )
        }
        batch.commit()
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }

    // Customer side: closes a rejected order after the message was read.
    fun acknowledge(orderId: String, onResult: (String?) -> Unit = {}) {
        orders.document(orderId).update("rated", true)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(friendly(it)) }
    }
}
