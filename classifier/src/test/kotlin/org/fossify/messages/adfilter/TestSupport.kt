package org.fossify.messages.adfilter

internal object TestSupport {
    fun toyModel(): LinearModel =
        checkNotNull(javaClass.getResourceAsStream("/toy_model.bin")) { "toy_model.bin missing" }.use { LinearModel.load(it) }

    fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r'); '\\' -> sb.append('\\')
                    else -> sb.append(c).append(s[i + 1])
                }
                i += 2
            } else { sb.append(c); i++ }
        }
        return sb.toString()
    }

    class Vector(val address: String, val body: String, val normalized: String, val addrNorm: String,
                 val kind: String, val flags: String, val meta: String, val pAd: Double)

    fun vectors(): List<Vector> =
        checkNotNull(javaClass.getResourceAsStream("/parity_vectors.tsv")).bufferedReader(Charsets.UTF_8).readLines()
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                val f = line.split('\t')
                require(f.size == 8) { "bad vector line (${f.size} fields)" }
                Vector(unescape(f[0]), unescape(f[1]), unescape(f[2]), unescape(f[3]), f[4], f[5], unescape(f[6]), f[7].toDouble())
            }
}
