package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals

class GamesTabTopTest {
    private fun game(system: SystemFolder, name: String) = Listed(
        system, GameEntry(ContentRef("Home/Roms/$name"), name, name, folder = ContentRef("Home/Roms"), sourceId = "home", relativeDir = "Roms"),
    )
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList())
    private val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
    private val nameless = SystemFolder("", "gpgx_sms", null, emptyList())

    @Test fun theTitleIsTheHighlightedGamesConsole() {
        val entries = listOf(game(gba, "Advance Wars"), game(android, "Alto"), game(nameless, "Alex Kidd"))
        assertEquals("Game Boy Advance", gamesTabTitle(entries, 0))
        assertEquals(ListSource.Console(gba).title, gamesTabTitle(entries, 0))
        assertEquals("Android", gamesTabTitle(entries, 1))
        assertEquals("GPGX", gamesTabTitle(entries, 2))
        assertEquals("Games", gamesTabTitle(emptyList(), 0))
        assertEquals("Games", gamesTabTitle(entries, 7))
    }

    @Test fun theTabsIconsFollowAConsoleListsConditions() {
        val console = ListSource.Console(gba)
        assertEquals(GameListIcons(search = true, layout = true), gameListIcons(console, tab = false, canSearch = false, layoutOptions = true))
        assertEquals(GameListIcons(search = true, layout = true), gameListIcons(ListSource.AllGames, tab = true, canSearch = true, layoutOptions = true))
        assertEquals(GameListIcons(search = false, layout = false), gameListIcons(ListSource.AllGames, tab = true, canSearch = false, layoutOptions = false))
        assertEquals(GameListIcons(search = false, layout = true), gameListIcons(ListSource.Hidden, tab = false, canSearch = true, layoutOptions = true))
    }
}
