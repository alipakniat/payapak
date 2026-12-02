package org.fossify.messages.activities

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.TextView
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivityAboutBinding

/**
 * Own About screen instead of commons' startAboutActivity(), which points to the upstream project's mail, store and
 * donation pages. The licence block at the bottom (GPL-3.0, "modified version of ...") is required by the licence.
 */
class AboutActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityAboutBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.aboutScrollview))
        setupMaterialScrollListener(scrollingView = binding.aboutScrollview, topAppBar = binding.aboutAppbar)

        binding.aboutVersion.text = getString(R.string.about_version, BuildConfig.VERSION_NAME)
        binding.aboutSourceOriginal.setOnClickListener { openLink(ORIGINAL_SOURCE_URL) }
        binding.aboutLicenseText.setOnClickListener { openLink(GPL_URL) }

        listOf(
            R.string.about_faq_contacts_q to R.string.about_faq_contacts_a,
            R.string.about_faq_blocked_q to R.string.about_faq_blocked_a,
            R.string.about_faq_schedule_q to R.string.about_faq_schedule_a,
            R.string.about_faq_mms_q to R.string.about_faq_mms_a,
        ).forEach { (title, text) ->
            binding.aboutFaqHolder.addView(faqView(title, bold = true, topMarginDp = 12))
            binding.aboutFaqHolder.addView(faqView(text, bold = false, topMarginDp = 2))
        }
        updateTextColors(binding.aboutHolder)
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.aboutAppbar, NavigationIcon.Arrow)
        listOf(
            binding.aboutSafeTitle, binding.aboutMistakesTitle, binding.aboutPrivacyTitle, binding.aboutFaqTitle,
            binding.aboutLicenseTitle, binding.aboutLibrariesTitle,
        ).forEach { it.setTextColor(getProperPrimaryColor()) }
        binding.aboutSourceOriginal.setTextColor(getProperPrimaryColor())
        binding.aboutLicenseText.setTextColor(getProperPrimaryColor())
    }

    private fun faqView(textRes: Int, bold: Boolean, topMarginDp: Int) = TextView(this).apply {
        setText(textRes)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(this@AboutActivity.getProperTextColor())
        layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = (topMarginDp * resources.displayMetrics.density).toInt() }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast(R.string.about_cannot_open_link)
        }
    }

    companion object {
        private const val ORIGINAL_SOURCE_URL = "https://github.com/FossifyOrg/Messages"
        private const val GPL_URL = "https://www.gnu.org/licenses/gpl-3.0.html"
    }
}
