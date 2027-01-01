package ir.karajrent.x.security

import android.app.Activity
import android.view.WindowManager

/** Keeps secrets out of screenshots/recents and crash output. There is no crash reporting SDK in this app. */
object PrivacyManager {
    fun secureWindow(activity: Activity, secure: Boolean) {
        if (secure) activity.window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private val keyLike = Regex("""(?i)(sk|tvly|fc|apify_api|lk|key|token|bearer)[-_ ]?[A-Za-z0-9_\-]{12,}""")
    fun redact(text: String): String = keyLike.replace(text, "[redacted]")

    fun installCrashRedactor() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            previous?.uncaughtException(t, RuntimeException(redact(e.toString())).apply { stackTrace = e.stackTrace })
        }
    }
}
