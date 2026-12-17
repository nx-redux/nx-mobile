package com.nxredux.mobile.ui

import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.settings.TitleElement
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.ui.nx.HomeShelf
import com.nxredux.mobile.ui.nx.NxButton

/** A Settings row's description: its [line] under the name (at most two lines), and a fuller [detail] for the info popup (empty: the line is all). */
internal data class SettingText(val line: String, val detail: String = "")

/** A compact row: no line, [text] (or a fuller [detail]) behind the info icon only. */
internal fun quiet(text: String, detail: String = "") = SettingText("", detail.ifEmpty { text })

/**
 * What Appearance's Reset to defaults puts back: the pad's settings only while their rows show ([padShown]; a controller
 * hides them, and a reset leaves them alone). The reset row carries it as its note.
 */
internal fun appearanceResetScope(padShown: Boolean): String =
    if (padShown) "Pad theme, Pad buttons, Accent, Secondary accent, Unselected art and Button layout"
    else "Accent, Secondary accent and Unselected art"

/** Reset to defaults' line on each page that has one, and the fuller text behind its info icon. */
private fun resetText(section: SettingsSection?, scope: String?): SettingText = when (section) {
    SettingsSection.APPEARANCE -> SettingText("Resets every setting on this page", "Put ${scope ?: appearanceResetScope(true)} back")
    SettingsSection.MAIN_MENU -> SettingText("Resets every setting on this page", "Put every Layouts page, its Info groups included, back to its defaults")
    SettingsSection.CONTROLS -> SettingText("Resets every setting on this page", "Put Pad vibration and Game rumble back to their defaults")
    SettingsSection.SHORTCUTS -> SettingText("Sets every shortcut to None", "Unbind every action and take both touch buttons off the pad")
    SettingsSection.TURBO -> SettingText("Resets every setting on this page", "Unbind every turbo shortcut and put Hold Turbo Button, Turbo Period and Turbo Duty Cycle back to their defaults")
    SettingsSection.SYSTEM_BUTTONS -> SettingText("Back to this controller's own buttons", "SELECT, START and MENU go back to the buttons that send them; other controllers keep theirs")
    else -> SettingText("Put this page back to its defaults")
}

/**
 * [row]'s description on its touch row ([settingsTouchRow]), from the user guide's Settings pages: a short line only
 * for a status, a consequence or a name that needs it, with the guide's fuller text behind the info icon; every other
 * row is compact, its text behind the icon ([quiet]). [section]: the page it is on (Reset to defaults'
 * line names that page's settings). Empty for a row that needs none (About's, a console's default emulator).
 */
internal fun settingsInfo(row: SettingsRow, section: SettingsSection? = null): SettingText = when (row.kind) {
    // Emulation.
    SettingsKind.DEFAULTS -> SettingText("The emulator each console's games run on")
    SettingsKind.EMULATORS -> SettingText("Each console's settings and emulator options; a game can override them")
    SettingsKind.PAUSE_UNFOCUSED -> quiet(
        "Pause a game while another app takes over the screen",
        "Pauses a game when another app takes over while the game is still on screen: in split screen, in a desktop " +
            "window such as Samsung DeX, or with an app open on a second screen. Go back to the game and it plays on by " +
            "itself. Turn it off to keep a game running while you use another app beside it. The game panel, the DS or 3DS " +
            "bottom screen and the in-game menu never pause it; leaving the app always does.",
    )
    SettingsKind.SCREEN_CARE -> quiet(
        "Protect OLED screens from burn-in",
        "Keeps the menu and a game's pad, frame and panel from marking an OLED screen. Everything on each screen moves by " +
            "a tiny step every few minutes, too little to notice, in the menu and in games. A game nobody has touched for 5 minutes dims both screens, and " +
            "after 10 minutes the screens turn off on your phone's screen timeout. Press anything or touch a screen to bring " +
            "them back.",
    )
    SettingsKind.SAVE_ON_QUIT -> quiet(
        "Keep your place when you leave a game",
        "Saves a hidden save state when you quit or leave a game, so it carries on where you left off. Turn it off and " +
            "games start fresh: Quit just quits, and the Game Switcher, Continue and the shelf start games from the " +
            "beginning. Your in-game saves and save slots are kept either way.",
    )
    SettingsKind.A_RESUMES -> quiet(
        "Pressing A on a game continues from its save",
        "Pressing A on a game with a save state continues from it. Turn it off and A starts games fresh; MENU → Resume " +
            "still continues from the save.",
    )
    SettingsKind.DOWNLOAD_PLAY -> quiet(
        "Join a friend's Download Play game",
        "Shows the Download Play row, so you can join a game a friend hosts and play it without owning it. With no games " +
            "for the console, its console shows just for this row. Turn it off to hide them.",
    )
    SettingsKind.GPU_DRIVER -> SettingText("Replaces the phone's Vulkan driver in games set to Vulkan", GPU_DRIVER_INFO)
    SettingsKind.GPU_DRIVER_ADD -> SettingText("Install a driver from a zip file")
    SettingsKind.DEFAULT_TAG -> SettingText("")   // a single-emulator console says nothing: its emulator name is all there is
    // Library's Saves row, then the Saves page.
    SettingsKind.SAVES -> quiet("Save file formats, and export or import your saves")
    SettingsKind.SAVE_FORMAT -> quiet(
        "How battery saves in Saves/<TAG>/ are named",
        "The format of battery saves in Saves/<TAG>/: MinUI (.sav), Retroarch compressed or uncompressed (.srm), or " +
            "Generic. Retroarch (uncompressed), the default, is directly compatible with RetroArch on other devices.",
    )
    SettingsKind.STATE_FORMAT -> quiet(
        "How save states are named",
        "The naming and format of save states: MinUI (.st0…), or Retroarch-ish / Retroarch (.state, .state1…), each " +
            "compressed or uncompressed. The default is Retroarch (uncompressed).",
    )
    SettingsKind.EXTRACTED_NAME -> SettingText(
        "Zipped games: changes which saves they find",
        "For zipped games, saves and states take the extracted file's name instead of the archive's. This changes which " +
            "saves and states a game finds.",
    )
    SettingsKind.EXPORT_SAVES -> quiet("Write one zip of your saves, states and slot pictures")
    SettingsKind.IMPORT_SAVES -> quiet("Copy saves in from a folder, a zip file or RetroArch")
    SettingsKind.IMPORT_BIOS -> quiet("Copy BIOS in from a folder, files or a zip. You can also put them in Bios/ yourself.")
    // Second screen.
    SettingsKind.SECOND_SCREEN_ENABLE -> SettingText(
        "Off leaves it free for another app",
        "Off leaves the second screen alone, free for another app. DS and 3DS games then use their usual single-screen " +
            "layouts and other games show no panel. The game panel's Second screen shortcut changes the same setting " +
            "without leaving the game.",
    )
    SettingsKind.BOTTOM_SCREEN -> SettingText(
        "Which screen is the touch screen",
        "Which screen is the touch screen. Auto picks by shape. Each console can override it with its own Bottom screen " +
            "row under Display.",
    )
    // Appearance.
    SettingsKind.PAD_SKIN -> quiet(
        "The handheld drawn around the game, or full screen",
        "On draws the Pad theme's handheld around the game and the menus. Off runs the game full screen with see-through " +
            "buttons over it, and the menus without an on-screen pad. With a controller connected, the game and the menus " +
            "show no skin or on-screen pad either way.",
    )
    SettingsKind.PAD_THEME -> quiet(
        "The skin of the on-screen pad",
        "The skin drawn around the game and the menus: the whole handheld, its buttons and screens. NX Carbon is smoke " +
            "grey, NX Onyx and NX Obsidian black, and Plasma, Ember, Volt and Tide translucent purple, red, green and blue. " +
            "Where a skin has no layout for the window, the plain dark pad shows instead.",
    )
    SettingsKind.ACCENT -> quiet(
        "The selection colour: the selected row, tile or card",
        "The selection colour: the highlight on the selected row, tile or card, and the line under the current tab. It " +
            "also colours Home's Pick a game picture and the in-game menu.",
    )
    SettingsKind.SECONDARY_ACCENT -> quiet(
        "Switches that are on, and the bar behind a selected value",
        "The second colour: a switch that is on, and the bar behind a selected setting's value. Auto uses a darker " +
            "shade of the Accent (with the White accent, Teal).",
    )
    SettingsKind.UNSELECTED_ART -> quiet(
        "How the games you are not on look",
        "How Home's Grid and Carousel, and every game list's Grid, draw the game pictures that are not selected. Row " +
            "focus: the row you are on in colour, the others in grey. Full colour: every picture in colour. Greyscale: " +
            "every picture but the selected one in grey. Apps, stats and text always stay in colour.",
    )
    SettingsKind.APP_ICONS -> quiet(
        "How Android apps' icons look in the Apps tab",
        "How the Android apps you added to the Apps tab look in its Grid, and every app in Apps → App Drawer. Minimal: " +
            "their white outline, as the built-in apps. Original: their own colours, the selected one ringed in the accent. " +
            "Y in Apps → App Drawer switches it too.",
    )
    SettingsKind.RESET_DEFAULTS -> resetText(section, row.note)
    // Layouts' group rows: no text on the row (their pages' rows say what each group holds).
    SettingsKind.LAYOUT_HOME, SettingsKind.LAYOUT_GAMES_TAB, SettingsKind.LAYOUT_CONSOLES, SettingsKind.LAYOUT_COLLECTIONS, SettingsKind.LAYOUT_TOOLS,
    SettingsKind.LAYOUT_WIDGETS, SettingsKind.LAYOUT_TOP_ROW, SettingsKind.LAYOUT_BUTTON_HINTS, SettingsKind.LAYOUT_SWITCHER -> SettingText("")
    SettingsKind.TAB_SHOWN -> quiet(
        "The ${row.category?.label ?: "tab"} tab in the tab row",
        "Hide takes the tab out of the tab row. A hidden tab is still one press away: MENU on any main menu item offers " +
            "it, or touch and hold the tab row.",
    )
    SettingsKind.MENU_STYLE -> quiet("How the ${row.category?.label ?: "tab"} tab lays out its items")
    SettingsKind.SHELF_SHOWN -> when (row.shelf) {
        HomeShelf.NEW -> SettingText("Games found in the last 30 days", "Home's shelf of games found in the last 30 days")
        HomeShelf.NOT_STARTED -> SettingText("Games you have never played")   // the line says it all: no info icon
        HomeShelf.MOST_PLAYED -> SettingText("Games you have played the longest")
        HomeShelf.PICK_UP -> SettingText("Games you last played over two weeks ago")
        else -> SettingText("")
    }
    SettingsKind.HOME_STATS -> SettingText(
        "This month and Most played",
        "Hide removes the This month and Most played cards from Home's grid and carousel, and their chips from the dock " +
            "on a tablet; the games move up into their places. Game cards keep their play time and achievements: the Info rows above hide those.",
    )
    SettingsKind.MENU_ORIENTATION -> quiet("A Carousel scrolls across, or up and down")
    SettingsKind.CONTROLLER_ART -> quiet(
        "What shows with the consoles: controller, background or none",
        "What shows with the consoles in the List and Carousel styles. Controller: each console's controller. " +
            "Background: the console's own picture (Roms/<console>/.media/bg.png) fills the screen. None: plain black.",
    )
    SettingsKind.GAME_LIST_STYLE -> quiet("How a game list shows its games")
    SettingsKind.GAME_LIST_ORIENTATION -> quiet("A Carousel scrolls across, or up and down")
    SettingsKind.LIST_ART -> quiet(
        "The picture a List game list shows",
        "Screenshot fills the background with the game's screenshot; Mix, 3D box art, 2D box art or Wheel show that " +
            "picture whole, in a box on the right; None shows no picture. A game without the picture shows its " +
            "screenshot instead.",
    )
    SettingsKind.HOME_LIST_ART -> quiet(
        "The picture List Home shows",
        "As a game list's List art, for Home alone: Screenshot fills the background with the selected game's " +
            "screenshot; Mix, 3D box art, 2D box art or Wheel show that picture whole, in a box on the right; None " +
            "shows no picture.",
    )
    SettingsKind.HOME_GRID_ART -> quiet(
        "How Home's Grid shows its games",
        "Square art: each game a square of its square art, else its screenshot. Landscape art: each game two squares " +
            "wide, its landscape art, else its hero, else its screenshot.",
    )
    SettingsKind.HOME_CAROUSEL_ART -> quiet(
        "What each game shows in Home's Carousel",
        "As a game list's Carousel Art type, for Home alone: 3D box art, 2D box art, Wheel or Mix as cut-outs; Square, " +
            "Landscape or Portrait art as cards. The stat cards before Continue stay cards.",
    )
    SettingsKind.HOME_CAROUSEL_BACKDROP -> quiet(
        "The selected game's picture behind Home's Carousel",
        "On: the selected game's picture fills the background, as a game list's Carousel. Off: plain black.",
    )
    SettingsKind.CAROUSEL_ART -> quiet(
        "What each game shows in a Carousel",
        "What each game shows in a Carousel. A game without it shows art of the same shape. When it is a box kind " +
            "(3D box art, 2D box art, Wheel or Mix), it also chooses the box in the game panel and the Game Switcher.",
    )
    SettingsKind.GRID_ART -> quiet("What each game shows in the Grid", "What each game shows in the Grid. Landscape tiles are two squares wide.")
    SettingsKind.GAME_LIST_BACKDROP -> quiet("The selected game's picture behind the Carousel.")
    SettingsKind.WIDGETS_PAGE -> quiet("A page for Android widgets, to the left of Home. Widgets come from the apps installed on this device.")
    SettingsKind.LOCK_WIDGETS -> quiet("Long-press and Y no longer open Edit, so widgets can't be moved, resized or removed by accident.")
    SettingsKind.LAYOUT_OPTIONS -> SettingText(
        "The Layout icon on menu tabs and game lists",
        "The Layout icon opens a dropdown of every layout for the current tab or game list; picking one updates Settings → Layouts. Hidden, " +
            "change the layout here instead.",
    )
    SettingsKind.ACHIEVEMENTS_PANEL -> SettingText(
        "Info icon and X hint in game lists",
        "Show puts the info icon and X hint on game lists. Hide removes them; X still opens the panel and the game's " +
            "MENU menu gains a Details item. Two screens: the trophy and Achievements, for a set.",
    )
    SettingsKind.RECENT_ICON -> SettingText("The Recent icon in the top row", "Hide removes the Recent icon from the top row. SELECT still opens Recent.")
    SettingsKind.SEARCH_ICON -> SettingText("The Search icon in the top row", "Hide removes the Search icon from the top row. START still opens Search.")
    SettingsKind.TITLE_SHOWN -> {
        val kept = " The rest of its line closes up."
        when (row.title?.element) {
            TitleElement.NAME -> SettingText("The name over the page", when (row.title.page) {
                TitlePage.HOME -> "The selected row's name: over Grid Home and under a Carousel's card. Why it is on Home stays."
                TitlePage.GAMES -> "The selected game's name, over the Grid and under a Carousel's card, on the Games tab and every console's and collection's game list."
                TitlePage.CONSOLES -> "The selected console's name on the tab."
                TitlePage.COLLECTIONS -> "The selected collection's name on the tab."
                TitlePage.TOOLS -> "The selected app's name on the tab."
            } + kept)
            TitleElement.COUNT -> SettingText("Where you are in the list", when (row.title.page) {
                TitlePage.HOME -> ""
                TitlePage.GAMES -> "Your place and the total, such as 3 / 15, on the Games tab and every game list."
                TitlePage.CONSOLES -> "A console's game count on the tab."
                TitlePage.COLLECTIONS -> "A collection's game count on the tab."
                TitlePage.TOOLS -> "Your place and the total, such as 3 / 15."
            } + kept)
            TitleElement.CONSOLE -> SettingText("The console over the game", when (row.title.page) {
                TitlePage.HOME -> "The selected game's console on Home, over its name under a Carousel's card and before why it is on Home over the Grid."
                else -> "The selected game's console on the Games tab, over its name under a Carousel's card and before its facts over the Grid."
            } + kept)
            null -> SettingText("")
        }
    }
    SettingsKind.INFO_SHOWN -> {
        val all = " On a tablet and on two screens everything shows."
        when (row.info?.element) {
            InfoElement.DETAILS -> SettingText("A game's genre, year and publisher", "A game's genre, year and publisher, from ScreenScraper." + all)
            InfoElement.DESCRIPTION -> SettingText("A game's description", "The first paragraph of the selected game's description." + all)
            InfoElement.ACHIEVEMENTS -> SettingText("RetroAchievements progress and the next goal", "A game's RetroAchievements progress and its next goal, when you are signed in and the game has a set." + all)
            InfoElement.PLAY_TIME -> SettingText("Total play time and when you last played", "Total play time and when you last played. Hidden, Home's reasons leave out the time too." + all)
            null -> SettingText("")
        }
    }
    SettingsKind.TAB_WORDS -> SettingText(
        "The tab names in the top row",
        "Hide leaves the top row and its icons where they are and shows only the current tab's name (Tab name can " +
            "hide that too). L1 and R1 still switch tabs, and so does a sideways swipe.",
    )
    SettingsKind.TAB_NAME -> SettingText(
        "The page's name in the top row",
        "The current tab's name while the tabs are hidden, and a console's or collection's name over its game list. " +
            "Hide leaves the top row with its icons alone.",
    )
    SettingsKind.PAGE_TITLE -> SettingText(
        "A console's or collection's game list title",
        "Hide removes a console's or collection's game list title and its place in the list from the top row. Its " +
            "room stays empty, so nothing moves.",
    )
    SettingsKind.BUTTON_HINTS -> quiet(
        "Hints beside the main menu's tabs and along game lists",
        "Hide removes the hints along the bottom of the main menu and the game lists; their room stays empty, so " +
            "nothing moves, and the main menu's tabs stay. Settings and the in-game menu keep theirs. With touch alone " +
            "there is no hint bar at all.",
    )
    SettingsKind.HINT_SHOWN -> when (row.hint) {
        NxButton.Y -> quiet("Y's Netplay hint; hidden, Netplay leads a game's menu")
        else -> SettingText("")
    }
    SettingsKind.SWITCHER_LAYOUT -> quiet(
        "One game at a time full screen, or a list of recent games",
        "Full screen: one game at a time, its picture filling the screen; LEFT / RIGHT move between games. List: the " +
            "games as a List-style game list titled Recent; UP / DOWN move between games.",
    )
    // Controls.
    SettingsKind.PAD_VIBRATION -> quiet(
        "A short tick when you press the on-screen pad",
        "A short tick when you press the on-screen pad. A controller never makes the phone tick. It follows Android's " +
            "touch feedback setting: with that off, the pad stays silent.",
    )
    SettingsKind.GAME_RUMBLE -> quiet(
        "Strength of the game's own rumble; a change plays a pulse",
        "The game's own rumble, on the controller you play with when it has a motor, else on the phone. Changing the " +
            "level plays a short pulse at that strength. In a multiplayer game it sets every player's strength.",
    )
    SettingsKind.BUTTON_LAYOUT -> quiet("Move and resize the buttons, per console")
    SettingsKind.BUTTON_LAYOUT_CONSOLE -> SettingText(
        "Whose buttons you edit",
        "Each console keeps its own button layout, in portrait and in landscape. The editor shows the layout a game " +
            "would show on this screen.",
    )
    SettingsKind.BUTTON_LAYOUT_WII_PAD -> quiet("Each Wii controller has its own layout")
    SettingsKind.BUTTON_LAYOUT_N3DS_PAD -> quiet(
        "Regular 3DS or New 3DS buttons",
        "Regular 3DS and New 3DS buttons each have their own layout. New 3DS adds ZL, ZR and the C-stick; a game uses it " +
            "when its New 3DS Controls setting turns them on.",
    )
    SettingsKind.BUTTON_LAYOUT_SEGA_PAD -> quiet(
        "6-button or 3-button pad",
        "The 6-button and 3-button pads each have their own layout. A game gets the one its Controller Type setting " +
            "picks; on Auto, the one the game asks for.",
    )
    SettingsKind.BUTTON_LAYOUT_ORIENTATION -> quiet("Edit the buttons for this orientation")
    SettingsKind.BUTTON_LAYOUT_RESET -> SettingText("Resets this console's buttons", "Put the chosen console's buttons back where the skin puts them")
    SettingsKind.SHORTCUTS -> quiet(
        "Controller buttons and touch buttons for fast forward, rewind and reset",
        "Bind a controller button or combo to fast forward, rewind or reset, and give the on-screen pad up to two touch " +
            "buttons. Every console and game uses these unless its in-game Shortcuts page overrides them. If your MENU " +
            "button does nothing, set it in Controls → System buttons.",
    )
    SettingsKind.TURBO -> quiet(
        "Buttons that fire repeatedly while held, and how fast",
        "Hold Turbo fires the Hold Turbo Button repeatedly while held. A Toggle Turbo action makes its own button fire " +
            "repeatedly while held, until toggled again or the game closes. Turbo Period and Turbo Duty Cycle set how " +
            "fast. Every console and game uses these unless its Turbo page changes them: in the game's Controls, in " +
            "Emulator Settings or in Game Settings.",
    )
    SettingsKind.TURBO_VALUE -> quiet(row.turboKey?.let(TurboOptions::row)?.info.orEmpty())
    // While it waits for a press, its line says how to bind.
    SettingsKind.SHORTCUT_BIND -> SettingText(
        row.note.orEmpty(),
        "Press A, then the button to use. For a combo, hold MENU and press another button. B cancels, X sets it back " +
            "to None. A button another action had moves to this one. MENU alone and SELECT+START open the menu, and " +
            "SELECT and START stay the game's, so MENU alone, SELECT and START can't be bound.",
    )
    SettingsKind.SYSTEM_BUTTONS -> quiet(
        "Which buttons are SELECT, START and MENU on your controller",
        "Some controllers send no MENU, or another code for SELECT or START. Pick the button to use for each; it then " +
            "acts only as that, in the menu and in games. Each controller model keeps its own.",
    )
    // While it waits for a press, its line says how to cancel.
    SettingsKind.SYSTEM_BUTTON_BIND -> SettingText(
        row.note.orEmpty(),
        "Press A, then the button to use. B or Back cancel. A button another role had swaps with this one. Without a " +
            "MENU button, SELECT+START opens the menu.",
    )
    SettingsKind.SHORTCUT_TOUCH -> quiet(
        "What this on-screen touch button does; None hides it",
        "The action of a touch button on the on-screen pad. None, the default, leaves it off the pad. Hold actions work " +
            "while your finger stays on it, toggles flip on each tap. All four sit in the row under the pad skin's " +
            "screen (Adjust buttons in the in-game Controls moves them); over a full-screen game they show as see-through pills.",
    )
    // System's Launcher and Developer groups.
    SettingsKind.HOME_SCREEN -> quiet(
        "Make the app your Android home screen",
        "On, Android asks whether to make NX Redux your home app; Home then brings you back to the main menu's Home " +
            "tab. Off opens Android's home settings, so you can pick your old launcher again.",
    )
    SettingsKind.ANDROID_GAMES -> quiet("Pick the apps in the Android games console")
    // Library (the home, extras and game rows describe themselves: [settingsTouchRow]).
    SettingsKind.ALL_FILES -> SettingText(row.note.orEmpty(), "Lets cores and saves use your home folder's real path")   // a line only for the warning
    SettingsKind.MIC_ACCESS -> quiet("Lets DS and 3DS games hear the Mic toggle's live mic")
    SettingsKind.ADD_EXTRA -> SettingText("Scan another folder for games too, such as one on an SD card")   // under its name, as an action row reads
    // System's About group: what each read-only value is, and the two actions.
    SettingsKind.INFO -> SettingText("")   // System's About values read alone, compact (no description)
    SettingsKind.COPY_INFO -> quiet("Put the version, build and device on the clipboard, for a bug report")
    SettingsKind.CLEAR_DOWNLOAD_PLAY -> quiet("Delete the games kept from DS and 3DS Download Play; each downloads again the next time you join it")
    SettingsKind.CLEAR_LINK_ROMS -> quiet("Delete the game files kept from Cable Link over Wi-Fi sessions; they are sent again next time")
    SettingsKind.APP_UPDATE -> quiet("Check for a new version and install it")
    SettingsKind.CABLE_LINK_DELAY -> quiet(
        "Frames between a press and the game in Cable Link over Wi-Fi",
        "How many frames a button press waits in a Cable Link over Wi-Fi session, the same on both phones. Auto starts " +
            "at 2 and rises when the network stalls; a number holds it there, for trying a game at a fixed delay. It " +
            "applies from the next session.",
    )
    SettingsKind.GAME_BADGE -> quiet(
        "The word shown by this game's name",
        "The word shown by this game's name in the lists. Auto takes it from the file name: (Hack) or [h1] shows Hack, " +
            "(Translated) or [T+Eng] Translated, (Proto) Proto, (Beta) Beta, (Demo) or (Sample) Demo, (Homebrew) or (PD) " +
            "Homebrew, and a game with its MSU set beside it shows MSU-1 or MSU-MD. None shows no word; any other choice " +
            "shows that word whatever the file name says.",
    )
    SettingsKind.CABLE_LINK_DELAY_OVERLAY -> quiet("Show the current input delay in a Cable Link over Wi-Fi session")
    SettingsKind.DEBUG_LOG -> quiet(
        "Saves detailed logs to Logs in your home folder, for a bug report",
        "Saves the app's and the emulators' detailed logs to the Logs folder in your home folder, one file each time " +
            "the app or a game starts, so you can attach it to a bug report. Off, only errors reach Android's system " +
            "log and no file is written. It takes effect at once.",
    )
    SettingsKind.PLAYER_NAME -> quiet(
        "Your name in games that show one, up to 10 characters",
        "The name 3DS games show for you, in local multiplayer for one. Up to 10 characters; until you set one, your " +
            "device's name is used. Clear it to go back to the device's name. It applies from the next game you start; " +
            "a game that saved a name in its own save keeps that one.",
    )
    SettingsKind.KEYBOARD -> quiet(
        "NX: type with the pad or touch. Android: your phone's keyboard",
        "NX: a keyboard you can use with the pad or touch. Android: your phone's keyboard (password managers, swipe " +
            "typing). A field on the top screen always uses NX.",
    )
    SettingsKind.LICENSES_LINK -> quiet(row.secondary.orEmpty())   // the URL behind the icon; A opens it
    // Settings -> Kids Mode.
    SettingsKind.KIDS_ENABLE -> quiet(
        "Big tiles of allowed apps outside play times",
        "On, games open only in the play times; outside them your kid sees big tiles of the allowed apps, and the Apps tab, " +
            "Settings and the App Drawer need your PIN. The first time you turn it on, a short setup asks for a PIN, the " +
            "apps, the play times and two permissions. It needs NX Redux as the home app.",
    )
    SettingsKind.KIDS_PIN -> quiet("Choose a new 6-digit PIN")
    SettingsKind.KIDS_DAY -> quiet(
        "When games open on this day",
        "The hours games open on this day, in half-hour steps, or Locked to keep them closed all day. Ten minutes " +
            "before the end your kid is told to save.",
    )
    SettingsKind.KIDS_APPS -> quiet("The apps your kid can open while games are closed", "The apps your kid can open while games are closed. $KIDS_APPS_AVOID")
    SettingsKind.KIDS_GUARD -> SettingText(
        row.secondary.orEmpty(),
        "Without Usage access, NX Redux cannot send your kid back from an app that isn't allowed. Grant it here.",
    )
    SettingsKind.KIDS_ALARMS -> SettingText(
        row.secondary.orEmpty(),
        "Without Alarms & reminders, the warning and the lock can come a few minutes late. Allow it here.",
    )
    SettingsKind.KIDS_HOME -> SettingText(
        row.secondary.orEmpty(),
        "Without NX Redux as the home app, Home leaves it and the lock can't bring your kid back from other apps. Set it here.",
    )
    SettingsKind.KIDS_FORGOT -> SettingText(
        row.secondary.orEmpty(),
        "Kids Mode keeps a file named kids-mode.flag at this path. Delete it with a file manager or from a computer and " +
            "Kids Mode turns off the next time NX Redux opens. The play times and allowed apps stay.",
    )
    else -> SettingText("")
}

