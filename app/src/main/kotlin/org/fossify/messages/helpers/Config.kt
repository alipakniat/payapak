package org.fossify.messages.helpers

import android.content.Context
import org.fossify.commons.helpers.BACKGROUND_COLOR
import org.fossify.commons.helpers.BaseConfig
import org.fossify.commons.helpers.IS_SYSTEM_THEME_ENABLED
import org.fossify.commons.helpers.TEXT_COLOR
import org.fossify.messages.extensions.getDefaultKeyboardHeight
import org.fossify.messages.models.Conversation

class Config(context: Context) : BaseConfig(context) {
    companion object {
        fun newInstance(context: Context) = Config(context)
    }

    // ---- Ad filter settings (see helpers/AdFilterManager.kt) ----
    var adFilterEnabled: Boolean
        get() = prefs.getBoolean(AD_FILTER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(AD_FILTER_ENABLED, value).apply()

    /** Minimum model probability to treat a message as an ad. Higher = fewer ads caught, fewer real messages hidden. */
    var adFilterThreshold: Float
        get() = prefs.getFloat(AD_FILTER_THRESHOLD, 0.97f) // new users start careful (Cautious)
        set(value) = prefs.edit().putFloat(AD_FILTER_THRESHOLD, value).apply()

    /** Days to keep filtered ads in the garbage before they are deleted. */
    var adRetentionDays: Int
        get() = prefs.getInt(AD_RETENTION_DAYS, 30)
        set(value) = prefs.edit().putInt(AD_RETENTION_DAYS, value.coerceAtLeast(1)).apply()

    var adTrustedSenders: Set<String>
        get() = prefs.getStringSet(AD_TRUSTED_SENDERS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(AD_TRUSTED_SENDERS, HashSet(value)).apply()

    var adBlockedSenders: Set<String>
        get() = prefs.getStringSet(AD_BLOCKED_SENDERS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(AD_BLOCKED_SENDERS, HashSet(value)).apply()

    var lastAdPurgeCheck: Long
        get() = prefs.getLong(LAST_AD_PURGE_CHECK, 0L)
        set(value) = prefs.edit().putLong(LAST_AD_PURGE_CHECK, value).apply()

    fun saveUseSIMIdAtNumber(number: String, SIMId: Int) {
        prefs.edit().putInt(USE_SIM_ID_PREFIX + number, SIMId).apply()
    }

    fun getUseSIMIdAtNumber(number: String) = prefs.getInt(USE_SIM_ID_PREFIX + number, 0)

    var showCharacterCounter: Boolean
        get() = prefs.getBoolean(SHOW_CHARACTER_COUNTER, false)
        set(showCharacterCounter) = prefs.edit()
            .putBoolean(SHOW_CHARACTER_COUNTER, showCharacterCounter).apply()

    var useSimpleCharacters: Boolean
        get() = prefs.getBoolean(USE_SIMPLE_CHARACTERS, false)
        set(useSimpleCharacters) = prefs.edit()
            .putBoolean(USE_SIMPLE_CHARACTERS, useSimpleCharacters).apply()

    var sendOnEnter: Boolean
        get() = prefs.getBoolean(SEND_ON_ENTER, false)
        set(sendOnEnter) = prefs.edit().putBoolean(SEND_ON_ENTER, sendOnEnter).apply()

    var enableDeliveryReports: Boolean
        get() = prefs.getBoolean(ENABLE_DELIVERY_REPORTS, true)
        set(enableDeliveryReports) = prefs.edit()
            .putBoolean(ENABLE_DELIVERY_REPORTS, enableDeliveryReports).apply()

    /** True once the one-time switch to the light default theme has been made (or skipped). */
    var defaultThemeApplied: Boolean
        get() = prefs.getBoolean(DEFAULT_THEME_APPLIED, false)
        set(value) = prefs.edit().putBoolean(DEFAULT_THEME_APPLIED, value).apply()

    /** The commons library stores colours only after the user saved a theme (or on old Android's "system" theme). */
    val hasStoredTheme: Boolean
        get() = listOf(TEXT_COLOR, BACKGROUND_COLOR, IS_SYSTEM_THEME_ENABLED).any { prefs.contains(it) }

    /** True once the first-start setup guide was finished or skipped. */
    var setupDone: Boolean
        get() = prefs.getBoolean(SETUP_DONE, false)
        set(value) = prefs.edit().putBoolean(SETUP_DONE, value).apply()

    /** The newest version whose changes this user has been shown (or installed fresh); 0 = never recorded. */
    var whatsNewSeenVersion: Int
        get() = prefs.getInt(WHATS_NEW_SEEN, 0)
        set(value) = prefs.edit().putInt(WHATS_NEW_SEEN, value).apply()

    /** How long a message waits before it is sent, so that it can still be edited; 0 = send at once. */
    var sendDelaySeconds: Int
        get() = prefs.getInt(SEND_DELAY_SECONDS, 0)
        set(value) = prefs.edit().putInt(SEND_DELAY_SECONDS, value.coerceAtLeast(0)).apply()

    /** Ids of the stored scheduled messages that are really delayed sends (see DelayedSend). */
    var delayedSendIds: Set<String>
        get() = prefs.getStringSet(DELAYED_SEND_IDS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(DELAYED_SEND_IDS, HashSet(value)).apply()

    /** Muted conversations and senders (see Mute). */
    var mutedKeys: Set<String>
        get() = prefs.getStringSet(MUTED_KEYS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(MUTED_KEYS, HashSet(value)).apply()

    /** Master switch: MMS is not usable for most users here, so it is off. Receiving MMS always works. */
    var mmsEnabled: Boolean
        get() = prefs.getBoolean(MMS_ENABLED, false)
        set(value) = prefs.edit().putBoolean(MMS_ENABLED, value).apply()

    var sendLongMessageMMS: Boolean
        get() = prefs.getBoolean(SEND_LONG_MESSAGE_MMS, false)
        set(sendLongMessageMMS) = prefs.edit().putBoolean(SEND_LONG_MESSAGE_MMS, sendLongMessageMMS)
            .apply()

    var sendGroupMessageMMS: Boolean
        get() = prefs.getBoolean(SEND_GROUP_MESSAGE_MMS, false)
        set(sendGroupMessageMMS) = prefs.edit()
            .putBoolean(SEND_GROUP_MESSAGE_MMS, sendGroupMessageMMS).apply()

    val isGroupMessageMmsPreferenceResolved: Boolean
        get() = prefs.contains(SEND_GROUP_MESSAGE_MMS)

    var lockScreenVisibilitySetting: Int
        get() = prefs.getInt(LOCK_SCREEN_VISIBILITY, LOCK_SCREEN_SENDER_MESSAGE)
        set(lockScreenVisibilitySetting) = prefs.edit()
            .putInt(LOCK_SCREEN_VISIBILITY, lockScreenVisibilitySetting).apply()

    var mmsFileSizeLimit: Long
        get() = prefs.getLong(MMS_FILE_SIZE_LIMIT, FILE_SIZE_200_KB)
        set(mmsFileSizeLimit) = prefs.edit().putLong(MMS_FILE_SIZE_LIMIT, mmsFileSizeLimit).apply()

    var pinnedConversations: Set<String>
        get() = prefs.getStringSet(PINNED_CONVERSATIONS, HashSet<String>())!!
        set(pinnedConversations) = prefs.edit()
            .putStringSet(PINNED_CONVERSATIONS, pinnedConversations).apply()

    fun addPinnedConversationByThreadId(threadId: Long) {
        pinnedConversations = pinnedConversations.plus(threadId.toString())
    }

    fun addPinnedConversations(conversations: List<Conversation>) {
        pinnedConversations = pinnedConversations.plus(conversations.map { it.threadId.toString() })
    }

    fun removePinnedConversationByThreadId(threadId: Long) {
        pinnedConversations = pinnedConversations.minus(threadId.toString())
    }

    fun removePinnedConversations(conversations: List<Conversation>) {
        pinnedConversations =
            pinnedConversations.minus(conversations.map { it.threadId.toString() })
    }

    var blockedKeywords: Set<String>
        get() = prefs.getStringSet(BLOCKED_KEYWORDS, HashSet<String>())!!
        set(blockedKeywords) = prefs.edit().putStringSet(BLOCKED_KEYWORDS, blockedKeywords).apply()

    fun addBlockedKeyword(keyword: String) {
        blockedKeywords = blockedKeywords.plus(keyword)
    }

    fun removeBlockedKeyword(keyword: String) {
        blockedKeywords = blockedKeywords.minus(keyword)
    }

    var exportSms: Boolean
        get() = prefs.getBoolean(EXPORT_SMS, true)
        set(exportSms) = prefs.edit().putBoolean(EXPORT_SMS, exportSms).apply()

    var exportMms: Boolean
        get() = prefs.getBoolean(EXPORT_MMS, true)
        set(exportMms) = prefs.edit().putBoolean(EXPORT_MMS, exportMms).apply()

    var importSms: Boolean
        get() = prefs.getBoolean(IMPORT_SMS, true)
        set(importSms) = prefs.edit().putBoolean(IMPORT_SMS, importSms).apply()

    var importMms: Boolean
        get() = prefs.getBoolean(IMPORT_MMS, true)
        set(importMms) = prefs.edit().putBoolean(IMPORT_MMS, importMms).apply()

    var wasDbCleared: Boolean
        get() = prefs.getBoolean(WAS_DB_CLEARED, false)
        set(wasDbCleared) = prefs.edit().putBoolean(WAS_DB_CLEARED, wasDbCleared).apply()

    var keyboardHeight: Int
        get() = prefs.getInt(SOFT_KEYBOARD_HEIGHT, context.getDefaultKeyboardHeight())
        set(keyboardHeight) = prefs.edit().putInt(SOFT_KEYBOARD_HEIGHT, keyboardHeight).apply()

    var useRecycleBin: Boolean
        get() = prefs.getBoolean(USE_RECYCLE_BIN, false)
        set(useRecycleBin) = prefs.edit().putBoolean(USE_RECYCLE_BIN, useRecycleBin).apply()

    var lastRecycleBinCheck: Long
        get() = prefs.getLong(LAST_RECYCLE_BIN_CHECK, 0L)
        set(lastRecycleBinCheck) = prefs.edit().putLong(LAST_RECYCLE_BIN_CHECK, lastRecycleBinCheck)
            .apply()

    var isArchiveAvailable: Boolean
        get() = prefs.getBoolean(IS_ARCHIVE_AVAILABLE, true)
        set(isArchiveAvailable) = prefs.edit().putBoolean(IS_ARCHIVE_AVAILABLE, isArchiveAvailable)
            .apply()

    var customNotifications: Set<String>
        get() = prefs.getStringSet(CUSTOM_NOTIFICATIONS, HashSet<String>())!!
        set(customNotifications) = prefs.edit()
            .putStringSet(CUSTOM_NOTIFICATIONS, customNotifications).apply()

    fun addCustomNotificationsByThreadId(threadId: Long) {
        customNotifications = customNotifications.plus(threadId.toString())
    }

    fun removeCustomNotificationsByThreadId(threadId: Long) {
        customNotifications = customNotifications.minus(threadId.toString())
    }

    var lastBlockedKeywordExportPath: String
        get() = prefs.getString(LAST_BLOCKED_KEYWORD_EXPORT_PATH, "")!!
        set(lastBlockedNumbersExportPath) = prefs.edit()
            .putString(LAST_BLOCKED_KEYWORD_EXPORT_PATH, lastBlockedNumbersExportPath).apply()

    var keepConversationsArchived: Boolean
        get() = prefs.getBoolean(KEEP_CONVERSATIONS_ARCHIVED, false)
        set(keepConversationsArchived) = prefs.edit()
            .putBoolean(KEEP_CONVERSATIONS_ARCHIVED, keepConversationsArchived).apply()
}
