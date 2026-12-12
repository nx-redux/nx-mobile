package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.TitlePage
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which Page title group a game list's title follows. */
class ListTitlePageTest {
    // A console's list is titled by the console's name, a collection's by the collection's: each follows its own tab's
    // Page title (its Name the list's title, its Count the list's place); every other list the Games page's.
    @Test fun a_list_follows_the_page_title_of_what_it_is_named_after() {
        assertEquals(TitlePage.CONSOLES, listTitlePage(ListSource.Console(emptyList())))
        assertEquals(TitlePage.COLLECTIONS, listTitlePage(ListSource.Collection("RPGs")))
        assertEquals(TitlePage.COLLECTIONS, listTitlePage(ListSource.Filtered(ListSource.Collection("RPGs"), "zel")))
        assertEquals(TitlePage.GAMES, listTitlePage(ListSource.AllGames))
        assertEquals(TitlePage.GAMES, listTitlePage(ListSource.Recent))
        assertEquals(TitlePage.GAMES, listTitlePage(ListSource.Search("zel")))
    }

    // The Games tab's Grid is titled by the selected game's name: the Games page's Name hides it, its room kept. A
    // console's or collection's list keeps it there (its Name hides the list's own title).
    @Test fun the_games_tab_grid_name_follows_the_games_page_name() {
        val hidden = com.nxredux.mobile.ui.nx.TitleShown(name = false, count = true)
        assertEquals(false, gamesGridNameShown(tab = true, games = hidden))
        assertEquals(true, gamesGridNameShown(tab = true, games = com.nxredux.mobile.ui.nx.TitleShown.ALL))
        assertEquals(true, gamesGridNameShown(tab = false, games = hidden))
    }
}
