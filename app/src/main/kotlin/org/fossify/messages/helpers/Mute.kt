package org.fossify.messages.helpers

import org.fossify.messages.adfilter.TextNormalizer

/**
 * Muted conversations: messages arrive as usual but notify silently.
 *
 * Two keys are stored per conversation. The sender's number or name keeps an SMS muted even after the conversation is
 * deleted and recreated; the conversation id covers groups and picture messages. [address] is null for a group.
 */
object Mute {
    fun isMuted(config: Config, threadId: Long, address: String?) = keys(threadId, address).any { it in config.mutedKeys }

    fun setMuted(config: Config, threadId: Long, address: String?, muted: Boolean) {
        val keys = keys(threadId, address).toSet()
        config.mutedKeys = if (muted) config.mutedKeys + keys else config.mutedKeys - keys
    }

    private fun keys(threadId: Long, address: String?): List<String> {
        val sender = address?.let { TextNormalizer.normalizeAddress(it).ifEmpty { it } }
        return listOfNotNull("thread:$threadId", sender?.takeIf { it.isNotEmpty() }?.let { "sender:$it" })
    }
}
