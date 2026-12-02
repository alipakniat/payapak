package org.fossify.messages.adfilter

import java.util.regex.Pattern

/**
 * "The same advert from another number": fingerprints of known advert texts.
 *
 * A text is reduced to the hashes of its word triples, with links and numbers masked, so the same advert with another
 * price, code or link still matches. A message matches when it contains at least [MATCH_SHARE] of one fingerprint.
 * Texts shorter than [MIN_TRIPLES] triples are neither stored nor matched: they are too generic to identify anything.
 */
class AdTextSignatures(signatures: List<Set<Long>>) {
    private val signatures = signatures.filter { it.size >= MIN_TRIPLES }
    val size: Int get() = signatures.size

    /** [normalized] must already have gone through [TextNormalizer.normalize]. */
    fun matches(normalized: String): Boolean {
        if (signatures.isEmpty()) return false
        val triples = fingerprint(normalized)
        if (triples.size < MIN_TRIPLES) return false
        return signatures.any { signature -> signature.count { it in triples } >= MATCH_SHARE * signature.size }
    }

    companion object {
        const val MATCH_SHARE = 0.7
        const val MIN_TRIPLES = 8

        private val LINK = Pattern.compile(
            "https?://[^ ]+|www\\.[^ ]+|(?:[a-z0-9\\-]+\\.)+(?:ir|com|net|org|me|ly|co|xyz|top|ink|click|link|app|shop)(?:/[^ ]*)?(?![a-z0-9])",
        )
        private val NUMBER = Pattern.compile("[0-9]+(?:[,./٫٬:][0-9]+)*")
        private val WORD = Pattern.compile("[\\p{L}\\p{N}]+")

        fun fingerprint(normalized: String): Set<Long> {
            val masked = NUMBER.matcher(LINK.matcher(normalized).replaceAll(" url ")).replaceAll("0")
            val matcher = WORD.matcher(masked)
            val words = ArrayList<String>()
            while (matcher.find()) words.add(matcher.group())
            return (0..words.size - 3).mapTo(HashSet()) { hash(words[it] + " " + words[it + 1] + " " + words[it + 2]) }
        }

        /** 64-bit FNV-1a over UTF-8: stable across platforms and app versions, unlike String.hashCode's 32 bits. */
        private fun hash(text: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (b in text.toByteArray(Charsets.UTF_8)) {
                h = (h xor (b.toLong() and 0xff)) * 0x100000001b3L
            }
            return h
        }

        /** One signature per line: hexadecimal hashes separated by spaces. Blank lines and `#` comments are skipped. */
        fun parse(lines: Sequence<String>) = AdTextSignatures(
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { line -> line.split(' ').mapTo(HashSet()) { java.lang.Long.parseUnsignedLong(it, 16) } as Set<Long> }
                .toList(),
        )

        fun format(signature: Set<Long>): String = signature.sorted().joinToString(" ") { java.lang.Long.toHexString(it) }
    }
}
