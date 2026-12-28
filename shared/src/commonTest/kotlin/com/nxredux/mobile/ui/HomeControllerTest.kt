package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.FixedOffsetCalendar
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [homeRowIn] and [homeLaunchedPin]: where a remembered Home row lands in rebuilt rows. */
class HomeControllerTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val g1 = listed("G1"); private val g2 = listed("G2")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)
    private val t2 = ToolRow(ToolKind.CHEAT_DB, "Cheats & Patches", null)
    private val t3 = ToolRow(ToolKind.ARTWORK, "Artwork", null)
    private val shelf = HomeShelf.entries.first()

    @Test fun aRowStillThereIsItself() {
        val rows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.PinnedTool(t1), MainRow.Pin(g2))
        assertEquals(2, homeRowIn(MainRow.Pin(g2), rows))
        assertNull(homeRowIn(null, rows))
    }

    // An unpinned tool is gone.
    @Test fun anUnpinnedToolIsGone() = assertNull(homeRowIn(MainRow.PinnedTool(t2), listOf(MainRow.PinnedTool(t1))))

    // A shelf game just pinned follows itself onto its pin.
    @Test fun aShelfGameFollowsItsPin() {
        val rows = listOf(MainRow.PinnedTool(t1), MainRow.Pin(g1))
        assertEquals(1, homeRowIn(MainRow.Shelf(g1, shelf), rows))
        assertNull(homeRowIn(MainRow.Shelf(g2, shelf), rows))
    }

    // A tool still pinned but now behind the strip's +N (a narrower frame) lands on +N.
    @Test fun aToolBehindMoreLandsOnIt() {
        val rows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.PinnedTool(t1), MainRow.MoreTools(2))
        assertEquals(2, homeToolIn(MainRow.PinnedTool(t2), rows, pinned = listOf(t1, t2)))
        assertNull(homeToolIn(MainRow.PinnedTool(t2), rows, pinned = listOf(t1)))   // unpinned: not behind +N
    }

    // A launched pin or shelf game left the rows for Continue: the focus follows it to row 0.
    @Test fun aLaunchedPinLandsOnContinue() {
        val rows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2))
        assertEquals(0, homeLaunchedPin(MainRow.Pin(g1), rows))
        assertEquals(0, homeLaunchedPin(MainRow.Shelf(g1, shelf), rows))
        assertNull(homeLaunchedPin(MainRow.Pin(g2), rows))   // still in the rows
        assertNull(homeLaunchedPin(MainRow.PinnedTool(t1), rows))
        assertNull(homeLaunchedPin(MainRow.Pin(g1), listOf(MainRow.Pin(g2))))   // no Continue
    }

    private class Host(val style: MenuStyle = MenuStyle.GRID) : HomeHost {
        val opened = ArrayList<ToolRow>()
        val switched = ArrayList<Int>()
        override fun homeStyle() = style
        override fun clockNow() = 0L
        override fun raSignedIn() = false
        override fun resolveOne(path: String): Listed? = null
        override fun shelvesFor(inputs: HomeInputs) = emptyList<Pair<HomeShelf, List<Listed>>>()
        override fun rebuildHomeTab() {}
        override fun refreshResume() {}
        override fun switchTab(step: Int) { switched += step }
        override fun openPinnedTool(row: ToolRow) { opened += row }
    }
    private var lastScreen = MutableStateFlow<Screen>(Screen.Loading)
    private fun tools(n: Int) = (1..n).map { ToolRow(ToolKind.APP, "App $it", null, "app.$it") }
    private fun controller(host: Host, rows: List<MainRow> = emptyList(), sel: Int = 0): Pair<HomeController, MutableStateFlow<ListSelection>> {
        val selection = MutableStateFlow(ListSelection(sel, rows.size))
        val screen = MutableStateFlow<Screen>(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, rows)))).also { lastScreen = it }
        val c = HomeController(CoroutineScope(Dispatchers.Unconfined), screen, selection, FixedOffsetCalendar(), null, null, Dispatchers.Unconfined, host)
        c.homeFrame = HomeFrame(844f, 346f, false, insetStart = 38f, insetEnd = 38f)   // a phone: five a sheet row
        return c to selection
    }

    @Test fun theSheetMovesOpensAndCloses() {
        val host = Host()
        val (c, _) = controller(host)
        c.homeInputs = HomeInputs(null, emptyList(), tools(7), emptySet())
        c.openToolsSheet(); assertEquals(0, c.toolsSheet.value)
        c.sheetButton(NxButton.RIGHT); assertEquals(1, c.toolsSheet.value)
        c.sheetButton(NxButton.DOWN); assertEquals(6, c.toolsSheet.value)    // five a row
        c.sheetButton(NxButton.RIGHT); assertEquals(6, c.toolsSheet.value)   // the last tool: no further
        c.sheetButton(NxButton.A)
        assertNull(c.toolsSheet.value); assertEquals(listOf(tools(7)[6]), host.opened)
        c.openToolsSheet(); c.sheetButton(NxButton.B); assertNull(c.toolsSheet.value)
        assertEquals(false, c.sheetButton(NxButton.B))   // closed: the button is not the sheet's
    }

    // +N gone after a rotation: the selection stays at its place in the strip.
    @Test fun moreToolsGoneKeepsTheStripPlace() {
        val cont = MainRow.Continue(g1, ResumeInfo.NONE)
        val from = listOf(cont, MainRow.PinnedTool(t1), MainRow.PinnedTool(t2), MainRow.MoreTools(2))
        val to = listOf(cont, MainRow.PinnedTool(t1), MainRow.PinnedTool(t2), MainRow.PinnedTool(t1.copy(label = "x")))
        val (c, _) = controller(Host(), from, sel = 3)
        assertEquals(3, c.keptIndex(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, from))), Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))))
    }

    // A pin removed while selected: the index stays, within the rows.
    @Test fun removedPinKeepsIndexInRange() {
        val cont = MainRow.Continue(g1, ResumeInfo.NONE)
        val from = listOf(cont, MainRow.MonthCard, MainRow.Pin(g2))
        val to = listOf(cont, MainRow.MonthCard)
        val (c, _) = controller(Host(), from, sel = 2)
        assertEquals(1, c.keptIndex(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, from))), Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))))
    }

    // The grid's d-pad: UP from Continue wraps to the strip.
    @Test fun gridMoveUsesUnitNav() {
        val rows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.MonthCard, MainRow.Pin(g2), MainRow.PinnedTool(t1), MainRow.PinnedTool(t3))
        val (c, sel) = controller(Host(), rows)
        c.homeMove(NxButton.UP, repeat = false)
        assertEquals(4, sel.value.index)                  // the strip square nearest Continue's centre
        c.homeMove(NxButton.DOWN, repeat = true)   // held: no wrap back
        assertEquals(4, sel.value.index)
    }

    private val minimalRows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2), MainRow.PinnedTool(t1), MainRow.PinnedTool(t2), MainRow.PinnedTool(t3))

    // Minimal: UP on the first name reaches the strip's first square; DOWN in the strip wraps back to the first name.
    @Test fun minimalUpFromFirstGoesToStrip() {
        val (c, sel) = controller(Host(MenuStyle.MINIMAL), minimalRows)
        c.homeMove(NxButton.UP, repeat = false); assertEquals(2, sel.value.index)
        c.homeMove(NxButton.RIGHT, repeat = false); assertEquals(3, sel.value.index)
        c.homeMove(NxButton.DOWN, repeat = false); assertEquals(0, sel.value.index)
    }
    // DOWN on the last name reaches the strip; UP from the strip goes back to the last name.
    @Test fun minimalDownFromLastGoesToStripAndBack() {
        val (c, sel) = controller(Host(MenuStyle.MINIMAL), minimalRows, sel = 1)
        c.homeMove(NxButton.DOWN, repeat = false); assertEquals(2, sel.value.index)
        c.homeMove(NxButton.UP, repeat = false); assertEquals(1, sel.value.index)
    }
    // A held key stops at the ends; LEFT / RIGHT on a name switch tab (fresh presses only), never past the strip's ends.
    @Test fun minimalHeldStopsAtEnd() {
        val host = Host(MenuStyle.MINIMAL)
        val (c, sel) = controller(host, minimalRows)
        c.homeMove(NxButton.UP, repeat = true); assertEquals(0, sel.value.index)
        c.homeMove(NxButton.LEFT, repeat = false); assertEquals(listOf(-1), host.switched)
        c.homeMove(NxButton.UP, repeat = false); c.homeMove(NxButton.LEFT, repeat = false)
        assertEquals(2, sel.value.index)
        c.homeMove(NxButton.RIGHT, repeat = false); c.homeMove(NxButton.RIGHT, repeat = false); c.homeMove(NxButton.RIGHT, repeat = false)
        assertEquals(4, sel.value.index)
        assertEquals(listOf(-1), host.switched)
    }
    // Carousel: a fresh press goes round the cards, never into the strip or another tab; a held one stops at the end.
    @Test fun carouselGoesRoundItsCards() {
        val host = Host(MenuStyle.CAROUSEL)
        val (c, sel) = controller(host, minimalRows)   // cards 0..1, the strip 2..4
        c.homeMove(NxButton.LEFT, repeat = true); assertEquals(0, sel.value.index)
        c.homeMove(NxButton.LEFT, repeat = false); assertEquals(1, sel.value.index)
        c.homeMove(NxButton.RIGHT, repeat = true); assertEquals(1, sel.value.index)
        c.homeMove(NxButton.RIGHT, repeat = false); assertEquals(0, sel.value.index)
        assertEquals(emptyList(), host.switched)
    }
    // No tools: the names wrap.
    @Test fun minimalWithoutStripWraps() {
        val rows = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2))
        val (c, sel) = controller(Host(MenuStyle.MINIMAL), rows)
        c.homeMove(NxButton.UP, repeat = false); assertEquals(1, sel.value.index)
    }

    // List Home's d-pad is Minimal's: past the list's ends a fresh press reaches the strip.
    @Test fun listUpFromFirstGoesToStrip() {
        val (c, sel) = controller(Host(MenuStyle.LIST), minimalRows)
        assertEquals(true, c.homeMove(NxButton.UP, repeat = false)); assertEquals(2, sel.value.index)
        c.homeMove(NxButton.DOWN, repeat = false); assertEquals(0, sel.value.index)
    }

    // Carousel: UP from a card reaches the strip's middle square; DOWN goes back to the card it left.
    @Test fun carouselUpGoesToStripAndBack() {
        val rows = listOf(MainRow.AllGames, MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2), MainRow.PinnedTool(t1), MainRow.PinnedTool(t2), MainRow.PinnedTool(t3))
        val (c, sel) = controller(Host(MenuStyle.CAROUSEL), rows, sel = 2)
        c.homeMove(NxButton.UP, repeat = true); assertEquals(2, sel.value.index)   // held: never crosses
        c.homeMove(NxButton.UP, repeat = false); assertEquals(4, sel.value.index)
        c.homeMove(NxButton.DOWN, repeat = true); assertEquals(4, sel.value.index)
        c.homeMove(NxButton.DOWN, repeat = false); assertEquals(2, sel.value.index)
    }

    // The stat cards arriving while the strip holds the selection: UP still goes back to the card it left.
    @Test fun carouselStripGoesBackToItsCardAfterARebuild() {
        val strip = listOf(MainRow.PinnedTool(t1), MainRow.PinnedTool(t2))
        for (card in listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2))) {
            val from = listOf(MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2)) + strip
            val to = listOf(MainRow.AllGames, MainRow.MonthCard) + from
            val (c, sel) = controller(Host(MenuStyle.CAROUSEL), from, sel = from.indexOf(card))
            c.homeMove(NxButton.UP, repeat = false); assertEquals(true, sel.value.index >= 2)
            sel.value = ListSelection(sel.value.index + 2, to.size)
            lastScreen.value = Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))
            c.homeMove(NxButton.UP, repeat = false); assertEquals(to.indexOf(card), sel.value.index)
        }
    }

    // Carousel after the first play: the stat cards come in before Continue, and the selection goes to Continue.
    @Test fun firstPlayMovesPickAGameToContinue() {
        val from = listOf(MainRow.PickAGame, MainRow.Pin(g2))
        val to = listOf(MainRow.AllGames, MainRow.MonthCard, MainRow.Continue(g1, ResumeInfo.NONE), MainRow.Pin(g2))
        val (c, _) = controller(Host(MenuStyle.CAROUSEL), from, sel = 0)
        assertEquals(2, c.keptIndex(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, from))), Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))))
        c.rememberHomeRow(from, 0)
        assertEquals(2, c.rememberedRow(ListSelection(0, from.size), to).index)
    }

    // The last card unpinned: the selection stays among the cards (the one before it), never jumping into the strip.
    @Test fun removedLastCardStaysInTheRow() {
        for (style in listOf(MenuStyle.GRID, MenuStyle.CAROUSEL)) {
            val cont = MainRow.Continue(g1, ResumeInfo.NONE)
            val from = listOf(cont, MainRow.Pin(g2), MainRow.PinnedTool(t1), MainRow.PinnedTool(t3))
            val to = listOf(cont, MainRow.PinnedTool(t1), MainRow.PinnedTool(t3))
            val (c, _) = controller(Host(style), from, sel = 1)
            assertEquals(0, c.keptIndex(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, from))), Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))), "$style")
        }
    }

    // The sheet belongs to Home: off Home it closes and takes no button.
    @Test fun theSheetClosesOffHome() {
        val (c, _) = controller(Host())
        c.homeInputs = HomeInputs(null, emptyList(), tools(7), emptySet())
        c.openToolsSheet()
        lastScreen.value = Screen.Systems(listOf(MenuTab(MenuCategory.TOOLS, emptyList())))
        assertEquals(false, c.sheetButton(NxButton.A))
        assertNull(c.toolsSheet.value)
    }

    // A tool unpinned (not behind +N) keeps its place in the strip, not +N.
    @Test fun anUnpinnedToolKeepsItsPlaceNotMore() {
        val cont = MainRow.Continue(g1, ResumeInfo.NONE)
        val tA = ToolRow(ToolKind.APP, "A", null, "a"); val tB = ToolRow(ToolKind.APP, "B", null, "b"); val tC = ToolRow(ToolKind.APP, "C", null, "c")
        val from = listOf(cont, MainRow.PinnedTool(tA), MainRow.PinnedTool(tB), MainRow.MoreTools(2))
        val to = listOf(cont, MainRow.PinnedTool(tA), MainRow.PinnedTool(tC), MainRow.MoreTools(1))
        val (c, _) = controller(Host(), from, sel = 2)
        c.homeInputs = HomeInputs(cont, emptyList(), listOf(tA, tC, tools(1)[0]), emptySet())   // B unpinned
        assertEquals(2, c.keptIndex(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, from))), Screen.Systems(listOf(MenuTab(MenuCategory.HOME, to)))))
    }
}
