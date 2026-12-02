package org.fossify.messages.activities

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beInvisible
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.viewBinding
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivitySetupBinding
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.WhatsNew

/**
 * One page, shown on the first start after an update (see [SplashActivity]): what changed, then the messages.
 * Uses the setup guide's layout with a single button.
 */
class WhatsNewActivity : SimpleActivity() {
    private val binding by viewBinding(ActivitySetupBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padTopSystem = listOf(binding.setupTopBar), padBottomImeAndSystem = listOf(binding.setupBottomBar))
        binding.setupSkip.beInvisible()
        binding.setupDots.beGone()
        binding.setupBack.beGone()
        // the guide leaves a gap for its Back button
        (binding.setupNext.layoutParams as LinearLayout.LayoutParams).marginStart = 0
        binding.setupNext.setText(R.string.whats_new_continue)
        binding.setupNext.setOnClickListener { close() }
    }

    override fun onResume() {
        super.onResume()
        window.statusBarColor = getProperBackgroundColor()
        binding.setupRoot.setBackgroundColor(getProperBackgroundColor())
        val primary = getProperPrimaryColor()
        binding.setupNext.setTextColor(primary.getContrastColor())
        binding.setupNext.background = GradientDrawable().apply {
            setColor(primary)
            cornerRadius = dp(26).toFloat()
        }

        binding.setupContent.removeAllViews()
        addText(getString(R.string.whats_new_title), sizeSp = 24f, topDp = 12, bold = true, center = true)
        addText(getString(R.string.about_version, BuildConfig.VERSION_NAME), sizeSp = 14f, topDp = 4, center = true)
            .alpha = 0.7f
        WhatsNew.notesSince(config.whatsNewSeenVersion)
            .flatMap { resources.getStringArray(it).asList() }
            .forEach { addText("•  $it", sizeSp = 17f, topDp = 22) }
    }

    override fun onBackPressedCompat(): Boolean {
        close()
        return true
    }

    private fun close() {
        config.whatsNewSeenVersion = BuildConfig.VERSION_CODE
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun addText(text: String, sizeSp: Float, topDp: Int, bold: Boolean = false, center: Boolean = false): TextView {
        val view = TextView(this)
        view.text = text
        view.textSize = sizeSp
        view.setTextColor(getProperTextColor())
        if (bold) view.setTypeface(view.typeface, android.graphics.Typeface.BOLD)
        if (center) view.gravity = Gravity.CENTER_HORIZONTAL
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(topDp) }
        binding.setupContent.addView(view)
        return view
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
