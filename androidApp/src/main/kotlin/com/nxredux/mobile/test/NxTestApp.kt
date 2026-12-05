package com.nxredux.mobile.test

import com.nxredux.mobile.ui.AppState

/**
 * Test-hook builds only (BuildConfig.TEST_HOOKS): the running menu's [AppState], for the debug receiver's art hooks, which
 * go through the same app objects the screens use. Set by MainActivity; null without a menu activity or without test hooks.
 */
object NxTestApp {
    @Volatile var state: AppState? = null
}
