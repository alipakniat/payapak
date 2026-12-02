package org.fossify.messages.models

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Why the ad filter moved a message to the garbage (recycle bin). Rows live as long as the message does. */
@Entity(tableName = "ad_verdicts")
data class AdVerdict(
    @PrimaryKey @ColumnInfo(name = "message_id") val messageId: Long,
    @ColumnInfo(name = "reason") val reason: String,
    @ColumnInfo(name = "probability") val probability: Double?,
    @ColumnInfo(name = "created_ts") val createdTS: Long,
)
