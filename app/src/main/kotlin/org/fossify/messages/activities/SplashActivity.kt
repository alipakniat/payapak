package org.fossify.messages.activities

import android.content.Intent
import android.os.SystemClock
import org.fossify.commons.activities.BaseSplashActivity
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.WhatsNew

class SplashActivity : BaseSplashActivity() {
    override fun initActivity() {
        // The app language (applied through AppCompat) can make Android re-create this screen a moment after it
        // started, so this code can run twice within a few milliseconds. Opening the next screen twice left two copies
        // on the back stack (Back from the inbox showed the old one underneath). The second run only closes itself.
        val now = SystemClock.elapsedRealtime()
        if (lastHandOff != 0L && now - lastHandOff < DUPLICATE_WINDOW_MS) {
            finish()
            return
        }
        lastHandOff = now

        val first = when {
            !config.setupDone -> SetupActivity::class.java
            WhatsNew.notesSince(config.whatsNewSeenVersion).isNotEmpty() -> WhatsNewActivity::class.java
            else -> MainActivity::class.java
        }
        startActivity(Intent(this, first))
        finish()
    }

    private companion object {
        const val DUPLICATE_WINDOW_MS = 700L

        @Volatile
        var lastHandOff = 0L
    }
}
