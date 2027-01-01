package com.jamakr4.sysmntr.ui

import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.Window
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hides the Android status bar at the top and the SAIC bar at the side, which is the system's navigation bar.
 * The car's own components bring them back, sometimes without any focus change. So they are hidden again on
 * every sign of them, until they stay away. Same approach as in ABettrLnchr and the 360 camera app.
 */
class Fullscreen(private val window: Window, private val content: View) {
    private val decor = window.decorView
    private var resumed = false
    private var pending = false
    private var lastApply = 0L
    private val restore = Runnable {
        pending = false
        if (resumed && decor.hasWindowFocus()) {
            apply()
            if (ViewCompat.getRootWindowInsets(decor)?.let(::barsVisible) == true) schedule(RETRY_MS)
        }
    }

    init {
        listenForLegacyVisibility()
        ViewCompat.setOnApplyWindowInsetsListener(content) { _, insets ->
            if (barsVisible(insets)) schedule(SETTLE_MS)
            insets
        }
        apply()
    }

    fun onResume() {
        resumed = true
        apply()
        schedule(0)
    }

    fun onPause() {
        resumed = false
        cancel()
    }

    fun onFocusChanged(hasFocus: Boolean) = if (hasFocus) schedule(0) else cancel()

    fun release() {
        onPause()
        ViewCompat.setOnApplyWindowInsetsListener(content, null)
        clearLegacyVisibility()
    }

    @Suppress("DEPRECATION") // the car has API 28
    private fun apply() {
        lastApply = SystemClock.uptimeMillis()
        // The bars lie on top of the content while they are visible and never resize it.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT < 30) {
            val flags = decor.systemUiVisibility or HIDDEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            if (decor.systemUiVisibility != flags) decor.systemUiVisibility = flags
        }
        val controller = WindowCompat.getInsetsController(window, decor)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    /** Collects bursts of callbacks into one attempt, at most every [SETTLE_MS]. */
    private fun schedule(delayMs: Long) {
        if (!resumed || pending || !decor.hasWindowFocus()) return
        pending = true
        decor.postDelayed(restore, maxOf(delayMs, SETTLE_MS - (SystemClock.uptimeMillis() - lastApply)))
    }

    private fun cancel() {
        decor.removeCallbacks(restore)
        pending = false
    }

    @Suppress("DEPRECATION")
    private fun listenForLegacyVisibility() {
        if (Build.VERSION.SDK_INT < 30) decor.setOnSystemUiVisibilityChangeListener { flags ->
            if (flags and HIDDEN != HIDDEN) schedule(0)
        }
    }

    @Suppress("DEPRECATION")
    private fun clearLegacyVisibility() {
        if (Build.VERSION.SDK_INT < 30) decor.setOnSystemUiVisibilityChangeListener(null)
    }

    private fun barsVisible(insets: WindowInsetsCompat) =
        insets.isVisible(WindowInsetsCompat.Type.statusBars()) || insets.isVisible(WindowInsetsCompat.Type.navigationBars())

    private companion object {
        const val SETTLE_MS = 100L
        const val RETRY_MS = 500L

        @Suppress("DEPRECATION")
        const val HIDDEN = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
    }
}
