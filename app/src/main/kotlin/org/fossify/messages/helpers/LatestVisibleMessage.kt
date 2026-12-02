package org.fossify.messages.helpers

import android.content.Context
import android.net.Uri
import android.provider.Telephony.Mms
import android.provider.Telephony.Sms
import org.fossify.messages.extensions.getMmsAttachment
import org.fossify.messages.models.HiddenMessageKey

/** What a conversation row shows: the time (seconds) and text of one message. */
data class LatestMessage(val dateSeconds: Long, val snippet: String)

data class VisibleMessage(val id: Long, val dateSeconds: Long, val isMMS: Boolean)

/**
 * Android's conversation table counts every message in the phone's SMS store. A hidden one (a blocked ad, or a message
 * in the recycle bin) would therefore move its conversation to the top and put its own time, or even its text, on the
 * row. For conversations with hidden messages the row is taken from the newest message that is still visible.
 *
 * Conversations with no visible message are absent (the list hides them), as is everything if the store cannot be read.
 * The cost is one query for SMS and one for picture messages however many conversations there are: after a cleanup of
 * old adverts there can be thousands.
 */
fun Context.findLatestVisibleMessages(hidden: Map<Long, List<HiddenMessageKey>>): Map<Long, VisibleMessage> {
    if (hidden.isEmpty()) return emptyMap()
    val threads = hidden.keys.joinToString(",")
    val keys = hidden.values.flatten()
    val newest = HashMap<Long, VisibleMessage>()

    fun look(uri: Uri, selection: String, isMms: Boolean, hiddenIds: Set<Long>) {
        try {
            contentResolver.query(uri, arrayOf("_id", "thread_id", "date"), selection, null, "date DESC")?.use {
                while (it.moveToNext()) {
                    val id = it.getLong(0)
                    val thread = it.getLong(1)
                    // SMS dates are in milliseconds, picture message dates already in seconds
                    val seconds = if (isMms) it.getLong(2) else it.getLong(2) / 1000
                    val known = newest[thread]
                    if (id !in hiddenIds && (known == null || known.dateSeconds < seconds)) {
                        newest[thread] = VisibleMessage(id, seconds, isMms)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    look(
        uri = Sms.CONTENT_URI,
        selection = "${Sms.THREAD_ID} IN ($threads) AND ${Sms.TYPE} != ${Sms.MESSAGE_TYPE_DRAFT}",
        isMms = false, hiddenIds = keys.filterNot { it.isMMS }.mapTo(HashSet()) { it.id },
    )
    look(
        uri = Mms.CONTENT_URI,
        selection = "${Mms.THREAD_ID} IN ($threads) AND ${Mms.MESSAGE_BOX} != ${Mms.MESSAGE_BOX_DRAFTS}",
        isMms = true, hiddenIds = keys.filter { it.isMMS }.mapTo(HashSet()) { it.id },
    )
    return newest
}

/** [findLatestVisibleMessages] with the text of each message. */
fun Context.getLatestVisibleMessages(hidden: Map<Long, List<HiddenMessageKey>>): Map<Long, LatestMessage> {
    val newest = findLatestVisibleMessages(hidden)
    val bodies = HashMap<Long, String>()
    newest.values.filterNot { it.isMMS }.map { it.id }.chunked(500).forEach { ids ->
        try {
            contentResolver.query(Sms.CONTENT_URI, arrayOf(Sms._ID, Sms.BODY), "${Sms._ID} IN (${ids.joinToString(",")})", null, null)
                ?.use { while (it.moveToNext()) bodies[it.getLong(0)] = it.getString(1).orEmpty() }
        } catch (_: Exception) {
        }
    }
    return newest.mapValues { (_, message) ->
        val text = if (message.isMMS) runCatching { getMmsAttachment(message.id).text }.getOrDefault("") else bodies[message.id].orEmpty()
        LatestMessage(message.dateSeconds, text)
    }
}
