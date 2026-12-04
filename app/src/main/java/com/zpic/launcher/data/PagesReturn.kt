package com.zpic.launcher.data

/**
 * Coming back from an app that was opened on the app pages. Return within the window (by Back, Home or recents)
 * and the app pages are still there, where you left them; come back later and it's the home screen, as usual.
 *
 * Times are a monotonic clock in milliseconds (SystemClock.elapsedRealtime), so changing the phone's time can't
 * keep the app pages open for good or close them early.
 */
class PagesReturn {
    private var openedAt = -1L
    private var leftAt = -1L

    /** An app was just opened; [fromPages] says whether the app pages were showing at the time. */
    fun opened(fromPages: Boolean, now: Long) {
        openedAt = if (fromPages) now else -1L
    }

    /**
     * Home is going to the background. True keeps the app pages open: an app opened from them moments ago is what's
     * taking over. Anything else (the screen turning off, a settings page) leaves home as before.
     */
    fun leaving(now: Long): Boolean {
        val keep = openedAt >= 0 && now - openedAt in 0..OPENING_MS
        leftAt = if (keep) now else -1L
        openedAt = -1L
        return keep
    }

    /**
     * Home is back. True when the app pages kept by [leaving] should still be showing: back within [windowMs].
     * Answers once per trip; a window of 0 or less turns this off.
     */
    fun back(now: Long, windowMs: Long): Boolean {
        val ok = windowMs > 0 && leftAt >= 0 && now - leftAt in 0..windowMs
        leftAt = -1L
        return ok
    }

    private companion object {
        /** How soon after a launch home must leave for it to count as that app taking over. */
        const val OPENING_MS = 3_000L
    }
}
