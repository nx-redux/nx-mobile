package com.nxredux.mobile.ui

import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.menu_icon_achievements
import com.nxredux.mobile.shared.res.nav_icon_info
import com.nxredux.mobile.ui.nx.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameListTitleIconsTest {
    private val entry = switcherEntryForTest()

    @Test fun theSwitcherListOnTouchHasTheTrashAndNoRecent() {
        val sent = mutableListOf<NxButton>()
        val icons = gameListTitleIcons(switcherHints(entry), { sent += it }, recentIcon = false, touch = true)
        assertEquals(listOf("Remove"), icons.map { it.description })
        icons.single().onClick()
        assertEquals(listOf(NxButton.Y), sent)
    }

    // With the pad, a game list on a touchscreen keeps Recent as an icon.
    @Test fun aGameListOnATouchscreenKeepsRecentAsAnIcon() {
        assertEquals(listOf("Recent"), gameListTitleIcons(emptyList(), {}, recentIcon = true, touch = false, touchscreen = true).map { it.description })
    }

    @Test fun noIconsOffTouchOrWithoutAnEntry() {
        assertTrue(gameListTitleIcons(switcherHints(entry), {}, recentIcon = false, touch = false).isEmpty())
        assertTrue(gameListTitleIcons(switcherHints(null), {}, recentIcon = false, touch = true).isEmpty())
    }

    // On a device with a touchscreen, Recent, Search and Layout show whatever the bar shows.
    @Test fun aTouchscreenShowsRecentSearchAndLayoutAlways() {
        var searched = 0; var layout = 0
        val icons = gameListTitleIcons(emptyList(), {}, recentIcon = true, touch = false, touchscreen = true, onSearch = { searched++ }, onLayout = { layout++ }, layoutOpen = true)
        assertEquals(listOf("Recent", "Search", "Layout"), icons.map { it.description })
        assertEquals(listOf(false, false, true), icons.map { it.lit })
        icons[1].onClick(); icons[2].onClick()
        assertEquals(1, searched); assertEquals(1, layout)
        // Inside Recent: no Recent icon; a list that cannot be searched: no Search.
        assertEquals(listOf("Layout"), gameListTitleIcons(emptyList(), {}, recentIcon = false, touch = false, touchscreen = true, onLayout = {}).map { it.description })
        // No touchscreen: no icons (SELECT, START and Layouts stand in).
        assertEquals(emptyList(), gameListTitleIcons(emptyList(), {}, recentIcon = true, touch = false, touchscreen = false, onSearch = {}, onLayout = {}).map { it.description })
    }

    // The panel's icon is the info icon named Details on one screen, the trophy named Achievements on two.
    @Test fun thePanelsIconFollowsItsName() {
        for ((dual, art) in listOf(false to Res.drawable.nav_icon_info, true to Res.drawable.menu_icon_achievements)) {
            val icon = gameListTitleIcons(
                emptyList(), {}, recentIcon = false, touch = false, touchscreen = true,
                onPanel = {}, panelDual = dual,
            ).single()
            assertEquals(panelLabel(dual), icon.description)
            assertEquals(art, icon.art)
        }
    }

    // A small screen's title keeps the row: only the Layout icon stays (Recent, Search and the panel have their buttons).
    @Test fun aSmallScreenKeepsOnlyTheLayoutAndInfoIcons() {
        val icons = gameListTitleIcons(
            emptyList(), {}, recentIcon = true, touch = false, touchscreen = true, onSearch = {}, onLayout = {}, onPanel = {},
            layoutOnly = true,
        )
        assertEquals(listOf("Layout", panelLabel(false)), icons.map { it.description })
        val kids = gameListTitleIcons(emptyList(), {}, recentIcon = true, touch = false, touchscreen = true, onLayout = {}, onKidsLock = {}, layoutOnly = true)
        assertEquals(listOf("Layout", "Parent"), kids.map { it.description })
    }
}
