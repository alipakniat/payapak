# پیاپک · PayaPak
<img alt="" src="graphics/icon.png" width="120" />

**پیامک بدون تبلیغ.** پیاپک برنامهٔ پیامک اندروید است که پیامک‌های تبلیغاتی فرستنده‌های ناشناس را بی‌صدا به پوشهٔ «تبلیغات مسدودشده» می‌برد. همهٔ تشخیص روی خود گوشی انجام می‌شود و برنامه اصلاً دسترسی اینترنت ندارد.

- هرگز فیلتر نمی‌شود: مخاطبان، کسانی که به آن‌ها پیام داده‌اید، فرستنده‌های مورد اعتماد، رمزهای یکبارمصرف و پیام‌های بانکی.
- «تبلیغ نیست» و «تبلیغ است» برای اصلاح اشتباه‌ها؛ پاک‌سازی تبلیغ‌های قدیمی با امکان بازگرداندن.
- تأخیر در ارسال، زمان‌بندی پیام، بی‌صدا کردن گفت‌وگو، تاریخ شمسی، رابط فارسی و انگلیسی.
- اندروید ۸ به بالا. رایگان و متن‌باز (GPL-3.0).

**[دریافت برنامه (APK) · Download the app](https://github.com/alipakniat/payapak/releases/latest)**

## PayaPak (English)
An Android SMS app that quietly moves adverts from unknown senders into a «Blocked ads» folder. Detection runs on the
phone only; the app has no internet permission. Contacts, people you have written to, trusted senders, one-time codes
and bank messages are never filtered. Persian and English, Android 8 and later.

### The ad filter
`app/src/main/assets/adfilter/` holds the filter files shipped with the app:
- `model.bin`: a logistic-regression model over character fragments (2-5 characters) of normalised text. It was
  trained on private messages, but keeps **only fragments that occur at 10 or more different senders and contain no
  digit**, so no personal text is in it.
- `sender_policy.csv`: company senders that are never filtered (`trusted`); no number of a person and no blocking rules.
- `ad_texts.txt`: fingerprints of known advert texts (empty in this release).

Users improve the filter by sharing their corrections (Settings, Export corrections, Share). The decision code is the
pure-Kotlin module `classifier/` (tested with `./gradlew :classifier:test`).

### Building
JDK 17 and the Android SDK:
```
./gradlew :app:assembleFossRelease      # app/build/outputs/apk/foss/release/
```
Release signing reads `keystore.properties` (see `keystore.properties_sample`); without it the APK is unsigned.

### Licence
GPL-3.0, see [LICENSE](LICENSE). PayaPak is based on [Fossify Messages](https://github.com/FossifyOrg/Messages)
(© Fossify and contributors), also GPL-3.0, and uses the [Fossify Commons](https://github.com/FossifyOrg/Commons) library.
