package org.fossify.messages.helpers

import org.fossify.messages.BuildConfig
import org.fossify.messages.R

/** What each release changed for the user, shown once after an update (see WhatsNewActivity). */
object WhatsNew {
    /**
     * VERSION_CODE to its notes, oldest first. Add an entry (strings in English and Persian) with every release that
     * changes something the user can notice; a release without one shows no page.
     */
    private val releases = listOf(
        32 to R.array.whats_new_32,
        33 to R.array.whats_new_33,
        34 to R.array.whats_new_34,
        35 to R.array.whats_new_35,
        100 to R.array.whats_new_100,
        101 to R.array.whats_new_101,
        102 to R.array.whats_new_102,
    )

    /**
     * The notes for someone who last saw version [seen], newest first. [seen] = 0 means they updated from a version
     * that did not record it: only the latest release is shown.
     */
    fun notesSince(seen: Int): List<Int> {
        val unseen = releases.filter { (version, _) -> version > seen && version <= BuildConfig.VERSION_CODE }
        return (if (seen == 0) unseen.takeLast(1) else unseen).map { it.second }.reversed()
    }
}
