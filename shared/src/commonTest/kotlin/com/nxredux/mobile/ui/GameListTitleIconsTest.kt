package com.nxredux.mobile.ui

import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.menu_icon_achievements
import com.nxredux.mobile.shared.res.nav_icon_info
import com.nxredux.mobile.ui.layouts.LayoutToggles
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class GameListTitleIconsTest {
    private val noRecent = LayoutToggles.ALL.copy(recentIcon = false)

    @Test fun aTouchscreenShowsRecentSearchLayoutPanelAndLock() {
        val sent = mutableListOf<NxButton>()
        var searched = 0; var layout = 0; var panel = 0; var lock = 0
        val icons = gameListTitleIcons(
            { sent += it }, touchscreen = true,
            onSearch = { searched++ }, onLayout = { layout++ }, layoutOpen = true, onPanel = { panel++ }, onKidsLock = { lock++ },
        )
        assertEquals(listOf("Recent", "Search", "Layout", "Details", "Parent"), icons.map { it.description })
        assertEquals(listOf(false, false, true, false, false), icons.map { it.lit })
        icons.forEach { it.onClick() }
        assertEquals(listOf(NxButton.SELECT), sent)
        assertEquals(listOf(1, 1, 1, 1), listOf(searched, layout, panel, lock))
        assertEquals(listOf("Layout"), gameListTitleIcons({}, touchscreen = true, onLayout = {}, toggles = noRecent).map { it.description })
        // Without a touchscreen only the Parent lock icon shows.
        assertEquals(listOf("Parent"), gameListTitleIcons({}, touchscreen = false, onSearch = {}, onLayout = {}, onKidsLock = {}).map { it.description })
        assertEquals(emptyList(), gameListTitleIcons({}, touchscreen = false, onSearch = {}, onLayout = {}).map { it.description })
    }

    @Test fun thePanelsIconFollowsItsName() {
        for ((dual, art) in listOf(false to Res.drawable.nav_icon_info, true to Res.drawable.menu_icon_achievements)) {
            val icon = gameListTitleIcons(
                {}, touchscreen = true, onPanel = {}, panelDual = dual, toggles = noRecent,
            ).single()
            assertEquals(panelLabel(dual), icon.description)
            assertEquals(art, icon.art)
        }
    }

    @Test fun aSmallScreenKeepsOnlyTheLayoutAndInfoOrParentIcons() {
        val icons = gameListTitleIcons(
            {}, touchscreen = true, onSearch = {}, onLayout = {}, onPanel = {},
            layoutOnly = true,
        )
        assertEquals(listOf("Layout", panelLabel(false)), icons.map { it.description })
        val kids = gameListTitleIcons({}, touchscreen = true, onLayout = {}, onKidsLock = {}, layoutOnly = true)
        assertEquals(listOf("Layout", "Parent"), kids.map { it.description })
    }
}
