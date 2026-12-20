package com.nxredux.mobile.settings

import com.nxredux.mobile.netplay.NetplayCores
import com.nxredux.mobile.runner.BottomScreen
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.SaveNaming
import com.nxredux.mobile.storage.StateFormat

/**
 * The value [by] places from [current] in this list, wrapping (LEFT -1, RIGHT and A +1): every cycled setting steps
 * through its values this way. A [current] not in the list counts as one before the first, so +1 lands on the first.
 */
fun <T> List<T>.stepFrom(current: T, by: Int): T = this[(indexOf(current) + by).mod(size)]

/**
 * The on-screen pad's look, a pad skin ([skin]: its pack in the app's skins):
 * NX_CARBON (the default, smoke grey), NX_ONYX (the same shell in smoked black) or one of its translucent colours
 * (NX_OBSIDIAN near-black; NX_PLASMA purple, NX_EMBER red, NX_VOLT green, NX_TIDE blue): in game and on the main menu it draws the whole device around the screen wherever the skin has a
 * layout for the window; where it has none (a console or window no layout fits), only its see-through buttons over the full-screen game.
 */
enum class PadTheme(val skin: String? = null) {
    NX_CARBON("nx-carbon"), NX_ONYX("nx-onyx"), NX_OBSIDIAN("nx-obsidian"), NX_PLASMA("nx-plasma"), NX_EMBER("nx-ember"), NX_VOLT("nx-volt"), NX_TIDE("nx-tide");

    companion object { val DEFAULT = NX_CARBON }
}

/**
 * Controls → Pad vibration: the haptic tick the on-screen pad gives on a press (and a new d-pad direction). OFF, or a
 * LIGHT (the default), MEDIUM or STRONG tick; stored by [name] ([fromStored]).
 */
enum class PadVibration(val label: String) {
    OFF("Off"), LIGHT("Light"), MEDIUM("Medium"), STRONG("Strong");

    /** The level [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): PadVibration = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = LIGHT

        /** The level stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): PadVibration = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Controls → Game rumble: how strongly a core's rumble (the libretro rumble interface, port 0) drives the controller in
 * use, or the phone. OFF, or LIGHT, MEDIUM (the default) or STRONG, each a felt range the platform maps a core's strength
 * into; stored by [name] ([fromStored]).
 */
enum class GameRumble(val label: String) {
    OFF("Off"), LIGHT("Light"), MEDIUM("Medium"), STRONG("Strong");

    /** The level [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): GameRumble = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = MEDIUM

        /** The level stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): GameRumble = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}


/**
 * A main menu tab, in the tab row's fixed order. Layouts can hide any; an empty Consoles or Collections tab is left out, and with none left Home shows.
 * APPS is Kids Mode's (the allowed apps, while Kids Mode is on and not locked): drawn before Tools, never in Layouts.
 * WIDGETS is the optional Widgets page (Layouts → Widgets → Visible): first in the row, with no tab word. Stored by name: append, never rename.
 */
enum class MenuCategory { HOME, GAMES, CONSOLES, COLLECTIONS, TOOLS, APPS, WIDGETS }

/**
 * How a main menu tab, or a game list, lays out its items (Appearance -> Layouts). BACKDROP is only ever drawn, never
 * chosen ([MenuStyles.drawnGameListStyle]: a Carousel with cut-out art); MINIMAL is big names only, the selected one
 * solid and the rest outlined. Stored by name: append, never rename.
 */
enum class MenuStyle { LIST, GRID, CAROUSEL, BACKDROP, MINIMAL }

/**
 * Which way a Carousel or a Backdrop runs (Appearance -> Layouts, the Orientation row under one): HORIZONTAL, the row, or
 * VERTICAL, the row stood on end. List and Grid ignore it ([MenuStyles.effectiveOrientation]).
 */
enum class MenuOrientation { HORIZONTAL, VERTICAL }

/**
 * Which side a vertical game list's stack sits (Appearance -> Layouts, the Vertical alignment row): LEFT, the stack left
 * of centre and its caption to its right, or RIGHT, the two mirrored (the caption's text still left-aligned).
 */
enum class VerticalListAlignment {
    LEFT, RIGHT;

    companion object { val DEFAULT = LEFT }
}

/**
 * Layouts → Consoles background: what shows behind the Consoles tab (List and Carousel). CONTROLLER (the default): each
 * console's controller. BACKGROUND: no controller; the selected console's own `.media/bg.png`. NONE: neither, plain black. Stored by [name] ([fromStored]).
 */
enum class ConsoleArt(val label: String) {
    CONTROLLER("Controller"), BACKGROUND("Background"), NONE("None");

    /** The value [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): ConsoleArt = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = CONTROLLER

        /** The value stored as [name]; [DEFAULT] with none (or an unknown one). */
        fun fromStored(name: String?): ConsoleArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Appearance → Unselected art: how Home's Grid and Carousel, and every game list's Grid, draw the game art that is not
 * selected. ROW_FOCUS (the default): the row holding the selection in colour, every other row greyscale. FULL_COLOUR:
 * all in colour. GREYSCALE: all greyscale. Stored by [name] ([fromStored]).
 */
enum class UnselectedArt(val label: String) {
    ROW_FOCUS("Row focus"), FULL_COLOUR("Full colour"), GREYSCALE("Greyscale");

    companion object {
        val DEFAULT = ROW_FOCUS

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): UnselectedArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Layouts → Apps → App icons: how the Tools tab's Grid and the app drawer draw an Android app's icon. MINIMAL (the default):
 * its white silhouette, as every tool's. ORIGINAL: its own colours, the selection ringed in the accent. Stored by [name]
 * ([fromStored]).
 */
enum class AppIconStyle(val label: String) {
    MINIMAL("Minimal"), ORIGINAL("Original");

    companion object {
        val DEFAULT = ORIGINAL

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): AppIconStyle = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Layouts → List art: the picture behind or beside a game list in the List style. SCREENSHOT (the default): the
 * full-screen picture. MIX, BOX3D, BOX2D, WHEEL ([boxed]): that picture whole, in a box on the right. NONE: no picture.
 */
enum class GameListArt(val label: String) {
    SCREENSHOT("Screenshot"), MIX("Mix"), BOX3D("3D box art"), BOX2D("2D box art"), WHEEL("Wheel"), NONE("None");

    /** Drawn in a box on the right, the game names stopping short of it. */
    val boxed: Boolean get() = this != SCREENSHOT && this != NONE

    /** The value [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): GameListArt = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = SCREENSHOT

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): GameListArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * A box kind: BOX3D (the default), BOX2D or WHEEL. It is what the game panel's header, the Game Switcher's Full screen
 * box and the top screen show first ([AppSettings.boxKind]).
 */
enum class BackdropArt(val label: String) {
    BOX3D("3D box art"), BOX2D("2D box art"), WHEEL("Wheel");

    companion object {
        val DEFAULT = BOX3D

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): BackdropArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Layouts → Art type: what a game list's Carousel shows per game. The cut-out types (3D box, 2D box, Wheel, Mix) are
 * pictures with no card; the card types ([card]: Square, Landscape, Portrait) are the Carousel's cards. The Backdrop
 * switch puts the screenshot behind either.
 */
enum class CarouselArt(val label: String, val card: Boolean) {
    BOX3D("3D box art", false), BOX2D("2D box art", false), WHEEL("Wheel", false), MIX("Mix", false),
    SQUARE("Square art", true), LANDSCAPE("Landscape art", true), PORTRAIT("Portrait art", true);

    /** The box kind this type is (Mix is the 3D box); null for a card type. */
    val boxKind: BackdropArt?
        get() = when (this) {
            BOX3D, MIX -> BackdropArt.BOX3D
            BOX2D -> BackdropArt.BOX2D
            WHEEL -> BackdropArt.WHEEL
            else -> null
        }

    /** The value [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): CarouselArt = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = BOX3D

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): CarouselArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** Layouts → Art type under the game lists' Grid: what each tile shows, and so its shape. */
enum class GridArt(val label: String) {
    /** Square tiles of square art, else the screenshot. */
    SQUARE("Square art"),
    /** Tiles two squares (and the gap between them) wide: landscape art, else the hero, else the real screenshot. */
    LANDSCAPE("Landscape art");

    /** The value [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): GridArt = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = SQUARE

        /** The value stored as [name]; missing or unknown reads as [DEFAULT], the Grid as it was before it had a choice. */
        fun fromStored(name: String?): GridArt = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * Layouts → Game Switcher layout: FULL (the default), one game's resume frame at a time; LIST, the
 * recent games as a game list's List, the selected one's resume frame behind it.
 */
enum class SwitcherLayout(val label: String) {
    FULL("Full screen"), LIST("List");

    /** The value [by] places on, wrapping (LEFT -1, RIGHT and A +1). */
    fun step(by: Int): SwitcherLayout = entries.stepFrom(this, by)

    companion object {
        val DEFAULT = FULL

        /** The value stored as [name]; missing or unknown reads as [DEFAULT]. */
        fun fromStored(name: String?): SwitcherLayout = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** An extra ROM folder: [id] is `Sources.idFor` of it (stable across remove and re-add) and names it in recents, the sidecar store, the index and `Roms/.sources/`. */
data class ExtraFolder(val id: String, val ref: ContentRef)

interface AppSettings {
    /** The home folder (holds Roms/, Bios/, Saves/), or null before the user picked one. */
    var treeRef: ContentRef?
    /** Folders scanned in place with the resolution chain, in the order they were added. */
    var extraFolders: List<ExtraFolder>
    /** Console id -> tag to use for files resolved by console; missing = the console's first tag. */
    var defaultTags: Map<String, String>
    /** Appearance → Pad skin: On (the default) draws the [padTheme] skin; Off, the game full screen under the see-through overlay pad. */
    var padSkin: Boolean
    /** The pad skin (Appearance → Pad theme). */
    var padTheme: PadTheme
    /**
     * Each main menu tab's style (one of [MenuStyles.MAIN_MENU_STYLES]), Home's too (Layouts → Home layout); a category
     * missing from the map is its default ([MenuStyles.defaultStyleOf]: Grid for Tools and Apps, Minimal for Home and
     * Collections, Carousel for Consoles), and a stored style a tab doesn't offer reads as none stored ([MenuStyles.decode]).
     */
    var menuStyles: Map<MenuCategory, MenuStyle>
    /** The style of every game list (a console's, a collection's, Recently Played); unset is [MenuStyles.DEFAULT_GAME_LIST_STYLE]. */
    var gameListStyle: MenuStyle
    /**
     * Each main menu tab's orientation, used while its style is Carousel; a category missing from the map is
     * [MenuStyles.DEFAULT_ORIENTATION] ([MenuStyles.orientationOf]). Kept while the tab is on another style.
     */
    var menuOrientations: Map<MenuCategory, MenuOrientation>
    /** The game lists' orientation, used while [gameListStyle] is Carousel; kept while it is List, Grid or Minimal. */
    var gameListOrientation: MenuOrientation
    /** The vertical game lists' side, used while the game lists are a Vertical Carousel; kept otherwise. */
    var gameListVerticalAlignment: VerticalListAlignment
    /** Android apps shown in the Tools tab ([com.nxredux.mobile.launcher.InstalledApp.id]), in the order added. */
    var toolApps: List<String>
    /** Apps hidden from the app drawer ([com.nxredux.mobile.launcher.InstalledApp.id]); X in the drawer shows them. */
    var hiddenApps: List<String>
    /** The drawer's Hide confirm's Don't show this again. */
    var hideAppConfirmOff: Boolean
    /**
     * The Android console's members ([com.nxredux.mobile.launcher.InstalledApp.id]), in the order added: by the onboarding
     * question or Settings → Library → Android games. One no longer installed is skipped but kept.
     */
    var androidConsoleApps: List<String>
    /** An Android game's own name by app id ([com.nxredux.mobile.launcher.InstalledApp.id]), when the user renamed it; kept for an app not installed. */
    var androidNames: Map<String, String>
    /**
     * The first-launch tips' Don't show again ([com.nxredux.mobile.ui.FirstTip]): the main menu's (MENU, SELECT + START,
     * START, SELECT) and a game list's (Y, X). Hidden here, so a store that keeps none (a test's) never shows them; the
     * app's store shows each until its Don't show again.
     */
    var mainMenuTipHidden: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    var gameListTipHidden: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The "Add N Android games to Consoles?" question was answered (Yes or Not now); it is never asked again. */
    var androidGamesAsked: Boolean
    /** Android games pinned on Home ([com.nxredux.mobile.launcher.InstalledApp.id]), in the order pinned (never shortcuts.txt). */
    var androidPins: List<String>

    // RetroAchievements (Apps → RetroAchievements → Settings). The token is the only credential kept.
    var raEnabled: Boolean
    var raUsername: String
    var raToken: String?
    var raShowNotifications: Boolean
    /** Unlock toast duration, 1..5 s. */
    var raNotificationSeconds: Int
    /** Progress pill duration, 0 (off)..5 s. */
    var raProgressSeconds: Int
    /** A chime when an achievement unlocks in a game (default on). */
    var raUnlockSound: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The game's picture saved when an achievement unlocks (default off). */
    var raUnlockScreenshot: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    var raSortOrder: com.nxredux.mobile.achievements.RaSortOrder

    // ScreenScraper (artwork fetching): the user's optional login; "" / null = none.
    var ssUsername: String
    var ssPassword: String?
    /** SteamGridDB (artwork fetching): the user's own API key, saved only after a check; null = none (source off). */
    var sgdbApiKey: String?
    /** Art settings → Replace existing art: a fetch re-downloads games that already have art (default off). */
    var artReplaceExisting: Boolean
    /** Art settings → 2D box art: a fetch also downloads the flat 2D box art beside the 3D box (default on). */
    var artBox2d: Boolean
        get() = true
        set(value) {}
    /** Art settings → Wheel: a fetch also downloads the game's logo (default on). */
    var artWheel: Boolean
        get() = true
        set(value) {}
    /** Art settings → Square art: a fetch also downloads SteamGridDB's square art, with its key (default on). */
    var artSquare: Boolean
        get() = true
        set(value) {}
    /** Art settings → Landscape art: a fetch also downloads SteamGridDB's landscape art, with its key (default on). */
    var artLandscape: Boolean
        get() = true
        set(value) {}
    /** Art settings → Portrait art: a fetch also downloads SteamGridDB's portrait art, with its key (default on). */
    var artPortrait: Boolean
        get() = true
        set(value) {}
    /** Art settings → Hero art: a fetch also downloads SteamGridDB's hero art, with its key (default on). */
    var artHero: Boolean
        get() = true
        set(value) {}
    /** Art settings → Fetch while browsing: the top screen fetches a highlighted game's missing art and its info (default on). */
    var fetchGameInfo: Boolean
        get() = true
        set(value) {}
    /** The Artwork page's SteamGridDB key tip was dismissed with Not now (default shown). */
    var sgdbTipHidden: Boolean
        get() = false
        set(value) {}
    /** Art settings → Mix: fetch the mix picture, else the device makes NX Redux's screenshot + box + wheel one (default on; a game has art only with it). */
    var artMix: Boolean
        get() = true
        set(value) {}
    /**
     * [migrateMixWheel] has run: Wheel was switched on once for a user who had Mix on when it forced the wheel.
     * Defaulted: a store without it counts as done, so it never touches Wheel.
     */
    var artWheelMigrated: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → Home tab, Consoles tab, Collections tab, Tools tab: Show (true, the default) or Hide. A hidden tab stays reachable from MENU. */
    var showHomeTab: Boolean
    var showConsolesTab: Boolean
    /** Layouts → Games tab: Show (true, the default) or Hide. */
    var showGamesTab: Boolean
        get() = true
        set(value) {}
    var showCollectionsTab: Boolean
    var showToolsTab: Boolean
    /** Layouts → Widgets → Visible: the Android widgets page left of Home shows (default off). */
    var showWidgetsPage: Boolean
    /** Layouts → Widgets → Lock: nothing opens the Widgets page's Edit, so no widget changes by accident (default off). */
    var lockWidgets: Boolean
    /** The Widgets page's widgets ([com.nxredux.mobile.widgets.WidgetList]'s form); kept while the page is off. Empty: none. */
    var widgetList: String
    /** Layouts → New shelf, Not started shelf: Home shows that shelf (true, the default) or not. */
    var showNewShelf: Boolean
    var showNotStartedShelf: Boolean
    /** Layouts → Most played shelf: Home shows it (true, the default) or not. */
    var showMostPlayedShelf: Boolean
        get() = true
        set(value) {}
    /** Layouts → Pick up again shelf: Home shows it (true, the default) or not. */
    var showPickUpShelf: Boolean
        get() = true
        set(value) {}
    /** Layouts → Netplay hint: Y Netplay shows in a game list's hint bar (true, the default) or not; hidden, it leads a game's context menu. */
    var showNetplayHint: Boolean
    /** Layouts → Consoles background ([ConsoleArt.DEFAULT] Controller). */
    var consoleArt: ConsoleArt
    /** Appearance → Unselected art ([UnselectedArt.DEFAULT] Row focus). */
    var unselectedArt: UnselectedArt
    /** Layouts → Apps → App icons ([AppIconStyle.DEFAULT] Original). */
    var appIconStyle: AppIconStyle
    /** Layouts → List art ([GameListArt.DEFAULT] Screenshot). */
    var gameListArt: GameListArt
    /** Layouts → Home → List art: List Home's picture, apart from the game lists' ([GameListArt.DEFAULT] Screenshot). */
    var homeListArt: GameListArt
    /** Layouts → Home → Art type: Home Grid's game tiles, square or landscape, apart from the game lists' ([GridArt.DEFAULT] Square art). */
    var homeGridArt: GridArt
    /** Layouts → Home → Art type under Carousel: Carousel Home's cards or cut-outs, apart from the game lists' ([CarouselArt.DEFAULT]). */
    var homeCarouselArt: CarouselArt
    /** Layouts → Home → Backdrop: the selected game's picture behind Carousel Home (default on), apart from the game lists'. */
    var homeCarouselBackdrop: Boolean
    /** Home's Layout panel → Orientation Vertical left or right: the side Carousel Home's stood-on-end row is on, apart from the game lists'. */
    var homeCarouselAlignment: VerticalListAlignment
    /** Layouts → Art type: the game lists' Carousel art ([CarouselArt.DEFAULT] 3D box art). */
    var carouselArt: CarouselArt
    /** Layouts → Art type under the game lists' Grid ([GridArt.DEFAULT] Square art). */
    var gameListGridArt: GridArt
    /** Layouts → Backdrop: the Carousel's screenshot background (default on). */
    var gameListBackdrop: Boolean
    /**
     * The box kind kept from the old Backdrop art setting (no longer written): the box kind while Art type is a card
     * type, so a Carousel player's choice for the panel header and the Game Switcher survives.
     */
    val backdropArt: BackdropArt
    /** The box kind the game panel's header, the Game Switcher's Full screen box and the top screen show: Art type's when it is a box kind, else [backdropArt]. */
    val boxKind: BackdropArt get() = carouselArt.boxKind ?: backdropArt
    /** Layouts → Game Switcher layout ([SwitcherLayout.DEFAULT] Full screen). */
    var switcherLayout: SwitcherLayout
        get() = SwitcherLayout.DEFAULT
        set(value) {}
    /** Layouts → Button hints: the main menu's and game lists' hints (default off); hidden only where buttons exist, their room kept. */
    var menuButtonHints: Boolean
    /** Layouts → Home → Stats: Home's stats strip (its cards' info follows Home's Info group); default on. */
    var menuHomeStats: Boolean
    /**
     * Layouts → each page's Info group: the elements hidden there ([InfoKey]); empty, everything shows. Applies on a
     * phone's single screen only: a tablet and two screens show everything.
     */
    var infoHidden: Set<InfoKey>
        get() = emptySet()
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → each page's Page title group: the names and counts hidden there ([TitleKey]); Count is hidden by default. */
    var titleHidden: Set<TitleKey>
        get() = InfoToggles.DEFAULT_TITLE_HIDDEN
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → Top row → Recent icon; hidden, SELECT still opens Recent. */
    var menuRecentIcon: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → Top row → Search icon; hidden, START still opens Search. */
    var menuSearchIcon: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → Top row → Tabs: the tab names in the top row; hidden, the row and its icons stay where they are. */
    var menuTabWords: Boolean
        get() = MenuStyles.DEFAULT_TAB_WORDS
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Layouts → Top row → Tab name: with the tabs hidden, the current tab's name in their place (default on); hidden, the row holds its icons alone. */
    var menuTabName: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * Layouts → Layout options: a game list's Layout icon and its dropdown (default on). Hidden, the layout changes in
     * Layouts or by SELECT + Left / Right.
     */
    var gameListLayoutOptions: Boolean
    /**
     * Layouts → Details panel: a game list's panel icon and X's hint (default on). Hidden, X still opens
     * the panel and a game's menu offers it.
     */
    var gameListAchievementsPanel: Boolean
    /** Controls → Pad vibration: the on-screen pad's press tick ([PadVibration.DEFAULT] Light). */
    var padVibration: PadVibration
    /**
     * Controls → Shortcuts: the base bindings and touch buttons every console and game inherits, as
     * [com.nxredux.mobile.shortcuts.Shortcuts.encodeBase] writes them. Empty: nothing bound. Defaulted so a platform or
     * fake without it stores nothing.
     */
    var shortcuts: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * Controls → Turbo: the turbo values every console and game inherits, as
     * [com.nxredux.mobile.options.TurboValues.encode] writes them. Empty: every row's default. Defaulted, like [shortcuts].
     */
    var turbo: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * Controls → System buttons: each pad model's SELECT / START / MENU bindings and the models already asked about, as
     * [com.nxredux.mobile.shortcuts.SystemButtons.encode] writes them. Empty: none. Defaulted, like [shortcuts].
     */
    var systemButtons: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Appearance → Pad skin: the player's nudges of each console's button groups, as
     * [com.nxredux.mobile.skin.SkinTweaks.encode] writes them. Empty: none. Defaulted, like [systemButtons].
     */
    var skinTweaks: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * The same nudges for the overlay (Pad skin Off), a layout of its own: a group edited there replaces the skin's
     * tweak of that group. Empty: none. Defaulted, like [skinTweaks].
     */
    var overlayTweaks: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → System → Debug log (default off): off, only errors reach logcat. Defaulted so a platform or fake
     * without it stores nothing.
     */
    var debugLog: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → Emulation → Default settings → mGBA → Cable Link → Input delay: 0 = Auto (the engine adapts it), 1..8 = pinned to that many frames.
     * Defaults to [NetplayCores.CABLE_LINK_DELAY_DEFAULT].
     */
    var cableLinkDelayPin: Int
        get() = NetplayCores.CABLE_LINK_DELAY_DEFAULT
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Settings → Emulation → Default settings → mGBA → Cable Link → Delay overlay: the current input delay in a corner of the game. Defaulted, like [debugLog]. */
    var cableLinkDelayOverlay: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** Settings → System → Player name ([PlayerName]); empty: the device's name is used. Defaulted, like [debugLog]. */
    var playerName: String
        get() = ""
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** Settings → System → Keyboard: Android's keyboard instead of NX's (default off). Defaulted, like [debugLog]. */
    var androidKeyboard: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** Kids Mode (default off) and its state; all defaulted, like [debugLog]. */
    var kidsEnabled: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The weekly schedule, as stored text (null = the default schedule). */
    var kidsSchedule: String?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Apps the kid may open, as `pkg/activity` ids. */
    var kidsAllowedApps: Set<String>
        get() = emptySet()
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Epoch millis the parent's timed unlock lasts to (0 = none). */
    var kidsUnlockUntil: Long
        get() = 0L
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The home ref string the flag file was written in. */
    var kidsFlagHome: String?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * Setup's last step asked Android to make NX Redux home: Kids Mode turns on once it is. Stored, since accepting the
     * role restarts the menu as a new home instance.
     */
    var kidsOnWhenHome: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Stores [pin] as a salted hash. */
    fun setKidsPin(@Suppress("UNUSED_PARAMETER") pin: String) {}
    fun kidsPinMatches(@Suppress("UNUSED_PARAMETER") pin: String): Boolean = false
    val kidsPinSet: Boolean get() = false
    /** Forgets the PIN (the flag file was deleted: a forgotten PIN), so switching Kids Mode on runs setup again. */
    fun clearKidsPin() {}

    /**
     * Settings → Second screen → Enable (default on): a built-in or wired second screen shows part of the frame.
     * Defaulted, like [debugLog].
     */
    var secondScreen: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * Settings → Second screen → Bottom screen (default Auto): which display is the touch screen; a console's own choice wins.
     * Defaulted, like [debugLog].
     */
    var bottomScreen: BottomScreen
        get() = BottomScreen.AUTO
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → System → Pause when unfocused (default on): a game whose window loses the focus to another app (split
     * screen, a freeform window, an app on another display) pauses until it is focused again. Defaulted, like [debugLog].
     */
    var pauseWhenUnfocused: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → System → Screen care (default on), for OLED screens: in the menu and in a game, what is on each screen
     * moves by a dp now and then, and a game nobody has touched for a while dims, then lets the screens turn off. Defaulted, like
     * [debugLog].
     */
    var screenCare: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → Emulation → Save on quit (default on): leaving a game (Quit, Home, the system stopping it) writes the
     * hidden save state it resumes from. Off: none is written, and one already on disk is ignored, never deleted, so
     * games start fresh. Defaulted, like [debugLog].
     */
    var saveOnQuit: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** Console tags whose "running on the built-in BIOS" notice was shown, so it comes once per console. Defaulted, like [debugLog]. */
    var hleBiosNoticeShown: Set<String>
        get() = emptySet()
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Console tags ("NDS", "3DS") whose Download Play is off (Settings → Emulation): no Download Play row, and no empty
     * console for it. Defaulted, like [debugLog].
     */
    var downloadPlayOff: Set<String>
        get() = emptySet()
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** Console tags whose "Keep Download Play?" question was answered (or whose switch was set), so it is not asked again. Defaulted, like [debugLog]. */
    var downloadPlayAsked: Set<String>
        get() = emptySet()
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * Settings → Emulation → A resumes (default on): A on a game with a save state continues from it. Off: A starts it
     * fresh, and its menu's Resume continues instead. Defaulted, like [debugLog].
     */
    var aResumes: Boolean
        get() = true
        set(@Suppress("UNUSED_PARAMETER") value) {}


    /**
     * The in-game Mic toggle has asked for the microphone permission once (never again from the toggle); Settings →
     * Library → Microphone access does not touch it. Defaulted, like [debugLog].
     */
    var micAsked: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * The app-wide mic button switch, read only as the DS / 3DS Mic button default
     * ([com.nxredux.mobile.options.AudioOptions.micButtonDefaults]), so a player who showed the button keeps it shown.
     * Defaulted, like [debugLog].
     */
    val micButtonShown: Boolean
        get() = false

    /** The DS layout chord's tip ([com.nxredux.mobile.runner.LayoutTip]) hidden for good from its button. Defaulted, like [debugLog]. */
    var layoutTipHidden: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** The 3DS's own flag for the same tip. */
    var layoutTipHidden3ds: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** The Wii U's own flag for the same tip. */
    var layoutTipHiddenWiiu: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /** The PSP's tip ([com.nxredux.mobile.runner.LayoutTip.PSP_TEXT]) hidden for good from its button. */
    var multiplayerTipHiddenPsp: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}

    /**
     * First setup's All files access step was answered (Allow or Skip); it is never shown again. Defaulted, like
     * [debugLog].
     */
    var allFilesAsked: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * First-launch onboarding was finished or skipped (true), is to run (false), or is not decided yet (null): the first
     * [com.nxredux.mobile.ui.AppState.load] settles it from whether a home folder is set.
     * Defaulted, like [debugLog].
     */
    var onboardingDone: Boolean?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The onboarding step reached ([com.nxredux.mobile.ui.OnboardingStep.name]), to resume at after the app was killed. */
    var onboardingStep: String?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Settings → Library → Saves, NX Redux's three save-naming settings. Defaulted, like [debugLog]. */
    var saveFormat: SaveFormat
        get() = SaveFormat.DEFAULT
        set(@Suppress("UNUSED_PARAMETER") value) {}
    var stateFormat: StateFormat
        get() = StateFormat.DEFAULT
        set(@Suppress("UNUSED_PARAMETER") value) {}
    var useExtractedFileName: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The three as one value, read by the game runner at launch. */
    val saveNaming: SaveNaming
        get() = SaveNaming(saveFormat, stateFormat, useExtractedFileName)
    /**
     * The cores whose Vulkan could not start on this phone under this app version
     * ([com.nxredux.mobile.options.VulkanFallback]); the game screen records them. Defaulted: none.
     */
    val vulkanFailedCores: Set<String>
        get() = emptySet()
    /** Settings → Emulation → GPU driver: [com.nxredux.mobile.gpudriver.GpuDriverChoice.SYSTEM] or an installed driver's id. Defaulted, like [debugLog]. */
    var gpuDriver: String
        get() = com.nxredux.mobile.gpudriver.GpuDriverChoice.SYSTEM
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * The custom-driver launch in flight ([com.nxredux.mobile.gpudriver.GpuDriverCrash.encode]); null: none. Setting a
     * marker is durable when it returns (it guards a launch that may kill the process), so it may block. Defaulted, like [debugLog].
     */
    var gpuDriverMarker: String?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /**
     * The last launch ran on a Mali's system Vulkan driver ([com.nxredux.mobile.gpudriver.GameCrashNotice.onMaliSystemVulkan]);
     * written by every launch, read for the notice of a crash. Defaulted, like [debugLog].
     */
    var lastLaunchMaliSystemVulkan: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The low-RAM Wii U warning was answered once. Defaulted, like [debugLog]. */
    var wiiuRamWarned: Boolean
        get() = false
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** The games a custom driver crashed in, one `gamePath<TAB>driverId` per line; null: none. Defaulted, like [debugLog]. */
    var gpuDriverCrashes: String?
        get() = null
        set(@Suppress("UNUSED_PARAMETER") value) {}
    /** Controls → Game rumble: a core's rumble on the controller in use or the phone ([GameRumble.DEFAULT] Medium). */
    var gameRumble: GameRumble
    /** Appearance → Accent: the selection colour; unset or unknown is [AccentPreset.DEFAULT] (White). */
    var accent: AccentPreset
    /** Appearance → Secondary accent: the bar behind a selected option's value; unset or unknown is [SecondaryAccent.DEFAULT] (Auto). */
    var secondaryAccent: SecondaryAccent
}

/**
 * One-time, for the Mix that no longer forces the wheel: before, Mix on fetched wheels whatever Wheel said. A user
 * who had it on gets Wheel switched on once, so nothing changes until they turn it off; done either way, so it never
 * runs again.
 */
fun AppSettings.migrateMixWheel() {
    if (artWheelMigrated) return
    if (artMix) artWheel = true
    artWheelMigrated = true
}

/** Opens the platform folder picker; the host passes the result to AppState.setHome or AppState.addExtra. */
interface FolderPicker {
    fun pickHome()
    fun pickExtra()
    /** Releases whatever grant the platform holds on [ref] (after the user removed an extra folder). */
    fun forget(ref: ContentRef)
}

/**
 * Whether [art]'s pictures are fetched (Apps → Artwork → Art to fetch): 3D box art always, the rest by their switch.
 * A type whose art is not fetched is not offered where art is picked ([offeredCarouselArts]).
 */
fun AppSettings.fetches(art: CarouselArt): Boolean = when (art) {
    CarouselArt.BOX3D -> true
    CarouselArt.BOX2D -> artBox2d
    CarouselArt.WHEEL -> artWheel
    CarouselArt.MIX -> artMix
    CarouselArt.SQUARE -> artSquare
    CarouselArt.LANDSCAPE -> artLandscape
    CarouselArt.PORTRAIT -> artPortrait
}

/** Whether [art]'s pictures are fetched or always there: the screenshot, 3D box art and None always; the rest by their switch. */
fun AppSettings.fetches(art: GameListArt): Boolean = when (art) {
    GameListArt.SCREENSHOT, GameListArt.BOX3D, GameListArt.NONE -> true
    GameListArt.BOX2D -> artBox2d
    GameListArt.WHEEL -> artWheel
    GameListArt.MIX -> artMix
}

/** The Carousel art types offered where art is picked: the fetched ones ([fetches]), and [current] whatever it is. */
fun AppSettings.offeredCarouselArts(current: CarouselArt): List<CarouselArt> = CarouselArt.entries.filter { it == current || fetches(it) }

/** The List art types offered where art is picked: the fetched ones ([fetches]), and [current] whatever it is. */
fun AppSettings.offeredListArts(current: GameListArt): List<GameListArt> = GameListArt.entries.filter { it == current || fetches(it) }

/** The value [by] places from [current] in [values], wrapping; [current] missing: the first. */
fun <T> List<T>.stepIn(current: T, by: Int): T = if (isEmpty()) current else this[(indexOf(current).coerceAtLeast(0) + by).mod(size)]
