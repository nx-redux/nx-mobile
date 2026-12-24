package com.nxredux.mobile.settings

import com.nxredux.mobile.runner.BottomScreen
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat

/**
 * [FakeAppSettings] that also keeps the settings an [com.nxredux.mobile.ui.AppState] test reads back on its way to
 * the menu: the stored basics, with onboarding done unless [onboardingDone] says otherwise. Anything else the
 * interface defaults still drops its writes, so each test file overrides only its own extras.
 */
open class MemoryAppSettings(
    treeRef: ContentRef? = null,
    padSkin: Boolean = true,
    menuStyles: Map<MenuCategory, MenuStyle> = emptyMap(),
    gameListStyle: MenuStyle = MenuStyles.DEFAULT_GAME_LIST_STYLE,
    androidGamesAsked: Boolean = false,
    override var onboardingDone: Boolean? = true,
) : FakeAppSettings(treeRef, padSkin, menuStyles, gameListStyle, androidGamesAsked) {
    override var debugLog = false
    override var secondScreen = true
    override var pauseWhenUnfocused = true
    override var bottomScreen = BottomScreen.AUTO
    override var saveFormat = SaveFormat.DEFAULT
    override var stateFormat = StateFormat.DEFAULT
    override var useExtractedFileName = false
    override var allFilesAsked = false
    override var onboardingStep: String? = null
    override var onboardingHandheld: Boolean? = null
    override var switcherLayout = SwitcherLayout.DEFAULT
}

/**
 * [MemoryAppSettings] with Kids Mode's settings kept: [pin] is compared as typed (the real store keeps a salted hash).
 */
open class KidsMemorySettings(
    treeRef: ContentRef? = ContentRef("Home"),
    androidGamesAsked: Boolean = false,
    override var kidsEnabled: Boolean,
    override var kidsFlagHome: String?,
    var pin: String?,
) : MemoryAppSettings(treeRef, padSkin = false, gameListStyle = MenuStyle.LIST, androidGamesAsked = androidGamesAsked) {
    override var kidsSchedule: String? = null   // the default: Mon–Thu locked, Fri–Sun 9:00–20:00
    override var kidsAllowedApps: Set<String> = emptySet()
    override var kidsUnlockUntil = 0L
    override fun setKidsPin(pin: String) { this.pin = pin }
    override fun kidsPinMatches(pin: String) = pin == this.pin
    override val kidsPinSet get() = pin != null
    override fun clearKidsPin() { pin = null }
}

/**
 * The art screens' settings: a home on "Home", onboarding done, and the art types kept (Square, Landscape and
 * Portrait on).
 */
open class ArtMemorySettings(padSkin: Boolean = true, androidGamesAsked: Boolean = false) :
    FakeAppSettings(ContentRef("Home"), padSkin = padSkin, androidGamesAsked = androidGamesAsked) {
    override var onboardingDone: Boolean? = true
    override var onboardingStep: String? = null
    override var onboardingHandheld: Boolean? = null
    override var artBox2d = false
    override var artWheel = false
    override var artSquare = true
    override var artLandscape = true
    override var artPortrait = true
    override var artMix = false
}
