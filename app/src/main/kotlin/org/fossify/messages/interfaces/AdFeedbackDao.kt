package org.fossify.messages.interfaces

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import org.fossify.messages.models.AdFeedback

@Dao
interface AdFeedbackDao {
    @Insert
    fun insert(feedback: AdFeedback): Long

    @Query("SELECT * FROM ad_feedback ORDER BY ts")
    fun getAll(): List<AdFeedback>

    @Query("SELECT COUNT(*) FROM ad_feedback")
    fun count(): Int
}
