package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.nxHeadedLayout
import com.nxredux.mobile.ui.nx.nxListContentPx
import com.nxredux.mobile.ui.nx.nxPillRowTop
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class MenuGroupNamesTest {
    private fun item(k: ContextKind) = ContextItem(k, k.name)

    @Test fun every_group_has_its_name() {
        assertEquals("Play", ContextGroup.PLAY.label)
        assertEquals("Organise", ContextGroup.ORGANISE.label)
        assertEquals("Set up", ContextGroup.SET_UP.label)
        assertEquals("This list", ContextGroup.SOURCE.label)
    }

    @Test fun a_single_group_menu_names_nothing() {
        assertEquals(emptySet(), groupNameRows(listOf(ContextKind.OPEN_GAMES, ContextKind.OPEN_TOOLS).map(::item)))
        assertEquals(emptySet(), groupNameRows(listOf(item(ContextKind.PIN))))
        assertEquals(emptySet(), groupNameRows(emptyList()))
    }

    @Test fun a_multi_group_menu_names_each_group_first_row() {
        val items = listOf(
            ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.ADD_TO_COLLECTION,
            ContextKind.HIDE, ContextKind.GAME_SETTINGS, ContextKind.REMOVE_FROM_COLLECTION,
        ).map(::item)
        assertEquals(setOf(0, 2, 5, 6), groupNameRows(items))
        assertEquals(setOf(0) + dividerBefore(items), groupNameRows(items))
    }

    @Test fun headed_rows_sit_below_their_name_and_the_gap() {
        // 28 px rows, a 20 px name line, 8 px more above a name that is not the list's first.
        val layout = nxHeadedLayout(listOf(true, false, true, false), rowPx = 28, namePx = 20, gapPx = 8)
        assertContentEquals(intArrayOf(0, 48, 76, 132, 160), layout.itemTops)
        assertContentEquals(intArrayOf(20, 48, 104, 132), layout.rowTops)
        assertEquals(160, layout.height)
    }

    @Test fun the_pill_sits_on_its_row_and_glides_between_rows() {
        val layout = nxHeadedLayout(listOf(true, false, true, false), rowPx = 28, namePx = 20, gapPx = 8)
        assertEquals(20f, layout.pillRowTop(0f, firstIndex = 0, firstOffset = 0))
        assertEquals(104f, layout.pillRowTop(2f, firstIndex = 0, firstOffset = 0))
        assertEquals(76f, layout.pillRowTop(1.5f, firstIndex = 0, firstOffset = 0))   // halfway from 48 to 104
        // Scrolled to item 2 plus 10 px: its row is 28 px down the viewport less the 10 px.
        assertEquals(18f, layout.pillRowTop(2f, firstIndex = 2, firstOffset = 10))
        // A wrap enters from one row off: before the first item a whole row above the list, clear of its name, then
        // gliding down onto the first row.
        assertEquals(-28f, layout.pillRowTop(-1f, firstIndex = 0, firstOffset = 0))
        assertEquals(-4f, layout.pillRowTop(-0.5f, firstIndex = 0, firstOffset = 0))   // halfway from -28 to 20
        assertEquals(-56f, layout.pillRowTop(-2f, firstIndex = 0, firstOffset = 0))
        assertEquals(160f, layout.pillRowTop(4f, firstIndex = 0, firstOffset = 0))
    }

    @Test fun without_names_the_pill_lands_where_a_plain_list_puts_it() {
        val layout = nxHeadedLayout(List(5) { false }, rowPx = 28, namePx = 20, gapPx = 8)
        for (p in listOf(-1f, 0f, 1.25f, 3f, 5f)) {
            assertEquals(nxPillRowTop(p, 1, 7, 28), layout.pillRowTop(p, 1, 7))
        }
        assertEquals(140, layout.height)
    }

    @Test fun a_lists_content_is_its_rows_rounded_px() {
        // 73.5 px rows lay out at 74 each: eight take 592 px, not 588.
        assertEquals(8 * 74, nxListContentPx(8, rowPx = 74, headed = null))
        val layout = nxHeadedLayout(listOf(true, false, true, false), rowPx = 28, namePx = 20, gapPx = 8)
        assertEquals(160, nxListContentPx(4, rowPx = 28, headed = layout))
    }
}
