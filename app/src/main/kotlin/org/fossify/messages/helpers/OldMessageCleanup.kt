package org.fossify.messages.helpers

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony.Mms
import android.provider.Telephony.Sms
import org.fossify.commons.extensions.notificationManager
import org.fossify.commons.models.PhoneNumber
import org.fossify.commons.models.SimpleContact
import org.fossify.messages.adfilter.Action
import org.fossify.messages.adfilter.Verdict
import org.fossify.messages.databases.MessagesDatabase
import org.fossify.messages.extensions.adVerdictsDB
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.getMMS
import org.fossify.messages.extensions.messagesDB
import org.fossify.messages.models.AdVerdict
import org.fossify.messages.models.HiddenMessageKey
import org.fossify.messages.models.Message
import org.fossify.messages.models.RecycleBinMessage
import java.util.concurrent.Executors

/**
 * Moving old adverts out of the inbox. [scan] only looks. [move] puts what the user left ticked into «Blocked ads»,
 * where messages moved this way stay until the user deletes them. [undo] brings them all back.
 *
 * Only received SMS are considered, with the rules of the receive path (contacts, people written to, trusted senders,
 * codes and bank messages are spared); pinned conversations are left alone too. One job runs at a time, in this
 * process-wide object, so leaving or rotating the screen does not restart it.
 */
object OldMessageCleanup {
    const val REASON_PREFIX = "CLEANUP_"

    /** The scan decides at the least strict level; the stricter ones are a subset (Verdict.hidesAt). */
    private const val SCAN_THRESHOLD = 0.70f
    private const val CHUNK = 500

    class Candidate(
        val id: Long, val threadId: Long, val address: String, val body: String, val dateMillis: Long,
        val read: Boolean, val subscriptionId: Int, val status: Int, val verdict: Verdict,
    )

    /** One conversation with adverts. [received] counts its visible received SMS, [candidates] is newest first. */
    class Sender(val threadId: Long, val address: String, val received: Int, val candidates: List<Candidate>)

    sealed class State {
        object Idle : State()
        class Working(val job: Job, val done: Int, val total: Int) : State()
        class Scanned(val senders: List<Sender>) : State()
        class Moved(val moved: Int, val skipped: Int) : State()
        class Restored(val count: Int) : State()
        class Failed(val noContactsPermission: Boolean) : State()
    }

    enum class Job { SCAN, MOVE, UNDO }

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var cancelled = false

    /** Read and written on the main thread only. */
    var state: State = State.Idle
        private set
    private var listener: ((State) -> Unit)? = null

    /** Conversations the user unticked on the result screen. */
    val unticked = HashSet<Long>()

    /** The level chosen on the result screen. It starts careful: many messages move at once. */
    var strictness = AdStrictness.CAUTIOUS

    fun observe(newListener: ((State) -> Unit)?) {
        listener = newListener
        newListener?.invoke(state)
    }

    fun reset() {
        if (state !is State.Working) publishOnMain(State.Idle)
    }

    fun cancelScan() {
        cancelled = true
    }

    fun scan(context: Context) = start(context, Job.SCAN) { app ->
        val evaluator = AdFilterManager.bulkEvaluator(app, SCAN_THRESHOLD)
            ?: return@start State.Failed(noContactsPermission = true)
        val hidden = app.messagesDB.getHiddenMessageKeys().filterNot { it.isMMS }.mapTo(HashSet()) { it.id }
        val pinned = app.config.pinnedConversations
        val received = HashMap<Long, Int>()
        val found = LinkedHashMap<Long, ArrayList<Candidate>>()
        val columns = arrayOf(Sms._ID, Sms.THREAD_ID, Sms.ADDRESS, Sms.BODY, Sms.DATE, Sms.READ, Sms.SUBSCRIPTION_ID, Sms.STATUS)
        val cursor = app.contentResolver.query(
            Sms.CONTENT_URI, columns, "${Sms.TYPE} = ${Sms.MESSAGE_TYPE_INBOX}", null, "${Sms.DATE} DESC"
        )
        checkNotNull(cursor) { "cannot read the message store" }.use {
            val total = it.count
            var done = 0
            while (it.moveToNext()) {
                if (cancelled) return@start State.Idle
                if (done++ % 100 == 0) publish(State.Working(Job.SCAN, done, total))
                val id = it.getLong(0)
                val threadId = it.getLong(1)
                val address = it.getString(2).orEmpty()
                if (id in hidden || threadId.toString() in pinned || address.isBlank()) continue
                received[threadId] = (received[threadId] ?: 0) + 1
                val body = it.getString(3).orEmpty()
                val verdict = evaluator.evaluate(address, body, threadId)
                if (verdict.action != Action.GARBAGE) continue
                found.getOrPut(threadId) { ArrayList() }.add(
                    Candidate(id, threadId, address, body, it.getLong(4), it.getInt(5) == 1, it.getInt(6), it.getInt(7), verdict)
                )
            }
        }
        unticked.clear()
        main.post { strictness = AdStrictness.CAUTIOUS }
        State.Scanned(found.map { (threadId, list) -> Sender(threadId, list.first().address, received[threadId] ?: list.size, list) })
    }

    /** Moves the messages of the ticked conversations that count as adverts at [threshold]. */
    fun move(context: Context) {
        val scanned = state as? State.Scanned ?: return
        val threshold = strictness.threshold
        val chosen = scanned.senders.filterNot { it.threadId in unticked }
            .flatMap { sender -> sender.candidates.filter { it.verdict.hidesAt(threshold.toDouble()) } }
        start(context, Job.MOVE) { app -> moveNow(app, chosen, threshold) }
    }

    private fun moveNow(app: Context, chosen: List<Candidate>, threshold: Float): State {
        // every message is decided again just before it moves: since the scan the user may have written to a sender,
        // trusted it, or pinned the conversation
        val evaluator = AdFilterManager.bulkEvaluator(app, threshold)
            ?: return State.Failed(noContactsPermission = true)
        val pinned = app.config.pinnedConversations
        val hidden = app.messagesDB.getHiddenMessageKeys()
        val hiddenSms = hidden.filterNot { it.isMMS }.mapTo(HashSet()) { it.id }
        val candidates = chosen.filter { it.id !in hiddenSms && it.threadId.toString() !in pinned }
        // An SMS whose number is taken by a cached picture message cannot be stored. Its whole conversation is left
        // alone: otherwise the list could lose a conversation that still has that message to show.
        val taken = candidates.map { it.id }.chunked(CHUNK).flatMap { app.messagesDB.getMmsIdsAmong(it) }.toHashSet()
        val blocked = candidates.filter { it.id in taken }.mapTo(HashSet()) { it.threadId }
        val movable = candidates.filterNot { it.threadId in blocked }
        publish(State.Working(Job.MOVE, 0, movable.size))

        // First, so that an interrupted move never hides a conversation that still has messages to show: the list
        // only lists conversations with a visible message in the app's own cache.
        val affected = movable.mapTo(HashSet()) { it.threadId }
        val hiddenAfterwards = hidden + movable.map { HiddenMessageKey(it.id, it.threadId, false) }
        cacheNewestVisible(app, hiddenAfterwards.filter { it.threadId in affected })

        val database = MessagesDatabase.getInstance(app)
        var moved = 0
        var done = 0
        for (chunk in movable.chunked(CHUNK)) {
            publish(State.Working(Job.MOVE, done, movable.size))
            val stored = storedDates(app, chunk.map { it.id })
            // skip what was deleted meanwhile, and decide again (see above)
            val batch = chunk.filter {
                stored[it.id] == it.dateMillis &&
                    evaluator.evaluate(it.address, it.body, it.threadId).action == Action.GARBAGE
            }
            val now = System.currentTimeMillis()
            database.runInTransaction {
                batch.forEach {
                    app.messagesDB.insertOrIgnore(it.toMessage())
                    app.messagesDB.insertRecycleBinEntry(RecycleBinMessage(it.id, now))
                    app.adVerdictsDB.insert(AdVerdict(it.id, REASON_PREFIX + it.verdict.reason.name, it.verdict.probabilityAd, now))
                }
            }
            markRead(app, batch.filterNot { it.read }.map { it.id })
            moved += batch.size
            done += chunk.size
        }
        movable.map { it.threadId }.distinct().forEach { app.notificationManager.cancel(it.hashCode()) }
        refreshConversations()
        refreshMessages()
        return State.Moved(moved, chosen.size - moved)
    }

    /** Puts every message the cleanup moved back, without marking any sender as trusted. */
    fun undo(context: Context) = start(context, Job.UNDO) { app ->
        val ids = app.adVerdictsDB.getCleanupMessageIds()
        val database = MessagesDatabase.getInstance(app)
        var done = 0
        for (chunk in ids.chunked(CHUNK)) {
            publish(State.Working(Job.UNDO, done, ids.size))
            database.runInTransaction {
                app.messagesDB.deleteFromRecycleBinIn(chunk)
                app.adVerdictsDB.deleteMany(chunk)
            }
            done += chunk.size
        }
        refreshConversations()
        refreshMessages()
        State.Restored(ids.size)
    }

    private fun cacheNewestVisible(app: Context, hiddenAfterwards: List<HiddenMessageKey>) {
        val newest = app.findLatestVisibleMessages(hiddenAfterwards.groupBy { it.threadId })
        newest.entries.filterNot { it.value.isMMS }.map { it.value.id }.chunked(CHUNK).forEach { ids ->
            val columns = arrayOf(Sms._ID, Sms.THREAD_ID, Sms.ADDRESS, Sms.BODY, Sms.DATE, Sms.READ, Sms.SUBSCRIPTION_ID, Sms.STATUS, Sms.TYPE)
            app.contentResolver.query(Sms.CONTENT_URI, columns, "${Sms._ID} IN (${ids.joinToString(",")})", null, null)?.use {
                while (it.moveToNext()) {
                    app.messagesDB.insertOrIgnore(
                        message(
                            id = it.getLong(0), threadId = it.getLong(1), address = it.getString(2).orEmpty(),
                            body = it.getString(3).orEmpty(), dateMillis = it.getLong(4), read = it.getInt(5) == 1,
                            subscriptionId = it.getInt(6), status = it.getInt(7), type = it.getInt(8),
                        )
                    )
                }
            }
        }
        newest.values.filter { it.isMMS }.forEach { picture ->
            app.getMMS(Uri.withAppendedPath(Mms.CONTENT_URI, picture.id.toString()))?.let { app.messagesDB.insertOrIgnore(it) }
        }
    }

    private fun storedDates(app: Context, ids: List<Long>): Map<Long, Long> {
        val dates = HashMap<Long, Long>()
        app.contentResolver.query(Sms.CONTENT_URI, arrayOf(Sms._ID, Sms.DATE), "${Sms._ID} IN (${ids.joinToString(",")})", null, null)
            ?.use { while (it.moveToNext()) dates[it.getLong(0)] = it.getLong(1) }
        return dates
    }

    /** Like a filtered incoming ad: no unread badge for hidden messages. */
    private fun markRead(app: Context, ids: List<Long>) {
        if (ids.isEmpty()) return
        try {
            val values = ContentValues().apply {
                put(Sms.READ, 1)
                put(Sms.SEEN, 1)
            }
            app.contentResolver.update(Sms.CONTENT_URI, values, "${Sms._ID} IN (${ids.joinToString(",")})", null)
            app.messagesDB.markReadMany(ids)
        } catch (_: Exception) {
        }
    }

    private fun Candidate.toMessage() = message(
        id = id, threadId = threadId, address = address, body = body, dateMillis = dateMillis, read = true,
        subscriptionId = subscriptionId, status = status, type = Sms.MESSAGE_TYPE_INBOX,
    )

    private fun message(
        id: Long, threadId: Long, address: String, body: String, dateMillis: Long, read: Boolean,
        subscriptionId: Int, status: Int, type: Int,
    ): Message {
        val participant = SimpleContact(
            rawId = 0, contactId = 0, name = address, photoUri = "",
            phoneNumbers = arrayListOf(PhoneNumber(value = address, type = 0, label = "", normalizedNumber = address)),
            birthdays = ArrayList(), anniversaries = ArrayList()
        )
        return Message(
            id = id, body = body, type = type, status = status, participants = arrayListOf(participant),
            date = (dateMillis / 1000).toInt(), read = read, threadId = threadId, isMMS = false, attachment = null,
            senderPhoneNumber = address, senderName = address, senderPhotoUri = "", subscriptionId = subscriptionId
        )
    }

    private fun start(context: Context, job: Job, work: (Context) -> State) {
        if (state is State.Working) return
        val app = context.applicationContext
        cancelled = false
        publishOnMain(State.Working(job, 0, 0))
        worker.execute {
            val result = try {
                work(app)
            } catch (_: Throwable) {
                refreshConversations()
                State.Failed(noContactsPermission = false)
            }
            publish(result)
        }
    }

    private fun publish(newState: State) {
        main.post { publishOnMain(newState) }
    }

    private fun publishOnMain(newState: State) {
        state = newState
        listener?.invoke(newState)
    }
}
