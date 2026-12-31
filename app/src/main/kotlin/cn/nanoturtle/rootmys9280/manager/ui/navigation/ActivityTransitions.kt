package cn.nanoturtle.rootmys9280.manager.ui.navigation

import android.app.Activity
import android.os.Build
import cn.nanoturtle.rootmys9280.manager.R

/**
 * Configures a child Activity to enter from the right and exit by sliding left-to-right,
 * replacing the default Android 14+ scale-down close transition.
 */
fun Activity.applyHorizontalSlideTransitions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(
            Activity.OVERRIDE_TRANSITION_OPEN,
            R.anim.activity_slide_in_right,
            R.anim.activity_slide_out_left,
        )
        overrideActivityTransition(
            Activity.OVERRIDE_TRANSITION_CLOSE,
            R.anim.activity_slide_in_left,
            R.anim.activity_slide_out_right,
        )
    }
}

/** Pre-API 34 fallback to pair with [applyHorizontalSlideTransitions] inside `finish()`. */
fun Activity.applyHorizontalCloseTransitionLegacy() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        @Suppress("DEPRECATION")
        overridePendingTransition(
            R.anim.activity_slide_in_left,
            R.anim.activity_slide_out_right,
        )
    }
}
