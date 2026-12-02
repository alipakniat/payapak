package org.fossify.messages.adfilter

import java.io.File
import java.util.Base64

/**
 * Local developer tool behind scripts/block_sender.py. Prints counts only, never message text.
 *
 *   add   <texts.b64> <ad_texts.txt>                  adds a signature for every text (one base64 text per line)
 *   check <inbox.tsv> <sender_policy.csv> <ad_texts.txt> <model.bin> <sender>
 *         runs the app's decision pipeline over received messages (lines: base64 address TAB base64 text)
 *   cleanup <rows.tsv> <sender_policy.csv> <ad_texts.txt> <model.bin>
 *         what the old-message cleanup would move at each strictness (lines: base64 address TAB base64 text TAB
 *         known sender 0|1 TAB label ad|normal|-)
 */
fun main(args: Array<String>) {
    fun decode(s: String) = String(Base64.getDecoder().decode(s), Charsets.UTF_8)
    when (args.firstOrNull()) {
        "add" -> {
            val out = File(args[2])
            val lines = LinkedHashSet<String>()
            if (out.exists()) out.readLines().filterTo(lines) { it.isNotBlank() && !it.startsWith("#") }
            val before = lines.size
            var tooShort = 0
            File(args[1]).readLines().filter { it.isNotBlank() }.forEach { encoded ->
                val signature = AdTextSignatures.fingerprint(TextNormalizer.normalize(decode(encoded)))
                if (signature.size < AdTextSignatures.MIN_TRIPLES) tooShort++ else lines.add(AdTextSignatures.format(signature))
            }
            out.writeText("# fingerprints of known advert texts; written by scripts/block_sender.py\n" + lines.joinToString("") { "$it\n" })
            println("signatures: $before -> ${lines.size} (texts too short to fingerprint: $tooShort)")
        }

        "check" -> {
            val rows = File(args[1]).readLines().map { it.split('\t') }.map { decode(it[0]) to decode(it[1]) }
            val policy = File(args[2]).readLines().map { it.split(',') }.filter { it.size >= 2 }
                .mapNotNull { p -> SenderPolicy.entries.firstOrNull { it.name.equals(p[1], true) }?.let { p[0] to it } }.toMap()
            val signatures = File(args[3]).useLines { AdTextSignatures.parse(it) }
            val model = File(args[4]).inputStream().use { LinearModel.load(it) }
            val sender = TextNormalizer.normalizeAddress(args[5])
            val filter = AdFilter(model, adTexts = signatures)
            val own = rows.filter { TextNormalizer.normalizeAddress(it.first) == sender }
            val others = rows - own.toSet()

            fun tally(verdicts: List<Verdict>) = verdicts.groupingBy { it.reason }.eachCount().toSortedMap()
            println("signatures loaded: ${signatures.size}")
            println("the sender's ${own.size} messages, from its own name: " +
                tally(own.map { filter.decide(it.first, it.second, false, policy[sender]) }))
            // the same texts arriving from an unrelated mobile number, with and without every digit changed
            println("the same texts from another number: " + tally(own.map { filter.decide("09120000000", it.second, false) }))
            val shifted = own.map { m -> m.second.map { c -> if (c.isDigit()) '0' + (c.digitToInt() + 1) % 10 else c }.joinToString("") }
            println("the same with all numbers changed: " + tally(shifted.map { filter.decide("09120000000", it, false) }))
            val matched = others.filter { signatures.matches(TextNormalizer.normalize(it.second)) }
            println("other received messages: ${others.size}; matching a signature: ${matched.size} " +
                "from ${matched.map { it.first }.toSet().size} senders; outcome ${tally(matched.map { m ->
                    filter.decide(m.first, m.second, false, policy[TextNormalizer.normalizeAddress(m.first)])
                })}")
        }

        "cleanup" -> {
            class Row(val address: String, val body: String, val known: Boolean, val label: String)
            val rows = File(args[1]).readLines().map { it.split('\t') }
                .map { Row(decode(it[0]), decode(it[1]), it[2] == "1", it[3]) }
            val policy = File(args[2]).readLines().map { it.split(',') }.filter { it.size >= 2 }
                .mapNotNull { p -> SenderPolicy.entries.firstOrNull { it.name.equals(p[1], true) }?.let { p[0] to it } }.toMap()
            val filter = AdFilter(File(args[4]).inputStream().use { LinearModel.load(it) }, 0.70, File(args[3]).useLines { AdTextSignatures.parse(it) })
            val verdicts = rows.map { filter.decide(it.address, it.body, it.known, policy[TextNormalizer.normalizeAddress(it.address)]) }
            val labelled = rows.indices.filter { rows[it].label != "-" }
            println("received messages: ${rows.size}, from ${rows.map { TextNormalizer.normalizeAddress(it.address) }.toSet().size} senders; " +
                "from known senders: ${rows.count { it.known }}")
            for (threshold in listOf(0.97, 0.90, 0.70)) {
                // the same widening of 0.97f etc. as the app, where the thresholds are floats
                val t = threshold.toFloat().toDouble()
                val moved = rows.indices.filter { verdicts[it].hidesAt(t) }
                var line = "strictness $threshold: would move ${moved.size} from " +
                    "${moved.map { TextNormalizer.normalizeAddress(rows[it].address) }.toSet().size} senders"
                if (labelled.isNotEmpty()) {
                    fun share(label: String) = labelled.filter { rows[it].label == label }.let { all -> "${all.count { verdicts[it].hidesAt(t) }} of ${all.size}" }
                    line += " | hand-labelled: normal moved ${share("normal")}, adverts moved ${share("ad")}"
                }
                println(line)
            }
        }

        "decide" -> {
            // decide <rows.tsv> <sender_policy.csv> <model.bin> <threshold> <out>: one 1/0 per row (hidden or not), unknown senders
            val policy = File(args[2]).readLines().map { it.split(',') }.filter { it.size >= 2 }
                .mapNotNull { p -> SenderPolicy.entries.firstOrNull { it.name.equals(p[1], true) }?.let { p[0] to it } }.toMap()
            val filter = AdFilter(File(args[3]).inputStream().use { LinearModel.load(it) }, args[4].toFloat().toDouble())
            File(args[5]).writeText(File(args[1]).readLines().joinToString("\n") { line ->
                val (a, b) = line.split('\t').map { decode(it) }
                if (filter.decide(a, b, false, policy[TextNormalizer.normalizeAddress(a)]).action == Action.GARBAGE) "1" else "0"
            })
        }

        else -> error("usage: add | check | cleanup | decide (see the source)")
    }
}
