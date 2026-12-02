package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.R
import org.fossify.messages.adapters.GarbageAdapter
import org.fossify.messages.databinding.ActivityGarbageBinding
import org.fossify.messages.extensions.adVerdictsDB
import org.fossify.messages.helpers.AdGarbage
import org.fossify.messages.models.GarbageItem

/** «تبلیغات مسدودشده»: every message the ad filter moved out of the inbox, with the reason, and one-tap corrections. */
class GarbageActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityGarbageBinding::inflate)
    private lateinit var adapter: GarbageAdapter
    private var itemCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.garbageList))
        setupMaterialScrollListener(scrollingView = binding.garbageList, topAppBar = binding.garbageAppbar)

        adapter = GarbageAdapter(
            activity = this,
            onNotAd = { item -> markNotAd(listOf(item)) },
            onDelete = { item -> confirmDelete(listOf(item), R.string.garbage_delete_selected_confirmation) },
            onSelectionChanged = { updateToolbar(it) },
        )
        binding.garbageList.adapter = adapter

        binding.garbageToolbar.inflateMenu(R.menu.menu_garbage)
        binding.garbageToolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.garbage_not_ad -> markNotAd(adapter.selectedItems())
                R.id.garbage_delete_selected -> confirmDelete(adapter.selectedItems(), R.string.garbage_delete_selected_confirmation)
                R.id.garbage_select_all -> adapter.selectAll()
                R.id.garbage_delete_all -> confirmDeleteAll()
                R.id.garbage_cleanup -> startActivity(Intent(this, CleanupActivity::class.java))
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (adapter.selectionMode) {
                    adapter.clearSelection()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
        updateTextColors(binding.garbageHolder)
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.garbageAppbar, NavigationIcon.Arrow)
        load()
    }

    private fun load() {
        ensureBackgroundThread {
            val items = try {
                adVerdictsDB.getGarbage()
            } catch (_: Exception) {
                emptyList()
            }
            runOnUiThread {
                itemCount = items.size
                adapter.submit(items)
                binding.garbagePlaceholder.beVisibleIf(items.isEmpty())
                binding.garbageList.beGoneIf(items.isEmpty())
                updateToolbar(adapter.selectedItems().size)
            }
        }
    }

    private fun updateToolbar(selectedCount: Int) {
        val selecting = selectedCount > 0
        binding.garbageToolbar.title = if (selecting) getString(R.string.garbage_selected_count, selectedCount) else getString(R.string.garbage_title)
        binding.garbageToolbar.menu.apply {
            findItem(R.id.garbage_not_ad).isVisible = selecting
            findItem(R.id.garbage_delete_selected).isVisible = selecting
            findItem(R.id.garbage_select_all).isVisible = selecting
            findItem(R.id.garbage_cleanup).isVisible = !selecting
            findItem(R.id.garbage_delete_all).isVisible = !selecting && itemCount > 0
        }
    }

    private fun markNotAd(items: List<GarbageItem>) {
        if (items.isEmpty()) return
        ensureBackgroundThread {
            AdGarbage.markNotAd(this, items)
            runOnUiThread {
                toast(R.string.garbage_not_ad_done)
                load()
            }
        }
    }

    private fun confirmDelete(items: List<GarbageItem>, messageRes: Int) {
        if (items.isEmpty()) return
        ConfirmationDialog(this, getString(messageRes)) {
            adapter.remove(items)
            itemCount = (itemCount - items.size).coerceAtLeast(0)
            ensureBackgroundThread {
                AdGarbage.delete(this, items)
                runOnUiThread { load() }
            }
        }
    }

    private fun confirmDeleteAll() {
        ConfirmationDialog(this, getString(R.string.garbage_delete_all_confirmation)) {
            ensureBackgroundThread {
                val all = adVerdictsDB.getGarbage()
                runOnUiThread { adapter.remove(all); itemCount = 0 }
                AdGarbage.delete(this, all)
                runOnUiThread { load() }
            }
        }
    }
}
