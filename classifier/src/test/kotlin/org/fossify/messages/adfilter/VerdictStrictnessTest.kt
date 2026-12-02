package org.fossify.messages.adfilter

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VerdictStrictnessTest {
    @Test fun modelVerdictsDependOnTheStrictness() {
        val verdict = Verdict(Action.GARBAGE, Reason.MODEL_AD, 0.93)
        assertTrue(verdict.hidesAt(0.70))
        assertTrue(verdict.hidesAt(0.93))
        assertFalse(verdict.hidesAt(0.97))
    }

    @Test fun rulesAboutSenderOrTextHideAtEveryStrictness() {
        assertTrue(Verdict(Action.GARBAGE, Reason.ALWAYS_AD_SENDER).hidesAt(0.99))
        assertTrue(Verdict(Action.GARBAGE, Reason.KNOWN_AD_TEXT).hidesAt(0.99))
    }

    @Test fun aShownMessageIsNeverHidden() {
        assertFalse(Verdict(Action.SHOW, Reason.SAFETY_NET).hidesAt(0.0))
        assertFalse(Verdict(Action.SHOW, Reason.MODEL_UNCERTAIN, 0.8).hidesAt(0.7))
        assertFalse(Verdict(Action.SHOW, Reason.KNOWN_SENDER).hidesAt(0.0))
    }

    /** The stored verdict of a low threshold must agree with a fresh decision at a higher one. */
    @Test fun decidingOnceAgreesWithDecidingAtEachStrictness() {
        val texts = listOf("تخفیف ویژه فروشگاه", "کد تایید شما: 48213", "سلام، فردا می‌بینمت")
        val filter = { threshold: Double -> AdFilter(model = null, threshold = threshold) }
        for (text in texts) for (policy in listOf(null, SenderPolicy.AD, SenderPolicy.TRUSTED)) {
            val once = filter(0.7).decide("3000123", text, knownSender = false, policy = policy)
            for (t in listOf(0.7, 0.9, 0.97)) {
                val fresh = filter(t).decide("3000123", text, knownSender = false, policy = policy)
                assertTrue(once.hidesAt(t) == (fresh.action == Action.GARBAGE), "$policy at $t")
            }
        }
    }
}
