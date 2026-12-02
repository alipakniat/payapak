package org.fossify.messages.models

import androidx.room.ColumnInfo

/** A message the lists do not show: a blocked ad, or one in the recycle bin. SMS and MMS ids are separate. */
data class HiddenMessageKey(
    @ColumnInfo(name = "id") val id: Long,
    @ColumnInfo(name = "thread_id") val threadId: Long,
    @ColumnInfo(name = "is_mms") val isMMS: Boolean,
)
