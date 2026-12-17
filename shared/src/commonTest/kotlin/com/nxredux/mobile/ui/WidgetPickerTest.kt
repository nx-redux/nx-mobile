package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.widgets.FakeWidgetHost
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetList
import com.nxredux.mobile.widgets.WidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Add widget: a row per app that offers widgets, an open app's widgets under its row, and the add that lands on the Widgets page. */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetPickerTest {
    private class MemorySettings : FakeAppSettings(ContentRef("Home"), padSkin = false, gameListStyle = MenuStyle.LIST) {
        override var debugLog = false
        override var secondScreen = true
        override var pauseWhenUnfocused = true
        override var bottomScreen = com.nxredux.mobile.runner.BottomScreen.AUTO
        override var saveFormat = SaveFormat.DEFAULT
        override var stateFormat = StateFormat.DEFAULT
        override var useExtractedFileName = false
        override var allFilesAsked = false
        override var onboardingDone: Boolean? = true
        override var onboardingStep: String? = null
        override var switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.DEFAULT
        override var showGamesTab = true
    }

    private val source = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")),
    )

    private val clock = WidgetProvider("com.clock/.Clock", "com.clock", "Clock", "Clock", 200f, 120f)
    private val alarm = WidgetProvider("com.clock/.Alarm", "com.clock", "Clock", "Alarm", 60f, 40f)
    private val notes = WidgetProvider("org.notes/.Note", "org.notes", "notes", "Note", 100f, 100f)
    private val weather = WidgetProvider("net.sky/.Weather", "net.sky", "Alpha Weather", "Today", 300f, 300f)

    private fun settingsWith(vararg stored: PlacedWidget) = MemorySettings().apply {
        showWidgetsPage = true
        widgetList = WidgetList.encode(stored.toList())
    }

    private fun TestScope.state(settings: MemorySettings, host: FakeWidgetHost) = AppState(
        AppDeps(settings, source, NoopRunner, NoopFolderPicker, compute = UnconfinedTestDispatcher(testScheduler), widgets = host),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    ).also { it.load() }

    private fun AppState.page() = assertIs<Screen.Widgets>(screen.value)
    private fun AppState.picker() = assertIs<Screen.WidgetPicker>(screen.value)
    private fun AppState.ring() = selection.value.index
    private fun AppState.press(vararg buttons: NxButton) = buttons.forEach { onButton(it) }

    /** The page with [stored] on it, in Edit, the ring on its first widget, then X: the picker. */
    private fun TestScope.pickerFromEdit(settings: MemorySettings, host: FakeWidgetHost): AppState {
        val st = state(settings, host)
        st.press(NxButton.L1, NxButton.Y, NxButton.X)
        st.picker()
        return st
    }

    private val stored = PlacedWidget(7, "com.old/.W", 1, 1)
    private fun hostWith(vararg providers: WidgetProvider) = FakeWidgetHost(mutableSetOf(stored.id), providers = providers.toList())

    @Test fun picker_lists_one_row_per_app_with_its_widget_count() = runTest {
        val listed = widgetApps(listOf(notes, clock, weather, alarm))
        assertEquals(
            listOf(
                WidgetApp("net.sky", "Alpha Weather", listOf(weather)),
                WidgetApp("com.clock", "Clock", listOf(alarm, clock)),
                WidgetApp("org.notes", "notes", listOf(notes)),
            ),
            listed,
        )
        assertEquals(listOf(PickerItem.App(0), PickerItem.App(1), PickerItem.App(2)), pickerItems(listed, null))

        val host = hostWith(notes, clock, weather, alarm).apply { apps = listOf(alarm, clock).associate { it.provider to "com.clock/.Main" } }
        val st = pickerFromEdit(settingsWith(stored), host)
        val s = st.picker()
        assertEquals(listOf("Alpha Weather", "Clock", "notes"), s.apps.map { it.label })
        assertEquals(listOf(1, 2, 1), s.apps.map { it.widgets.size })   // the count at each row's end
        assertEquals(listOf(null, "com.clock/.Main", null), s.apps.map { it.icon })   // the app's launcher icon where it has one
        assertNull(s.open)
        assertEquals(ListSelection(0, 3), st.selection.value)
        st.press(NxButton.DOWN); assertEquals(1, st.ring())
        st.press(NxButton.RIGHT); assertEquals(1, st.ring())
        st.press(NxButton.UP, NxButton.UP); assertEquals(0, st.ring())
    }

    @Test fun opening_an_app_shows_its_widgets_under_its_row_and_closes_the_other() = runTest {
        val st = pickerFromEdit(settingsWith(stored), hostWith(notes, clock, weather, alarm))
        st.press(NxButton.DOWN, NxButton.A)   // Clock
        assertEquals(1, st.picker().open)
        assertEquals(
            listOf(PickerItem.App(0), PickerItem.App(1), PickerItem.Widget(1, 0), PickerItem.Widget(1, 1), PickerItem.App(2)),
            pickerItems(st.picker().apps, 1),
        )
        assertEquals(ListSelection(1, 5), st.selection.value)   // the ring stays on the app's row
        st.press(NxButton.DOWN, NxButton.DOWN, NxButton.DOWN, NxButton.A)   // notes' row: it opens, Clock closes
        assertEquals(2, st.picker().open)
        assertEquals(ListSelection(2, 4), st.selection.value)
        st.press(NxButton.A)   // the open row again: closed
        assertNull(st.picker().open)
        assertEquals(ListSelection(2, 3), st.selection.value)
    }

    @Test fun the_pad_moves_through_rows_and_the_open_apps_tiles() {
        fun w(app: String, n: Int) = WidgetProvider("$app/.W$n", app, app, "W$n", 40f, 40f)
        val apps = listOf(
            WidgetApp("a", "a", listOf(w("a", 0))),
            WidgetApp("b", "b", List(4) { w("b", it) }),
            WidgetApp("c", "c", listOf(w("c", 0))),
        )
        val sizes = listOf(1 to 1, 1 to 1, 2 to 2, 1 to 1)
        val cells = pickerCells(apps[1].widgets, 2) { sizes[apps[1].widgets.indexOf(it)] }
        // Items: a 0, b 1, b's widgets 2..5, c 6.
        fun move(from: Int, button: NxButton) = pickerMove(apps, 1, cells, from, button)
        assertEquals(2, move(1, NxButton.DOWN))   // the app's row to widget 0
        assertEquals(3, move(2, NxButton.RIGHT))
        assertEquals(3, move(3, NxButton.RIGHT))   // the panel's right edge
        assertEquals(4, move(2, NxButton.DOWN))
        assertEquals(4, move(3, NxButton.DOWN))
        assertEquals(5, move(4, NxButton.DOWN))
        assertEquals(6, move(5, NxButton.DOWN))   // the panel's bottom to the next app's row
        assertEquals(1, move(2, NxButton.UP))   // the panel's top back to the app's row
        assertEquals(1, move(3, NxButton.UP))
        assertEquals(4, move(5, NxButton.UP))
        assertEquals(5, move(6, NxButton.UP))   // the next app's row up into the panel's last widget
        assertEquals(1, move(0, NxButton.DOWN))
        assertEquals(1, move(1, NxButton.LEFT))
        assertEquals(1, move(1, NxButton.RIGHT))
        assertEquals(0, move(0, NxButton.UP))
        assertEquals(6, move(6, NxButton.DOWN))
        assertEquals(0, pickerMove(apps, null, emptyList(), 1, NxButton.UP))   // nothing open: row to row
    }

    @Test fun the_panels_edges_follow_the_masonry_blocks() {
        fun w(app: String, n: Int) = WidgetProvider("$app/.W$n", app, app, "W$n", 40f, 40f)
        val apps = listOf(WidgetApp("b", "b", List(3) { w("b", it) }), WidgetApp("c", "c", listOf(w("c", 0))))
        val sizes = listOf(1 to 2, 1 to 1, 1 to 1)
        val cells = pickerCells(apps[0].widgets, 2) { sizes[apps[0].widgets.indexOf(it)] }
        assertEquals(listOf(0 to 0, 1 to 0, 1 to 1), cells.map { it.column to it.row })   // the third tucks in under the second
        // Items: b 0, b's widgets 1..3, c 4.
        fun move(from: Int, button: NxButton) = pickerMove(apps, 0, cells, from, button)
        assertEquals(3, move(2, NxButton.DOWN)); assertEquals(2, move(3, NxButton.UP))
        assertEquals(4, move(1, NxButton.DOWN))   // the tall one: no block below it, the next app's row
        assertEquals(4, move(3, NxButton.DOWN))
        assertEquals(0, move(2, NxButton.UP))   // no block above it: the app's row
        assertEquals(1, move(4, NxButton.UP))   // up to the lowest block, the leftmost of a tie
        assertEquals(1, move(3, NxButton.LEFT)); assertEquals(3, move(3, NxButton.RIGHT))
    }

    @Test fun left_and_right_in_the_panel_take_the_nearest_block_that_way_and_never_leave_it() {
        fun w(app: String, n: Int) = WidgetProvider("$app/.W$n", app, app, "W$n", 40f, 40f)
        val apps = listOf(WidgetApp("b", "b", List(5) { w("b", it) }), WidgetApp("c", "c", listOf(w("c", 0))))
        val sizes = listOf(1 to 1, 1 to 3, 1 to 1, 1 to 1, 1 to 1)
        val cells = pickerCells(apps[0].widgets, 2) { sizes[apps[0].widgets.indexOf(it)] }
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 0 to 2, 0 to 3), cells.map { it.column to it.row })
        // Items: b 0, b's widgets 1..5, c 6.
        fun move(from: Int, button: NxButton) = pickerMove(apps, 0, cells, from, button)
        assertEquals(2, move(5, NxButton.RIGHT))   // below the tall one, none level: the nearest that way
        assertEquals(5, move(5, NxButton.LEFT)); assertEquals(2, move(2, NxButton.RIGHT))   // nothing that way: stays in the panel
    }

    @Test fun an_open_apps_widgets_are_placed_at_their_first_size_held_to_five_rows() {
        val tall = WidgetProvider("t/.Tall", "t", "t", "Tall", 40f, 40f)
        val cells = pickerCells(listOf(tall, clock), 4) { if (it == tall) 1 to 10 else 6 to 1 }
        assertEquals(listOf(WidgetCell(0, 0, 0, 1, 5), WidgetCell(1, 0, 5, 4, 1)), cells)
    }

    @Test fun a_on_a_tile_adds_it() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(notes, clock, alarm).apply { nextAdd = 42 }
        val st = pickerFromEdit(settings, host)
        st.press(NxButton.A, NxButton.DOWN, NxButton.DOWN)   // Clock open, its Clock (under Alarm)
        assertEquals(PickerItem.Widget(0, 1), pickerItems(st.picker().apps, st.picker().open)[st.ring()])
        st.press(NxButton.A)
        assertEquals(listOf(clock.provider), host.adds)
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, 4, 2)), st.page().items)
    }

    @Test fun b_closes_the_open_app_then_leaves() = runTest {
        val settings = settingsWith(stored)
        val st = pickerFromEdit(settings, hostWith(notes, clock, alarm))
        st.press(NxButton.A, NxButton.DOWN, NxButton.B)   // from a tile
        assertNull(st.picker().open)
        assertEquals(ListSelection(0, 2), st.selection.value)   // on Clock's row
        st.press(NxButton.DOWN, NxButton.A, NxButton.B)   // from the open row
        assertNull(st.picker().open)
        assertEquals(ListSelection(1, 2), st.selection.value)
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(listOf(stored), st.page().items)
        assertEquals(ListSelection(0, 1), st.selection.value)   // the ring where it was

        // System Back, one step at a time.
        st.press(NxButton.X, NxButton.A, NxButton.DOWN)
        st.picker()
        assertTrue(st.back())
        assertNull(st.picker().open)
        assertEquals(0, st.ring())
        assertTrue(st.back())
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(0, 1), st.selection.value)
        assertEquals(listOf(stored), WidgetList.decode(settings.widgetList))

        // From the empty page: back to it as it was, not in Edit.
        val st2 = state(MemorySettings().apply { showWidgetsPage = true }, hostWith(clock))
        st2.press(NxButton.L1, NxButton.A)
        st2.picker()
        st2.press(NxButton.B)
        assertNull(st2.page().edit)
        assertEquals(emptyList(), st2.page().items)
    }

    @Test fun picking_a_widget_adds_it_at_the_end_with_its_first_size() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock, alarm).apply { nextAdd = 42 }
        val st = pickerFromEdit(settings, host)
        st.onWidgetColumns(2)
        st.press(NxButton.A)
        assertEquals(listOf(alarm, clock), st.picker().apps[0].widgets)
        st.press(NxButton.DOWN, NxButton.DOWN, NxButton.A)   // Clock, the grid's width under Alarm
        assertEquals(2 to 2, st.widgetFirstSize(clock))   // 200 x 120 dp: 4 x 2 cells, held to the 2 columns
        val added = PlacedWidget(42, clock.provider, 2, 2)
        assertEquals(listOf(stored, added), st.page().items)
        assertEquals(listOf(stored, added), WidgetList.decode(settings.widgetList))
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 2), st.selection.value)   // the ring on it: items.lastIndex
        assertEquals("2 × 2", st.widgetFirstSize(clock).let { (c, r) -> widgetSizeText(c, r) })
    }

    @Test fun a_widget_that_states_its_cells_is_added_at_them() = runTest {
        val stated = WidgetProvider("net.sky/.Big", "net.sky", "Alpha Weather", "Big", 40f, 40f, cellsWide = 4, cellsHigh = 2)
        val settings = settingsWith(stored)
        val host = hostWith(stated).apply { nextAdd = 44 }
        val st = pickerFromEdit(settings, host)
        st.onWidgetColumns(5)
        assertEquals("4 × 2", st.widgetFirstSize(stated).let { (c, r) -> widgetSizeText(c, r) })
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(PlacedWidget(44, stated.provider, 4, 2), st.page().items.last())
    }

    @Test fun before_the_page_lays_out_a_new_widget_is_not_held_to_a_grid() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(weather).apply { nextAdd = 43 }
        val st = pickerFromEdit(settings, host)
        assertEquals("5 × 5", st.widgetFirstSize(weather).let { (c, r) -> widgetSizeText(c, r) })   // 300 x 300 dp
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(PlacedWidget(43, weather.provider, 5, 5), st.page().items.last())
    }

    @Test fun a_cancelled_add_adds_nothing() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock)   // nextAdd null: refused or cancelled
        val st = state(settings, host)
        st.press(NxButton.L1, NxButton.Y)
        val page = st.page()
        val ring = st.selection.value
        assertEquals(ListSelection(0, 1), ring)
        val before = settings.widgetList
        st.press(NxButton.X, NxButton.A, NxButton.DOWN, NxButton.A)
        assertTrue(host.known == mutableSetOf(stored.id))
        assertEquals(page, st.page())
        assertEquals(ring, st.selection.value)
        assertEquals(before, settings.widgetList)

        // From the empty page, not in Edit: back as it was too.
        val empty = MemorySettings().apply { showWidgetsPage = true }
        val st2 = state(empty, hostWith(clock))
        st2.press(NxButton.L1, NxButton.A, NxButton.A, NxButton.DOWN, NxButton.A)
        assertNull(st2.page().edit)
        assertEquals(emptyList(), st2.page().items)
        assertEquals("", empty.widgetList)
    }

    @Test fun an_add_that_lands_after_leaving_the_picker_reaches_the_page() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42; deferAdd = true }
        val st = pickerFromEdit(settings, host)
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)   // Clock's widget: the platform has not answered yet
        st.press(NxButton.B, NxButton.B)
        assertEquals(listOf(stored), st.page().items)
        host.finishAdd()
        val added = PlacedWidget(42, clock.provider, 4, 2)
        assertEquals(listOf(stored, added), st.page().items)
        assertEquals(ListSelection(0, 2), st.selection.value)   // the ring kept
        st.select(0)
        st.press(NxButton.A, NxButton.DOWN, NxButton.DOWN, NxButton.A)   // Remove the old widget
        assertEquals(listOf(added), st.page().items)
        assertEquals(listOf(added), WidgetList.decode(settings.widgetList))
    }

    @Test fun back_from_the_picker_shows_the_tabs_as_they_are_now() = runTest {
        val settings = settingsWith(stored)
        val st = pickerFromEdit(settings, hostWith(clock))
        settings.showGamesTab = false
        st.press(NxButton.B)
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.TOOLS), st.page().tabBar.categories)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(0, 1), st.selection.value)   // the ring where it was
    }

    @Test fun the_page_gone_while_the_picker_is_up_returns_to_home() = runTest {
        val st = pickerFromEdit(settingsWith(stored), hostWith(clock))
        st.onMenuOnSecondChanged(true)
        assertIs<Screen.Systems>(st.screen.value)   // at once: a pick can't reach the other display's prompt
        assertEquals(MenuCategory.HOME, st.screen.value.menuTab)

        // An add already under way is kept when it answers, the menu on Home, no id left unlisted.
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42; deferAdd = true }
        val st2 = pickerFromEdit(settings, host)
        st2.press(NxButton.A, NxButton.DOWN, NxButton.A)
        st2.onMenuOnSecondChanged(true)
        assertIs<Screen.Systems>(st2.screen.value)
        host.finishAdd()
        assertIs<Screen.Systems>(st2.screen.value)
        assertEquals(MenuCategory.HOME, st2.screen.value.menuTab)
        val added = listOf(stored, PlacedWidget(42, clock.provider, 4, 2))
        assertEquals(added, WidgetList.decode(settings.widgetList))
        assertEquals(added.map { it.id }.toSet(), host.boundIds().toSet())
    }

    @Test fun a_second_pick_while_an_add_is_under_way_is_ignored() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42; deferAdd = true }
        val st = pickerFromEdit(settings, host)
        st.press(NxButton.A, NxButton.DOWN, NxButton.A, NxButton.A)
        assertEquals(listOf(clock.provider), host.adds)
        host.finishAdd()
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, 4, 2)), st.page().items)
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, 4, 2)), WidgetList.decode(settings.widgetList))
    }

    @Test fun no_apps_offer_widgets_shows_an_empty_note() = runTest {
        val st = pickerFromEdit(settingsWith(stored), hostWith())
        assertEquals(emptyList(), st.picker().apps)
        assertEquals("No installed app offers widgets.", WIDGET_PICKER_EMPTY.text)
        st.press(NxButton.A)
        st.picker()
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
    }

    @Test fun a_on_the_empty_page_and_x_or_the_floating_button_in_edit_open_the_picker() = runTest {
        val st = state(MemorySettings().apply { showWidgetsPage = true }, hostWith(clock))
        st.press(NxButton.L1, NxButton.A)
        assertEquals(listOf("Clock"), st.picker().apps.map { it.label })
        st.press(NxButton.B)
        assertNull(st.page().edit)
        st.press(NxButton.Y, NxButton.X)   // Edit with no widgets
        st.picker()
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        st.tapAddWidget()   // the floating button
        st.picker()
    }

    @Test fun size_text_names_the_columns_and_rows() {
        assertEquals("2 × 1", widgetSizeText(2, 1))
        assertEquals("1 × 3", widgetSizeText(1, 3))
        assertEquals("4 × 8", widgetSizeText(4, 8))
    }
}
