package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.compositionLocalOf

/**
 * What the launcher screens (the main menu, Home included, and the game lists) draw of their chrome, after the Layouts
 * settings: [buttonHints] their hints, [homeStats] (Home stats) Home's stats strip, and [toggles] the rest (the Info
 * and Page title groups, the tab words, the Recent and Search icons). A part turned off leaves its room empty. Every
 * other screen (Settings, the tool pages, the in-game menu) keeps all of it whatever the settings, but Settings and the
 * tool pages drop their hint bars with [buttonHints] ([com.nxredux.mobile.ui.pageHintBarHidden]).
 */
data class LauncherChrome(
    val buttonHints: Boolean = true,
    /** Y Netplay in the hint bar (its Layouts row); out of it, the game's menu offers Netplay. */
    val netplayHint: Boolean = true,
    /** A touch-only screen: no hint bar at all ([NxHintBar]); a game list keeps the bar's row empty all the same. */
    val noBar: Boolean = false,
    val homeStats: Boolean = true,
    val toggles: LayoutToggles = LayoutToggles.ALL,
) {
    /** Button hints Off with buttons to press: the bar's hints hidden, its room empty. False on touch, which has no hints to hide. */
    val emptyBarRoom: Boolean get() = !buttonHints && !noBar

    /** A game list's title (the Games page's Page title name). */
    val listTitle: Boolean get() = toggles.title(com.nxredux.mobile.settings.TitlePage.GAMES).name

    /** Any of the Games page's info shows. */
    val extraInfo: Boolean get() = toggles.games != InfoShown.NONE
}

/**
 * The chrome in effect: Button hints and Home stats follow their settings in every footer mode, a part turned off
 * leaving its room empty, and [toggles] ride along. Touch only ([FooterMode.BUTTONS]) there is no hint bar
 * ([NxHintBar]) and Netplay always moves to the game's menu.
 */
fun launcherChromeFor(
    buttonHints: Boolean, mode: FooterMode, netplayHint: Boolean = true, homeStats: Boolean = true,
    toggles: LayoutToggles = LayoutToggles.ALL,
): LauncherChrome {
    val touch = mode == FooterMode.BUTTONS
    return LauncherChrome(
        buttonHints = buttonHints,
        netplayHint = buttonHints && netplayHint && !touch,   // touch: no bar, the game's menu leads with Netplay
        noBar = touch, homeStats = homeStats, toggles = toggles,
    )
}

/**
 * The main menu body's chrome under [shown] (the chrome in effect): the tabs are at the bottom and the main menu has no
 * hint bar, so the body is laid out as on a touch-only screen: no bar under it, Recent and Search icons at the top
 * right, Netplay in the game's menu.
 */
fun mainMenuBodyChrome(shown: LauncherChrome): LauncherChrome =
    shown.copy(buttonHints = false, netplayHint = false, noBar = true)

/** The launcher screens' chrome ([launcherChromeFor]); App provides it. Everything shown by default. */
val LocalLauncherChrome = compositionLocalOf { LauncherChrome() }
