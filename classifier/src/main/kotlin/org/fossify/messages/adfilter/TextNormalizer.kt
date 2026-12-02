package org.fossify.messages.adfilter

/**
 * Persian SMS normalizer. MUST stay byte-for-byte equivalent to scripts/textnorm.py (+ features.norm_addr).
 * Parity is enforced by ParityTest against vectors generated from the Python implementation.
 */
object TextNormalizer {
    private val ARABIC_TO_PERSIAN = mapOf(
        'ي' to 'ی', 'ك' to 'ک', 'ى' to 'ی', 'ۀ' to 'ه', 'ة' to 'ه', 'أ' to 'ا', 'إ' to 'ا', 'ؤ' to 'و',
    )
    private const val DIGITS_FROM = "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩"
    private const val DIGITS_TO = "01234567890123456789"

    /** Mirrors Python's str.isspace() / re `\s` for str patterns (Unicode White_Space + 0x1c..0x1f). */
    fun isPySpace(c: Char): Boolean = when (c.code) {
        0x09, 0x0a, 0x0b, 0x0c, 0x0d, 0x1c, 0x1d, 0x1e, 0x1f, 0x20, 0x85, 0xa0, 0x1680,
        in 0x2000..0x200a, 0x2028, 0x2029, 0x202f, 0x205f, 0x3000 -> true
        else -> false
    }

    private fun isStripped(c: Char): Boolean = when (c.code) {
        0x200c, 0x200d, 0x200e, 0x200f, 0x0640, in 0x064b..0x065f, 0x0670, 0xfeff -> true
        else -> false
    }

    fun normalize(text: String): String {
        val sb = StringBuilder(text.length)
        var pendingSpace = false
        for (ch in text) {
            var c = ARABIC_TO_PERSIAN[ch] ?: ch
            val di = DIGITS_FROM.indexOf(c)
            if (di >= 0) c = DIGITS_TO[di]
            if (isStripped(c)) continue          // removed BEFORE whitespace collapsing, like the Python regex sub
            if (isPySpace(c)) {
                pendingSpace = sb.isNotEmpty()    // leading whitespace dropped (strip)
            } else {
                if (pendingSpace) sb.append(' ')
                pendingSpace = false
                sb.append(c)
            }
        }
        return sb.toString().lowercase(java.util.Locale.ROOT)
    }

    /** Mirrors features.norm_addr: strip, remove ASCII spaces, +98 / 0098 -> 0. */
    fun normalizeAddress(address: String): String {
        var a = address.trim { isPySpace(it) }.replace(" ", "")
        if (a.startsWith("+98")) a = "0" + a.substring(3)
        else if (a.startsWith("0098")) a = "0" + a.substring(4)
        return a
    }
}
