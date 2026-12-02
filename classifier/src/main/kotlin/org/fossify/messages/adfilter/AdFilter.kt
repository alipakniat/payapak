package org.fossify.messages.adfilter

enum class SenderPolicy { TRUSTED, CONTENT, AD }

enum class Action { SHOW, GARBAGE }

enum class Reason {
    KNOWN_SENDER,       // contact / user has written to them / marked "not ad": never filtered
    TRUSTED_SENDER,     // sender policy: trusted
    ALWAYS_AD_SENDER,   // sender policy: always ad
    SAFETY_NET,         // OTP or bank-transaction pattern: never hidden, even from unknown senders
    KNOWN_AD_TEXT,      // same text as a known advert, whatever number it comes from
    MODEL_AD,           // model probability >= threshold
    MODEL_UNCERTAIN,    // below threshold: shown (hiding a real SMS is worse than showing an ad)
    NO_MODEL,           // model not available: show everything
}

data class Verdict(val action: Action, val reason: Reason, val probabilityAd: Double? = null) {
    /**
     * Whether the message is hidden at [threshold], for a verdict reached with that threshold or a lower one. Used to
     * decide once and then compare strictness levels: only the model's verdicts depend on the threshold.
     */
    fun hidesAt(threshold: Double) =
        action == Action.GARBAGE && (reason != Reason.MODEL_AD || (probabilityAd ?: 0.0) >= threshold)
}

/**
 * Decision pipeline for an incoming SMS. Order matters (first decisive stage wins):
 * known sender -> trusted sender -> safety net -> always-ad sender -> known advert text -> model.
 */
class AdFilter(
    private val model: LinearModel?,
    private val threshold: Double = DEFAULT_THRESHOLD,
    private val adTexts: AdTextSignatures? = null,
) {

    fun decide(address: String, body: String, knownSender: Boolean, policy: SenderPolicy? = null): Verdict {
        if (knownSender) return Verdict(Action.SHOW, Reason.KNOWN_SENDER)
        if (policy == SenderPolicy.TRUSTED) return Verdict(Action.SHOW, Reason.TRUSTED_SENDER)
        val text = TextNormalizer.normalize(body)
        val flags = Features.flags(text)
        // the safety net outranks even an "always ad" sender: a real code or bank message must never be hidden
        if (flags.otp || flags.txn) return Verdict(Action.SHOW, Reason.SAFETY_NET)
        if (policy == SenderPolicy.AD) return Verdict(Action.GARBAGE, Reason.ALWAYS_AD_SENDER)
        if (adTexts?.matches(text) == true) return Verdict(Action.GARBAGE, Reason.KNOWN_AD_TEXT)
        val m = model ?: return Verdict(Action.SHOW, Reason.NO_MODEL)
        val addr = TextNormalizer.normalizeAddress(address)
        val p = m.probabilityAd(text, Features.metaString(addr, text, flags))
        return if (p >= threshold) Verdict(Action.GARBAGE, Reason.MODEL_AD, p) else Verdict(Action.SHOW, Reason.MODEL_UNCERTAIN, p)
    }

    companion object {
        const val DEFAULT_THRESHOLD = 0.9
    }
}
