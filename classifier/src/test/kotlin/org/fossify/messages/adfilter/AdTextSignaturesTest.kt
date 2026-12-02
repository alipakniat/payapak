package org.fossify.messages.adfilter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdTextSignaturesTest {
    private val ad = "مشترک گرامی، در فروشگاه نمونه گوشی و مودم را با قیمت ۱۲۵۰۰۰۰ تومان و ارسال رایگان تا ۱۵ آذر بخرید: shop.example.ir/a1"
    private fun normalized(text: String) = TextNormalizer.normalize(text)
    private val signatures = AdTextSignatures(listOf(AdTextSignatures.fingerprint(normalized(ad))))

    @Test fun matchesTheSameTextWithOtherNumbersAndLink() {
        val copy = ad.replace("۱۲۵۰۰۰۰", "990,000").replace("۱۵ آذر", "۳۰ آذر").replace("shop.example.ir/a1", "https://other.example.com/x?y=2")
        assertTrue(signatures.matches(normalized(copy)))
    }

    @Test fun matchesTheTextInsideALongerMessage() =
        assertTrue(signatures.matches(normalized("سلام دوست عزیز. $ad برای اطلاعات بیشتر با ما تماس بگیرید")))

    @Test fun doesNotMatchADifferentTextOnTheSameSubject() =
        assertFalse(signatures.matches(normalized("مشترک گرامی، صورت‌حساب این دوره شما صادر شد. برای مشاهده جزئیات به پنل کاربری مراجعه کنید")))

    @Test fun shortTextsAreNeverStoredOrMatched() {
        val short = "تخفیف ویژه فقط امروز"
        val onlyShort = AdTextSignatures(listOf(AdTextSignatures.fingerprint(normalized(short))))
        assertEquals(0, onlyShort.size)
        assertFalse(onlyShort.matches(normalized(short)))
    }

    @Test fun survivesTheFileFormat() {
        val line = AdTextSignatures.format(AdTextSignatures.fingerprint(normalized(ad)))
        assertTrue(AdTextSignatures.parse(sequenceOf("# comment", "", line)).matches(normalized(ad)))
    }

    @Test fun hashesAreStableAcrossVersions() =
        // the shipped signature file stores hashes: changing the algorithm would silently disable every signature
        assertEquals("a63947c27151dd91", AdTextSignatures.format(AdTextSignatures.fingerprint("one two three")))

    @Test fun filterBlocksAKnownAdTextFromAnyNumberButKeepsTheSafetyRules() {
        val filter = AdFilter(model = null, adTexts = signatures)
        assertEquals(Verdict(Action.GARBAGE, Reason.KNOWN_AD_TEXT), filter.decide("09123334455", ad, false))
        assertEquals(Reason.KNOWN_SENDER, filter.decide("09123334455", ad, knownSender = true).reason)
        assertEquals(Reason.TRUSTED_SENDER, filter.decide("09123334455", ad, false, SenderPolicy.TRUSTED).reason)
        assertEquals(Reason.SAFETY_NET, filter.decide("09123334455", "$ad کد تایید شما: 48213", false).reason)
    }
}
