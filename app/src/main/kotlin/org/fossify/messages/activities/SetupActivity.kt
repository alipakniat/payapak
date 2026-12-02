package org.fossify.messages.activities

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.ColorUtils
import androidx.core.os.LocaleListCompat
import org.fossify.commons.extensions.beInvisibleIf
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.viewBinding
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivitySetupBinding
import org.fossify.messages.databinding.ItemSetupChoiceBinding
import org.fossify.messages.databinding.ItemSetupFeatureBinding
import org.fossify.messages.extensions.config

/**
 * Full-screen setup guide: language, ad filter (on/off and strictness), then a tour of the features people would not find
 * by themselves. Shown on the first start (see [SplashActivity]) and again from Settings. Every choice is saved the moment
 * it is tapped, so leaving or skipping keeps what was already chosen.
 */
class SetupActivity : SimpleActivity() {
    private val binding by viewBinding(ActivitySetupBinding::inflate)
    private val pages = listOf(::languagePage, ::filterPage, ::sendingPage, ::backupPage, ::morePage, ::readyPage)
    private var page = 0
    private val openedFromSettings by lazy { intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padTopSystem = listOf(binding.setupTopBar), padBottomImeAndSystem = listOf(binding.setupBottomBar))
        // kept across the recreation that follows a language change
        page = savedInstanceState?.getInt(STATE_PAGE) ?: 0

        binding.setupSkip.setOnClickListener { close() }
        binding.setupBack.setOnClickListener { showPage(page - 1) }
        binding.setupNext.setOnClickListener {
            if (page == pages.lastIndex) close() else showPage(page + 1)
        }
    }

    override fun onResume() {
        super.onResume()
        window.statusBarColor = getProperBackgroundColor()
        binding.setupRoot.setBackgroundColor(getProperBackgroundColor())
        showPage(page)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PAGE, page)
    }

    override fun onBackPressedCompat(): Boolean {
        if (page == 0) return false
        showPage(page - 1)
        return true
    }

    private fun close() {
        config.setupDone = true
        if (!openedFromSettings) {
            config.whatsNewSeenVersion = BuildConfig.VERSION_CODE // a new user needs no list of changes
            startActivity(Intent(this, MainActivity::class.java))
        }
        finish()
    }

    /** Draws a page; calling it again for the current page refreshes the selection and keeps the scroll position. */
    private fun showPage(index: Int) {
        val changed = index != page
        page = index.coerceIn(0, pages.lastIndex)
        binding.setupContent.removeAllViews()
        pages[page].invoke()
        if (changed) binding.setupScroll.scrollTo(0, 0)

        val last = page == pages.lastIndex
        val textColor = getProperTextColor()
        val primary = getProperPrimaryColor()
        binding.setupSkip.setTextColor(primary)
        binding.setupSkip.beInvisibleIf(last)
        binding.setupBack.setTextColor(textColor)
        binding.setupBack.beInvisibleIf(page == 0)
        binding.setupNext.setText(
            when {
                !last -> R.string.setup_next
                openedFromSettings -> R.string.setup_done
                else -> R.string.setup_start
            }
        )
        binding.setupNext.setTextColor(primary.getContrastColor())
        binding.setupNext.background = rounded(fill = primary, radiusDp = 26)
        drawDots(primary, textColor)
    }

    private fun drawDots(primary: Int, textColor: Int) {
        binding.setupDots.removeAllViews()
        binding.setupDots.contentDescription = getString(R.string.setup_page_of, page + 1, pages.size)
        pages.indices.forEach { i ->
            val dot = View(this)
            dot.background = rounded(fill = if (i == page) primary else ColorUtils.setAlphaComponent(textColor, 60), radiusDp = 4)
            dot.layoutParams = LinearLayout.LayoutParams(dp(if (i == page) 20 else 8), dp(8)).apply { marginStart = dp(3); marginEnd = dp(3) }
            binding.setupDots.addView(dot)
        }
    }

    // ---------------------------------------------------------------- pages

    private fun languagePage() {
        icon(R.mipmap.ic_launcher, sizeDp = 96, tint = false)
        title(R.string.app_name)
        // deliberately in both languages: at this point we do not know which one the reader understands
        heading(R.string.setup_language_title)

        // the language actually in use: the in-app choice if there is one, otherwise the phone's
        val current = resources.configuration.locales[0].language
        listOf("fa" to R.string.setup_language_persian, "en" to R.string.setup_language_english).forEach { (tag, name) ->
            choice(getString(name), null, selected = current == tag) {
                // recreates the screen in the new language; onSaveInstanceState keeps the page
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
            }
        }
    }

    private fun filterPage() {
        icon(org.fossify.commons.R.drawable.ic_block_vector)
        title(R.string.setup_filter_title)
        paragraph(getString(R.string.setup_filter_text))

        listOf(true to R.string.setup_filter_yes, false to R.string.setup_filter_no).forEach { (enabled, label) ->
            choice(
                title = getString(label),
                text = getString(if (enabled) R.string.setup_filter_yes_text else R.string.setup_filter_no_text),
                selected = config.adFilterEnabled == enabled,
            ) {
                config.adFilterEnabled = enabled
                showPage(page)
            }
        }

        if (config.adFilterEnabled) {
            heading(R.string.setup_strictness_title)
            // the same three levels as Settings
            listOf(
                Triple(0.97f, R.string.ad_sensitivity_short_cautious, R.string.setup_strictness_cautious),
                Triple(0.90f, R.string.ad_sensitivity_short_balanced, R.string.setup_strictness_balanced),
                Triple(0.70f, R.string.ad_sensitivity_short_aggressive, R.string.setup_strictness_aggressive),
            ).forEach { (threshold, name, description) ->
                choice(getString(name), getString(description), selected = kotlin.math.abs(config.adFilterThreshold - threshold) < 0.001f) {
                    config.adFilterThreshold = threshold
                    showPage(page)
                }
            }
            paragraph(getString(R.string.setup_filter_note, config.adRetentionDays), faded = true)
            paragraph(getString(R.string.setup_cleanup_text), faded = true)
        }
    }

    private fun sendingPage() {
        title(R.string.setup_sending_title)
        feature(R.drawable.ic_schedule_send_vector, R.string.setup_schedule_title, R.string.setup_schedule_text)
        feature(org.fossify.commons.R.drawable.ic_clock_vector, R.string.send_delay, R.string.setup_delay_text)
        feature(org.fossify.commons.R.drawable.ic_add_person_vector, R.string.setup_many_title, R.string.setup_many_text)
        feature(org.fossify.commons.R.drawable.ic_sms_vector, R.string.setup_long_title, R.string.setup_long_text)
    }

    private fun backupPage() {
        title(R.string.setup_backup_title)
        feature(org.fossify.commons.R.drawable.ic_save_vector, R.string.setup_export_title, R.string.setup_export_text)
        feature(R.drawable.ic_unarchive_vector, R.string.setup_import_title, R.string.setup_import_text)
        feature(org.fossify.commons.R.drawable.ic_check_circle_vector, R.string.setup_corrections_title, R.string.setup_corrections_text)
        paragraph(getString(R.string.setup_backup_note), faded = true)
    }

    private fun morePage() {
        title(R.string.setup_more_title)
        feature(org.fossify.commons.R.drawable.ic_pin_vector, R.string.setup_pin_title, R.string.setup_pin_text)
        feature(org.fossify.commons.R.drawable.ic_search_vector, R.string.setup_search_title, R.string.setup_search_text)
        feature(org.fossify.commons.R.drawable.ic_bell_vector, R.string.setup_reply_title, R.string.setup_reply_text)
        feature(org.fossify.commons.R.drawable.ic_block_vector, R.string.setup_block_title, R.string.setup_block_text)
        feature(org.fossify.commons.R.drawable.ic_delete_vector, R.string.setup_bin_title, R.string.setup_bin_text)
        feature(org.fossify.commons.R.drawable.ic_lock_vector, R.string.setup_lock_title, R.string.setup_lock_text)
        feature(R.drawable.ic_image_vector, R.string.setup_look_title, R.string.setup_look_text)
        feature(org.fossify.commons.R.drawable.ic_sim_vector, R.string.setup_sim_title, R.string.setup_sim_text)
    }

    private fun readyPage() {
        icon(org.fossify.commons.R.drawable.ic_check_circle_vector)
        title(R.string.setup_ready_title)
        if (!openedFromSettings) {
            paragraph(getString(R.string.setup_ready_permissions))
        }
        paragraph(getString(R.string.setup_ready_mistakes))
        paragraph(getString(R.string.setup_ready_again), faded = true)
    }

    // ---------------------------------------------------------------- building blocks

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int? = null, strokeDp: Int = 1) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(strokeDp), stroke)
    }

    private fun addText(text: CharSequence, sizeSp: Float, topDp: Int, bold: Boolean = false, center: Boolean = false): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = sizeSp
        view.setTextColor(getProperTextColor())
        if (bold) view.setTypeface(view.typeface, Typeface.BOLD)
        view.textAlignment = if (center) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_VIEW_START
        view.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(topDp) }
        binding.setupContent.addView(view)
        return view
    }

    private fun title(@StringRes res: Int) = addText(getString(res), sizeSp = 24f, topDp = 12, bold = true, center = true)

    private fun heading(@StringRes res: Int) = addText(getString(res), sizeSp = 18f, topDp = 28, bold = true)

    private fun paragraph(text: String, faded: Boolean = false) {
        addText(text, sizeSp = 16f, topDp = 16).apply { if (faded) alpha = 0.7f }
    }

    private fun icon(@DrawableRes res: Int, sizeDp: Int = 72, tint: Boolean = true) {
        val view = ImageView(this)
        view.setImageResource(res)
        if (tint) view.imageTintList = ColorStateList.valueOf(getProperPrimaryColor())
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        view.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        binding.setupContent.addView(view)
    }

    private fun choice(title: String, text: String?, selected: Boolean, onClick: () -> Unit) {
        val textColor = getProperTextColor()
        val primary = getProperPrimaryColor()
        val item = ItemSetupChoiceBinding.inflate(LayoutInflater.from(this), binding.setupContent, false)
        item.setupChoiceTitle.text = title
        item.setupChoiceTitle.setTextColor(textColor)
        item.setupChoiceText.text = text
        item.setupChoiceText.setTextColor(textColor)
        item.setupChoiceText.visibility = if (text == null) View.GONE else View.VISIBLE
        item.setupChoiceRadio.isChecked = selected
        item.setupChoiceRadio.buttonTintList = ColorStateList.valueOf(if (selected) primary else textColor)
        item.setupChoice.isSelected = selected
        item.setupChoice.background = rounded(
            fill = if (selected) ColorUtils.setAlphaComponent(primary, 30) else 0,
            radiusDp = 14,
            stroke = if (selected) primary else ColorUtils.setAlphaComponent(textColor, 60),
            strokeDp = if (selected) 2 else 1,
        )
        item.setupChoice.setOnClickListener { onClick() }
        binding.setupContent.addView(item.root)
    }

    private fun feature(@DrawableRes iconRes: Int, @StringRes titleRes: Int, @StringRes textRes: Int) {
        val item = ItemSetupFeatureBinding.inflate(LayoutInflater.from(this), binding.setupContent, false)
        item.setupFeatureIcon.setImageResource(iconRes)
        item.setupFeatureIcon.imageTintList = ColorStateList.valueOf(getProperPrimaryColor())
        item.setupFeatureTitle.setText(titleRes)
        item.setupFeatureTitle.setTextColor(getProperTextColor())
        item.setupFeatureText.setText(textRes)
        item.setupFeatureText.setTextColor(getProperTextColor())
        binding.setupContent.addView(item.root)
    }

    companion object {
        const val EXTRA_FROM_SETTINGS = "from_settings"
        private const val STATE_PAGE = "setup_page"
    }
}
