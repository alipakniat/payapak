package org.fossify.messages

import android.app.Activity
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.view.View
import org.fossify.commons.FossifyApp
import org.fossify.commons.activities.CustomizationActivity
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.SIDELOADING_FALSE
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.messages.extensions.config
import org.fossify.messages.extensions.rescheduleAllScheduledMessages
import org.fossify.messages.helpers.MessagingCache
import org.fossify.commons.R as commonsR

class App : FossifyApp() {
    override val isAppLockFeatureAvailable = true

    override fun onCreate() {
        super.onCreate()
        disableCommonsPromotions()
        useLightThemeByDefault()
        registerActivityLifecycleCallbacks(HideAppIconColor)
        if (hasPermission(PERMISSION_READ_CONTACTS)) {
            listOf(
                ContactsContract.Contacts.CONTENT_URI,
                ContactsContract.Data.CONTENT_URI,
                ContactsContract.DisplayPhoto.CONTENT_URI
            ).forEach {
                try {
                    contentResolver.registerContentObserver(it, true, contactsObserver)
                } catch (_: Exception) {
                }
            }
        }

        ensureBackgroundThread {
            rescheduleAllScheduledMessages()
        }
    }

    /**
     * The commons library sells a "Fossify Thank You" add-on, can show a "download this app from us" dialog and warns
     * that changing the app icon may lose it. None applies to PayaPak: mark the add-on as owned (hides the offers,
     * unlocks the font picker), the check as passed and the warning as seen.
     */
    private fun disableCommonsPromotions() {
        config.hadThankYouInstalled = true
        config.appSideloadingStatus = SIDELOADING_FALSE
        config.wasAppIconCustomizationWarningShown = true // the icon never changes, see HideAppIconColor
    }

    /**
     * The commons library starts dark (and follows the phone on Android 12+). PayaPak starts light; a theme the user
     * saved earlier is kept.
     */
    private fun useLightThemeByDefault() {
        if (config.defaultThemeApplied) return
        config.defaultThemeApplied = true
        if (config.hasStoredTheme) return
        config.isSystemThemeEnabled = false
        config.textColor = getColor(commonsR.color.theme_light_text_color)
        config.backgroundColor = getColor(commonsR.color.theme_light_background_color)
    }

    /**
     * PayaPak has one launcher icon. Hide the library's icon colour row (and its "the icon may disappear" warning);
     * the switching itself is disabled at build time, see app/build.gradle.kts.
     */
    private object HideAppIconColor : ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            if (activity is CustomizationActivity) {
                activity.findViewById<View>(commonsR.id.customization_app_icon_color_holder)?.beGone()
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    private val contactsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            MessagingCache.namePhoto.evictAll()
            MessagingCache.participantsCache.evictAll()
        }
    }
}
