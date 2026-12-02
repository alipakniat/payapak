package org.fossify.messages.dialogs

import android.app.Activity
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.messages.R
import org.fossify.messages.databinding.DialogExportCorrectionsBinding

/** Share or save the corrections; real messages ("not an ad") are left out unless the box is ticked. */
class ExportCorrectionsDialog(
    activity: Activity,
    onShare: (includeNotAd: Boolean) -> Unit,
    onSave: (includeNotAd: Boolean) -> Unit,
) {
    init {
        val binding = DialogExportCorrectionsBinding.inflate(activity.layoutInflater)
        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.ad_export_share) { _, _ -> onShare(binding.exportCorrectionsIncludeNotAd.isChecked) }
            .setNeutralButton(R.string.ad_export_save) { _, _ -> onSave(binding.exportCorrectionsIncludeNotAd.isChecked) }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply { activity.setupDialogStuff(binding.root, this, R.string.ad_export_corrections) }
    }
}
