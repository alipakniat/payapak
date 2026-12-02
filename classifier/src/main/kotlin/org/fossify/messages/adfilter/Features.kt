package org.fossify.messages.adfilter

import java.util.regex.Pattern

/** Rule flags + meta-token string. Mirrors scripts/features.py exactly (see that file for the Python originals). */
data class Flags(
    val optOut: Boolean,
    val adWord: Boolean,
    val link: Boolean,
    val otp: Boolean,
    val txn: Boolean,
) {
    /** "10101"-style string in the order optout, adword, link, otp, txn (used by parity tests). */
    fun bits(): String = listOf(optOut, adWord, link, otp, txn).joinToString("") { if (it) "1" else "0" }
}

object Features {
    // Python's \b / \s / \d are replaced by explicit constructs so desktop JVM, Android (ICU) and Python agree:
    //  - normalized text has only single ASCII spaces, so \s == ' '
    //  - \d == [0-9] after digit normalization; \D == [^0-9]
    //  - \b is expressed with lookarounds over [\p{L}\p{N}_]
    private const val W = "[\\p{L}\\p{N}_]"
    private const val NOT_W_AFTER = "(?!$W)"
    private const val NOT_W_BEFORE = "(?<!$W)"

    private val OPT_OUT = Pattern.compile(
        "لغو *(عضویت|اشتراک)? *[:\\-]? *[0-9]{1,4}" +
            "|لغو *[0-9]{1,3}$NOT_W_AFTER" +
            "|برای لغو" +
            "|ارسال *(عدد)? *[0-9]{1,3} *(به|جهت)" +
            "|stop *[0-9]" +
            "|ارسال *(کلمه)? *«?لغو",
    )
    private val AD_WORDS = Pattern.compile(
        "تخفیف|جشنواره|قرعه ?کشی|فروش ویژه|حراج|هدیه رایگان|جایزه|کد تخفیف|پیشنهاد ویژه|ثبت ?نام کنید|همین امروز|" +
            "فرصت (محدود|استثنایی)|ارزان|مشاوره رایگان|وام (بدون|فوری)|سود ?(ماهانه|روزانه)|درآمد|بیمه|" +
            "پیامک تبلیغاتی|مجتمع|املاک|آموزشگاه|کلاس",
    )
    private val LINK = Pattern.compile(
        "https?://|www\\.|[a-z0-9\\-]+\\.(ir|com|net|org|me|ly|co|xyz|top|ink|click|link)$NOT_W_AFTER|bit\\.ly|t\\.me|wa\\.me",
    )
    private val OTP = Pattern.compile(
        "کد (تایید|ورود|فعال ?سازی|امنیتی|یکبار مصرف|احراز)|رمز (یکبار|پویا|دوم|ورود|موقت)|otp|verification code|" +
            "code *[:\\-]? *[0-9]{4,8}|${NOT_W_BEFORE}cvv2$NOT_W_AFTER",
    )
    private val TXN = Pattern.compile(
        "(برداشت|واریز|انتقال|خرید|مانده|موجودی|پرداخت|کارت به کارت|پایا|ساتنا)[^0-9]{0,40}[0-9][0-9,.]* *(ریال|تومان|rial)" +
            "|مبلغ[^0-9]{0,10}[0-9]|مانده *[:\\-]? *[0-9]",
    )

    fun flags(normalized: String): Flags = Flags(
        optOut = OPT_OUT.matcher(normalized).find(),
        adWord = AD_WORDS.matcher(normalized).find(),
        link = LINK.matcher(normalized).find(),
        otp = OTP.matcher(normalized).find(),
        txn = TXN.matcher(normalized).find(),
    )

    private val MOBILE = Pattern.compile("09[0-9]{9}")

    /** [address] must already be normalized with [TextNormalizer.normalizeAddress]. */
    fun senderKind(address: String): String {
        if (MOBILE.matcher(address).matches()) return "mobile"
        if (address.isNotEmpty() && address.all { it.isDigit() }) {
            return "digits" + minOf(address.codePointCount(0, address.length), 13)
        }
        return "alpha"
    }

    /** The meta "sentence" fed to the word-level vectorizer. Note the deliberate trailing space when no flags are set. */
    fun metaString(address: String, normalized: String, flags: Flags = flags(normalized)): String {
        val sb = StringBuilder("__k_").append(senderKind(address)).append(' ')
        val names = listOf("optout" to flags.optOut, "adword" to flags.adWord, "link" to flags.link, "otp" to flags.otp, "txn" to flags.txn)
        sb.append(names.filter { it.second }.joinToString(" ") { "__" + it.first })
        return sb.toString()
    }
}
