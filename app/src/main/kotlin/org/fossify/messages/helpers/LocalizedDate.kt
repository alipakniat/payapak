package org.fossify.messages.helpers

import android.content.Context
import android.icu.text.DateFormat
import android.icu.util.ULocale
import org.fossify.commons.extensions.formatDateOrTime
import org.fossify.messages.extensions.config
import java.util.Calendar
import java.util.Locale

/**
 * Date formatting for the ad-filter screens. With a Persian UI language dates are Jalali (Solar Hijri) through
 * Android's built-in ICU PersianCalendar (no library needed); for every other language the device locale is used.
 */
object LocalizedDate {
    private fun isPersian() = Locale.getDefault().language == "fa"

    private fun uLocale(): ULocale =
        if (isPersian()) ULocale("fa_IR@calendar=persian") else ULocale.forLocale(Locale.getDefault())

    /** Today: time only. Otherwise: short date. */
    fun short(context: Context, millis: Long): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = millis }
        val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        val skeleton = if (sameDay) "Hm" else "yMMMd"
        return DateFormat.getInstanceForSkeleton(skeleton, uLocale()).format(millis)
    }

    fun full(context: Context, millis: Long): String =
        DateFormat.getInstanceForSkeleton("yMMMdHm", uLocale()).format(millis)

    /**
     * Drop-in for commons' formatDateOrTime(): with a Persian UI the date is Jalali, otherwise it delegates to commons
     * (so every other language keeps the user's chosen date format).
     */
    fun dateOrTime(context: Context, millis: Long, hideTimeOnOtherDays: Boolean, showCurrentYear: Boolean): String {
        if (!isPersian()) return millis.formatDateOrTime(context, hideTimeOnOtherDays, showCurrentYear)
        val timeSkeleton = if (context.config.use24HourFormat) "Hm" else "hm"
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = millis }
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val sameDay = sameYear && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        val skeleton = when {
            sameDay -> timeSkeleton
            else -> {
                val date = if (sameYear && !showCurrentYear) "MMMd" else "yMMMd"
                if (hideTimeOnOtherDays) date else date + timeSkeleton
            }
        }
        return DateFormat.getInstanceForSkeleton(skeleton, uLocale()).format(millis)
    }

    /** Full date + time with seconds, e.g. for the message-details dialog. */
    fun fullWithSeconds(context: Context, millis: Long): String {
        val time = if (context.config.use24HourFormat) "Hms" else "hms"
        return DateFormat.getInstanceForSkeleton("yMMMd$time", uLocale()).format(millis)
    }
}
