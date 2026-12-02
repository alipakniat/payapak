package org.fossify.messages.adapters

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.messages.R
import org.fossify.messages.activities.SimpleActivity
import org.fossify.messages.databinding.ItemGarbageBinding
import org.fossify.messages.helpers.AdReasonText
import org.fossify.messages.helpers.LocalizedDate
import org.fossify.messages.models.GarbageItem

/** Flat list of filtered messages. Tap a row to expand it; long-press to select several. */
class GarbageAdapter(
    private val activity: SimpleActivity,
    private val onNotAd: (GarbageItem) -> Unit,
    private val onDelete: (GarbageItem) -> Unit,
    private val onSelectionChanged: (Int) -> Unit,
) : RecyclerView.Adapter<GarbageAdapter.Holder>() {

    private var items: List<GarbageItem> = emptyList()
    private val selected = LinkedHashSet<Long>()
    private val expanded = HashSet<Long>()

    val selectionMode get() = selected.isNotEmpty()
    fun selectedItems(): List<GarbageItem> = items.filter { it.id in selected }

    @SuppressLint("NotifyDataSetChanged")
    /** Drops rows at once (before the slow delete finishes). */
    fun remove(removed: List<GarbageItem>) {
        val ids = removed.map { it.id }.toSet()
        selected.removeAll(ids)
        submit(items.filterNot { it.id in ids })
    }

    fun submit(newItems: List<GarbageItem>) {
        items = newItems
        val ids = newItems.map { it.id }.toSet()
        selected.retainAll(ids)
        expanded.retainAll(ids)
        notifyDataSetChanged()
        onSelectionChanged(selected.size)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun selectAll() {
        selected.addAll(items.map { it.id })
        notifyDataSetChanged()
        onSelectionChanged(selected.size)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun clearSelection() {
        selected.clear()
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    private fun toggleSelected(id: Long, position: Int) {
        if (!selected.add(id)) selected.remove(id)
        notifyItemChanged(position)
        onSelectionChanged(selected.size)
    }

    override fun getItemCount() = items.size
    override fun getItemId(position: Int) = items[position].id
    init { setHasStableIds(true) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemGarbageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    inner class Holder(private val b: ItemGarbageBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: GarbageItem) {
            val text = activity.getProperTextColor()
            val primary = activity.getProperPrimaryColor()
            val isSelected = item.id in selected
            val isExpanded = item.id in expanded

            b.garbageSender.setTextColor(text)
            b.garbageDate.setTextColor(text)
            b.garbageBody.setTextColor(text)
            b.garbageSender.text = item.address
            b.garbageDate.text = LocalizedDate.short(activity, item.date * 1000L)
            b.garbageBody.text = item.body
            b.garbageBody.maxLines = if (isExpanded) Int.MAX_VALUE else 3

            b.garbageReason.text = AdReasonText.of(activity, item.reason, item.probability)
            b.garbageReason.background.mutate().setTint(ColorUtils.setAlphaComponent(primary, 40))
            b.garbageReason.setTextColor(text)

            // pill-shaped button in the theme colour so it stays readable on light and dark themes
            b.garbageBtnNotAd.background = androidx.core.content.ContextCompat.getDrawable(activity, R.drawable.bg_reason_chip)?.mutate()?.apply { setTint(ColorUtils.setAlphaComponent(primary, 70)) }
            b.garbageBtnNotAd.setTextColor(text)
            b.garbageBtnDelete.setTextColor(text)
            // row actions only when not selecting and the row is expanded (keeps the list calm)
            val showActions = isExpanded && !selectionMode
            b.garbageActions.visibility = if (showActions) android.view.View.VISIBLE else android.view.View.GONE

            b.garbageItemFrame.setBackgroundColor(if (isSelected) ColorUtils.setAlphaComponent(primary, 50) else Color.TRANSPARENT)

            b.garbageItemFrame.setOnClickListener {
                val pos = bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION } ?: return@setOnClickListener
                if (selectionMode) {
                    toggleSelected(item.id, pos)
                } else {
                    if (!expanded.add(item.id)) expanded.remove(item.id)
                    notifyItemChanged(pos)
                }
            }
            b.garbageItemFrame.setOnLongClickListener {
                val pos = bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION } ?: return@setOnLongClickListener true
                toggleSelected(item.id, pos)
                notifyDataSetChanged_noAnim()
                true
            }
            b.garbageBtnNotAd.setOnClickListener { onNotAd(item) }
            b.garbageBtnDelete.setOnClickListener { onDelete(item) }
        }

        // entering selection mode hides the per-row actions of every row, so rebind all rows
        @SuppressLint("NotifyDataSetChanged")
        private fun notifyDataSetChanged_noAnim() = this@GarbageAdapter.notifyDataSetChanged()
    }
}
