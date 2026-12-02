package org.fossify.messages.activities

import android.os.Bundle
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.messages.adapters.CleanupMessagesAdapter
import org.fossify.messages.databinding.ActivityCleanupSenderBinding
import org.fossify.messages.helpers.OldMessageCleanup

/** What the old-message cleanup would move from one sender. */
class CleanupSenderActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityCleanupSenderBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.cleanupSenderList))
        setupMaterialScrollListener(scrollingView = binding.cleanupSenderList, topAppBar = binding.cleanupSenderAppbar)

        val threadId = intent.getLongExtra(EXTRA_THREAD, 0L)
        val sender = (OldMessageCleanup.state as? OldMessageCleanup.State.Scanned)?.senders?.firstOrNull { it.threadId == threadId }
        if (sender == null) { // the scan is gone (for example the app was restarted)
            finish()
            return
        }
        binding.cleanupSenderToolbar.title = sender.address
        val threshold = OldMessageCleanup.strictness.threshold.toDouble()
        binding.cleanupSenderList.adapter =
            CleanupMessagesAdapter(this, sender.candidates.filter { it.verdict.hidesAt(threshold) })
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.cleanupSenderAppbar, NavigationIcon.Arrow)
    }

    companion object {
        const val EXTRA_THREAD = "thread_id"
    }
}
