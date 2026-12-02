package org.fossify.messages.interfaces

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import org.fossify.messages.models.AdVerdict
import org.fossify.messages.models.GarbageItem

@Dao
interface AdVerdictsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(verdict: AdVerdict)

    @Query("SELECT * FROM ad_verdicts WHERE message_id = :messageId")
    fun get(messageId: Long): AdVerdict?

    /**
     * Verdicts old enough to purge. Joined with the recycle bin on purpose: a verdict whose message is no longer in
     * the bin (restored, or an SMS id that was reused) must never cause a delete of a real message.
     * Messages moved by the old-message cleanup are never purged: the user decides when they go.
     */
    @Query(
        "SELECT ad_verdicts.* FROM ad_verdicts JOIN recycle_bin_messages ON recycle_bin_messages.id = ad_verdicts.message_id " +
            "WHERE ad_verdicts.created_ts < :timestamp AND ad_verdicts.reason NOT LIKE 'CLEANUP%'"
    )
    fun getExpired(timestamp: Long): List<AdVerdict>

    /** Messages the old-message cleanup moved that are still in the blocked list. */
    @Query(
        "SELECT ad_verdicts.message_id FROM ad_verdicts JOIN recycle_bin_messages ON recycle_bin_messages.id = ad_verdicts.message_id " +
            "WHERE ad_verdicts.reason LIKE 'CLEANUP%'"
    )
    fun getCleanupMessageIds(): List<Long>

    @Query("DELETE FROM ad_verdicts WHERE message_id = :messageId")
    fun delete(messageId: Long)

    @Query("DELETE FROM ad_verdicts WHERE message_id IN (:messageIds)")
    fun deleteMany(messageIds: List<Long>)

    /** Verdicts whose message left the recycle bin (restored by any path) carry no meaning any more. */
    @Query("DELETE FROM ad_verdicts WHERE message_id NOT IN (SELECT id FROM recycle_bin_messages)")
    fun deleteOrphans()

    @Query(
        "SELECT messages.id AS id, messages.body AS body, messages.date AS date, messages.thread_id AS thread_id, " +
            "messages.sender_phone_number AS sender_phone_number, ad_verdicts.reason AS reason, ad_verdicts.probability AS probability " +
            "FROM ad_verdicts JOIN recycle_bin_messages ON recycle_bin_messages.id = ad_verdicts.message_id " +
            "JOIN messages ON messages.id = ad_verdicts.message_id ORDER BY messages.date DESC"
    )
    fun getGarbage(): List<GarbageItem>

    @Query(
        "SELECT COUNT(*) FROM ad_verdicts JOIN recycle_bin_messages ON recycle_bin_messages.id = ad_verdicts.message_id"
    )
    fun countGarbage(): Int
}
