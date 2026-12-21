package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals

/** The hidden list's second line: the console tag, an extra copy's folder after it; Unassigned keeps its dir. */
class TagLineTest {
    private fun listed(tag: String, subtitle: String?, unassigned: Boolean = false, badge: String? = null) = Listed(
        SystemFolder(if (unassigned) "Unassigned" else tag, tag, null, emptyList(), unassigned = unassigned),
        GameEntry(ContentRef("r"), "g.chd", "g", folder = ContentRef("f"), sourceId = "e1", relativeDir = "", subtitle = subtitle, badge = badge),
    )

    @Test fun the_tag_alone_without_a_folder() = assertEquals("DC", tagLine(listed("DC", null)))

    @Test fun the_tag_then_the_folder() = assertEquals("DC · My Dreamcast", tagLine(listed("DC", "My Dreamcast")))

    @Test fun the_handhelds_tag_not_the_internal_one() = assertEquals("GPGX", tagLine(listed("GPGX_SMS", null)))

    @Test fun unassigned_shows_its_dir() = assertEquals("a/b", tagLine(listed("", "a/b", unassigned = true)))

    // The Games tab's title names the selected game's console, so its rows carry no tag; a search and the hidden list,
    // titled by their own names, keep each game's.
    @Test fun only_lists_whose_title_doesnt_name_the_console_show_tags() {
        assertEquals(false, listShowsConsoleTag(ListSource.AllGames))
        assertEquals(true, listShowsConsoleTag(ListSource.Search("mario")))
        assertEquals(true, listShowsConsoleTag(ListSource.Hidden))
    }

    // A game's badge is its row's tag in List and after its name in Minimal alike; Minimal shows nothing else.
    @Test fun a_game_lists_minimal_names_carry_the_badge_as_its_list_rows_do() {
        val games = listOf(listed("GBA", null, badge = "Hack"), listed("GBA", "Extra", badge = null), listed("SFC", null, badge = "MSU-1"))
        val list = gameListRows(games, showTag = false)
        val minimal = gameMinimalRows(games)
        assertEquals(listOf("Hack", null, "MSU-1"), minimal.map { it.tag })
        assertEquals(list.map { it.tag }, minimal.map { it.tag })
        assertEquals(list.map { it.label }, minimal.map { it.label })
        assertEquals(listOf<String?>(null, null, null), minimal.map { it.secondary })
        assertEquals(listOf(null, "Extra", null), list.map { it.secondary })
        assertEquals(listOf("GBA", "GBA · Extra", "SFC"), gameListRows(games, showTag = true).map { it.secondary })
    }
}
