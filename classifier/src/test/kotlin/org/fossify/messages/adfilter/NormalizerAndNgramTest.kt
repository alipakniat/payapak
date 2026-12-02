package org.fossify.messages.adfilter

import kotlin.test.Test
import kotlin.test.assertEquals

class NormalizerAndNgramTest {
    @Test fun arabicLettersAndDigitsAreUnified() =
        assertEquals("کد تایید 123", TextNormalizer.normalize("كد تاييد ۱۲۳"))

    @Test fun zwnjTatweelAndDiacriticsAreRemoved() {
        assertEquals("میخواهم", TextNormalizer.normalize("می‌خواهم"))
        assertEquals("تخفیف", TextNormalizer.normalize("تخفیـــف"))
        assertEquals("سلام", TextNormalizer.normalize("سَلام"))
    }

    @Test fun whitespaceIsCollapsedTrimmedAndNbspCounts() {
        assertEquals("a b c", TextNormalizer.normalize("  a  \n\tb   c  "))
        assertEquals("", TextNormalizer.normalize("   "))
    }

    @Test fun addressNormalization() {
        assertEquals("09121112233", TextNormalizer.normalizeAddress("+989121112233"))
        assertEquals("09121112233", TextNormalizer.normalizeAddress("0098 912 111 2233"))
        assertEquals("30001234", TextNormalizer.normalizeAddress(" 3000 1234 "))
    }

    private fun grams(s: String) = buildList { LinearModel.charWbNgrams(s) { add(it) } }

    @Test fun charWbMatchesSklearnSemantics() {
        // sklearn: word "a" -> " a " ; n=2: " a","a " ; n=3: " a " (shorter-than-n slice emitted once, then stop)
        assertEquals(listOf(" a", "a ", " a "), grams("a"))
        assertEquals(listOf(" ab", "ab ").let { listOf(" a", "ab", "b ") + it + listOf(" ab ") }, grams("ab"))
        assertEquals(emptyList(), grams(""))
    }

    @Test fun ngramsUseCodePointsNotUtf16Units() {
        // one emoji (surrogate pair) must count as ONE character: " 😀 " -> n=2: " 😀", "😀 " ; n=3: " 😀 "
        assertEquals(listOf(" 😀", "😀 ", " 😀 "), grams("😀"))
    }
}
