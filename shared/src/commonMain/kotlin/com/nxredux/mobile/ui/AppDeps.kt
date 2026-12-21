package com.nxredux.mobile.ui

import com.nxredux.mobile.netplay.cablelink.LinkRomCache
import com.nxredux.mobile.shortcuts.PadModel
import com.nxredux.mobile.update.UpdateController
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.cheats.db.CheatDbController
import com.nxredux.mobile.sync.DeviceSyncController
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.LocalCalendar
import com.nxredux.mobile.gametime.systemLocalCalendar
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.library.ArcadeSets
import com.nxredux.mobile.library.NaomiSets
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.options.CoreOptionSource
import com.nxredux.mobile.options.NoCoreOptions
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.EmulatorRunner
import com.nxredux.mobile.scraper.AndroidArtStore
import com.nxredux.mobile.scraper.ArtworkController
import com.nxredux.mobile.scraper.ArtworkHost
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.gpudriver.GpuDriverStore
import com.nxredux.mobile.settings.SaveTransfer
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.FolderPicker
import com.nxredux.mobile.storage.AllFilesAccess
import com.nxredux.mobile.runner.MicAccess
import com.nxredux.mobile.storage.HomeLocator
import com.nxredux.mobile.storage.StorageUpgradePlatform
import com.nxredux.mobile.storage.LocalFiles
import com.nxredux.mobile.storage.EmulatorConfigStore
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.NoEmulatorConfigs
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemorySidecarStore
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.launcher.PhoneShortcuts
import com.nxredux.mobile.storage.SidecarStore
import com.nxredux.mobile.storage.UserDataStore
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.CoroutineContext

class AppDeps(
    val settings: AppSettings,
    val source: RomsSource,
    val runner: EmulatorRunner,
    val folderPicker: FolderPicker,
    val userData: UserDataStore = NoUserData,
    val cheatDb: CheatDbController? = null,
    /** The RetroAchievements tool (null on a platform without it). */
    val achievements: RaController? = null,
    val sidecarStore: SidecarStore = MemorySidecarStore(),
    /** The persisted library index (app-private on Android). */
    val indexStore: LibraryIndexStore = MemoryLibraryIndexStore(),
    /** Settings -> System's About rows: the version, build and device. */
    val appInfo: AppInfo = AppInfo("0.0.0"),
    /** About's GPU name, asked once when the page first shows (off the main thread on the platform's side); null: unknown. */
    val deviceGpu: suspend () -> String? = { null },
    /** Puts plain text on the clipboard (About's Copy device info); a no-op on a platform without one. */
    val copyText: (String) -> Unit = {},
    /** Opens a web page in the browser (System's Full list of licenses); a no-op on a platform without one. */
    val openUrl: (String) -> Unit = {},
    /** Records started games; process-lifetime on a platform whose menu can die while a game loads. Null = on the state's scope. */
    val recents: RecentsRecorder? = null,
    /** FBNeo's set table (titles, parents, BIOS); read on first use. Empty on a platform or build without it. */
    val arcadeSets: () -> ArcadeSets = { ArcadeSets.EMPTY },
    /** flycast's NAOMI/Atomiswave set table (titles, BIOS); read on first use. Empty on a platform or build without it. */
    val naomiSets: () -> NaomiSets = { NaomiSets.EMPTY },
    /** The bundled core option tables (Emulator Settings). */
    val coreOptions: CoreOptionSource = NoCoreOptions,
    /** Console and game `.cfg` files for Emulator / Game Settings. */
    val emulatorConfigs: EmulatorConfigStore = NoEmulatorConfigs,
    /** Extra defaults per core id the platform adds (melonDS DS's renderer by GLES version). */
    val coreDefaults: (String) -> Map<String, String> = { emptyMap() },
    /** Tools -> Game Tracker's data (null on a platform without the tracker: no Tools row). */
    val gameTime: GameTimeData? = null,
    /** Moves a game's saves, states and options to a new file name (a disc set's playlist, [PlaylistMigrator]); null: none to move. */
    val gameDataRenamer: com.nxredux.mobile.library.GameDataRenamer? = null,
    /** The top screen's details page reads a game's file and BIOS facts here (null on a platform without them). */
    val topFacts: TopFactsPlatform? = null,
    /** The wall clock (epoch ms) that stamps a successful scan for Settings -> Library's "Last scan"; null records none. */
    val now: (() -> Long)? = null,
    /**
     * Tools -> Artwork: builds (or, on Android, re-hosts the process's) controller with this AppState as its host, so every
     * index write stays here. Null on a platform without it: no Tools row.
     */
    val artwork: ((ArtworkHost) -> ArtworkController)? = null,
    /** Settings -> System's Launcher group, Library's Android games and Android apps in Tools. Null on a platform without them: none of those. */
    val launcher: AppLauncher? = null,
    /** Game shortcuts on the phone's own launcher; null on a platform without one: no Add home screen icon. */
    val phoneShortcuts: PhoneShortcuts? = null,
    /** App-private text files (the artwork job and its written-art log). */
    val privateFiles: PrivateFiles = MemoryPrivateFiles(),
    /** Where CPU-bound UI work runs off the main thread (the collection counts, Emulator Settings' pages); tests pass their own. */
    val compute: CoroutineContext = Dispatchers.Default,
    /** The local calendar Home's stats month follows (the device's zone); tests pass a fixed one. */
    val calendar: LocalCalendar = systemLocalCalendar(),
    /** The Android games console's fetched screenshots (app-private); null: none (a platform without it, or not wired yet). */
    val androidArtStore: AndroidArtStore? = null,
    /** Controls → Game rumble changed: one short pulse at the new level's floor (none for Off); a no-op without a vibrator. */
    val rumblePreview: (GameRumble) -> Unit = {},
    /** Wi-Fi netplay's platform side (sockets, discovery, save staging); null: no netplay (tests, other platforms). */
    val netplay: com.nxredux.mobile.netplay.NetplayPlatform? = null,
    /** The menu window's screen class now (Emulator Settings' DS and 3DS layout rows); null: unknown. */
    val screenClass: () -> com.nxredux.mobile.layout.ScreenClass? = { null },
    /** The menu window's size in px now, width to height (Emulator Settings' DS 3D scales); null: unknown. */
    val windowPx: () -> Pair<Int, Int>? = { null },
    /** The ".bin" names in Bios/PS2/ (Emulator Settings' PS2 BIOS row); blocking, called off the main thread. */
    val ps2BiosFiles: () -> List<String> = { emptyList() },
    /** DS Download Play (our own client, no files of the player's): its row, and its console in a library without DS games. */
    val ndsDownloadPlay: Boolean = false,
    /** 3DS Download Play (our own client, no files of the player's): its row, and its console in a library without 3DS games. */
    val n3dsDownloadPlay: Boolean = false,
    /**
     * The device turns its screen for an app that asks (Android's auto-rotate on). Off, Button layout offers only the
     * window's current orientation: a display that keeps its rotation leaves the other one's editor with nothing drawn.
     */
    val screenRotates: () -> Boolean = { true },
    /** Opens the skin's button layout editor (Android: its own activity); it saves to the settings and ends with [AppState.onSkinLayoutEdited]. Null: no editor. */
    val skinEditor: SkinEditorLauncher? = null,
    /** Settings → Library → Saves: Export and Import (null: rows do nothing). */
    val saveTransfer: SaveTransfer? = null,
    /** Settings → Library → Import BIOS (null: no row). */
    val biosIntake: com.nxredux.mobile.bios.BiosIntake? = null,
    /** Apps → Device Sync (null: a platform without it, so no Tools row). */
    val deviceSync: DeviceSyncController? = null,
    /** Android widgets for the Widgets page; null: a platform without them, so no page whatever Layouts says. */
    val widgets: WidgetHost? = null,
    /** All files access (a sideloaded Android 11+ build); null: none (SAF only, no setup step, no Settings row). */
    val allFilesAccess: AllFilesAccess? = null,
    /** Microphone access for DS / 3DS games' Mic toggle (Settings → Library row); null: none, or no mic to use. */
    val micAccess: MicAccess? = null,
    /** ROMs received over a Cable Link session (the Clear link ROM cache row on mGBA's Emulator Settings page); null: none on this platform. */
    val linkRomCache: LinkRomCache? = null,
    /** The games kept by DS and 3DS Download Play: Library's Clear Download Play data. */
    val downloadPlayData: com.nxredux.mobile.runner.DownloadPlayData? = null,
    /** Local folders for the list-style picker and the SAF → file conversion; null: Android's pickers only. */
    val localFiles: LocalFiles? = null,
    /** The folder the home pick makes on a chosen storage, or takes when it is there: a dev build keeps its own, apart from the release app's. */
    val homeFolderName: String = "NXRedux",
    /**
     * The first [max] bytes of the ROM entry a launch would unpack from the zip/7z archive [name] at [ref] (picked by
     * [romExtensions], as the runner's unpack picks it), read without unpacking it; null when unreadable or none.
     */
    val archiveHead: suspend (ref: ContentRef, name: String, romExtensions: Set<String>, max: Int) -> ByteArray? = { _, _, _, _ -> null },
    /** A CD CHD's sectors for the scan's disc probe (libchdr on Android); null places only GD and DVD CHDs by their metadata. */
    val chdSectors: com.nxredux.mobile.library.disc.ChdSectors? = null,
    /** The notification permission (Android 13+), asked with All files access on setup's Permissions page. */
    val notificationAccess: com.nxredux.mobile.storage.NotificationAccess? = null,
    /**
     * A built-in second screen is there now (a dual-screen handheld's, not an attached one): onboarding asks which screen
     * is the bottom one. The platform shows the step's second button on it ([AppState.onboardingBottomScreenOnSecond]).
     */
    val builtInSecondScreen: () -> Boolean = { false },
    /** The physical pads connected now, by model (gamepads and joysticks, not virtual ones): the SELECT / START / MENU page's. */
    val connectedPads: () -> List<PadModel> = { emptyList() },
    /** Where the home is now (the full-access folder, else the app's Android/media one); null: the saved [AppSettings.treeRef] (tests). */
    val homes: HomeLocator? = null,
    /** The one-time storage upgrade for installs from v0.3.0 and earlier (remove after v1.0); null: none (tests, other platforms). */
    val storageUpgrade: StorageUpgradePlatform? = null,
    /** The in-app updater (Android's, process-wide): the main menu's Update available popup and About's update row; null: neither. */
    val updater: UpdateController? = null,
    /** The switcher return kept on disk (the game runs in another process, which may outlive this one); null: memory only. */
    val switcherReturns: com.nxredux.mobile.runner.SwitcherReturnMark? = null,
    /** The platform draws the NX keyboard ([AppState.textEntry]); off: every prompt types through the platform's own. */
    val ownKeyboard: Boolean = false,
    /** The device's own name (Android's About phone → Device name), the Player name until one is set; null: unknown. */
    val deviceName: () -> String? = { null },
    /** The clipboard's plain text for the keyboard's Paste; null when it holds none. */
    val pasteText: () -> String? = { null },
    /** The open prompt is drawn on the second display, where Android's keyboard does not open: NX's always types there. */
    val promptOnSecondDisplay: () -> Boolean = { false },
    /** A diagnostic line (Android: NxLog, so only with Settings → System → Debug log on). */
    val log: (String) -> Unit = {},
    /** Settings → Emulation → GPU driver and the consoles' GPU driver rows; null: a platform without custom drivers (no row). */
    val gpuDrivers: GpuDriverStore? = null,
)

/**
 * Appearance → Button layout → Portrait or Landscape: edit [consoleId]'s pad skin buttons in that orientation, on this
 * screen. [wiiPad]: the Wii controller whose layout is edited (null for every other console). [n3dsNew]: the 3DS's New
 * 3DS controls layout (ZL / ZR, the C-stick), else the regular 3DS's. [segaThree]: the Sega pad's 3-button layout, else
 * the 6-button one.
 */
data class SkinEditRequest(val consoleId: String, val landscape: Boolean, val wiiPad: WiiPad?, val n3dsNew: Boolean = false, val segaThree: Boolean = false)

/** Opens the button layout editor for a [SkinEditRequest], [title] naming it there. */
interface SkinEditorLauncher { fun open(request: SkinEditRequest, title: String) }
