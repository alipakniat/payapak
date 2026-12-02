package org.fossify.messages.adfilter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AdFilterTest {
    private val model = TestSupport.toyModel()
    private val filter = AdFilter(model, threshold = 0.5)
    private val ad = "فروشگاه نمونه: تخفیف ویژه ۵۰ درصدی تا پایان هفته! لغو۱۱"

    @Test fun knownSenderIsNeverFiltered() =
        assertEquals(Reason.KNOWN_SENDER, filter.decide("3000111", ad, knownSender = true).reason)

    @Test fun trustedPolicyShowsAndAlwaysAdPolicyBlocks() {
        assertEquals(Action.SHOW, filter.decide("3000111", ad, false, SenderPolicy.TRUSTED).action)
        assertEquals(Verdict(Action.GARBAGE, Reason.ALWAYS_AD_SENDER), filter.decide("3000111", "سلام", false, SenderPolicy.AD))
    }

    @Test fun safetyNetBeatsAlwaysAdPolicy() {
        // a sender the user (or the policy list) calls "ad" must still get its OTP / bank messages through
        val otp = filter.decide("3000111", "کد تایید شما: 48213 این کد را به هیچکس ندهید", false, SenderPolicy.AD)
        assertEquals(Verdict(Action.SHOW, Reason.SAFETY_NET), otp)
    }

    @Test fun knownBeatsAlwaysAdPolicy() =
        assertEquals(Action.SHOW, filter.decide("3000111", ad, knownSender = true, policy = SenderPolicy.AD).action)

    @Test fun otpAndBankTransactionsAreNeverHiddenFromUnknownSenders() {
        val otp = filter.decide("10008888", "کد تایید شما: 48213 تخفیف ویژه لغو۱۱", false)
        assertEquals(Verdict(Action.SHOW, Reason.SAFETY_NET), otp)
        val txn = filter.decide("BANKTEST", "برداشت 1,500,000 ریال از حساب شما انجام شد. مانده: 12,300,000 ریال", false)
        assertEquals(Reason.SAFETY_NET, txn.reason)
    }

    @Test fun modelBlocksObviousAdAndShowsNormalMessage() {
        val a = filter.decide("3000111", ad, false)
        assertEquals(Action.GARBAGE, a.action); assertNotNull(a.probabilityAd)
        val n = filter.decide("09122223344", "ممنون که خبر دادی. من تا نیم ساعت دیگه می‌رسم", false)
        assertEquals(Action.SHOW, n.action)
        assertTrue(n.probabilityAd!! < 0.5)
    }

    @Test fun highThresholdTurnsBlockIntoShow() =
        assertEquals(Reason.MODEL_UNCERTAIN, AdFilter(model, threshold = 0.9999).decide("3000111", ad, false).reason)

    @Test fun withoutModelEverythingIsShown() =
        assertEquals(Reason.NO_MODEL, AdFilter(null).decide("3000111", ad, false).reason)
}
