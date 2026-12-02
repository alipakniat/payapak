package org.fossify.messages.helpers

import java.util.concurrent.ConcurrentHashMap

/**
 * Threads the user has just deleted but whose (slow) removal from the phone's SMS store is still running. The list
 * hides them at once, and [org.fossify.messages.extensions.getConversations] skips them so a refresh that happens
 * meanwhile cannot bring a half-deleted conversation back ("delete does not work").
 */
object PendingDeletes {
    val threadIds: MutableSet<Long> = ConcurrentHashMap.newKeySet()
}
