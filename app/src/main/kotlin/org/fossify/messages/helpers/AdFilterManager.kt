package org.fossify.messages.helpers

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import org.fossify.commons.extensions.getMyContactsCursor
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.ContactLookupResult
import org.fossify.commons.helpers.SimpleContactsHelper
import org.fossify.messages.adfilter.AdFilter
import org.fossify.messages.adfilter.AdTextSignatures
import org.fossify.messages.adfilter.Action
import org.fossify.messages.adfilter.LinearModel
import org.fossify.messages.adfilter.Reason
import org.fossify.messages.adfilter.SenderPolicy
import org.fossify.messages.adfilter.TextNormalizer
import org.fossify.messages.adfilter.Verdict
import org.fossify.messages.extensions.config

/**
 * Glue between the pure-Kotlin :classifier module and the app. Loads the model, the bundled sender-policy list and
 * the known-advert fingerprints from assets/adfilter/ (all optional), resolves "known sender"
 * (contact, or the user has already written to them) and always FAILS OPEN: on any error the message is shown.
 */
object AdFilterManager {
    private const val MODEL_ASSET = "adfilter/model.bin"
    private const val POLICY_ASSET = "adfilter/sender_policy.csv"   // lines: address,trusted|content|ad
    private const val AD_TEXTS_ASSET = "adfilter/ad_texts.txt"      // fingerprints of known advert texts

    @Volatile private var loaded = false
    private var model: LinearModel? = null
    private var assetPolicy: Map<String, SenderPolicy> = emptyMap()
    private var adTexts: AdTextSignatures? = null

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loaded) return
        model = runCatching { context.assets.open(MODEL_ASSET).use { LinearModel.load(it) } }.getOrNull()
        assetPolicy = runCatching {
            context.assets.open(POLICY_ASSET).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.mapNotNull { line ->
                    val parts = line.trim().split(',')
                    val policy = parts.getOrNull(1)?.let { p -> SenderPolicy.entries.firstOrNull { it.name.equals(p, true) } }
                    if (parts.size >= 2 && policy != null && parts[0].isNotEmpty()) parts[0] to policy else null
                }.toMap()
            }
        }.getOrDefault(emptyMap())
        adTexts = runCatching {
            context.assets.open(AD_TEXTS_ASSET).bufferedReader(Charsets.UTF_8).useLines { AdTextSignatures.parse(it) }
        }.getOrNull()
        loaded = true
    }

    fun decide(context: Context, address: String, body: String, threadId: Long): Verdict = try {
        val config = context.config
        if (!config.adFilterEnabled) {
            Verdict(Action.SHOW, Reason.NO_MODEL)
        } else if (!context.hasPermission(PERMISSION_READ_CONTACTS)) {
            // without the contacts permission we cannot tell friends from strangers, and hiding a real message is
            // worse than showing an ad: do not filter at all
            Verdict(Action.SHOW, Reason.NO_MODEL)
        } else {
            ensureLoaded(context)
            val policy = policyFor(address, config.adTrustedSenders, config.adBlockedSenders)
            val known = isKnownSender(context, address, threadId)
            AdFilter(model, config.adFilterThreshold.toDouble(), adTexts).decide(address, body, known, policy)
        }
    } catch (_: Exception) {
        Verdict(Action.SHOW, Reason.NO_MODEL)
    }

    private fun policyFor(address: String, trusted: Set<String>, blocked: Set<String>): SenderPolicy? {
        val addr = TextNormalizer.normalizeAddress(address)
        return when {
            addr in trusted -> SenderPolicy.TRUSTED
            addr in blocked -> SenderPolicy.AD
            else -> assetPolicy[addr]
        }
    }

    /**
     * The rules of [decide] for many stored messages (the old-message cleanup), reading the settings and the list of
     * conversations the user has written in once. Null when it must not act: without the contacts permission friends
     * cannot be told from strangers. It works whether or not filtering of new messages is switched on.
     */
    fun bulkEvaluator(context: Context, threshold: Float): BulkEvaluator? {
        if (!context.hasPermission(PERMISSION_READ_CONTACTS)) return null
        ensureLoaded(context)
        return BulkEvaluator(context.applicationContext, AdFilter(model, threshold.toDouble(), adTexts))
    }

    /** Not thread-safe. Throws if the message store cannot be read; a failing contact lookup counts as "known". */
    class BulkEvaluator internal constructor(private val context: Context, private val filter: AdFilter) {
        private val trusted = context.config.adTrustedSenders
        private val blocked = context.config.adBlockedSenders
        private val writtenIn = threadsWrittenIn(context)
        private val inContacts = HashMap<String, Boolean>()

        fun evaluate(address: String, body: String, threadId: Long): Verdict {
            val verdict = filter.decide(address, body, knownSender = false, policy = policyFor(address, trusted, blocked))
            // the contact lookup is slow, so it is made only for messages that would be hidden: same result
            if (verdict.action != Action.GARBAGE) return verdict
            val known = threadId in writtenIn || inContacts.getOrPut(address) {
                runCatching { isInContacts(context, address) }.getOrDefault(true)
            }
            return if (known) Verdict(Action.SHOW, Reason.KNOWN_SENDER) else verdict
        }
    }

    /** Conversations holding any message the user wrote (sent, waiting or failed; SMS or picture message). */
    private fun threadsWrittenIn(context: Context): Set<Long> {
        val threads = HashSet<Long>()
        fun collect(uri: Uri, selection: String) {
            val cursor = context.contentResolver.query(uri, arrayOf(Telephony.Sms.THREAD_ID), selection, null, null)
            checkNotNull(cursor) { "cannot read the message store" }.use { while (it.moveToNext()) threads.add(it.getLong(0)) }
        }
        collect(Telephony.Sms.CONTENT_URI, "${Telephony.Sms.TYPE} NOT IN (${Telephony.Sms.MESSAGE_TYPE_INBOX}, ${Telephony.Sms.MESSAGE_TYPE_DRAFT})")
        collect(Telephony.Mms.CONTENT_URI, "${Telephony.Mms.MESSAGE_BOX} NOT IN (${Telephony.Mms.MESSAGE_BOX_INBOX}, ${Telephony.Mms.MESSAGE_BOX_DRAFTS})")
        return threads
    }

    private fun isInContacts(context: Context, address: String) =
        context.getMyContactsCursor(favoritesOnly = false, withPhoneNumbersOnly = true).use { cursor ->
            SimpleContactsHelper(context).existsSync(address, cursor) != ContactLookupResult.NotFound
        }

    /** Known = in the user's contacts, or the user has already sent a message in this thread. */
    private fun isKnownSender(context: Context, address: String, threadId: Long): Boolean {
        if (isInContacts(context, address)) return true
        return context.contentResolver.query(
            Telephony.Sms.Sent.CONTENT_URI, arrayOf(Telephony.Sms._ID), "${Telephony.Sms.THREAD_ID} = ?",
            arrayOf(threadId.toString()), null,
        )?.use { it.moveToFirst() } ?: false
    }
}
