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
import com.nxredux.mobile.widgets.WidgetList
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.WidgetWidth
import com.nxredux.mobile.widgets.firstSize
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

/** Add widget: the apps that offer widgets, an app's widgets, and the add that lands on the Widgets page. */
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

    /** The page with [stored] on it, in Edit, the ring on the Add tile, then A: the picker. */
    private fun TestScope.pickerFromAddTile(settings: MemorySettings, host: FakeWidgetHost): AppState {
        val st = state(settings, host)
        st.press(NxButton.L1, NxButton.Y)
        st.select(st.page().items.size)
        st.press(NxButton.A)
        st.picker()
        return st
    }

    private val stored = PlacedWidget(7, "com.old/.W", WidgetWidth.HALF, 1)
    private fun hostWith(vararg providers: WidgetProvider) = FakeWidgetHost(mutableSetOf(stored.id), providers = providers.toList())

    @Test fun picker_groups_widgets_by_app_sorted_by_label() = runTest {
        assertEquals(
            listOf(
                WidgetApp("net.sky", "Alpha Weather", listOf(weather)),
                WidgetApp("com.clock", "Clock", listOf(alarm, clock)),
                WidgetApp("org.notes", "notes", listOf(notes)),
            ),
            widgetApps(listOf(notes, clock, weather, alarm)),
        )

        val host = hostWith(notes, clock, weather, alarm).apply { apps = listOf(alarm, clock).associate { it.provider to "com.clock/.Main" } }
        val st = pickerFromAddTile(settingsWith(stored), host)
        val s = st.picker()
        assertEquals(listOf("Alpha Weather", "Clock", "notes"), s.apps.map { it.label })
        assertEquals(listOf(null, "com.clock/.Main", null), s.apps.map { it.icon })   // the app's launcher icon where it has one
        assertNull(s.app)
        assertEquals(ListSelection(0, 3), st.selection.value)
        st.onWidgetPickerColumns(2)
        st.press(NxButton.RIGHT); assertEquals(1, st.ring())
        st.press(NxButton.DOWN); assertEquals(2, st.ring())   // the last tile, under an empty spot
        st.press(NxButton.UP); assertEquals(0, st.ring())
    }

    @Test fun a_on_an_app_opens_its_widgets_and_b_goes_back_a_level() = runTest {
        val settings = settingsWith(stored)
        val st = pickerFromAddTile(settings, hostWith(notes, clock, alarm))
        st.press(NxButton.DOWN)   // one column until the grid lays out: notes
        st.press(NxButton.A)
        assertEquals(WidgetApp("org.notes", "notes", listOf(notes)), st.picker().app)   // one widget: still its list
        assertEquals(ListSelection(0, 1), st.selection.value)
        st.press(NxButton.B)
        assertNull(st.picker().app)
        assertEquals(1, st.ring())   // on the app it came from
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(listOf(stored), st.page().items)
        assertEquals(ListSelection(1, 2), st.selection.value)   // on the Add tile

        // System Back, both levels.
        st.press(NxButton.A, NxButton.A)
        assertEquals("Clock", st.picker().app?.label)
        assertTrue(st.back())
        assertNull(st.picker().app)
        assertTrue(st.back())
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(1, st.ring())
        assertEquals(listOf(stored), WidgetList.decode(settings.widgetList))
    }

    @Test fun picking_a_widget_adds_it_at_the_end_with_its_first_size() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock, alarm).apply { nextAdd = 42 }
        val st = pickerFromAddTile(settings, host)
        st.onWidgetColumns(2, 150f)
        st.press(NxButton.A)
        assertEquals(listOf(alarm, clock), st.picker().app?.widgets)
        st.press(NxButton.DOWN, NxButton.A)   // Clock
        val (width, rows) = firstSize(clock.minWidthDp, clock.minHeightDp, 150f, WIDGET_ROW_HEIGHT.toFloat(), 2)
        assertEquals(WidgetWidth.FULL to 2, width to rows)
        val added = PlacedWidget(42, clock.provider, width, rows)
        assertEquals(listOf(stored, added), st.page().items)
        assertEquals(listOf(stored, added), WidgetList.decode(settings.widgetList))
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 3), st.selection.value)   // the ring on it, the Add tile after it
        assertEquals("Full × 2", st.widgetSizeText(clock))
    }

    @Test fun before_the_page_lays_out_a_new_widget_is_a_half_one_row_tall() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(weather).apply { nextAdd = 43 }
        val st = pickerFromAddTile(settings, host)
        assertEquals("Half × 1", st.widgetSizeText(weather))
        st.press(NxButton.A, NxButton.A)
        assertEquals(PlacedWidget(43, weather.provider, WidgetWidth.HALF, 1), st.page().items.last())
    }

    @Test fun a_cancelled_add_adds_nothing() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock)   // nextAdd null: refused or cancelled
        val st = state(settings, host)
        st.press(NxButton.L1, NxButton.Y, NxButton.RIGHT)
        val page = st.page()
        val ring = st.selection.value
        assertEquals(ListSelection(1, 2), ring)   // the Add tile
        val before = settings.widgetList
        st.press(NxButton.A, NxButton.A, NxButton.A)
        assertTrue(host.known == mutableSetOf(stored.id))
        assertEquals(page, st.page())
        assertEquals(ring, st.selection.value)
        assertEquals(before, settings.widgetList)

        // From the empty page, not in Edit: back as it was too.
        val empty = MemorySettings().apply { showWidgetsPage = true }
        val st2 = state(empty, hostWith(clock))
        st2.press(NxButton.L1, NxButton.A, NxButton.A, NxButton.A)
        assertNull(st2.page().edit)
        assertEquals(emptyList(), st2.page().items)
        assertEquals("", empty.widgetList)
    }

    @Test fun an_add_that_lands_after_leaving_the_picker_reaches_the_page() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42; deferAdd = true }
        val st = pickerFromAddTile(settings, host)
        st.press(NxButton.A, NxButton.A)   // Clock's widget: the platform has not answered yet
        st.press(NxButton.B, NxButton.B)
        assertEquals(listOf(stored), st.page().items)
        host.finishAdd()
        val added = PlacedWidget(42, clock.provider, WidgetWidth.HALF, 1)
        assertEquals(listOf(stored, added), st.page().items)
        assertEquals(ListSelection(1, 3), st.selection.value)   // the ring kept, the Add tile counted
        st.select(0)
        st.press(NxButton.A, NxButton.DOWN, NxButton.DOWN, NxButton.A)   // Remove the old widget
        assertEquals(listOf(added), st.page().items)
        assertEquals(listOf(added), WidgetList.decode(settings.widgetList))
    }

    @Test fun back_from_the_picker_shows_the_tabs_as_they_are_now() = runTest {
        val settings = settingsWith(stored)
        val st = pickerFromAddTile(settings, hostWith(clock))
        settings.showGamesTab = false
        st.press(NxButton.B)
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.TOOLS), st.page().tabBar.categories)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 2), st.selection.value)   // on the Add tile
    }

    @Test fun the_page_gone_while_the_picker_is_up_returns_to_home() = runTest {
        val st = pickerFromAddTile(settingsWith(stored), hostWith(clock))
        st.onMenuOnSecondChanged(true)
        st.press(NxButton.B)
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(MenuCategory.HOME, st.screen.value.menuTab)

        // An add that lands then is kept, the menu on Home.
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42 }
        val st2 = pickerFromAddTile(settings, host)
        st2.onMenuOnSecondChanged(true)
        st2.press(NxButton.A, NxButton.A)
        assertIs<Screen.Systems>(st2.screen.value)
        assertEquals(MenuCategory.HOME, st2.screen.value.menuTab)
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, WidgetWidth.HALF, 1)), WidgetList.decode(settings.widgetList))
    }

    @Test fun a_second_pick_while_an_add_is_under_way_is_ignored() = runTest {
        val settings = settingsWith(stored)
        val host = hostWith(clock).apply { nextAdd = 42; deferAdd = true }
        val st = pickerFromAddTile(settings, host)
        st.press(NxButton.A, NxButton.A, NxButton.A)
        assertEquals(listOf(clock.provider), host.adds)
        host.finishAdd()
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, WidgetWidth.HALF, 1)), st.page().items)
        assertEquals(listOf(stored, PlacedWidget(42, clock.provider, WidgetWidth.HALF, 1)), WidgetList.decode(settings.widgetList))
    }

    @Test fun no_apps_offer_widgets_shows_an_empty_note() = runTest {
        val st = pickerFromAddTile(settingsWith(stored), hostWith())
        assertEquals(emptyList(), st.picker().apps)
        assertEquals("No installed app offers widgets.", WIDGET_PICKER_EMPTY.text)
        st.press(NxButton.A)
        st.picker()
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
    }

    @Test fun a_on_the_empty_page_and_on_the_add_tile_open_the_picker() = runTest {
        val st = state(MemorySettings().apply { showWidgetsPage = true }, hostWith(clock))
        st.press(NxButton.L1, NxButton.A)
        assertEquals(listOf("Clock"), st.picker().apps.map { it.label })
        st.press(NxButton.B)
        assertNull(st.page().edit)
        st.press(NxButton.Y, NxButton.A)   // Edit: the ring on the Add tile
        st.picker()
        st.press(NxButton.B)
        st.tapWidget(0)   // a tap on the Add tile
        st.picker()
    }

    @Test fun size_text_names_the_width_and_rows() {
        assertEquals("Half × 1", widgetSizeText(WidgetWidth.HALF, 1))
        assertEquals("Quarter × 3", widgetSizeText(WidgetWidth.QUARTER, 3))
        assertEquals("Full × 4", widgetSizeText(WidgetWidth.FULL, 4))
    }
}
