package org.fossify.messages.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One correction made by the user: "this is not an ad" (restored from the garbage) or "this is an ad" (moved there).
 * The address and body are SNAPSHOTS, so the correction can still be exported after the message itself is purged.
 * Stays on the device; the user decides if and when to export it (Settings -> export corrections).
 */
@Entity(tableName = "ad_feedback")
data class AdFeedback(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "message_id") val messageId: Long,
    @ColumnInfo(name = "address") val address: String,
    @ColumnInfo(name = "body") val body: String,
    @ColumnInfo(name = "label") val label: String,           // LABEL_NOT_AD | LABEL_AD
    @ColumnInfo(name = "reason") val reason: String?,        // why the filter acted (null if it did not)
    @ColumnInfo(name = "probability") val probability: Double?,
    @ColumnInfo(name = "ts") val ts: Long,
) {
    companion object {
        const val LABEL_NOT_AD = "not_ad"
        const val LABEL_AD = "ad"
    }
}
