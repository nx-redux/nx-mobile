package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MemoryAppSettings
import com.nxredux.mobile.settings.MenuStyle

/** The Widgets page tests' settings: a home on "Home", onboarding done, the Games tab's switch kept. */
internal open class WidgetsTestSettings : MemoryAppSettings(ContentRef("Home"), padSkin = false, gameListStyle = MenuStyle.LIST) {
    override var showGamesTab = true
}
