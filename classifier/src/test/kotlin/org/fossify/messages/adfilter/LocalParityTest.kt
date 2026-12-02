package org.fossify.messages.adfilter

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * LOCAL-ONLY check against the REAL model and REAL messages. Runs only when both env vars are set:
 *   ADFILTER_MODEL=<model.bin>  ADFILTER_LOCAL_PARITY=<parity_local.tsv>
 * Never prints message text — only counts and row indices.
 */
class LocalParityTest {
    @Test fun realModelMatchesPythonOnRealMessages() {
        val modelPath = System.getenv("ADFILTER_MODEL")
        val parityPath = System.getenv("ADFILTER_LOCAL_PARITY")
        if (modelPath == null || parityPath == null) { println("LocalParityTest skipped (env vars not set)"); return }
        val t0 = System.nanoTime()
        val model = File(modelPath).inputStream().use { LinearModel.load(it) }
        val loadMs = (System.nanoTime() - t0) / 1_000_000
        var n = 0; var flagBad = 0; var pBad = 0; var worst = 0.0
        val badRows = mutableListOf<Int>()
        val t1 = System.nanoTime()
        File(parityPath).forEachLine(Charsets.UTF_8) { line ->
            val f = line.split('\t'); if (f.size != 4) return@forEachLine
            val body = TestSupport.unescape(f[1])
            val addr = TextNormalizer.normalizeAddress(TestSupport.unescape(f[0]))
            val text = TextNormalizer.normalize(body)
            val flags = Features.flags(text)
            val p = model.probabilityAd(text, Features.metaString(addr, text, flags))
            val d = abs(p - f[3].toDouble()); worst = maxOf(worst, d)
            if (flags.bits() != f[2]) { flagBad++; if (badRows.size < 10) badRows.add(n) }
            if (d > 1e-4) { pBad++; if (badRows.size < 10) badRows.add(n) }
            n++
        }
        val perMsgUs = (System.nanoTime() - t1) / 1000 / maxOf(n, 1)
        println("LocalParity: rows=$n flagMismatches=$flagBad probMismatches=$pBad maxDiff=$worst loadMs=$loadMs scoreMicrosPerMsg=$perMsgUs badRows=$badRows")
        assertEquals(0, flagBad + pBad, "mismatches: flags=$flagBad prob=$pBad (rows $badRows)")
    }
}
