package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaGameView
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.kids.KidsSchedule
import com.nxredux.mobile.kids.PinPurpose
import com.nxredux.mobile.kids.PlayWindow
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.library.MoveResult
import com.nxredux.mobile.options.EmulatorPage
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.SwitcherLive
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.storage.LocalVolume
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.widgets.PlacedWidget

sealed interface Screen {
    /**
     * First setup's Permissions page, before the home pick: each permission this device uses, as granted (true), not yet
     * (false) or not used here (null). A row asks for its permission; Continue goes on.
     */
    data class PermissionsStep(val allFiles: Boolean?, val notifications: Boolean?) : Screen
    /**
     * The list-style picker for [mode], in [dir] (null: the volume list), titled [title]. [prompt]: New folder's
     * text while its prompt is open; [replace]: Export's target path while "Replace …?" is open.
     */
    data class FilePicker(
        val mode: FilePickMode, val dir: String?, val title: String, val rows: List<PickerRow>,
        val prompt: String? = null, val replace: String? = null,
    ) : Screen
    /**
     * The home pick. [volumes]: with All files access, the storages a new NXRedux folder can go on, a row each
     * ([pickFolderRows]); empty: Pick folder alone.
     */
    data class PickFolder(val volumes: List<LocalVolume> = emptyList()) : Screen
    /**
     * An onboarding step ([OnboardingStep]): its page [title] (the step count), [details] (the step's headline, then its
     * lines) and [rows], drawn as a tool page. [prompt]: the RetroAchievements sign-in prompt is up over it, with its drafts.
     * [accent]: the accent the page shows, so a previewed accent makes a new screen (App reads the colours per screen).
     * [canGoBack]: B goes somewhere (anywhere but WELCOME), so its hint shows.
     */
    data class Onboarding(
        val step: OnboardingStep, val title: String, val details: List<String>, val rows: List<NxRow>,
        val prompt: Boolean = false, val draftUser: String = "", val draftPassword: String = "",
        val accent: AccentPreset? = null, val padTheme: PadTheme? = null, val canGoBack: Boolean = true,
        val shot: LayoutShot? = null,   // a layout page's picture of the layout in use
        val touchRows: List<NxSettingRow>? = null,   // its rows as Settings' touch rows, drawn as the Settings rows block (null: WELCOME)
        // The artwork step's prompts over it: ScreenScraper's sign-in (its drafts [draftUser] / [draftPassword]) or a source's key.
        val artSignIn: Boolean = false, val artKey: Boolean = false, val draftKey: String = "",
    ) : Screen
    /** First setup only: offer an existing ROMs folder as an extra source. */
    data object AddFirstExtra : Screen
    /**
     * Settings' Home folder with All files access: the storages the home can go to ([volumes]: each whose NX Redux
     * folder is not the home [from] already). Nothing is moved: once one is chosen its folder is the home ([made]) and
     * the page says what is still in [from] for the player to move. [lost]: no storage offers [from], so it cannot be
     * chosen again. [used]: [made] already held a home's data.
     */
    data class HomeStorage(
        val from: ContentRef, val volumes: List<LocalVolume>, val made: ContentRef? = null, val lost: Boolean = false, val used: Boolean = false,
    ) : Screen
    /** First setup's last step, after the ROM folders: "Add N Android games to Consoles?" (A Yes, B Not now). */
    data class AndroidGamesStep(val ask: AndroidGamesAsk) : Screen

    /**
     * First setup, after a ROMs folder was added: what its scan found ([summary]), whether to [move] its placed games into
     * the home's Roms (off until chosen), the move's [progress] (done, total) while it runs and its [result] after.
     * [confirmMove]: Continue with Move on asks first ([folderMoveAsk]); A moves, B goes back to the page.
     */
    data class FolderSummary(
        val extraId: String, val name: String, val home: String,
        val summary: com.nxredux.mobile.library.FolderSummary,
        val move: Boolean = false, val progress: Pair<Int, Int>? = null, val result: MoveResult? = null,
        val confirmMove: Boolean = false,
    ) : Screen
    /** A finished Import BIOS: what went where, read-only, with Done (A or B) back to Library on the Import BIOS row. */
    data class BiosImportResult(val summary: com.nxredux.mobile.bios.BiosIntakeSummary) : Screen
    data object Loading : Screen
    /** Kids Mode while Locked: the big tiles screen of the allowed apps, in place of the main menu. */
    data object KidsHome : Screen
    /**
     * Kids Mode's PIN prompt for [purpose]: the digits [typed] so far, the [wrong] tries in a row and, after the fifth,
     * [waitUntil] (epoch ms) before another try counts.
     */
    data class KidsPin(
        val purpose: PinPurpose, val typed: String = "", val wrong: Int = 0, val waitUntil: Long = 0,
        /** A line under the dots until a digit is typed (setup's "PINs didn't match"). */
        val message: String? = null,
    ) : Screen {
        /** The generated form, but the digits typed never reach a log or an assertion message. */
        override fun toString(): String =
            "KidsPin(purpose=$purpose, typed=${"*".repeat(typed.length)}, wrong=$wrong, waitUntil=$waitUntil, message=$message)"
    }
    /** After the right PIN on the tiles screen: Let them play's chips, Open full menu and Kids Mode settings. */
    data object KidsUnlock : Screen
    /**
     * Kids Mode's first switch-on, one [step] at a time ([KidsSetupStep]; its PIN step is [KidsPin]), or, not [setup],
     * Settings → Kids Mode → Allowed apps (the APPS step alone, Done back to the page). [apps]: the installed apps (APPS;
     * empty until listed), [allowed] the kid's, [schedule] the week's play times (TIMES).
     */
    data class KidsSetup(
        val step: KidsSetupStep, val setup: Boolean = true, val apps: List<InstalledApp> = emptyList(), val allowed: Set<String> = emptySet(),
        val schedule: KidsSchedule = KidsSchedule.DEFAULT,
    ) : Screen
    /**
     * One day's play time ([day], ISO): [window] null when it is locked; [kept] the window Locked off brings back. [setup]:
     * opened from setup's TIMES step (B returns there), else from the Kids Mode page.
     */
    data class KidsDayEdit(val day: Int, val window: PlayWindow?, val kept: PlayWindow, val setup: Boolean = false) : Screen
    /**
     * The main menu: [tabs] (see [buildMenuTabs]) on [tab]. [menu]: a game's or a tool's menu is open over its row.
     * [search]: START's search prompt is open with this text as typed. [pushed]: a tab Layouts hides, opened over the
     * menu from MENU ([AppState.openHiddenTab]): [tabs] holds that one tab, titled with its label; B returns. [hidden]: the
     * tabs Layouts hides that have content (MENU's and the long press's items); none while [pushed]. [layoutMenu]: the
     * Layout panel is open, the pad on that item ([PageLayoutPanel]).
     */
    data class Systems(val tabs: List<MenuTab>, val tab: Int = 0, val menu: ContextMenu? = null, val search: String? = null, val pushed: Boolean = false, val hidden: List<MenuCategory> = emptyList(), val layoutMenu: LayoutPanelItem? = null) : Screen {
        /** The current tab's items: what the selection indexes. */
        val rows: List<MainRow> get() = tabs.getOrNull(tab)?.rows.orEmpty()
        val category: MenuCategory? get() = tabs.getOrNull(tab)?.category
    }
    /**
     * A game list from [source]; each entry carries its system. [menu]: the context menu is open over the list.
     * [search]: the list's own search prompt is up (its draft); [layoutMenu]: the Layout panel is open, the pad on that
     * item. [tabBar]: this list is a main menu tab (the Games tab, [isTab]), drawn under
     * the tab row; null for every other list.
     */
    data class Games(val source: ListSource, val entries: List<Listed>, val menu: ContextMenu? = null, val search: String? = null, val layoutMenu: LayoutPanelItem? = null, val tabBar: TabBar? = null) : Screen
    /**
     * The main menu's Widgets page (Layouts → Widgets → Visible), a tab of its own in the tab loop ([tabBar]), as the
     * Games tab is, with no top row: [items] its widgets in order; [edit] what the pad is changing, null while
     * browsing.
     */
    data class Widgets(val tabBar: TabBar, val items: List<PlacedWidget> = emptyList(), val edit: WidgetEdit? = null) : Screen
    /** The Widgets page's Add widget: a row per app in [apps] that offers widgets, the one at [open] showing its widgets under it. */
    data class WidgetPicker(val apps: List<WidgetApp>, val open: Int? = null) : Screen
    /**
     * [confirmRemove]: the "remove from recents?" dialog is open over the entry at [index]. [list]: Layouts → Game
     * Switcher layout is List (read on opening): a game list's List, UP/DOWN in place of LEFT/RIGHT. [live]: the running
     * game it was opened from, whose card goes back to it; null for any other opening, and once that game is gone.
     * [grown]: the card at [index] grows to where its game's picture will be, and stays there until the game covers the
     * menu. [launched]: that game's launch reached the runner, so the row is back at once after it; without it the card is
     * seen to shrink back. [held]: the live game as a launch took it out of [live]: its card stays as it was until the
     * game covers the menu.
     */
    data class Switcher(
        val entries: List<SwitcherEntry>, val index: Int, val confirmRemove: Boolean = false, val list: Boolean = false,
        val live: SwitcherLive? = null, val grown: Boolean = false, val launched: Boolean = false, val held: SwitcherLive? = null,
    ) : Screen
    /**
     * [confirmRemove]: the "remove this ROM folder?" dialog is open for that extra. [details]: the lines above the rows
     * (Library: games and consoles, last scan; Default emulators: its explanation); empty elsewhere.
     * [shot]: a Layouts group's picture of its values (null: none, as a hidden tab's). [banner]: a note under the title, above the rows.
     */
    data class Settings(
        val section: SettingsSection, val rows: List<SettingsRow>, val confirmRemove: ExtraFolder? = null, val details: List<String> = emptyList(),
        val shot: LayoutShot? = null, val banner: String? = null,
        /** Each row's values for its touch control ([SettingChoices]), in [rows]' order; null for a row that holds none. */
        val choices: List<SettingChoices?> = emptyList(),
        /** The selected reset row (Reset to defaults, Clear all, Reset console) asks first ([settingsResetAsk]): A resets, B keeps. */
        val confirmReset: Boolean = false,
        /** System → Player name's prompt is up (its draft): A saves it, B keeps the old name. */
        val nameDraft: String? = null,
        /** Emulation → GPU driver: "Remove driver?" is open for this driver; A removes it, B keeps it. */
        val confirmDriver: GpuDriver? = null,
    ) : Screen
    /** Apps -> Settings: one row per section. */
    data class SettingsMenu(val sections: List<SettingsSection>) : Screen
    /**
     * The app drawer (Apps → App Drawer), every launchable app but the Android games console's; A opens one, [menu] adds
     * it to Tools, pins it on Home or puts it in the Android games console, [ToolAppRow.shown] is "in Tools".
     */
    data class ToolApps(
        val apps: List<ToolAppRow>, val menu: ContextMenu? = null,
        val showHidden: Boolean = false,
        /** Some installed app is hidden: an empty drawer offers X rather than saying nothing is installed. */
        val hasHidden: Boolean = false,
        // The drawer's own copy of Layouts → Apps → App icons, so Y repaints it at once (an equal screen is not republished).
        val iconStyle: com.nxredux.mobile.settings.AppIconStyle = com.nxredux.mobile.settings.AppIconStyle.DEFAULT,
    ) : Screen
    /** [confirmRemove]: the "remove Cheats & Patches?" dialog is open. */
    data class CheatDb(val confirmRemove: Boolean = false) : Screen
    /** Apps → Device Sync: no list selection here; its page (and the link choice) live in [AppDeps.deviceSync]. */
    data object DeviceSync : Screen
    /** The RetroAchievements tool page. */
    data object RetroAchievements : Screen
    /** Apps -> RetroAchievements -> the game data download's progress ([RaController.download]); [confirmCancel]: "Cancel download?" is open. */
    data class RaDownload(val confirmCancel: Boolean = false) : Screen
    /** Apps -> RetroAchievements -> Profile: the signed-in player's summary ([AppState.raProfile]), to read; B goes back. */
    data object RaProfile : Screen
    /** Apps -> RetroAchievements -> Achievements: the consoles of the cached games. */
    data class RaConsoles(val consoles: List<com.nxredux.mobile.achievements.RaConsoleView>) : Screen
    /** A console's cached games, opened from [RaConsoles]; [console] is its name (the page's title). */
    data class RaGames(val console: String, val games: List<RaGameView>) : Screen
    /** One game's achievements, in the chosen sort order; [lockedOnly] hides unlocked and pending ones. */
    data class RaGame(val game: RaGameView, val achievements: List<com.nxredux.mobile.achievements.RaAchievement>, val lockedOnly: Boolean = false, val badges: Map<String, String> = emptyMap()) : Screen
    data class RaAchievement(val game: RaGameView, val achievement: com.nxredux.mobile.achievements.RaAchievement, val badges: Map<String, String> = emptyMap()) : Screen
    /**
     * The RetroAchievements settings page; [signingIn]: the sign-in modal is open with [draftUser] / [draftPassword] as typed,
     * [confirm]: a destructive action's dialog.
     */
    data class RaSettings(
        val rows: List<RaSettingsRow>, val signingIn: Boolean = false, val confirm: RaConfirm? = null,
        val draftUser: String = "", val draftPassword: String = "",
    ) : Screen {
        /** The generated form, but the typed password never reaches a log or an assertion message. */
        override fun toString(): String =
            "RaSettings(rows=$rows, signingIn=$signingIn, confirm=$confirm, draftUser=$draftUser, draftPassword=***)"
    }
    /** Settings -> Emulation -> Default settings: one row per core with games. */
    data class EmulatorList(val rows: List<EmulatorListRow>) : Screen
    /** The console picker of a core serving several tags with games. */
    data class EmulatorConsoles(val coreId: String, val emulator: String, val tags: List<String>) : Screen
    /**
     * One tag's emulator settings page, or a game's (Game Settings, [game] set). [category]: the open category (null =
     * top level). [confirmReset]: Reset to defaults asks first ([EmulatorRow.ResetDefaults]): A resets, B keeps.
     * [buttonMapping]: the console's Button Mapping list is open ([EmulatorRows.buttonMapping]); [turbo]: its Turbo list
     * ([EmulatorRows.turbo]).
     */
    data class EmulatorOptions(
        val page: EmulatorPage, val rows: List<EmulatorRow>, val category: String? = null, val game: Listed? = null,
        val confirmReset: Boolean = false, val buttonMapping: Boolean = false, val turbo: Boolean = false,
    ) : Screen
    /** Apps -> Game Tracker: play time per game group, most played first; [modal]: an options / pick / confirm modal is open. */
    data class GameTime(val rows: List<GameTimeRow>, val grandTotalMs: Long, val modal: GameTimeModal? = null, val loading: Boolean = false) : Screen
    /** Game Tracker -> a game: its group's sessions, newest first; [canMerge]: another game to merge into (Merge shows). */
    data class GameTimeSessions(val game: com.nxredux.mobile.gametime.GameTotal, val sessions: com.nxredux.mobile.gametime.GameSessions, val canMerge: Boolean = false) : Screen
    /**
     * Apps -> Artwork: its status lines ([artworkDetails]), then the rows ([ArtworkScreenController]); [tip]: the
     * SteamGridDB key card above them; [tipFocus]: the card's button the pad is on ([SGDB_TIP_BUTTONS]), -1 on the rows.
     * [optimize]: what Settings' Optimize images would convert, as last counted (the Settings preview on the wide stage
     * is drawn again when it changes).
     */
    data class Artwork(
        val details: List<String>, val rows: List<ArtworkRow>, val tip: Boolean = false, val tipFocus: Int = -1,
        val optimize: com.nxredux.mobile.scraper.OptimizePlan? = null,
    ) : Screen
    /** Artwork -> Fetch by console: one row per main-menu console group with a supported game. */
    data class ArtworkConsoles(val rows: List<ArtworkConsole>) : Screen
    /**
     * The art fetch job, one row per game; [confirmCancel]: the "Cancel art fetch?" dialog is open; [starting]: a fetch
     * was asked for and its job is not there yet ([job] empty, never the last job's rows).
     */
    data class ArtworkProgress(
        val job: com.nxredux.mobile.scraper.ScrapeState, val confirmCancel: Boolean = false, val starting: Boolean = false,
    ) : Screen
    /**
     * Artwork -> Settings: Replace existing art, the art sources' accounts and Reset artwork; [signingIn]: the ScreenScraper
     * sign-in modal is open with [draftUser] / [draftPassword] as typed; [editingKey]: the SteamGridDB key prompt
     * is open with [draftKey]; [confirmLogout]: the "Log out of ScreenScraper?" dialog is open;
     * [confirmClearCache]: the "Clear unused images" dialog is open; [confirmOptimize]: the "Optimize images?" one.
     */
    data class ArtworkSettings(
        val rows: List<ArtworkSettingRow>, val signingIn: Boolean = false, val draftUser: String = "", val draftPassword: String = "",
        val editingKey: Boolean = false, val draftKey: String = "",
        val confirmLogout: Boolean = false, val confirmClearCache: Boolean = false, val confirmOptimize: Boolean = false,
    ) : Screen {
        /** A prompt or dialog is open over the rows: it takes every input. */
        val dialogOpen: Boolean get() = signingIn || editingKey || confirmLogout || confirmClearCache || confirmOptimize

        /** The typed password and key never reach a log or an assertion message. */
        override fun toString(): String =
            "ArtworkSettings(rows=$rows, signingIn=$signingIn, draftUser=$draftUser, draftPassword=***, editingKey=$editingKey, draftKey=***, confirmLogout=$confirmLogout, confirmClearCache=$confirmClearCache, confirmOptimize=$confirmOptimize)"
    }
    /**
     * Settings -> Reset artwork: one row per kind of [offered], then All art, each with what it would delete ([sizes],
     * null while they load); [running]: an art fetch runs, so nothing can be deleted. [confirm]: the delete dialog for
     * [kind] (null: All art), [stillOn] while that kind is on in Art to fetch (its text says so), [choice] its button the
     * pad is on ([RESET_CHOICES]).
     */
    data class ArtworkReset(
        val offered: List<ArtSlot> = RESET_KINDS, val sizes: com.nxredux.mobile.scraper.ResetSizes? = null, val running: Boolean = false,
        val confirm: Boolean = false, val kind: ArtSlot? = null, val stillOn: Boolean = false, val choice: Int = 0,
    ) : Screen
}

/** This game list is the main menu's Games tab: every game, under the tab row ([Screen.Games.tabBar]). */
val Screen.Games.isTab: Boolean get() = source == ListSource.AllGames

/** What the pad is changing on the Widgets page ([Screen.Widgets.edit]). */
sealed interface WidgetEdit {
    /** Edit mode, the ring moving between the widgets. */
    data object Browse : WidgetEdit
    /** A touch selection: the ring's widget framed with its resize handles and remove button, its body dragged to move. */
    data object Handles : WidgetEdit
    /** The widget's menu open on [item]: Move, Size or Remove ([WIDGET_MENU]). */
    data class Menu(val item: Int) : WidgetEdit
    data object Move : WidgetEdit
    data object Size : WidgetEdit
}

/**
 * The main menu: a [Screen.Systems], the Games tab ([isTab]) while it is the tab shown, or the Widgets page (the app's
 * dual-screen rule too).
 */
val Screen.isMainMenu: Boolean get() = this is Screen.Systems || (this is Screen.Games && isTab) || this is Screen.Widgets

/** The tab the main menu shows ([isMainMenu]); null on any other screen (or a menu with no tab). */
internal val Screen.menuTab: MenuCategory?
    get() = when (this) {
        is Screen.Systems -> category
        is Screen.Games -> tabBar?.let { it.categories.getOrNull(it.index) }
        is Screen.Widgets -> tabBar.categories.getOrNull(tabBar.index)
        else -> null
    }

/** The main menu shows a hidden tab opened over it from MENU ([AppState.openHiddenTab]). */
internal val Screen.menuPushed: Boolean
    get() = when (this) {
        is Screen.Systems -> pushed
        is Screen.Games -> tabBar?.pushed == true
        else -> false
    }

/** Kids Mode's first switch-on, in order: PIN, allowed apps, play times, then the three permissions and home. */
enum class KidsSetupStep { PIN, APPS, TIMES, NOTIFICATIONS, USAGE, ALARMS, HOME }

/** The screens Kids Mode itself shows: its tiles screen, PIN prompt and unlock sheet. */
internal fun isKidsScreen(s: Screen): Boolean = s == Screen.KidsHome || s == Screen.KidsUnlock || s is Screen.KidsPin

/** Whether [s] has a text field up ([AppState.textEntryOpen]). */
internal fun textEntryOpen(s: Screen): Boolean = when (s) {
    is Screen.RaSettings -> s.signingIn
    is Screen.Onboarding -> s.prompt || s.artSignIn || s.artKey   // setup's sign-in and art prompts
    is Screen.ArtworkSettings -> s.signingIn || s.editingKey
    is Screen.FilePicker -> s.prompt != null
    is Screen.Settings -> s.nameDraft != null
    is Screen.Systems -> s.search != null || s.menu?.prompt.isTextEntry
    is Screen.Games -> s.search != null || s.menu?.prompt.isTextEntry
    else -> s.contextMenu?.prompt.isTextEntry
}
