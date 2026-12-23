package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.TitleElement
import com.nxredux.mobile.settings.TitleKey
import com.nxredux.mobile.settings.TitlePage
import androidx.compose.runtime.compositionLocalOf

/** One page's Info group: which parts of a game's info its layouts draw. */
data class InfoShown(val details: Boolean, val description: Boolean, val achievements: Boolean, val playTime: Boolean) {
    companion object {
        val ALL = InfoShown(details = true, description = true, achievements = true, playTime = true)
        val NONE = InfoShown(details = false, description = false, achievements = false, playTime = false)
    }
}

/** One page's Page title group: whether its name, its count and (the Games tab's) console draw (hidden, left out: a row goes only with all of it hidden). */
data class TitleShown(val name: Boolean, val count: Boolean, val console: Boolean = true) {
    companion object { val ALL = TitleShown(name = true, count = true) }
}

/**
 * The Layouts switches the menus draw by, decoded once from the settings ([layoutToggles]) so moving through a menu
 * reads none of them.
 */
data class LayoutToggles(
    val home: InfoShown = InfoShown.ALL, val games: InfoShown = InfoShown.ALL, val switcher: InfoShown = InfoShown.ALL,
    val titles: Map<TitlePage, TitleShown> = emptyMap(),
    val tabWords: Boolean = true, val recentIcon: Boolean = true, val searchIcon: Boolean = true,
    val tabName: Boolean = true, val layoutIcon: Boolean = true, val detailsIcon: Boolean = true,
) {
    fun title(page: TitlePage): TitleShown = titles[page] ?: TitleShown.ALL

    /** The Info groups apply on a phone's [single] screen only: on a tablet or two screens everything shows. */
    fun phone(single: Boolean): LayoutToggles = if (single) this else copy(home = InfoShown.ALL, games = InfoShown.ALL, switcher = InfoShown.ALL)

    /**
     * Whether the top row stays: anything in it shows, a word ([words]: the tabs, the tab's name, a list's title), an
     * icon the device draws (with a [touchscreen]; Recent and Search not on a [small] screen; the page's [details] icon,
     * where it has one) or Kids Mode's lock. The settings decide, never the selection, so the content never jumps as the
     * selection moves.
     */
    fun topRowShown(words: Boolean, touchscreen: Boolean, small: Boolean, kidsLock: Boolean, details: Boolean): Boolean =
        words || kidsLock || touchscreen && (layoutIcon || details || !small && (recentIcon || searchIcon))

    /**
     * A game list's top row title: a [console]'s name follows the Games page's Console, any other list's (a
     * collection's) [tabName]; its place ("3 / 15") the Games page's Count, as every game list's.
     */
    fun listTitle(console: Boolean): TitleShown =
        TitleShown(name = if (console) title(TitlePage.GAMES).console else tabName, count = title(TitlePage.GAMES).count)

    companion object { val ALL = LayoutToggles() }
}

/** Whether this page has its top row ([LayoutToggles.topRowShown]); dropped, the content takes its room. */
val LocalTopRow = compositionLocalOf { true }

fun layoutToggles(
    infoHidden: Set<InfoKey>, titleHidden: Set<TitleKey>, tabWords: Boolean, recentIcon: Boolean, searchIcon: Boolean, tabName: Boolean = true,
    layoutIcon: Boolean = true, detailsIcon: Boolean = true,
): LayoutToggles {
    fun info(page: InfoPage): InfoShown {
        fun on(e: InfoElement) = InfoKey(page, e) !in infoHidden
        return InfoShown(on(InfoElement.DETAILS), on(InfoElement.DESCRIPTION), on(InfoElement.ACHIEVEMENTS), on(InfoElement.PLAY_TIME))
    }
    val titles = TitlePage.entries.associateWith { p ->
        fun on(e: TitleElement) = TitleKey(p, e) !in titleHidden
        TitleShown(on(TitleElement.NAME), on(TitleElement.COUNT), on(TitleElement.CONSOLE))
    }
    return LayoutToggles(info(InfoPage.HOME), info(InfoPage.GAMES), info(InfoPage.SWITCHER), titles, tabWords, recentIcon, searchIcon, tabName, layoutIcon, detailsIcon)
}
