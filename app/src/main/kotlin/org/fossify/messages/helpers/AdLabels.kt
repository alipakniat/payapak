package org.fossify.messages.helpers

import android.content.Context
import org.fossify.messages.R

/** The three strictness levels offered to the user: a higher threshold hides fewer messages. */
enum class AdStrictness(val threshold: Float, val shortName: Int, val description: Int) {
    CAUTIOUS(0.97f, R.string.ad_sensitivity_short_cautious, R.string.ad_sensitivity_cautious),
    BALANCED(0.90f, R.string.ad_sensitivity_short_balanced, R.string.ad_sensitivity_balanced),
    AGGRESSIVE(0.70f, R.string.ad_sensitivity_short_aggressive, R.string.ad_sensitivity_aggressive);

    companion object {
        fun nearest(threshold: Float) = entries.minBy { kotlin.math.abs(it.threshold - threshold) }
    }
}

/** The label under a hidden message: why it was hidden and, for the filter's own judgement, its score. */
object AdReasonText {
    fun of(context: Context, reason: String, probability: Double?): String {
        val base = reason.removePrefix(OldMessageCleanup.REASON_PREFIX)
        val why = context.getString(
            when (base) {
                "MODEL_AD" -> R.string.ad_reason_model
                "ALWAYS_AD_SENDER" -> R.string.ad_reason_sender
                "KNOWN_AD_TEXT" -> R.string.ad_reason_text
                AdGarbage.REASON_USER_MARKED -> R.string.ad_reason_user
                else -> R.string.ad_reason_other
            }
        )
        val scored = probability?.let { "$why · ${AdConfidence.format(context, it)}" } ?: why
        return if (base == reason) scored else context.getString(R.string.cleanup_reason, scored)
    }
}
