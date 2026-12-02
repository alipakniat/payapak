package org.fossify.messages.helpers

import android.content.Context
import org.fossify.messages.R
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * The filter's score as shown on a blocked message. Most ads score close to 1, so a whole percent shows nearly all of them
 * as "99%". We show one decimal, rounded down. Everything from 99.9% up gets a single "over 99.9%" label, because more
 * digits would suggest a precision the model does not have.
 */
object AdConfidence {
    private const val TOP = 0.999

    fun format(context: Context, probability: Double, locale: Locale = Locale.getDefault()): String {
        val percent = NumberFormat.getPercentInstance(locale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
            roundingMode = RoundingMode.FLOOR
        }
        // BigDecimal.valueOf keeps 0.997 as 0.997 (the raw double is a hair below it and would round down to 99.6)
        val shown = percent.format(BigDecimal.valueOf(probability.coerceAtMost(TOP)))
        return if (probability >= TOP) context.getString(R.string.ad_confidence_over, shown) else shown
    }
}
