package org.fossify.messages.adapters

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.databinding.ItemCleanupSenderBinding
import org.fossify.messages.databinding.ItemGarbageBinding
import org.fossify.messages.helpers.AdReasonText
import org.fossify.messages.helpers.LocalizedDate
import org.fossify.messages.helpers.OldMessageCleanup

/** A conversation the cleanup would move messages from, with how many at the chosen strictness. */
class CleanupRow(val sender: OldMessageCleanup.Sender, val count: Int)

/** The senders found by a scan: tick boxes choose what moves, a tap on the row shows the messages. */
class CleanupSendersAdapter(
    private val activity: SimpleActivity,
    private val onOpen: (OldMessageCleanup.Sender) -> Unit,
    private val onTicked: () -> Unit,
) : RecyclerView.Adapter<CleanupSendersAdapter.Holder>() {
    private var rows: List<CleanupRow> = emptyList()

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newRows: List<CleanupRow>) {
        rows = newRows
        notifyDataSetChanged()
    }

    override fun getItemCount() = rows.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCleanupSenderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(rows[position])

    inner class Holder(private val b: ItemCleanupSenderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(row: CleanupRow) {
            val text = activity.getProperTextColor()
            val threadId = row.sender.threadId
            b.cleanupSenderName.text = row.sender.address
            b.cleanupSenderName.setTextColor(text)
            b.cleanupSenderCount.text = activity.resources.getQuantityString(
                R.plurals.cleanup_sender_count, row.sender.received, row.count, row.sender.received
            )
            b.cleanupSenderCount.setTextColor(text)
            b.cleanupSenderCheck.setColors(text, activity.getProperPrimaryColor(), 0)
            b.cleanupSenderCheck.setOnCheckedChangeListener(null)
            b.cleanupSenderCheck.isChecked = threadId !in OldMessageCleanup.unticked
            b.cleanupSenderCheck.contentDescription = row.sender.address
            b.cleanupSenderCheck.setOnCheckedChangeListener { _, checked ->
                if (checked) OldMessageCleanup.unticked.remove(threadId) else OldMessageCleanup.unticked.add(threadId)
                onTicked()
            }
            b.cleanupSenderRow.setOnClickListener { onOpen(row.sender) }
        }
    }
}

/** The messages of one sender that would move: read only. */
class CleanupMessagesAdapter(
    private val activity: SimpleActivity,
    private val messages: List<OldMessageCleanup.Candidate>,
) : RecyclerView.Adapter<CleanupMessagesAdapter.Holder>() {

    class Holder(val b: ItemGarbageBinding) : RecyclerView.ViewHolder(b.root)

    override fun getItemCount() = messages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemGarbageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val message = messages[position]
        val text = activity.getProperTextColor()
        holder.b.apply {
            garbageItemFrame.isClickable = false
            garbageSender.visibility = View.INVISIBLE
            garbageActions.visibility = View.GONE
            garbageDate.text = LocalizedDate.short(activity, message.dateMillis)
            garbageDate.setTextColor(text)
            garbageBody.text = message.body
            garbageBody.maxLines = Int.MAX_VALUE
            garbageBody.setTextColor(text)
            garbageReason.text = AdReasonText.of(activity, message.verdict.reason.name, message.verdict.probabilityAd)
            garbageReason.setTextColor(text)
            garbageReason.background.mutate().setTint(ColorUtils.setAlphaComponent(activity.getProperPrimaryColor(), 40))
        }
    }
}
