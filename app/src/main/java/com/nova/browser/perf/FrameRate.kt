package com.nova.browser

import android.view.Window

object FrameRate {
    fun apply(window: Window) {
        runCatching {
            val want = if (Prefs.cap60 && Adaptive.level >= 1) 60f else 0f
            val lp = window.attributes
            if (lp.preferredRefreshRate != want) {
                lp.preferredRefreshRate = want
                window.attributes = lp
            }
        }
    }
}
