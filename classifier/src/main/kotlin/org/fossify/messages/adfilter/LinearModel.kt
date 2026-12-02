package org.fossify.messages.adfilter

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Char-n-gram TF-IDF + logistic regression, reimplementing scikit-learn's
 *   TfidfVectorizer(analyzer='char_wb', ngram_range=(2,5), sublinear_tf=True)   [text]
 *   TfidfVectorizer(analyzer='word', token_pattern=r'\S+', lowercase=False)    [meta tokens]
 * hstack'ed, followed by LogisticRegression. Each vectorizer is L2-normalized separately (as in sklearn).
 * Binary format is written by scripts/export_model.py.
 */
class LinearModel private constructor(
    private val intercept: Double,
    private val charIndex: HashMap<String, Int>,
    private val charIdf: FloatArray,
    private val charWeight: FloatArray,
    private val metaIndex: HashMap<String, Int>,
    private val metaIdf: FloatArray,
    private val metaWeight: FloatArray,
) {
    /** Probability that the message is an ad. [normalized] comes from [TextNormalizer.normalize]; [meta] from [Features.metaString]. */
    fun probabilityAd(normalized: String, meta: String): Double {
        val z = intercept + charContribution(normalized) + metaContribution(meta)
        return 1.0 / (1.0 + exp(-z))
    }

    private fun charContribution(normalized: String): Double {
        val counts = HashMap<Int, Int>()
        charWbNgrams(normalized) { gram -> charIndex[gram]?.let { counts.merge(it, 1, Int::plus) } }
        var sumSq = 0.0
        var dot = 0.0
        for ((idx, c) in counts) {
            val v = (1.0 + ln(c.toDouble())) * charIdf[idx]
            sumSq += v * v
            dot += v * charWeight[idx]
        }
        return if (sumSq > 0.0) dot / sqrt(sumSq) else 0.0
    }

    private fun metaContribution(meta: String): Double {
        val counts = HashMap<Int, Int>()
        for (tok in meta.split(' ')) if (tok.isNotEmpty()) metaIndex[tok]?.let { counts.merge(it, 1, Int::plus) }
        var sumSq = 0.0
        var dot = 0.0
        for ((idx, c) in counts) {
            val v = c * metaIdf[idx].toDouble()
            sumSq += v * v
            dot += v * metaWeight[idx]
        }
        return if (sumSq > 0.0) dot / sqrt(sumSq) else 0.0
    }

    companion object {
        /**
         * sklearn's _char_wb_ngrams, operating on Unicode CODE POINTS (Python str semantics), not UTF-16 units.
         * Words are padded with a space on both sides; for each n in 2..5 all windows are emitted; a word shorter
         * than n is emitted once (as a shorter slice) and ends the loop.
         */
        fun charWbNgrams(text: String, emit: (String) -> Unit) {
            for (word in text.split(' ')) {
                if (word.isEmpty()) continue
                val cps = IntArray(word.codePointCount(0, word.length) + 2)
                cps[0] = ' '.code
                var i = 1
                var p = 0
                while (p < word.length) {
                    val cp = word.codePointAt(p)
                    cps[i++] = cp
                    p += Character.charCount(cp)
                }
                cps[cps.size - 1] = ' '.code
                val wLen = cps.size
                for (n in 2..5) {
                    var offset = 0
                    emit(slice(cps, offset, minOf(offset + n, wLen)))
                    while (offset + n < wLen) {
                        offset++
                        emit(slice(cps, offset, minOf(offset + n, wLen)))
                    }
                    if (offset == 0) break
                }
            }
        }

        private fun slice(cps: IntArray, from: Int, to: Int): String {
            val sb = StringBuilder(to - from)
            for (k in from until to) sb.appendCodePoint(cps[k])
            return sb.toString()
        }

        fun load(input: InputStream): LinearModel = DataInputStream(BufferedInputStream(input, 1 shl 16)).use { d ->
            val magic = ByteArray(4).also { d.readFully(it) }
            require(String(magic, Charsets.US_ASCII) == "ADM1") { "not an ad-filter model file" }
            require(d.readInt() == 1) { "unsupported model version" }
            val intercept = d.readDouble()
            val nChar = d.readInt()
            val nMeta = d.readInt()
            fun section(n: Int): Triple<HashMap<String, Int>, FloatArray, FloatArray> {
                val index = HashMap<String, Int>(n * 2)
                val idf = FloatArray(n)
                val w = FloatArray(n)
                for (i in 0 until n) {
                    val len = d.readUnsignedShort()
                    val bytes = ByteArray(len).also { d.readFully(it) }
                    index[String(bytes, Charsets.UTF_8)] = i
                    idf[i] = d.readFloat()
                    w[i] = d.readFloat()
                }
                return Triple(index, idf, w)
            }
            val (ci, cidf, cw) = section(nChar)
            val (mi, midf, mw) = section(nMeta)
            LinearModel(intercept, ci, cidf, cw, mi, midf, mw)
        }
    }
}
