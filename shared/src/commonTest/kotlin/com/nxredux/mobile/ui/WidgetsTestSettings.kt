package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.BottomScreen
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat

/** The Widgets page tests' settings: a home on "Home", onboarding done, the defaulted settings kept in memory. */
internal open class WidgetsTestSettings : FakeAppSettings(ContentRef("Home"), padSkin = false, gameListStyle = MenuStyle.LIST) {
    override var debugLog = false
    override var secondScreen = true
    override var pauseWhenUnfocused = true
    override var bottomScreen = BottomScreen.AUTO
    override var saveFormat = SaveFormat.DEFAULT
    override var stateFormat = StateFormat.DEFAULT
    override var useExtractedFileName = false
    override var allFilesAsked = false
    override var onboardingDone: Boolean? = true
    override var onboardingStep: String? = null
    override var switcherLayout = SwitcherLayout.DEFAULT
    override var showGamesTab = true
}
