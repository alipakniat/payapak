package org.fossify.messages.activities

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.models.RadioItem
import org.fossify.messages.R
import org.fossify.messages.adapters.CleanupRow
import org.fossify.messages.adapters.CleanupSendersAdapter
import org.fossify.messages.databinding.ActivityCleanupBinding
import org.fossify.messages.extensions.adVerdictsDB
import org.fossify.messages.helpers.AdStrictness
import org.fossify.messages.helpers.OldMessageCleanup
import org.fossify.messages.helpers.OldMessageCleanup.Job
import org.fossify.messages.helpers.OldMessageCleanup.State

/**
 * «پاک‌سازی پیام‌های قدیمی»: scan the messages already on the phone, show the senders of what looks like advertising,
 * and move what the user confirms to «Blocked ads». All the work is in [OldMessageCleanup].
 */
class CleanupActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityCleanupBinding::inflate)
    private val adapter by lazy { CleanupSendersAdapter(this, ::openSender) { render(OldMessageCleanup.state) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.cleanupButtons))
        binding.cleanupList.adapter = adapter
        binding.cleanupStrictness.setOnClickListener { chooseStrictness() }
        binding.cleanupUndo.setOnClickListener { confirmUndo() }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.cleanupAppbar, NavigationIcon.Arrow)
        OldMessageCleanup.observe(::render)
    }

    override fun onPause() {
        super.onPause()
        OldMessageCleanup.observe(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) OldMessageCleanup.reset() // a running job goes on; a finished one starts afresh next time
    }

    private fun render(state: State) {
        val textColor = getProperTextColor()
        val primary = getProperPrimaryColor()
        binding.cleanupText.setTextColor(textColor)
        binding.cleanupStrictness.setTextColor(primary)
        binding.cleanupUndo.setTextColor(primary)

        val working = state as? State.Working
        binding.cleanupProgress.beVisibleIf(working != null)
        binding.cleanupStrictness.beVisibleIf(state is State.Scanned)
        binding.cleanupList.beVisibleIf(state is State.Scanned)
        if (state !is State.Scanned) adapter.submit(emptyList())
        binding.cleanupUndo.beVisibleIf(false)

        when (state) {
            is State.Idle -> {
                binding.cleanupText.setText(R.string.cleanup_intro)
                button(getString(R.string.cleanup_scan)) { scan() }
                showUndo()
            }

            is State.Working -> {
                val label = when (state.job) {
                    Job.SCAN -> R.string.cleanup_scanning
                    Job.MOVE -> R.string.cleanup_moving
                    Job.UNDO -> R.string.cleanup_restoring
                }
                binding.cleanupText.text = getString(label, state.done, state.total)
                binding.cleanupProgress.isIndeterminate = state.total == 0
                binding.cleanupProgress.max = state.total
                binding.cleanupProgress.progress = state.done
                // only a scan can be stopped: it changes nothing
                if (state.job == Job.SCAN) {
                    button(getString(org.fossify.commons.R.string.cancel)) { OldMessageCleanup.cancelScan() }
                } else {
                    button(null) {}
                }
            }

            is State.Scanned -> renderResult(state)

            is State.Moved -> {
                val moved = messages(state.moved)
                val skipped = if (state.skipped > 0) "\n" + getString(R.string.cleanup_skipped, messages(state.skipped)) else ""
                binding.cleanupText.text = getString(R.string.cleanup_moved, moved) + skipped
                button(getString(R.string.cleanup_open_blocked)) { startActivity(Intent(this, GarbageActivity::class.java)) }
                showUndo()
            }

            is State.Restored -> {
                binding.cleanupText.text = getString(R.string.cleanup_restored, messages(state.count))
                button(getString(R.string.cleanup_scan)) { scan() }
                showUndo()
            }

            is State.Failed -> {
                binding.cleanupText.setText(
                    if (state.noContactsPermission) R.string.cleanup_needs_contacts else R.string.cleanup_failed
                )
                button(getString(R.string.cleanup_scan)) { scan() }
                showUndo()
            }
        }
    }

    private fun renderResult(state: State.Scanned) {
        val strictness = OldMessageCleanup.strictness
        binding.cleanupStrictness.text = getString(R.string.cleanup_strictness, getString(strictness.shortName))
        val rows = state.senders
            .map { sender -> CleanupRow(sender, sender.candidates.count { it.verdict.hidesAt(strictness.threshold.toDouble()) }) }
            .filter { it.count > 0 }
            .sortedByDescending { it.count }
        adapter.submit(rows)

        val found = rows.sumOf { it.count }
        binding.cleanupText.text = if (found == 0) {
            getString(R.string.cleanup_nothing)
        } else {
            getString(R.string.cleanup_found, messages(found), resources.getQuantityString(R.plurals.cleanup_senders, rows.size, rows.size))
        }
        val chosen = rows.filterNot { it.sender.threadId in OldMessageCleanup.unticked }.sumOf { it.count }
        if (found == 0) {
            button(null) {}
        } else {
            button(getString(R.string.cleanup_move, messages(chosen)), enabled = chosen > 0) { confirmMove(chosen) }
        }
        showUndo()
    }

    private fun messages(count: Int) = resources.getQuantityString(R.plurals.cleanup_messages, count, count)

    /** The one big button at the bottom; a null [label] hides it. */
    private fun button(label: String?, enabled: Boolean = true, onClick: () -> Unit) {
        binding.cleanupButton.beVisibleIf(label != null)
        binding.cleanupButton.text = label
        val primary = getProperPrimaryColor()
        binding.cleanupButton.setTextColor(primary.getContrastColor())
        binding.cleanupButton.background = GradientDrawable().apply {
            setColor(primary)
            cornerRadius = 26 * resources.displayMetrics.density
        }
        binding.cleanupButton.isEnabled = enabled
        binding.cleanupButton.alpha = if (enabled) 1f else 0.4f
        binding.cleanupButton.setOnClickListener { onClick() }
    }

    /** Offered whenever earlier cleanups left messages in the blocked list. */
    private fun showUndo() {
        ensureBackgroundThread {
            val count = try { adVerdictsDB.getCleanupMessageIds().size } catch (_: Exception) { 0 }
            runOnUiThread {
                binding.cleanupUndo.text = getString(R.string.cleanup_undo, count)
                binding.cleanupUndo.beVisibleIf(count > 0 && OldMessageCleanup.state !is State.Working)
            }
        }
    }

    private fun scan() {
        handlePermission(PERMISSION_READ_CONTACTS) { granted ->
            if (granted) OldMessageCleanup.scan(this) else binding.cleanupText.setText(R.string.cleanup_needs_contacts)
        }
    }

    private fun chooseStrictness() {
        val items = ArrayList(AdStrictness.entries.map { RadioItem(it.ordinal, getString(it.description)) })
        RadioGroupDialog(this, items, OldMessageCleanup.strictness.ordinal) {
            OldMessageCleanup.strictness = AdStrictness.entries[it as Int]
            render(OldMessageCleanup.state)
        }
    }

    private fun confirmMove(count: Int) {
        ConfirmationDialog(this, getString(R.string.cleanup_move_confirm, messages(count))) {
            OldMessageCleanup.move(this)
        }
    }

    private fun confirmUndo() {
        ensureBackgroundThread {
            val count = try { adVerdictsDB.getCleanupMessageIds().size } catch (_: Exception) { 0 }
            runOnUiThread {
                ConfirmationDialog(this, getString(R.string.cleanup_undo_confirm, messages(count))) {
                    OldMessageCleanup.undo(this)
                }
            }
        }
    }

    private fun openSender(sender: OldMessageCleanup.Sender) {
        startActivity(Intent(this, CleanupSenderActivity::class.java).putExtra(CleanupSenderActivity.EXTRA_THREAD, sender.threadId))
    }
}
