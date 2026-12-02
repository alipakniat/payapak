package org.fossify.messages.helpers

import android.content.ContentValues
import android.content.Context
import android.provider.Telephony
import org.fossify.commons.extensions.notificationManager
import org.fossify.messages.adfilter.Features
import org.fossify.messages.adfilter.TextNormalizer
import org.fossify.messages.extensions.deleteMessages
import org.fossify.messages.extensions.adFeedbackDB
import org.fossify.messages.extensions.adVerdictsDB
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.deleteMessage
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.extensions.moveMessageToRecycleBin
import org.fossify.messages.extensions.restoreMessageFromRecycleBin
import org.fossify.messages.models.Message
import org.fossify.messages.models.AdFeedback
import org.fossify.messages.models.AdVerdict
import org.fossify.messages.models.GarbageItem

/** User-visible actions on the ad garbage. All of them are blocking (call from a background thread). */
object AdGarbage {
    const val REASON_USER_MARKED = "USER_MARKED"

    /** «تبلیغ نیست»: put the messages back in the inbox, trust their senders, remember the correction. */
    fun markNotAd(context: Context, items: List<GarbageItem>) {
        val now = System.currentTimeMillis()
        items.forEach { item ->
            context.adFeedbackDB.insert(
                AdFeedback(
                    messageId = item.id, address = item.address, body = item.body, label = AdFeedback.LABEL_NOT_AD,
                    reason = item.reason, probability = item.probability, ts = now,
                )
            )
            context.restoreMessageFromRecycleBin(item.id)   // also drops the verdict
        }
        val senders = items.map { TextNormalizer.normalizeAddress(it.address) }.filter { it.isNotEmpty() }.toSet()
        context.config.apply {
            adTrustedSenders = adTrustedSenders + senders
            adBlockedSenders = adBlockedSenders - senders      // the two lists are mutually exclusive
        }
        refreshConversations()
        refreshMessages()
    }

    /** Permanently deletes filtered messages (from the phone's SMS store too). */
    fun delete(context: Context, items: List<GarbageItem>) {
        context.deleteMessages(items.map { it.id to false })
        refreshConversations()
    }

    /**
     * «تبلیغ است» on a conversation: block the sender and move its received messages to the garbage.
     * Only offered for senders the filter itself would act on (see [canMarkAsAd]).
     */
    fun markAsAd(context: Context, threadId: Long, address: String) {
        val normalized = TextNormalizer.normalizeAddress(address)
        val now = System.currentTimeMillis()
        if (normalized.isNotEmpty()) {
            context.config.apply {
                adBlockedSenders = adBlockedSenders + normalized
                adTrustedSenders = adTrustedSenders - normalized
            }
        }
        context.messagesDB.getNonRecycledThreadMessages(threadId)
            .filter { it.isReceivedMessage() && !it.isScheduled && !it.isMMS }
            // same rule as AdFilter: OTP / bank-transaction messages are never hidden, even from a sender marked as ad,
            // and they are not recorded as "ad" training examples either
            .filterNot { message ->
                val flags = Features.flags(TextNormalizer.normalize(message.body))
                flags.otp || flags.txn
            }
            .forEach { message -> moveToGarbage(context, message, address, now) }
        context.notificationManager.cancel(threadId.hashCode())
        refreshConversations()
        refreshMessages()
    }

    /**
     * «تبلیغ است» on chosen messages: move exactly those messages to the garbage and record them as ad examples.
     * The sender is NOT blocked (that is the conversation-level action). Unlike there, OTP/bank-looking text is allowed:
     * the user picked this very message.
     */
    fun markMessagesAsAd(context: Context, messages: List<Message>) {
        val now = System.currentTimeMillis()
        messages.forEach { moveToGarbage(context, it, it.senderPhoneNumber, now) }
        messages.map { it.threadId }.distinct().forEach { context.notificationManager.cancel(it.hashCode()) }
        refreshConversations()
        refreshMessages()
    }

    private fun moveToGarbage(context: Context, message: Message, address: String, now: Long) {
        context.adFeedbackDB.insert(
            AdFeedback(
                messageId = message.id, address = address, body = message.body, label = AdFeedback.LABEL_AD,
                reason = null, probability = null, ts = now,
            )
        )
        context.moveMessageToRecycleBin(message.id)
        context.adVerdictsDB.insert(AdVerdict(message.id, REASON_USER_MARKED, null, now))
        markRead(context, message.id)   // like a filtered incoming ad: no unread badge for hidden messages
    }

    private fun markRead(context: Context, id: Long) {
        try {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
            }
            context.contentResolver.update(Telephony.Sms.CONTENT_URI, values, "${Telephony.Sms._ID} = ?", arrayOf(id.toString()))
            context.messagesDB.markRead(id)
        } catch (_: Exception) {
        }
    }

    /**
     * The filter never acts on contacts or on people the user has written to, so offering «تبلیغ است» for them
     * would silently do nothing. [hasSentMessage] = the thread contains a message the user sent.
     */
    fun canMarkAsAd(isContact: Boolean, hasSentMessage: Boolean, singleParticipant: Boolean) =
        singleParticipant && !isContact && !hasSentMessage
}
