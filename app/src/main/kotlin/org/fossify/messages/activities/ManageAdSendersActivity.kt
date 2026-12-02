package org.fossify.messages.activities

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.os.Bundle
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivityManageAdSendersBinding
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.refreshConversations

/**
 * Lists the senders the user taught the filter about: TRUSTED (tapped «تبلیغ نیست»; never filtered) or
 * BLOCKED (chose «تبلیغ است»; always filtered, except OTP/bank messages). Tap a row to remove the sender.
 */
class ManageAdSendersActivity : SimpleActivity() {
    companion object {
        const val EXTRA_BLOCKED = "blocked"
    }

    private val binding by viewBinding(ActivityManageAdSendersBinding::inflate)
    private val showBlocked by lazy { intent.getBooleanExtra(EXTRA_BLOCKED, false) }
    private val adapter = SenderAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.adSendersList))
        setupMaterialScrollListener(scrollingView = binding.adSendersList, topAppBar = binding.adSendersAppbar)
        binding.adSendersToolbar.title = getString(if (showBlocked) R.string.ad_blocked_senders else R.string.ad_trusted_senders)
        binding.adSendersPlaceholder.setText(if (showBlocked) R.string.ad_blocked_senders_empty else R.string.ad_trusted_senders_empty)
        binding.adSendersList.adapter = adapter
        updateTextColors(binding.adSendersHolder)
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.adSendersAppbar, NavigationIcon.Arrow)
        reload()
    }

    private fun currentSenders() = (if (showBlocked) config.adBlockedSenders else config.adTrustedSenders).sorted()

    private fun reload() {
        val senders = currentSenders()
        adapter.submit(senders)
        binding.adSendersPlaceholder.beVisibleIf(senders.isEmpty())
        binding.adSendersList.beGoneIf(senders.isEmpty())
    }

    private fun confirmRemove(sender: String) {
        ConfirmationDialog(this, getString(R.string.ad_sender_remove_confirmation, sender)) {
            if (showBlocked) config.adBlockedSenders = config.adBlockedSenders - sender
            else config.adTrustedSenders = config.adTrustedSenders - sender
            refreshConversations()
            reload()
        }
    }

    private inner class SenderAdapter : RecyclerView.Adapter<SenderAdapter.Holder>() {
        private var items: List<String> = emptyList()

        fun submit(list: List<String>) {
            items = list
            notifyDataSetChanged()
        }

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val text: TextView = view.findViewById(R.id.ad_sender_address)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_ad_sender, parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val sender = items[position]
            holder.text.text = sender
            holder.text.setTextColor(getProperTextColor())
            holder.itemView.setOnClickListener { confirmRemove(sender) }
        }
    }
}
