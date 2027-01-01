package com.jamakr4.sysmntr.ui

import android.view.View
import android.view.Window

/** Hides the system bars. The car's Android 9 brings them back now and then, so they are hidden again. */
@Suppress("DEPRECATION") // the replacement needs API 30, the car has API 28
class Fullscreen(window: Window) {
    private val decor = window.decorView
    private val hide = Runnable { apply() }

    init {
        decor.setOnSystemUiVisibilityChangeListener { visible ->
            if (visible and HIDDEN != HIDDEN) {
                decor.removeCallbacks(hide)
                decor.postDelayed(hide, 100)
            }
        }
    }

    fun apply() {
        decor.systemUiVisibility = HIDDEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
    }

    fun release() {
        decor.removeCallbacks(hide)
        decor.setOnSystemUiVisibilityChangeListener(null)
    }

    private companion object {
        const val HIDDEN = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
    }
}
