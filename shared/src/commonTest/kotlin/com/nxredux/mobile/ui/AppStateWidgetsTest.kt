package com.nxredux.mobile.ui

import com.nxredux.mobile.kids.FlagSeen
import com.nxredux.mobile.kids.KidsController
import com.nxredux.mobile.kids.KidsFlag
import com.nxredux.mobile.kids.KidsMode
import com.nxredux.mobile.kids.KidsPlatform
import com.nxredux.mobile.kids.LocalNow
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.widgets.FakeWidgetHost
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The Widgets page in the main menu's loop: off by default, first in the row when on, never the start page. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateWidgetsTest {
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

        override var kidsEnabled = false
        override var kidsSchedule: String? = null   // the default: Mon–Thu locked, Fri–Sun 9:00–20:00
        override var kidsAllowedApps: Set<String> = emptySet()
        override var kidsUnlockUntil = 0L
        override var kidsFlagHome: String? = "Home"
        private var pin: String? = "123456"
        override fun setKidsPin(pin: String) { this.pin = pin }
        override fun kidsPinMatches(pin: String) = pin == this.pin
        override val kidsPinSet get() = pin != null
        override fun clearKidsPin() { pin = null }
    }

    private class Flag : KidsFlag {
        private var seen = FlagSeen.PRESENT
        override fun homeKey() = "Home"
        override fun seen() = seen
        override fun write(): Boolean { seen = FlagSeen.PRESENT; return true }
        override fun delete() { seen = FlagSeen.MISSING }
    }

    /** Monday 10:00, a locked day: Kids Mode on is the tiles until a parent or a timed unlock opens it. */
    private class Platform : KidsPlatform {
        override val flag: KidsFlag = Flag()
        val epochMs = 10 * 3_600_000L
        override fun now() = LocalNow(epochMs, 1, epochMs)
        override fun hasUsageAccess() = true
        override fun openUsageAccess() {}
        override fun canExactAlarms() = true
        override fun openExactAlarms() {}
        override fun reschedule(mode: KidsMode) {}
        override fun lockNow() {}
        override fun setStartReceiver(enabled: Boolean) {}
    }

    private val source = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms", "Collections"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "Home/Collections" to listOf("Mix.txt"),
        ),
        texts = mapOf("Home/Collections/Mix.txt" to "/Roms/Game Boy (GB)/Tetris.gb\n"),
    )

    private fun TestScope.state(settings: MemorySettings, kids: KidsController? = null, widgets: FakeWidgetHost? = FakeWidgetHost()) = AppState(
        AppDeps(settings, source, NoopRunner, NoopFolderPicker, compute = UnconfinedTestDispatcher(testScheduler), widgets = widgets),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        kids,
    ).also { it.load() }

    private fun on() = MemorySettings().apply { showWidgetsPage = true }
    private fun AppState.tab() = screen.value.menuTab
    private fun AppState.tabs() = assertIs<Screen.Systems>(screen.value).tabs.map { it.category }

    /** B until the main menu shows. */
    private fun AppState.backToMenu() {
        repeat(6) { if (screen.value.isMainMenu) return; onButton(NxButton.B) }
        assertTrue(screen.value.isMainMenu, "not back on the menu: ${screen.value}")
    }

    @Test fun off_by_default_the_loop_is_unchanged() = runTest {
        val settings = MemorySettings()
        assertFalse(settings.showWidgetsPage)
        val st = state(settings)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), st.tabs())
        st.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, st.tab())
        st.onButton(NxButton.R1)
        assertEquals(MenuCategory.HOME, st.tab())
        st.swipeTab(-1)
        assertEquals(MenuCategory.TOOLS, st.tab())
    }

    @Test fun l1_from_home_and_r1_from_tools_open_widgets() = runTest {
        val st = state(on())
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.L1)
        val w = assertIs<Screen.Widgets>(st.screen.value)
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), w.tabBar.categories)
        assertEquals(0, w.tabBar.index)
        assertTrue(st.screen.value.isMainMenu)
        assertEquals(TopContent.Backdrop, DualMenu.top(w, 0))
        st.onButton(NxButton.R1)
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.L1); st.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, st.tab())
        st.onButton(NxButton.R1)
        assertIs<Screen.Widgets>(st.screen.value)
        st.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, st.tab())
    }

    @Test fun swipes_follow_the_same_order() = runTest {
        val st = state(on())
        assertIs<Screen.Widgets>(st.tabPage(0)?.first)   // the page beside Home, before the swipe lands on it
        st.swipeTab(-1)
        assertIs<Screen.Widgets>(st.screen.value)
        assertEquals(MenuCategory.HOME, st.tabPage(1)?.first?.menuTab)
        assertEquals(MenuCategory.TOOLS, st.tabPage(5)?.first?.menuTab)
        st.swipeTab(-1)
        assertEquals(MenuCategory.TOOLS, st.tab())
        st.swipeTab(1)
        assertIs<Screen.Widgets>(st.screen.value)
        st.swipeTab(1)
        assertEquals(MenuCategory.HOME, st.tab())
    }

    @Test fun left_at_homes_left_edge_opens_widgets() = runTest {
        val st = state(on().apply { menuStyles = mapOf(MenuCategory.HOME to MenuStyle.LIST) })
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.LEFT)
        assertIs<Screen.Widgets>(st.screen.value)
    }

    @Test fun the_menu_never_starts_or_goes_home_on_widgets() = runTest {
        val st = state(on())
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.L1); st.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, st.tab())
        st.goHome()
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.L1)
        assertIs<Screen.Widgets>(st.screen.value)
        st.goHome()
        assertEquals(MenuCategory.HOME, st.tab())
        // Home hidden: the menu opens on the first tab after it, Widgets still beside it.
        val hidden = state(on().apply { showHomeTab = false })
        assertEquals(MenuCategory.GAMES, hidden.tab())
        hidden.goHome()
        assertEquals(MenuCategory.GAMES, hidden.tab())
    }

    @Test fun leaving_conditions_move_the_menu_to_home() = runTest {
        // The setting turned off while on the page: the menu's next rebuild lands on Home.
        val settings = on()
        val st = state(settings)
        st.onButton(NxButton.L1)
        assertIs<Screen.Widgets>(st.screen.value)
        settings.showWidgetsPage = false
        st.onForeground()
        assertEquals(MenuCategory.HOME, st.tab())
        assertFalse(MenuCategory.WIDGETS in st.tabs())

        // Turned off in Layouts (opened from the page's neighbour, Tools): back on the menu the page is gone.
        val laid = on()
        val viaTools = state(laid)
        viaTools.onButton(NxButton.L1); viaTools.onButton(NxButton.L1)
        viaTools.openSettings(SettingsSection.LAYOUT_WIDGETS)
        viaTools.select(assertIs<Screen.Settings>(viaTools.screen.value).rows.indexOfFirst { it.kind == SettingsKind.WIDGETS_PAGE })
        viaTools.onButton(NxButton.A)
        assertFalse(laid.showWidgetsPage)
        viaTools.backToMenu()
        assertFalse(MenuCategory.WIDGETS in viaTools.tabs())
        viaTools.onButton(NxButton.R1)
        assertEquals(MenuCategory.HOME, viaTools.tab())

        // The menu moved to the second display: Home, the page gone from the loop; back, it returns.
        val dual = state(on())
        dual.onButton(NxButton.L1)
        assertIs<Screen.Widgets>(dual.screen.value)
        dual.onMenuOnSecondChanged(true)
        assertEquals(MenuCategory.HOME, dual.tab())
        assertFalse(MenuCategory.WIDGETS in dual.tabs())
        dual.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, dual.tab())
        dual.onMenuOnSecondChanged(false)
        assertEquals(MenuCategory.WIDGETS, dual.tabs().first())
        dual.onButton(NxButton.R1)
        assertIs<Screen.Widgets>(dual.screen.value)
    }

    @Test fun a_display_move_with_the_page_off_leaves_the_menu_alone() = runTest {
        val settings = MemorySettings()
        val st = state(settings)
        val home = st.screen.value
        settings.showGamesTab = false   // unseen until a rebuild: one would drop the tab
        st.onMenuOnSecondChanged(true)
        assertSame(home, st.screen.value)
        st.onMenuOnSecondChanged(false)
        assertSame(home, st.screen.value)
    }

    @Test fun kids_mode_takes_the_page_away_but_parent_mode_keeps_it() = runTest {
        val settings = on().apply { kidsEnabled = true }
        val platform = Platform()
        val kids = KidsController(settings, platform)
        val st = state(settings, kids)
        assertIs<Screen.KidsHome>(st.screen.value)
        settings.kidsUnlockUntil = platform.epochMs + 3_600_000L   // an hour given earlier: Open once Parent ends
        kids.enterParent(platform.epochMs)
        assertEquals(MenuCategory.HOME, st.tab())
        st.onButton(NxButton.L1)
        assertIs<Screen.Widgets>(st.screen.value)
        st.kidsEndParent()
        assertIs<KidsMode.Open>(kids.mode.value)
        assertEquals(MenuCategory.HOME, st.tab())
        assertFalse(MenuCategory.WIDGETS in st.tabs())
    }

    @Test fun kids_mode_closes_add_widget_left_open_in_parent_mode() = runTest {
        val settings = on().apply { kidsEnabled = true }
        val platform = Platform()
        val kids = KidsController(settings, platform)
        val st = state(settings, kids)
        settings.kidsUnlockUntil = platform.epochMs + 3_600_000L
        kids.enterParent(platform.epochMs)
        st.onButton(NxButton.L1)
        st.onButton(NxButton.A)   // the empty page: Add widget
        assertIs<Screen.WidgetPicker>(st.screen.value)
        st.kidsEndParent()
        assertIs<KidsMode.Open>(kids.mode.value)
        assertEquals(MenuCategory.HOME, st.tab())
    }

    @Test fun with_every_other_tab_hidden_widgets_sits_beside_home() = runTest {
        val st = state(on().apply { showHomeTab = false; showGamesTab = false; showConsolesTab = false; showCollectionsTab = false; showToolsTab = false })
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME), st.tabs())
        assertEquals(MenuCategory.HOME, st.tab())
        assertEquals(APP_NAME, mainMenuTitle(assertIs<Screen.Systems>(st.screen.value)))
        st.onButton(NxButton.R1)
        assertIs<Screen.Widgets>(st.screen.value)
    }

    @Test fun reset_to_defaults_turns_the_page_off_and_keeps_the_widgets() = runTest {
        val stored = WidgetList.encode(listOf(PlacedWidget(12, "com.example/.Clock", 4, 2)))
        val settings = on().apply { widgetList = stored }
        val st = state(settings)
        st.openSettings(SettingsSection.MAIN_MENU)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        st.onButton(NxButton.A); st.onButton(NxButton.A)   // asks, then Reset
        assertFalse(settings.showWidgetsPage)
        assertEquals(stored, settings.widgetList)
    }

    @Test fun reset_to_defaults_unlocks() = runTest {
        val settings = on().apply { lockWidgets = true }
        val st = state(settings)
        st.openSettings(SettingsSection.MAIN_MENU)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        st.onButton(NxButton.A); st.onButton(NxButton.A)   // asks, then Reset
        assertFalse(settings.lockWidgets)
    }

    @Test fun layouts_has_a_widgets_group_with_visible_and_lock() = runTest {
        val settings = MemorySettings()
        val st = state(settings)
        fun rows() = assertIs<Screen.Settings>(st.screen.value).rows
        fun group(): SettingsRow {
            st.openSettings(SettingsSection.MAIN_MENU)
            return rows().first { it.kind == SettingsKind.LAYOUT_WIDGETS }
        }
        st.openSettings(SettingsSection.MAIN_MENU)
        assertEquals(
            listOf("Tabs", "Home", "Games", "Consoles", "Collections", "Tools", "Widgets", "Every page"),
            rows().map { it.label }.take(8),
        )
        assertEquals(SettingsRow(SettingsKind.LAYOUT_WIDGETS, "Widgets", "Hidden"), group())
        assertTrue(rows().none { it.kind == SettingsKind.WIDGETS_PAGE })   // its Visible row is on the group's page
        assertTrue(SettingsSection.entries.none { it.tab == MenuCategory.WIDGETS })
        assertEquals(SettingsSection.MAIN_MENU, SettingsSection.LAYOUT_WIDGETS.parent)
        settings.showWidgetsPage = true
        assertEquals("Shown", group().secondary)
        settings.lockWidgets = true
        assertEquals("Locked", group().secondary)
        settings.showWidgetsPage = false
        assertEquals("Hidden", group().secondary)   // hidden says so, locked or not

        st.select(rows().indexOfFirst { it.kind == SettingsKind.LAYOUT_WIDGETS }); st.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LAYOUT_WIDGETS, page.section)
        assertEquals(listOf(SettingsRow(SettingsKind.WIDGETS_PAGE, "Visible", "Hide"), SettingsRow(SettingsKind.LOCK_WIDGETS, "Lock", "On")), page.rows)
        assertTrue(page.rows.all { settingsNxRow(it).cycleable })
        assertEquals(listOf(SettingChoices(listOf("Hide", "Show"), 0), SettingChoices(listOf("Off", "On"), 1)), page.choices)
        st.select(1); st.onButton(NxButton.A)
        assertFalse(settings.lockWidgets)
        assertEquals("Off", rows()[1].secondary)

        val noHost = state(MemorySettings(), widgets = null)
        noHost.openSettings(SettingsSection.MAIN_MENU)
        assertTrue(assertIs<Screen.Settings>(noHost.screen.value).rows.none { it.kind == SettingsKind.LAYOUT_WIDGETS })
    }

    @Test fun visible_shows_and_hides_the_page() = runTest {
        val settings = MemorySettings()
        val st = state(settings)
        st.openSettings(SettingsSection.LAYOUT_WIDGETS)
        fun rows() = assertIs<Screen.Settings>(st.screen.value).rows
        st.select(rows().indexOfFirst { it.kind == SettingsKind.WIDGETS_PAGE }); st.onButton(NxButton.A)
        assertTrue(settings.showWidgetsPage)
        assertEquals("Show", rows()[0].secondary)
        st.backToMenu()
        assertEquals(MenuCategory.WIDGETS, st.tabs().first())
        assertEquals(MenuCategory.HOME, st.tab())

        st.openSettings(SettingsSection.LAYOUT_WIDGETS)
        st.select(0); st.onButton(NxButton.A)
        assertFalse(settings.showWidgetsPage)
        assertEquals("Hide", rows()[0].secondary)
        st.backToMenu()
        assertFalse(MenuCategory.WIDGETS in st.tabs())
    }
}
