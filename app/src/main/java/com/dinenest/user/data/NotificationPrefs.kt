package com.dinenest.user.data

import android.content.Context

// Remembers which thank-you notifications the customer has already opened.
object NotificationPrefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("dinenest_notifications", Context.MODE_PRIVATE)

    private fun key(uid: String?) = "seen_${uid ?: "none"}"

    fun seenIds(context: Context, uid: String?): Set<String> =
        prefs(context).getStringSet(key(uid), emptySet()) ?: emptySet()

    fun markSeen(context: Context, uid: String?, ids: Collection<String>) {
        val updated = HashSet(seenIds(context, uid))
        updated.addAll(ids)
        prefs(context).edit().putStringSet(key(uid), updated).apply()
    }
}