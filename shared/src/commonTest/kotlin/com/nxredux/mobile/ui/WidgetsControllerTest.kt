package com.nxredux.mobile.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.widgets.FakeWidgetHost
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetList
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.flowWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Widgets page's pad: moves between widgets as blocks, A opens a widget's app, Y's Edit mode, the stored list. */
@OptIn(ExperimentalCoroutinesApi::class)
class WidgetsControllerTest {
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

    private class Launcher : AppLauncher {
        val launched = mutableListOf<String>()
        override suspend fun installedApps() = emptyList<com.nxredux.mobile.launcher.InstalledApp>()
        override fun label(id: String): String? = null
        override suspend fun icon(id: String): ImageBitmap? = null
        override fun launch(id: String): Boolean { launched += id; return true }
        override fun isHome() = false
        override fun setHome(on: Boolean) {}
    }

    private val source = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")),
    )

    private fun w(id: Int, columns: Int = 1, rows: Int = 1) = PlacedWidget(id, "app.$id/.W", columns, rows)

    /** The page on, [stored] saved, every stored widget known to the host and belonging to its app. */
    private fun settingsWith(vararg stored: PlacedWidget) = MemorySettings().apply {
        showWidgetsPage = true
        widgetList = WidgetList.encode(stored.toList())
    }

    private fun hostFor(vararg stored: PlacedWidget) =
        FakeWidgetHost(stored.map { it.id }.toMutableSet(), stored.associate { it.provider to "app.${it.id}" })

    private fun TestScope.state(settings: MemorySettings, host: FakeWidgetHost, launcher: AppLauncher? = null) = AppState(
        AppDeps(settings, source, NoopRunner, NoopFolderPicker, compute = UnconfinedTestDispatcher(testScheduler), launcher = launcher, widgets = host),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    ).also { it.load() }

    private fun AppState.page() = assertIs<Screen.Widgets>(screen.value)
    private fun AppState.ring() = selection.value.index
    private fun AppState.ids() = page().items.map { it.id }
    private fun AppState.openPage() { onButton(NxButton.L1); page() }
    private fun AppState.press(vararg buttons: NxButton) = buttons.forEach { onButton(it) }
    private fun MemorySettings.stored() = WidgetList.decode(widgetList)

    @Test fun open_prunes_widgets_the_host_no_longer_knows() = runTest {
        val settings = settingsWith(w(1), w(2), w(3))
        val host = hostFor(w(1), w(2), w(3)).apply { known -= 2 }
        val st = state(settings, host)
        st.openPage()
        assertEquals(listOf(1, 3), st.ids())
        assertEquals(listOf(2), host.removed)
        assertEquals(listOf(1, 3), settings.stored().map { it.id })
    }

    @Test fun dpad_moves_between_widgets_as_blocks() = runTest {
        val items = arrayOf(w(1), w(2), w(3, 2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onWidgetColumns(2)
        assertEquals(0, st.ring())
        st.press(NxButton.RIGHT); assertEquals(1, st.ring())
        st.press(NxButton.DOWN); assertEquals(2, st.ring())
        st.press(NxButton.UP); assertEquals(0, st.ring())   // the widget above the ring's left column
        st.press(NxButton.UP); assertEquals(0, st.ring())   // the first line: nowhere to go
        st.press(NxButton.DOWN, NxButton.DOWN); assertEquals(2, st.ring())   // the last line: stays
        st.page()
    }

    @Test fun the_pad_moves_by_geometry_in_a_masonry_arrangement() {
        // 4 columns: 0 2x2 at (0,0), 1 at (2,0), 2 at (3,0), 3 2x1 at (2,1), 4 at (0,2).
        val cells = flowWidgets(listOf(w(1, 2, 2), w(2), w(3), w(4, 2), w(5)), 4)
        fun step(from: Int, button: NxButton) = widgetStep(cells, from, button)
        assertEquals(1, step(0, NxButton.RIGHT))   // level with both 1 and 3: the one starting on the ring's row
        assertEquals(2, step(1, NxButton.RIGHT)); assertNull(step(2, NxButton.RIGHT))   // the page's edge
        assertEquals(0, step(1, NxButton.LEFT)); assertEquals(0, step(3, NxButton.LEFT))
        assertEquals(3, step(1, NxButton.DOWN)); assertEquals(3, step(2, NxButton.DOWN))
        assertEquals(1, step(3, NxButton.UP))   // the block above whose start lines up with the ring's
        assertEquals(4, step(0, NxButton.DOWN)); assertEquals(0, step(4, NxButton.UP))
        assertEquals(4, step(3, NxButton.DOWN))   // nothing under it: the nearest lower block
        assertEquals(3, step(4, NxButton.RIGHT))   // nothing level beside it: the nearest that way, edge to edge then across
        assertNull(step(2, NxButton.RIGHT)); assertNull(step(0, NxButton.LEFT)); assertNull(step(4, NxButton.LEFT))   // nothing that way: the page's edge
        assertNull(step(0, NxButton.UP)); assertNull(step(4, NxButton.DOWN))
    }

    @Test fun the_pad_reaches_every_widget_in_a_masonry_arrangement() {
        fun reached(cells: List<WidgetCell>): Set<Int> {
            val seen = mutableSetOf(0)
            val queue = ArrayDeque(listOf(0))
            while (queue.isNotEmpty()) {
                val at = queue.removeFirst()
                listOf(NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT)
                    .mapNotNull { widgetStep(cells, at, it) }.filter { seen.add(it) }.forEach { queue.addLast(it) }
            }
            return seen
        }
        val mix = listOf(w(1, 2, 2), w(2), w(3), w(4, 2), w(5), w(6, 4), w(7, 1, 3), w(8), w(9, 2, 2), w(10))
        assertEquals(mix.indices.toSet(), reached(flowWidgets(mix, 4)))
        // Every arrangement of a seeded sweep, on narrow to wide grids, some widgets wider than the grid.
        val random = kotlin.random.Random(17)
        repeat(500) { n ->
            val columns = listOf(2, 3, 4, 7)[n % 4]
            val items = List(1 + random.nextInt(12)) { i -> w(i, 1 + random.nextInt(columns + 2), 1 + random.nextInt(WIDGET_MAX_ROWS)) }
            assertEquals(items.indices.toSet(), reached(flowWidgets(items, columns)), "$columns columns: $items")
        }
    }

    @Test fun right_from_a_short_widget_reaches_the_ones_beside_its_column_not_the_next_page() = runTest {
        // 2 columns: 0 1x1 at (0,0), 1 1x3 at (1,0), 2 1x1 at (0,1), 3 1x1 at (0,2), 4 1x1 at (0,3), below the tall one.
        val items = arrayOf(w(1), w(2, 1, 3), w(3), w(4), w(5))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onWidgetColumns(2)
        st.press(NxButton.DOWN, NxButton.DOWN, NxButton.DOWN); assertEquals(4, st.ring())
        st.press(NxButton.RIGHT)
        assertEquals(1, st.ring())   // the tall one, the nearest that way: the page stays
        st.page()
    }

    @Test fun opening_the_page_frees_bound_ids_the_list_does_not_hold() = runTest {
        val items = arrayOf(w(1), w(2))
        val host = hostFor(*items).apply { known += setOf(30, 31) }
        val settings = settingsWith(*items)
        val st = state(settings, host)
        st.openPage()
        assertEquals(setOf(30, 31), host.removed.toSet())   // listed ids left alone
        assertEquals(setOf(1, 2), host.known)
        assertEquals(listOf(1, 2), settings.stored().map { it.id })
    }

    @Test fun an_id_whose_add_is_under_way_is_not_freed() = runTest {
        val clock = WidgetProvider("com.clock/.Clock", "com.clock", "Clock", "Clock", 60f, 40f)
        val items = arrayOf(w(1))
        val host = hostFor(*items).apply { providers = listOf(clock); nextAdd = 42; deferAdd = true }
        val st = state(settingsWith(*items), host)
        st.openPage()
        st.press(NxButton.Y, NxButton.X, NxButton.A, NxButton.DOWN, NxButton.A)   // Clock's widget: 42 bound, not yet answered
        st.press(NxButton.B, NxButton.B)   // back on the page while the add waits
        st.page()
        assertEquals(emptyList(), host.removed)
        host.finishAdd()
        assertEquals(listOf(1, 42), st.ids())
        st.press(NxButton.L1, NxButton.R1)   // away and back: both listed, nothing freed
        assertEquals(emptyList(), host.removed)
    }

    @Test fun left_and_right_past_the_edge_change_page() = runTest {
        val items = arrayOf(w(1), w(2), w(3, 2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onButton(NxButton.LEFT, repeat = true)
        st.page()   // a held key's repeat stays
        st.press(NxButton.LEFT)
        assertEquals(MenuCategory.TOOLS, st.screen.value.menuTab)
        st.press(NxButton.R1)
        st.press(NxButton.RIGHT)
        assertEquals(1, st.ring())
        st.onButton(NxButton.RIGHT, repeat = true)
        assertEquals(1, st.ring())
        st.page()
        st.press(NxButton.RIGHT)
        assertEquals(MenuCategory.HOME, st.screen.value.menuTab)
    }

    @Test fun a_opens_the_widgets_app() = runTest {
        val items = arrayOf(w(1), w(2))
        val launcher = Launcher()
        val host = hostFor(*items).apply { apps = mapOf(w(1).provider to "app.1") }   // widget 2's app has no launcher entry
        val st = state(settingsWith(*items), host, launcher)
        st.openPage()
        st.press(NxButton.A)
        assertEquals(listOf(host.appOf(w(1).provider)), launcher.launched)
        assertTrue(st.widgetHints(st.page()).any { it.button == NxButton.A })
        st.press(NxButton.RIGHT, NxButton.A)
        assertEquals(listOf("app.1"), launcher.launched)
        assertTrue(st.widgetHints(st.page()).none { it.button == NxButton.A })
    }

    @Test fun y_enters_edit_and_b_leaves() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.press(NxButton.Y)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(0, 2), st.selection.value)
        st.press(NxButton.RIGHT)
        st.press(NxButton.B)
        assertNull(st.page().edit)
        assertEquals(ListSelection(1, 2), st.selection.value)
    }

    @Test fun page_changes_are_off_in_edit() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        assertEquals(st.page().tabBar.categories to 0, pagedTabs(st.page()))
        st.press(NxButton.Y)
        assertEquals(st.page().tabBar.categories to 0, pagedTabs(st.page()))   // the page stays where it is composed
        st.press(NxButton.L1, NxButton.R1, NxButton.LEFT)
        st.swipeTab(-1); st.swipeTab(1)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(0, st.ring())
        st.press(NxButton.RIGHT, NxButton.RIGHT)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(1, st.ring())
    }

    @Test fun edit_survives_a_menu_refresh() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.press(NxButton.Y, NxButton.RIGHT)
        st.onForeground()
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 3), st.selection.value)
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(WidgetEdit.Size, st.page().edit)
        st.onForeground()
        assertEquals(WidgetEdit.Size, st.page().edit)
        assertEquals(ListSelection(1, 3), st.selection.value)
        st.press(NxButton.RIGHT)
        assertEquals(2, st.page().items[1].columns)
    }

    @Test fun edit_menu_moves_sizes_and_removes() = runTest {
        val items = arrayOf(w(1), w(2), w(3, 2))
        val host = hostFor(*items)
        val st = state(settingsWith(*items), host)
        st.openPage()
        st.onWidgetColumns(2)
        st.press(NxButton.Y, NxButton.A)
        assertEquals(WidgetEdit.Menu(0), st.page().edit)
        st.press(NxButton.A)
        assertEquals(WidgetEdit.Move, st.page().edit)
        st.press(NxButton.RIGHT); assertEquals(listOf(2, 1, 3), st.ids()); assertEquals(1, st.ring())
        st.press(NxButton.DOWN); assertEquals(listOf(2, 3, 1), st.ids()); assertEquals(2, st.ring())
        st.press(NxButton.DOWN); assertEquals(listOf(2, 3, 1), st.ids()); assertEquals(2, st.ring())   // the end: stays
        st.press(NxButton.LEFT); assertEquals(listOf(2, 1, 3), st.ids()); assertEquals(1, st.ring())
        st.press(NxButton.UP); assertEquals(listOf(1, 2, 3), st.ids()); assertEquals(0, st.ring())
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)

        st.press(NxButton.A, NxButton.DOWN)
        assertEquals(WidgetEdit.Menu(1), st.page().edit)
        st.press(NxButton.A)
        assertEquals(WidgetEdit.Size, st.page().edit)
        fun first() = st.page().items[0]
        st.press(NxButton.RIGHT); assertEquals(2, first().columns)
        st.press(NxButton.RIGHT); assertEquals(2, first().columns)   // the grid's width: stays
        st.press(NxButton.LEFT); assertEquals(1, first().columns)
        st.press(NxButton.LEFT); assertEquals(1, first().columns)
        st.press(NxButton.DOWN); assertEquals(2, first().rows)
        st.press(NxButton.UP); assertEquals(1, first().rows)
        st.press(NxButton.UP); assertEquals(1, first().rows)
        st.press(NxButton.A)
        assertEquals(WidgetEdit.Browse, st.page().edit)

        st.press(NxButton.RIGHT, NxButton.A, NxButton.DOWN, NxButton.DOWN)
        assertEquals(WidgetEdit.Menu(2), st.page().edit)
        st.press(NxButton.A)
        assertEquals(listOf(1, 3), st.ids())
        assertEquals(listOf(2), host.removed)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 2), st.selection.value)   // on widget 3, the one after it
        st.press(NxButton.A, NxButton.UP)   // Menu wraps: UP from Move is Remove
        assertEquals(WidgetEdit.Menu(2), st.page().edit)
        st.press(NxButton.A)
        assertEquals(listOf(1), st.ids())
        assertEquals(ListSelection(0, 1), st.selection.value)   // the last one gone: the one before it
    }

    @Test fun every_change_is_saved() = runTest {
        val items = arrayOf(w(1), w(2), w(3, 2))
        val settings = settingsWith(*items)
        val st = state(settings, hostFor(*items))
        st.openPage()
        fun saved() = assertEquals(st.page().items, settings.stored())
        st.press(NxButton.Y, NxButton.A, NxButton.A, NxButton.RIGHT); saved()   // Move
        st.press(NxButton.B, NxButton.A, NxButton.DOWN, NxButton.A, NxButton.RIGHT); saved()   // Size: wider
        st.press(NxButton.DOWN); saved()   // taller
        st.press(NxButton.B, NxButton.A, NxButton.UP, NxButton.A); saved()   // Remove
        assertEquals(2, settings.stored().size)
        st.tapWidget(1)
        st.moveWidget(1, 0); saved()
        st.resizeWidget(0, 1, 3); saved()
        st.removeWidget(0); saved()
        assertEquals(1, settings.stored().size)
    }

    @Test fun a_tap_in_edit_selects_the_widget_with_handles() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.tapWidget(1)
        assertNull(st.page().edit)   // outside Edit a tap is the widget's own
        st.press(NxButton.Y)
        st.tapWidget(1)
        assertEquals(WidgetEdit.Handles, st.page().edit)   // no menu
        assertEquals(ListSelection(1, 3), st.selection.value)
        st.tapWidget(2)
        assertEquals(WidgetEdit.Handles, st.page().edit)
        assertEquals(2, st.ring())
        st.widgetEditDone()   // a tap on empty space
        assertNull(st.page().edit)
    }

    @Test fun a_long_press_enters_edit_with_the_widget_selected() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.press(NxButton.RIGHT)
        st.longPressWidget(0)
        assertEquals(WidgetEdit.Handles, st.page().edit)
        assertEquals(ListSelection(0, 2), st.selection.value)
        st.longPressWidget(null)   // the page's long press under the widget's: the selection stays
        assertEquals(WidgetEdit.Handles, st.page().edit)
        st.widgetEditDone()
        st.longPressWidget(null)   // empty space: Browse, the ring where it was
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(0, st.ring())
    }

    @Test fun dragging_a_handle_resizes_to_the_given_size() = runTest {
        val items = arrayOf(w(1), w(2))
        val settings = settingsWith(*items)
        val st = state(settings, hostFor(*items))
        st.openPage()
        st.onWidgetColumns(2)
        fun saved() = assertEquals(st.page().items, settings.stored())
        st.longPressWidget(0)
        st.resizeWidget(0, 2, 3)
        assertEquals(w(1, 2, 3), st.page().items[0]); saved()
        st.resizeWidget(0, 1, 4)
        assertEquals(w(1, 1, 4), st.page().items[0]); saved()
        st.resizeWidget(0, 5, 3)   // wider than the grid: held to it
        assertEquals(w(1, 2, 3), st.page().items[0]); saved()
        st.resizeWidget(0, 0, 0)
        assertEquals(w(1, 1, 1), st.page().items[0]); saved()
        st.resizeWidget(0, 1, 11)
        assertEquals(w(1, 1, 10), st.page().items[0]); saved()
        assertEquals(WidgetEdit.Handles, st.page().edit)
        assertEquals(0, st.ring())
    }

    @Test fun a_wide_widget_keeps_its_columns_when_dragged_to_its_shown_span() = runTest {
        val items = arrayOf(w(1, 6))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onWidgetColumns(4)
        st.longPressWidget(0)
        st.resizeWidget(0, 4, 2)   // drawn 4 wide on this grid: only the rows change
        assertEquals(w(1, 6, 2), st.page().items[0])
        st.resizeWidget(0, 6, 3)   // a bottom handle passes the stored columns
        assertEquals(w(1, 6, 3), st.page().items[0])
        st.resizeWidget(0, 3, 3)
        assertEquals(w(1, 3, 3), st.page().items[0])
    }

    @Test fun pad_size_steps_a_wide_widget_from_its_shown_span() = runTest {
        val items = arrayOf(w(1, 6))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onWidgetColumns(4)
        st.press(NxButton.Y, NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(WidgetEdit.Size, st.page().edit)
        st.press(NxButton.RIGHT); assertEquals(6, st.page().items[0].columns)   // already the grid's width
        st.press(NxButton.DOWN); assertEquals(w(1, 6, 2), st.page().items[0])
        st.press(NxButton.LEFT); assertEquals(3, st.page().items[0].columns)
        repeat(11) { st.press(NxButton.DOWN) }; assertEquals(10, st.page().items[0].rows)
    }

    @Test fun dragging_a_widget_reorders_and_the_ring_follows() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val settings = settingsWith(*items)
        val st = state(settings, hostFor(*items))
        st.openPage()
        st.longPressWidget(0)
        st.moveWidget(0, 2)
        assertEquals(listOf(2, 3, 1), st.ids())
        assertEquals(listOf(2, 3, 1), settings.stored().map { it.id })
        assertEquals(2, st.ring())
        assertEquals(WidgetEdit.Handles, st.page().edit)
        val before = st.page()
        st.moveWidget(1, 1); st.moveWidget(0, 3); st.moveWidget(-1, 0)
        assertEquals(before, st.page())
        assertEquals(2, st.ring())
    }

    @Test fun the_remove_button_removes_and_returns_to_browse() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val host = hostFor(*items)
        val settings = settingsWith(*items)
        val st = state(settings, host)
        st.openPage()
        st.longPressWidget(1)
        st.removeWidget(1)
        assertEquals(listOf(1, 3), st.ids())
        assertEquals(listOf(1, 3), settings.stored().map { it.id })
        assertEquals(listOf(2), host.removed)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(1, 2), st.selection.value)
    }

    @Test fun the_pad_still_edits_through_the_menu() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.longPressWidget(0)
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done")), st.widgetHints(st.page()))
        st.press(NxButton.A)
        assertEquals(WidgetEdit.Menu(0), st.page().edit)
        assertEquals(0, st.ring())
        st.tapWidget(0)
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        st.tapWidget(0)
        st.press(NxButton.RIGHT)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(1, st.ring())
    }

    @Test fun handles_survive_a_menu_refresh_and_system_back_steps_out() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.longPressWidget(1)
        st.onForeground()
        assertEquals(WidgetEdit.Handles, st.page().edit)
        assertEquals(ListSelection(1, 3), st.selection.value)
        assertTrue(st.back()); assertEquals(WidgetEdit.Browse, st.page().edit)
        assertTrue(st.back()); assertNull(st.page().edit)
    }

    @Test fun the_menu_picks_by_tap() = runTest {
        val items = arrayOf(w(1), w(2), w(3))
        val host = hostFor(*items)
        val st = state(settingsWith(*items), host)
        st.openPage()
        st.press(NxButton.Y, NxButton.RIGHT, NxButton.A)
        assertEquals(WidgetEdit.Menu(0), st.page().edit)
        st.pickWidgetMenuItem(1)
        assertEquals(WidgetEdit.Size, st.page().edit)
        st.widgetEditDone()
        assertEquals(WidgetEdit.Browse, st.page().edit)
        st.press(NxButton.A)
        st.pickWidgetMenuItem(2)
        assertEquals(listOf(1, 3), st.ids())
        assertEquals(listOf(2), host.removed)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        st.pickWidgetMenuItem(2)   // no menu open: nothing
        assertEquals(listOf(1, 3), st.ids())
    }

    @Test fun in_edit_x_opens_add_widget() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.press(NxButton.X)
        assertNull(st.page().edit)   // outside Edit X is the menu's, as before
        st.press(NxButton.Y, NxButton.X)   // Browse
        assertIs<Screen.WidgetPicker>(st.screen.value)
        st.press(NxButton.B)
        st.tapWidget(1)   // Handles
        assertEquals(WidgetEdit.Handles, st.page().edit)
        st.press(NxButton.X)
        assertIs<Screen.WidgetPicker>(st.screen.value)
        st.press(NxButton.B)
        assertEquals(WidgetEdit.Handles, st.page().edit)
        for (step in listOf(listOf(NxButton.A), listOf(NxButton.A, NxButton.A), listOf(NxButton.A, NxButton.DOWN, NxButton.A))) {
            st.widgetEditDone(); st.press(NxButton.Y)
            st.press(*step.toTypedArray())   // Menu, Move, Size
            val page = st.page()
            st.press(NxButton.X)
            assertEquals(page, st.page())
        }
        // The floating button opens it from any step.
        st.tapAddWidget()
        assertIs<Screen.WidgetPicker>(st.screen.value)
    }

    @Test fun edit_has_no_add_tile_stop() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        st.onWidgetColumns(2)
        st.press(NxButton.Y)
        assertEquals(ListSelection(0, 2), st.selection.value)
        st.press(NxButton.RIGHT, NxButton.RIGHT, NxButton.DOWN)
        assertEquals(ListSelection(1, 2), st.selection.value)   // past the last widget: stays on it
        st.press(NxButton.A)
        assertEquals(WidgetEdit.Menu(0), st.page().edit)
    }

    @Test fun the_page_has_no_hidden_tab_menu() = runTest {
        val items = arrayOf(w(1))
        val settings = settingsWith(*items).apply { showConsolesTab = false }
        val st = state(settings, hostFor(*items))
        st.openPage()
        val page = st.page()
        st.openTabMenu()   // no top row on the page to long-press: nothing opens
        assertEquals(page, st.page())
    }

    @Test fun system_back_steps_out_of_edit() = runTest {
        val items = arrayOf(w(1), w(2))
        val st = state(settingsWith(*items), hostFor(*items))
        st.openPage()
        assertTrue(!st.back())   // nothing over the page: the platform's Back
        assertNull(st.page().edit)

        st.press(NxButton.Y, NxButton.A)
        assertEquals(WidgetEdit.Menu(0), st.page().edit)
        assertTrue(st.back()); assertEquals(WidgetEdit.Browse, st.page().edit)
        st.press(NxButton.A, NxButton.A)
        assertEquals(WidgetEdit.Move, st.page().edit)
        assertTrue(st.back()); assertEquals(WidgetEdit.Browse, st.page().edit)
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(WidgetEdit.Size, st.page().edit)
        assertTrue(st.back()); assertEquals(WidgetEdit.Browse, st.page().edit)
        assertTrue(st.back()); assertNull(st.page().edit)
        assertEquals(listOf(1, 2), st.ids())
    }

    @Test fun empty_page_a_opens_add() = runTest {
        val settings = MemorySettings().apply { showWidgetsPage = true }
        var adds = 0
        val screen = MutableStateFlow<Screen>(Screen.Widgets(TabBar(listOf(MenuCategory.WIDGETS, MenuCategory.HOME), 0)))
        val selection = MutableStateFlow(ListSelection(0, 0))
        val c = WidgetsController(settings, FakeWidgetHost(), null, screen, selection, ScreenLoader(this), showPage = {}) { adds++ }
        assertTrue(c.onButton(screen.value as Screen.Widgets, NxButton.A, repeat = false))
        assertEquals(1, adds)
        c.enterEdit(null)
        assertEquals(ListSelection(0, 0), selection.value)
        c.onButton(screen.value as Screen.Widgets, NxButton.A, repeat = false)   // in Edit A has no widget to act on
        assertEquals(1, adds)
        c.onButton(screen.value as Screen.Widgets, NxButton.X, repeat = false)
        assertEquals(2, adds)
        assertEquals(WidgetEdit.Browse, (screen.value as Screen.Widgets).edit)
    }

    @Test fun hints_follow_the_standard_order() = runTest {
        val items = arrayOf(w(1))
        val st = state(settingsWith(*items), hostFor(*items), Launcher())
        st.openPage()
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.Y, "Edit")), st.widgetHints(st.page()))
        st.press(NxButton.Y)
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done")), st.widgetHints(st.page()))
        st.press(NxButton.A)
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Back")), st.widgetHints(st.page()))
        st.press(NxButton.A)
        assertEquals(listOf(Hint(NxButton.A, "Done"), Hint(NxButton.LEFT, "Move")), st.widgetHints(st.page()))
        st.press(NxButton.B, NxButton.A, NxButton.DOWN, NxButton.A)
        assertEquals(WidgetEdit.Size, st.page().edit)
        assertEquals(listOf(Hint(NxButton.A, "Done"), Hint(NxButton.LEFT, "Width"), Hint(NxButton.UP, "Height")), st.widgetHints(st.page()))
        // The empty page: A adds one.
        val empty = state(MemorySettings().apply { showWidgetsPage = true }, FakeWidgetHost(), Launcher())
        empty.openPage()
        assertEquals(listOf(Hint(NxButton.A, "Add widget"), Hint(NxButton.Y, "Edit")), empty.widgetHints(empty.page()))
        empty.press(NxButton.Y)   // Edit with nothing to select: no A
        assertEquals(listOf(Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done")), empty.widgetHints(empty.page()))
    }

    @Test fun a_locked_page_with_widgets_has_no_hints_row() {
        assertEquals(false, widgetsPageHasHintsRow(locked = true, widgetCount = 2))
        assertEquals(true, widgetsPageHasHintsRow(locked = true, widgetCount = 0))
        assertEquals(true, widgetsPageHasHintsRow(locked = false, widgetCount = 2))
        assertEquals(true, widgetsPageHasHintsRow(locked = false, widgetCount = 0))
    }

    @Test fun hints_in_edit_offer_x_add_widget() = runTest {
        val items = arrayOf(w(1))
        val st = state(settingsWith(*items), hostFor(*items), Launcher())
        st.openPage()
        st.press(NxButton.Y)   // Browse
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done")), st.widgetHints(st.page()))
        st.tapWidget(0)   // Handles
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done")), st.widgetHints(st.page()))
        st.press(NxButton.A)   // Menu: no X
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Back")), st.widgetHints(st.page()))
    }

    @Test fun listening_follows_the_setting() = runTest {
        val offHost = FakeWidgetHost()
        val off = MemorySettings()
        val st = state(off, offHost)
        st.press(NxButton.L1, NxButton.R1)
        assertEquals(emptyList(), offHost.listeningCalls)   // off at start-up: never asked

        st.openSettings(SettingsSection.LAYOUT_WIDGETS)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.WIDGETS_PAGE })
        st.press(NxButton.A)
        assertTrue(off.showWidgetsPage)
        assertTrue(offHost.listening)
        st.press(NxButton.A)
        assertEquals(listOf(true, false), offHost.listeningCalls)

        val onHost = FakeWidgetHost()
        val on = MemorySettings().apply { showWidgetsPage = true }
        val started = state(on, onHost)
        assertEquals(listOf(true), onHost.listeningCalls)
        started.openSettings(SettingsSection.MAIN_MENU)
        started.select(assertIs<Screen.Settings>(started.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        started.press(NxButton.A, NxButton.A)   // asks, then Reset
        assertEquals(listOf(true, false), onHost.listeningCalls)
        assertTrue(!onHost.listening)
    }

    @Test fun a_locked_page_cannot_enter_edit() = runTest {
        val items = arrayOf(w(1), w(2))
        val launcher = Launcher()
        val settings = settingsWith(*items).apply { lockWidgets = true }
        val st = state(settings, hostFor(*items), launcher)
        st.openPage()
        st.press(NxButton.Y)
        assertNull(st.page().edit)
        st.longPressWidget(1)
        assertNull(st.page().edit)
        st.longPressWidget(null)
        assertNull(st.page().edit)
        assertEquals(listOf(Hint(NxButton.A, "Open")), st.widgetHints(st.page()))
        st.press(NxButton.A)
        assertEquals(listOf("app.1"), launcher.launched)
        st.press(NxButton.RIGHT); assertEquals(1, st.ring())

        // Locked while in Edit: the page leaves it.
        settings.lockWidgets = false
        st.press(NxButton.Y)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        settings.lockWidgets = true
        st.onForeground()
        assertNull(st.page().edit)
    }

    @Test fun an_empty_locked_page_can_still_add() = runTest {
        val clock = WidgetProvider("com.clock/.Clock", "com.clock", "Clock", "Clock", 60f, 40f)
        val settings = MemorySettings().apply { showWidgetsPage = true; lockWidgets = true }
        val st = state(settings, FakeWidgetHost(providers = listOf(clock)).apply { nextAdd = 42 })
        st.openPage()
        assertEquals(listOf(Hint(NxButton.A, "Add widget")), st.widgetHints(st.page()))
        st.press(NxButton.A)
        assertIs<Screen.WidgetPicker>(st.screen.value)
        st.press(NxButton.A, NxButton.DOWN, NxButton.A)   // Clock's row, then its widget
        assertEquals(listOf(42), st.ids())
        assertNull(st.page().edit)
        assertEquals(0, st.ring())
    }

    @Test fun the_selected_widget_takes_touches_and_others_need_a_tap() = runTest {
        val items = arrayOf(w(1), w(2))
        val launcher = Launcher()
        val st = state(settingsWith(*items), hostFor(*items), launcher)
        fun open() = (0..1).filter { st.widgetTakesTouches(it) }

        // With a controller: the ring on the first widget, which takes touches at once.
        st.openPage()
        assertEquals(0, st.ring())
        assertEquals(listOf(0), open())
        st.tapWidget(1)   // the first tap on another widget selects it, nothing more
        assertEquals(1, st.ring())
        assertEquals(listOf(1), open())
        assertNull(st.page().edit)
        assertEquals(emptyList(), launcher.launched)
        st.press(NxButton.LEFT)   // the pad moves the one selection
        assertEquals(listOf(0), open())

        // Touch only: nothing selected, no ring, every widget covered.
        st.onFooterMode(FooterMode.BUTTONS)
        st.press(NxButton.R1, NxButton.L1)
        assertEquals(NO_WIDGET, st.ring())
        assertEquals(emptyList(), open())
        assertTrue(st.widgetHints(st.page()).none { it.button == NxButton.A })
        st.tapWidget(0)
        assertEquals(0, st.ring())
        assertEquals(listOf(0), open())
        st.widgetEditDone()   // a tap on empty space
        assertEquals(NO_WIDGET, st.ring())
        assertEquals(emptyList(), open())
        st.tapWidget(1)
        st.onForeground()   // a rebuild in place keeps it
        assertEquals(listOf(1), open())
        st.press(NxButton.R1, NxButton.L1)   // left and opened again: none
        assertEquals(NO_WIDGET, st.ring())

        // A pad press with nothing selected selects the first widget; Y starts Edit there.
        st.press(NxButton.RIGHT)
        assertEquals(0, st.ring())
        st.page()
        assertEquals(emptyList(), launcher.launched)
        st.widgetEditDone()
        st.press(NxButton.A)
        assertEquals(0, st.ring())
        assertEquals(emptyList(), launcher.launched)
        st.widgetEditDone()
        st.press(NxButton.Y)
        assertEquals(WidgetEdit.Browse, st.page().edit)
        assertEquals(ListSelection(0, 2), st.selection.value)
        assertEquals(emptyList(), open())   // in Edit no widget takes touches
    }
}
