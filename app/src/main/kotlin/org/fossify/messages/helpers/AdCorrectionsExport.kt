package org.fossify.messages.helpers

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.fossify.messages.BuildConfig
import org.fossify.messages.extensions.adFeedbackDB
import org.fossify.messages.models.AdFeedback
import java.io.File
import java.io.Writer
import java.util.zip.CRC32

/**
 * The user's corrections («تبلیغ نیست» / «تبلیغ است») as UTF-8 CSV, so that the filter can be retrained with them.
 * The file holds message text, so it goes only where the user picks: a file (SAF dialog) or the share menu.
 * Corrections that say "not an ad" are real messages: they are included only when the user asks for it.
 * Columns: time_ms,label,address,reason,probability,body,app_version,model_version   (label = ad | not_ad)
 */
object AdCorrectionsExport {
    const val DEFAULT_FILE_NAME = "payapak-corrections.csv"
    private const val SHARE_FOLDER = "shared"

    fun rows(context: Context, includeNotAd: Boolean): List<AdFeedback> =
        context.adFeedbackDB.getAll().filter { includeNotAd || it.label == AdFeedback.LABEL_AD }

    /** @return number of rows written, or -1 on failure */
    fun write(context: Context, uri: Uri, includeNotAd: Boolean): Int = try {
        val rows = rows(context, includeNotAd)
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: return -1
        out.bufferedWriter(Charsets.UTF_8).use { writeCsv(context, rows, it) }
        rows.size
    } catch (_: Exception) {
        -1
    }

    /** A share-menu intent with the CSV attached, or null when there is nothing to share or writing failed. */
    fun shareIntent(context: Context, includeNotAd: Boolean): Intent? = try {
        val rows = rows(context, includeNotAd)
        if (rows.isEmpty()) {
            null
        } else {
            val folder = File(context.cacheDir, SHARE_FOLDER).apply { mkdirs() }
            folder.listFiles()?.forEach { it.delete() } // nothing older stays around
            val file = File(folder, DEFAULT_FILE_NAME)
            file.bufferedWriter(Charsets.UTF_8).use { writeCsv(context, rows, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "PayaPak corrections")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(send, null)
        }
    } catch (_: Exception) {
        null
    }

    private fun writeCsv(context: Context, rows: List<AdFeedback>, w: Writer) {
        val model = modelVersion(context)
        w.write("\uFEFF")   // BOM so spreadsheet programs detect UTF-8 (Persian text)
        w.write("time_ms,label,address,reason,probability,body,app_version,model_version\r\n")
        for (r in rows) {
            w.write(
                listOf(
                    r.ts.toString(), r.label, r.address, r.reason.orEmpty(), r.probability?.toString().orEmpty(), r.body,
                    BuildConfig.VERSION_NAME, model
                ).joinToString(",") { csvField(it) }
            )
            w.write("\r\n")
        }
    }

    /** Which model judged the messages: a checksum of the bundled model file. */
    private fun modelVersion(context: Context): String = try {
        val crc = CRC32()
        context.assets.open("adfilter/model.bin").use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                crc.update(buffer, 0, n)
            }
        }
        "%08x".format(crc.value)
    } catch (_: Exception) {
        "none"
    }

    internal fun csvField(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
}
