package com.conreo.couchytv

import android.accessibilityservice.AccessibilityService
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

class HomeRedirectService : AccessibilityService() {
    private val recent = ArrayDeque<Long>()
    private var pausedUntil = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.className?.toString() !in STOCK_HOMES) return

        val now = SystemClock.elapsedRealtime()
        if (now < pausedUntil || now < stockHomeAllowedUntil) return
        if (isSameHomePress(now)) return
        if (isRedirectLoop(now)) {
            recent.clear()
            pausedUntil = now + BURST_PAUSE_MS
            return
        }
        recent.addLast(now)

        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val noTransition = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        runCatching { startActivity(intent, noTransition) }
    }

    private fun isSameHomePress(now: Long) = recent.isNotEmpty() && now - recent.last() < DEBOUNCE_MS

    private fun isRedirectLoop(now: Long): Boolean {
        while (recent.isNotEmpty() && now - recent.first() > BURST_WINDOW_MS) recent.removeFirst()
        return recent.size >= BURST_MAX
    }

    override fun onInterrupt() {}

    companion object {
        private const val GOOGLE_TV_HOME = "com.google.android.apps.tv.launcherx.home.HomeActivity"
        private const val GOOGLE_TV_FALLBACK_HOME = "com.google.android.tungsten.setupwraith.RecoveryActivity"
        private const val ANDROID_TV_HOME = "com.google.android.tvlauncher.MainActivity"
        private val STOCK_HOMES = setOf(GOOGLE_TV_HOME, GOOGLE_TV_FALLBACK_HOME, ANDROID_TV_HOME)
        private const val DEBOUNCE_MS = 700L
        private const val BURST_WINDOW_MS = 20_000L
        private const val BURST_MAX = 5
        private const val BURST_PAUSE_MS = 60_000L
        private const val STOCK_HOME_GRACE_MS = 5_000L

        @Volatile private var stockHomeAllowedUntil = 0L

        /** Keeps the redirect from bouncing the stock home straight back to Couchy when the user opens it on purpose. */
        fun allowStockHome() {
            stockHomeAllowedUntil = SystemClock.elapsedRealtime() + STOCK_HOME_GRACE_MS
        }

        fun isEnabled(context: Context): Boolean {
            val self = ComponentName(context, HomeRedirectService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
        }
    }
}
