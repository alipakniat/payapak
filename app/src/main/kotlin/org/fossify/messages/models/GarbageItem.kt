package org.fossify.messages.models

import androidx.room.ColumnInfo

/** A filtered message as shown in the garbage screen (join of messages + ad_verdicts + recycle_bin_messages). */
data class GarbageItem(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "body") val body: String,
    @ColumnInfo(name = "date") val date: Int,                 // seconds
    @ColumnInfo(name = "thread_id") val threadId: Long,
    @ColumnInfo(name = "sender_phone_number") val address: String,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "probability") val probability: Double?,
)
