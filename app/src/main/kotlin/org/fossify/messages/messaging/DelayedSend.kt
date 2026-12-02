package org.fossify.messages.messaging

import android.content.Context
import android.provider.Telephony.Sms
import org.fossify.commons.extensions.showErrorToast
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.deleteScheduledMessage
import org.fossify.messages.extensions.getAddresses
import org.fossify.messages.extensions.getMessages
import org.fossify.messages.extensions.getThreadId
import org.fossify.messages.extensions.getThreadTitle
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.extensions.notificationHelper
import org.fossify.messages.extensions.saveSmsDraft
import org.fossify.messages.extensions.updateLastConversationMessage
import org.fossify.messages.helpers.refreshConversations
import org.fossify.messages.helpers.refreshMessages
import org.fossify.messages.models.Message
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * «Send delay»: a message waits for the chosen time and can be edited or cancelled until then.
 *
 * It is stored like a scheduled message (so it survives the app being closed) and its id is listed in
 * `Config.delayedSendIds`. [sendNow] and [cancel] are synchronized: a message is sent or cancelled exactly once,
 * whichever of the in-app timer, the alarm or the user comes first. All functions block: call them off the main thread.
 */
object DelayedSend {
    private val timer = Executors.newSingleThreadScheduledExecutor()

    fun isPending(context: Context, id: Long) = id.toString() in context.config.delayedSendIds

    /** When a message queued now goes out, in whole seconds (how messages store their time), rounded up. */
    fun dueSeconds(delaySeconds: Int) = ((System.currentTimeMillis() + delaySeconds * 1000L + 999L) / 1000L).toInt()

    /** [message] must have `isScheduled = true`, the real thread id and the time from [dueSeconds]. */
    @Synchronized
    fun queue(context: Context, message: Message) {
        // listed first: an unlisted pending message that is overdue gets removed as an expired scheduled message
        context.config.delayedSendIds = context.config.delayedSendIds + message.id.toString()
        context.messagesDB.insertOrUpdate(message)
        arm(context, message)
    }

    /** Starts the countdown: an alarm, which works even if the app is closed, and a more punctual in-app timer. */
    fun arm(context: Context, message: Message) {
        val app = context.applicationContext
        runCatching { app.scheduleMessage(message) }
        val wait = (message.millis() - System.currentTimeMillis()).coerceAtLeast(0L)
        timer.schedule({ runCatching { sendNow(app, message.id) } }, wait, TimeUnit.MILLISECONDS)
    }

    /** Sends a pending message. Does nothing if it has already been sent or cancelled. */
    @Synchronized
    fun sendNow(context: Context, id: Long) {
        if (!isPending(context, id)) return
        val message = find(context, id)
        if (message == null) { // deleted together with its conversation
            discard(context, id)
            return
        }

        val since = System.currentTimeMillis()
        val stored = try {
            context.sendMessageCompat(
                text = message.body,
                addresses = message.participants.getAddresses(),
                subId = message.subscriptionId,
                attachments = message.attachment?.attachments ?: emptyList()
            )
            message.isMMS || wasStored(context, since)
        } catch (e: Exception) {
            context.showErrorToast(e)
            false
        }
        discard(context, id) // only after sending: if the app dies in between, a message is repeated rather than lost

        // not message.threadId: a waiting message can have been moved to a temporary thread meanwhile
        val threadId = context.getThreadId(message.participants.getAddresses().toSet())
        if (stored) {
            context.getMessages(threadId, includeScheduledMessages = false, limit = 1).lastOrNull()
                ?.let { context.messagesDB.insertOrUpdate(it) }
            context.updateLastConversationMessage(threadId)
        } else {
            // nothing reached the phone's message store (for example: no longer the default SMS app): keep the text
            context.saveSmsDraft(message.body, threadId)
            context.notificationHelper.showSendingFailedNotification(message.participants.getThreadTitle(), threadId)
        }
        refreshMessages()
        refreshConversations()
    }

    /** Stops a pending message and returns it, or null if it is too late (already sent or cancelled). */
    @Synchronized
    fun cancel(context: Context, id: Long): Message? {
        if (!isPending(context, id)) return null
        val message = find(context, id)
        discard(context, id)
        return message
    }

    private fun find(context: Context, id: Long) = context.messagesDB.getAllScheduledMessages().firstOrNull { it.id == id }

    private fun discard(context: Context, id: Long) {
        context.deleteScheduledMessage(id)
        context.cancelScheduleSendPendingIntent(id)
        context.config.delayedSendIds = context.config.delayedSendIds - id.toString()
    }

    private fun wasStored(context: Context, since: Long) = try {
        context.contentResolver.query(
            Sms.CONTENT_URI, arrayOf(Sms._ID), "${Sms.DATE} >= ? AND ${Sms.TYPE} != ${Sms.MESSAGE_TYPE_INBOX}",
            arrayOf(since.toString()), null
        )?.use { it.count > 0 } ?: true
    } catch (_: Exception) {
        true // cannot tell: do not report a failure that may not have happened
    }
}
