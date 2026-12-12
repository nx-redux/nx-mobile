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
}
