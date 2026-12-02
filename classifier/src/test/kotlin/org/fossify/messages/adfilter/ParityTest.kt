package org.fossify.messages.adfilter

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Kotlin must reproduce the Python reference (scripts/features.py + sklearn) on every vector. */
class ParityTest {
    private val vectors = TestSupport.vectors()
    private val model = TestSupport.toyModel()

    @Test fun vectorsAreLoaded() = assertTrue(vectors.size >= 40, "only ${vectors.size} vectors")

    @Test fun normalizedTextMatchesPython() = vectors.forEachIndexed { i, v ->
        assertEquals(v.normalized, TextNormalizer.normalize(v.body), "normalize() mismatch on vector #$i")
    }

    @Test fun addressNormalizationAndKindMatchPython() = vectors.forEachIndexed { i, v ->
        val a = TextNormalizer.normalizeAddress(v.address)
        assertEquals(v.addrNorm, a, "normalizeAddress() mismatch on vector #$i")
        assertEquals(v.kind, Features.senderKind(a), "senderKind() mismatch on vector #$i")
    }

    @Test fun flagsAndMetaMatchPython() = vectors.forEachIndexed { i, v ->
        val flags = Features.flags(v.normalized)
        assertEquals(v.flags, flags.bits(), "flags mismatch on vector #$i")
        assertEquals(v.meta, Features.metaString(v.addrNorm, v.normalized, flags), "meta string mismatch on vector #$i")
    }

    @Test fun probabilityMatchesPython() {
        var worst = 0.0
        vectors.forEachIndexed { i, v ->
            val p = model.probabilityAd(v.normalized, v.meta)
            worst = maxOf(worst, abs(p - v.pAd))
            assertTrue(abs(p - v.pAd) < 1e-4, "p mismatch on vector #$i: kotlin=$p python=${v.pAd}")
        }
        println("max |p_kotlin - p_python| = $worst over ${vectors.size} vectors")
    }
}
