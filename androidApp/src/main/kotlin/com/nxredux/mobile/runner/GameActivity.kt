package com.nxredux.mobile.runner

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.foundation.layout.displayCutout
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.ui.layout.layout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.AppProcess
import com.nxredux.mobile.BuildConfig
import com.nxredux.mobile.R
import com.nxredux.mobile.gametime.GameTimeRecorder
import com.nxredux.mobile.gametime.GameTimeService
import com.nxredux.mobile.gametime.GameTimeStore
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.gpudriver.GpuDriverChoice
import com.nxredux.mobile.gpudriver.GpuDriverCrash
import com.nxredux.mobile.gpudriver.GpuDriverMarkerGuard
import com.nxredux.mobile.launcher.bringHomeTaskToFront
import com.nxredux.mobile.layout.DsKind
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.netplay.NetplayLinkKind
import com.nxredux.mobile.netplay.NetplayLinkOptions
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.options.AudioOptions
import com.nxredux.mobile.options.BottomScreenOptions
import com.nxredux.mobile.options.ConfigFile
import com.nxredux.mobile.options.ConfigSource
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.FrameSkipOptions
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.FrontendSettings
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsScreen
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.PadOptions
import com.nxredux.mobile.options.PspOptions
import com.nxredux.mobile.options.ScreenScaling
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.SpeedOptions
import com.nxredux.mobile.options.SpeedSettings
import com.nxredux.mobile.options.VulkanFallback
import com.nxredux.mobile.options.WiiOptions
import com.nxredux.mobile.options.WiiuOptions
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.Prefs
import com.nxredux.mobile.settings.ProviderPreferences
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.storage.AndroidRefs
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.test.NxTestResults
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.components.NxToast
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.nxredux.mobile.ui.ingame.MenuEffect
import com.nxredux.mobile.ui.ingame.SlotUi
import com.nxredux.mobile.ui.ingame.TouchShortcut
import com.nxredux.mobile.ui.pad.InputRouter
import com.nxredux.mobile.ui.pad.PadMic
import com.nxredux.mobile.ui.pad.PadMotion
import com.nxredux.mobile.ui.pad.PadProfile
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.ScaleMode
import com.swordfish.libretrodroid.ScreenRegion
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** The process-wide log tag of the game screen and its controllers. */
internal const val TAG_LOG = "NXAPP"

internal class GameActivity : ComponentActivity(), PadLayoutHost, FrontendHost,
    Res3dHost, ShortcutsMicHost, GameNetplayHost, WiiDolphinHost,
    SaveSessionHost, GameCheatsHost, GameNoticesHost, GameDialogsHost, GameAchievementsHost, SkinEditHost, GameKidsHost, N3dsCoreSyncHost, LocalWirelessHost, SwitcherExitHost {

    companion object {
        /** How long a quit waits for Save on quit's current value from the menu's process before using its own copy. */
        private const val QUIT_SETTINGS_REFRESH_MS = 300L
        /** How long a chosen Save & Quit may take before the frozen menu says it is saving: a quick one shows nothing. */
        private const val QUIT_SAVING_NOTICE_MS = 300L
        /** How long the focus may be gone before the game leaves its local wireless room. */
        private const val ROOM_LEAVE_MS = 1_000L
        /** Process-wide: false only until this process's first game screen; a process killed in the background starts over. */
        private var screenShownInProcess = false
        /** The frontend rows a pad skin leaves out ([menuLocked]): it places the screens itself (Scaling & Overlay stay shown unavailable). */
        private val SKIN_HIDDEN_OPTIONS = setOf(
            com.nxredux.mobile.options.FrontendOptions.OFFSET_X, com.nxredux.mobile.options.FrontendOptions.OFFSET_Y,
            com.nxredux.mobile.options.FrontendOptions.PAD_LANDSCAPE_OPACITY,
            NdsOptions.LAYOUT_PORTRAIT, NdsOptions.LAYOUT_LANDSCAPE, NdsOptions.PIP_CORNER, NdsOptions.PIP_SIZE, NdsOptions.PIP_OPACITY,
        )
        const val EXTRA_CORE_FILE = "core_file"
        const val EXTRA_CORE_ID = "core_id"
        const val EXTRA_TAG = "tag"
        const val EXTRA_LEAVE_DISPLAY = "leave_display"   // Int: an app the player opened on this display stays there
        const val EXTRA_TITLE = "title"
        const val EXTRA_FILE_NAME = "file_name"      // ROM file name; keys save data
        const val EXTRA_CONTENT_URI = "content_uri"
        const val EXTRA_FOLDER_URI = "folder_uri"    // the folder holding the content (RetroAchievements hashes a sheet's files); "" = unknown
        const val EXTRA_LOAD_MODE = "load_mode"      // "FILE_DESCRIPTOR" | "REAL_PATH"
        const val EXTRA_OPTIONS = "options"          // array of "key=value"
        const val EXTRA_PAD_HIDDEN = "pad_hidden"    // Touch Controls is Hide for the game: no pad from the first layout on
        const val EXTRA_RESUME_SLOT = "resume_slot"  // Int save slot to load after start (0..7, 9 = auto); absent = fresh
        const val EXTRA_COMPANION_NAMES = "companion_names"  // String[]: files a disc sheet loads, as the sheet spells them, or an arcade set's parent/BIOS sets beside it (<set>.zip|7z, lowercase)
        const val EXTRA_COMPANION_URIS = "companion_uris"    // String[]: their content URIs, same order
        const val EXTRA_DISCS = "discs"                      // String[]: a loose multi-disc set's discs in order, the content first (DiscSets)
        const val EXTRA_SYSTEM_SETS = "system_sets"          // String[]: arcade BIOS sets not beside the game, looked for in the system dir
        const val EXTRA_LAUNCH_ID = "launch_id"      // Long: the launcher's launch record (LaunchRecords), marked started once the game runs
        const val EXTRA_GAME_PATH = "game_path"      // the library path (GamePath): game time's identity; absent = not recorded
        const val EXTRA_ART_PATH = "art_path"        // the game's box art (GameSession.artPath): the game panel's header; absent = the console logo
        private const val OPENING_HOLD_MS = 2_000L   // the menu stays on screen at most this long for a resume's picture ([OpeningHold])
        private const val FINISH_WHEN_HIDDEN_MS = 1_500L   // a quit still on screen this long after asking for the menu finishes anyway
        const val EXTRA_OWN_TASK = "own_task"        // Boolean: launcher mode, the game runs in its own task
        const val EXTRA_NO_OPEN_ANIMATION = "no_open_animation"   // Boolean: opens as a cut (opensWithNoAnimation)
        const val EXTRA_FORCE_GLES = "force_gles"    // Boolean: the relaunch after Vulkan could not start (VulkanFallback)
        const val EXTRA_FORCE_SYSTEM_DRIVER = "force_system_driver"   // Boolean: the relaunch after a custom driver could not start
        /** The failure dialog's title unless a caller names another. */
        internal const val START_FAILED = "Could not start the game"
        /** [onCoreHung]: between the hung game's finish and the process kill. */
        private const val HUNG_FINISH_GRACE_MS = 500L
        /** [endProcess]: at most this long for the netplay engine's shutdown before the process goes anyway. */
        private const val PROCESS_END_WAIT_S = 5L
        /** How long the process waits for its last log lines to reach the Debug log file before it ends. */
        private const val LOG_DRAIN_MS = 1_000L
        /** A quit's save of a large state (Wii, PS2) on a slow phone; past it the process ends without it. */
        private const val QUIT_WRITE_WAIT_MS = 60_000L

        /** Test-hook builds only (BuildConfig.TEST_HOOKS): the latest game screen, for the adb GAME_STOP hook ([debugQuit]). Main thread. */
        private var debugGame: java.lang.ref.WeakReference<GameActivity>? = null

        private inline fun withDebugGame(block: (GameActivity) -> Unit): Boolean {
            if (!BuildConfig.TEST_HOOKS) return false
            val game = debugGame?.get()?.takeIf { !it.isFinishing } ?: return false
            block(game)
            return true
        }

        /** Test-hook builds only (BuildConfig.TEST_HOOKS): adb GAME_STOP, GAME_FF, GAME_DISC, GAME_RESET, GAME_PATCH, GAME_SAVE_OPTIONS, GAME_SLOT. Main thread. */
        internal fun debugQuit(): Boolean = withDebugGame { it.quitWithAutoState(chosen = true) }
        internal fun debugFastForward(on: Boolean): Boolean = withDebugGame { it.menu.handle(MenuEffect.SetSpeed(ff = on, rewind = if (on) false else null)) }
        internal fun debugDisc(index: Int): Boolean = withDebugGame { it.menu.handle(MenuEffect.ChangeDisc(index, toast = true)) }
        internal fun debugReset(): Boolean = withDebugGame { it.menu.handle(MenuEffect.ResetGame) }
        internal fun debugPatch(name: String, on: Boolean): Boolean = withDebugGame { it.menu.handle(MenuEffect.SetPatch(name, on)) }
        internal fun debugSaveOptions(game: Boolean): Boolean = withDebugGame { it.menu.handle(if (game) MenuEffect.SaveForGame else MenuEffect.SaveForConsole) }
        internal fun debugSlot(slot: Int, save: Boolean): Boolean = withDebugGame { it.menu.handle(if (save) MenuEffect.SaveSlot(slot) else MenuEffect.LoadSlot(slot)) }

        // The runner's native session is process-wide: one game screen owns it at a time (main thread only). A screen
        // created while another is alive (a second launcher stacked over a stopped game) makes that one quit and waits for
        // its teardown, native destroy included, before it starts its own emulator.
        private val sessions = SessionHandoff()

        /** Game screens created in this process and not yet destroyed (main thread): the last one's teardown ends a game process. */
        private var screens = 0
        /** The last screen's teardown is ending this process ([endProcess]): an END_GAME then has nothing left to do. */
        @Volatile internal var ending = false
        /** The latest game screen, for [endForHandoff]. Main thread. */
        private var latest: java.lang.ref.WeakReference<GameActivity>? = null

        /**
         * [EndGameReceiver]: the menu starts another game, so this process's game quits as a handoff does (battery save,
         * auto state, then finish; its teardown ends the process). True while a screen is alive here (one already
         * closing included); false: none, nothing will end the process. [moveResume]: its next resume is from here, also
         * after a manual save. Main thread.
         */
        internal fun endForHandoff(moveResume: Boolean): Boolean {
            if (screens == 0) return false
            latest?.get()?.takeIf { !it.isFinishing }?.onSessionHandedOff(moveResume)
            return true
        }

        /** Kids Mode lock: as [endForHandoff], but the auto state is not written (the battery save still is). */
        internal fun endForKidsLock(): Boolean {
            if (screens == 0) return false
            latest?.get()?.takeIf { !it.isFinishing }?.onKidsLock()
            return true
        }
    }

    private var sessionClaim: SessionHandoff.Claim? = null
    private val liveGameStore by lazy { LiveGameStore.of(this) }

    override var retroView: GLRetroView? = null
        private set
    internal val input = GameInputRouter(this)
    internal val padLayout = PadLayoutController(this, input)
    internal val renderer = FrontendRenderer(this, input, padLayout)
    internal val dual = DualScreenController(this, input, padLayout, renderer)
    internal val menu = InGameMenuController(this, input, padLayout, renderer, dual)
    internal val shortcuts = ShortcutsMicController(this, padLayout, renderer, menu, dual)
    override var inputManager: InputManager? = null
        private set

    /** The pad table for this game (Sega pad type resolved at launch and on a Controller Type change; [PadMap.IDENTITY] for DC). */
    internal var padMap: PadMap = PadMap.IDENTITY
        private set
    internal var buttonMap: ButtonMap = ButtonMap.DEFAULT
    /** The resolved Sega pad (Sega pad tags only; null = unknown or another console). */
    private var segaPad: SegaPad? = null
    /** The cart header's pad type read at launch (null = none read), kept so Auto can be resolved again mid-game. */
    private var segaHeader: SegaPad? = null
    /** The 3DS game's title read from its file at launch (null = not read: compressed, homebrew, unreadable). */
    private var n3dsTitle: N3dsTitle? = null
    /** The 3DS pad draws the New 3DS controls (ZL, ZR, the C-stick): New 3DS Controls resolved ([N3dsNewControls]). */
    private var n3dsNew = false
    override val wiiPad: WiiPad? get() = wii.pad
    /** Ends the game if its core hangs inside a frame ([onCoreHung]); from the view's creation to the end of onDestroy. */
    private var coreWatchdog: CoreWatchdog? = null
    override val isWii: Boolean get() = WiiOptions.appliesTo(gameTag) && !wii.gameCube
    override val isDolphin: Boolean get() = gameCoreId == WiiDolphinController.DOLPHIN_ID
    /** The custom GPU driver this launch loads ([GpuDriverChoice]); null: the system driver (or not on Vulkan). */
    @Volatile private var launchedDriver: GpuDriver? = null
    /** This launch's custom-driver crash marker ([GpuDriverCrash]): written by the launch, cleared by this screen. */
    private val driverMarker = GpuDriverMarkerGuard { settings.gpuDriverMarker = it }
    /** Clears the marker once the game has presented frames for [GpuDriverCrash.CLEAR_AFTER_MS]. */
    private var driverMarkerClear: Job? = null
    private var presentedFrame = false   // the first frame is up (clearDriverMarkerLater has run): main thread
    /**
     * This screen is being recreated to start the game again on OpenGL ES ([relaunchOnGles]): it writes no auto state
     * and shows no failure dialog.
     */
    private var relaunching = false
    /**
     * The core options this launch's Graphics API forced (SwanStation's renderer on Vulkan), and a netplay link session's
     * (NetplayLinkOptions, still set once the game is local): locked for the session, so hidden from Core Options, never
     * applied by a restore, and saved with their stored value ([CoreConfig.valuesToSave]).
     */
    @Volatile internal var graphicsForcedOptions: Set<String> = emptySet()
        private set

    internal fun onInputDevicesChanged() {
        relayoutPad()
        onPlayersChanged()
    }

    internal fun onPlayersChanged() {
        if (menuOpen) menu.menuModel?.let(menu::publishPlayers)
        dual.refreshDualPanel()
    }

    private val menuOpenState = mutableStateOf(false)   // read by the notifications overlay (hides the speed indicator)
    override var menuOpen: Boolean
        get() = menuOpenState.value
        set(value) { menuOpenState.value = value }
    /**
     * Settings → System → Pause when unfocused: another app took the top focus while this window stays visible (split
     * screen, a freeform window, an app on another display), so the game holds, as under the menu, until it is back.
     */
    override var focusPaused = false
        private set
    private val saves = SaveSession(this, renderer, menu, dual)
    internal val switcher = SwitcherExit(this, saves, renderer, padLayout)
    /** The phone's motion sensors, which a Wii, 3DS or Wii U game's controller feeds from. */
    private val motion = PhoneMotion(this)
    private val wii = WiiDolphinController(this, input, saves, motion)
    private val wiiuMotion = WiiuMotionController(this, motion)
    private val launchPipeline = LaunchPipeline(LaunchState())
    internal val wireless = LocalWirelessController(this, launchPipeline, dual, shortcuts)
    internal val slotsUi: androidx.compose.runtime.State<List<SlotUi>> get() = saves.slotsUi
    override var lastSlotCache: Int?
        get() = saves.lastSlotCache
        set(value) { saves.lastSlotCache = value }
    override val saveStates: SaveStates? get() = saves.saveStates
    /** Saves, states, their pictures and markers, configs: [DataRoot.settled] once per session. */
    private lateinit var dataRoot: File
    override lateinit var overlayRoots: Overlays.Roots
        private set
    override lateinit var shaderRoots: Shaders.Roots
        private set
    private lateinit var paths: NxPaths
    internal var configStore: CoreConfigStore? = null
        private set
    internal var configSource = ConfigSource.NONE
    override var lockedOptions: Set<String> = emptySet()
    internal var restartOnlyOptions: Set<String> = emptySet()   // hidden from Core Options; applied only at game start
        private set
    internal var forcedOptions: Set<String> = emptySet()   // the descriptor's lockedOptions: defaults a .cfg cannot change
        private set
    internal var hiddenValues: Map<String, Set<String>> = emptyMap()   // the descriptor's values never offered nor read from a .cfg
        private set
    internal var descriptorDefaults: Map<String, String> = emptyMap()
        private set
    internal var storedValues: Map<String, String> = emptyMap()   // the config's resolved values (launch, or the last restore)
    var launchCoreValues: Map<String, String> = emptyMap()
        set(value) { field = value; appliedCoreValues = emptyMap() }
    private var appliedCoreValues: Map<String, String> = emptyMap()   // set mid-game ([applyOptions]), over the launch's
    override val cheatsSupported: Boolean get() = cheats.cheatsSupported
    @Volatile override var gameReady = false   // set on the first rendered frame; SRAM is only valid after load
        private set
    // This launch's record: marked started on the first frame (the game is recent), dropped on a refusal or finish.
    private val launchRecords by lazy { LaunchRecords.of(this) }
    private val launchId by lazy { intent.getLongExtra(EXTRA_LAUNCH_ID, LaunchRecords.NONE) }
    private var failShown = false   // the could-not-start dialog is up (it only leaves by finishing)
    override var quitting = false   // set by quitWithAutoState: quit is single-shot, the menu freezes, onStop skips its auto state
    private var finishWhenHidden = false   // a quit in launcher mode waits for the menu to cover it ([finish])
        private set
    internal val resumePending: Boolean get() = saves.resumePending
    /** Game time for this activity's game (null until the first frame, or when the launch had no library path). */
    private var gameTime: GameTimeRecorder? = null
    private var gameTimeTicker: Job? = null

    // Settings → System → Screen care: both screens' layers (this window's, the second display's while it is up).
    private var mainCare: CareLayer? = null
    internal val care = ScreenCare(SystemClock::uptimeMillis, { listOfNotNull(mainCare, dual.presentation?.careLayer) }, { syncKeepScreenOn() })
    private var careTicker: Job? = null

    override var gameTag = "UNKNOWN"
        private set
    override var gameCoreId = ""
        private set
    /** Debug builds: when this screen was created; game.json's autoState names only a slot 9 written since. */
    private var debugStartedAt = 0L
    /** Players this game's core gives ([CoreRegistry.playersFor]); 1 until launch. */
    override var playerCount = 1
        private set
    override var frontendValues: Map<String, String> = FrontendOptions.defaults()   // every frontend key, as in effect now
        private set
    /** The core can rewind ([com.nxredux.mobile.runner.CoreDescriptor.rewind]); false until the launch resolves the core. */
    override var canRewind = false
        private set
    /** The core saves states ([com.nxredux.mobile.runner.CoreDescriptor.saveStates]); set when the launch resolves the core. */
    override var canSaveStates = true
        private set
    /**
     * Fast forward and rewind on the view; the shortcuts drive it ([onShortcut]), the speed rows configure it ([applyFrontend]).
     * Off for a netplay session ([SpeedController.setSession]): a link session's end turns it back on ([becomeLocal]), a
     * lockstep session's does not, so a game played on alone after lockstep keeps it off, as it keeps save states off.
     */
    override val speed by lazy {
        // The panels' Fast forward / Rewind tiles follow whatever changed them (a shortcut, a tile, the buffer running out).
        // So do the touch shortcut buttons' toggled look and their Rewind rows.
        SpeedController(lifecycleScope, lifecycle, onTiles = { dual.refreshDualPanel(); shortcuts.refreshTouchShortcuts() }) { retroView }
    }
    // Settings → Controls → Game rumble, read once per game: each port's rumble on its own pad; port 0 falls back to the phone.
    private val gameRumble by lazy { settings.gameRumble }
    private val intentTitle: String? get() = intent.getStringExtra(EXTRA_TITLE)
    private val intentTag: String? get() = intent.getStringExtra(EXTRA_TAG)
    // One instance per game: the game process's prefs refresh in place (Prefs.refreshGame), so reads stay current.
    override val settings by lazy { AndroidAppSettings(this) }
    /** Each port's rumble (index = port); empty until the launch ([LaunchPipeline]) builds it, so every use must tolerate empty. */
    override var rumbles: Array<RumbleMotor> = emptyArray()
        private set

    // ---- Nintendo DS screens (NdsLayout regions) ----
    override var ndsRenderMode: String? = null              // melonds_render_mode this game started with (the notice's)
        private set
    override var ndsFellBack = false                        // OpenGL was asked for, the core draws in software ([NdsRenderer.showFallbackNotice])
        private set
    override val secondPictureDisplay: Pair<Int, Int>? get() = dual.secondPictureDisplay()

    private val res3d = Res3dController(this, renderer)
    override val ndsView: NdsView?
        get() = if (DualScreenConsole.appliesTo(gameTag)) NdsView(isLandscape(), renderer.ndsControllerMode()) else null
    internal val nds3dDisplayMax: Int? get() = res3d.displayMax
    internal val configWrites = Mutex()           // hotkey saves land in press order
    override val isNds: Boolean get() = NdsOptions.appliesTo(gameTag)

    // ---- Nintendo 3DS controls (N3dsHotkeys): the core draws both screens and its own touch cursor ----
    override val isN3ds: Boolean get() = N3dsOptions.appliesTo(gameTag)

    internal val isDc: Boolean get() = DcInput.appliesTo(gameTag)
    internal val isN64: Boolean get() = N64Input.appliesTo(gameTag)

    /** [padProfile]'s value, built once per game (and again when the resolved Sega pad changes it); null = not built yet. */
    private var padProfileCache: PadProfile? = null
    /** Bumped whenever [padProfileCache] is dropped, so Compose readers of [padProfile] (the menu's hint glyphs) redraw. */
    internal val padProfileRevision = mutableIntStateOf(0)
    override fun dropPadProfile() { padProfileCache = null; padProfileRevision.intValue++; input.gcClearTriggers() }
    /** The on-screen pad's profile for this game's system (its kind, face letters, hidden buttons); the intent's tag, for onCreate's layout. */
    override fun padProfile(): PadProfile =
        padProfileCache ?: PadProfile.forTag(layoutTag(), segaPad, n3dsNew, wiiPad, gameCube = wii.gameCube).also { padProfileCache = it }

    internal val cheats = GameCheats(this, dual, wii)

    // ---- netplay (see the "netplay" block) ----
    override val gameNetplay = GameNetplay(this)
    override val netplay: NetplaySession? get() = gameNetplay.session
    internal val netplayEnded: Boolean get() = gameNetplay.ended
    internal val netplayQuitOnly: Boolean get() = gameNetplay.quitOnly
    override fun showMenu() { if (!menuOpen) menu.toggleMenu() }
    override fun sessionChanged() = dual.refreshDualPanel()
    override val netplayNow: NetplaySession? get() = gameNetplay.now
    internal val sessionLocked: Boolean get() = netplayNow != null || wireless.dsWireless

    // ---- RetroAchievements (see the "achievements" block) ----
    internal val ra = GameAchievements(this, saves, dual)
    internal val achievements: AchievementsBridge? get() = ra.achievements
    private val notices = GameNotices(this, input, padLayout, renderer, dual, menu, gameNetplay)
    override val notifications: NotificationQueue get() = notices.notifications
    override val notificationsView: ComposeView? get() = notices.notificationsView
    override fun publishNotifications() = notices.publishNotifications()
    /** The notices the open menu shows over itself ([GameNotices.overMenu]). */
    val noticesOverMenu: List<NxToast> get() = notices.overMenu
    override fun toast(msg: String): android.widget.Toast? = notices.toast(msg)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inputManager = getSystemService(Context.INPUT_SERVICE) as InputManager
        padLayout.warmSkinPack()   // first: the pack is read while the window below is built
        screens++
        latest = java.lang.ref.WeakReference(this)
        if (BuildConfig.TEST_HOOKS) { debugGame = java.lang.ref.WeakReference(this); debugStartedAt = System.currentTimeMillis() }
        // Test-hook builds only: a GAME test hook's game runs on a locked test device (NxTestResults.markShowWhenLocked).
        if (BuildConfig.TEST_HOOKS && com.nxredux.mobile.test.NxTestResults.takeShowWhenLocked(this)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) { setShowWhenLocked(true); setTurnScreenOn(true) }
            testAwake = true
        }
        // The game fades in over the menu instead of the default slide-from-right, the menu holding still under it:
        // the bottom pad is identical and in the same position in both screens, so only the top (game) area changes
        // (LibretroRunner gives the same with the start: the :game process starts too late for this alone). Back to
        // the menu the game fades to black over 150 ms (launch_return_out, see [finish]). A resume from the Game Switcher
        // opens with neither ([opensWithNoAnimation]).
        // Only while the game shares the menu's task (launcher mode off); in launcher mode it has its own task, where
        // Android ignores these overrides, and opens with no animation at all (LibretroRunner's gameLaunchFlags).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val still = intent.getBooleanExtra(EXTRA_NO_OPEN_ANIMATION, false)
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, if (still) 0 else R.anim.game_open_in, if (still) 0 else R.anim.game_open_out)
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, R.anim.launch_return_out)
        }
        // The game's own Recents entry (launcher mode) carries its title; sharing the menu's task, the entry stays the app's.
        if (isTaskRoot) {
            val recentsLabel = intentTitle ?: "Game"
            if (Build.VERSION.SDK_INT >= 33) setTaskDescription(ActivityManager.TaskDescription.Builder().setLabel(recentsLabel).build())
            else @Suppress("DEPRECATION") setTaskDescription(ActivityManager.TaskDescription(recentsLabel))
        }
        setContentView(R.layout.activity_game)
        mainCare = CareLayer(findViewById(R.id.root))
        care.enabled = settings.screenCare
        opaqueAfterFirstFrame()
        dual.readPlayTotal()   // before this launch's own slices land: the header's total stays as it was
        volumeControlStream = AudioManager.STREAM_MUSIC   // volume keys set the game's (media) volume, even between sounds
        syncKeepScreenOn()
        window.goImmersive()
        // Portrait: start the game below a top camera cutout. Returned unconsumed so children still get it.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { _, insets ->
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val top = cutout.top
            if (top != padLayout.cutoutTop) {
                padLayout.cutoutTop = top
                padLayout.applyGameTopMargin(resources.configuration.orientation)
            }
            insets
        }
        inputManager?.registerInputDeviceListener(input.inputDeviceListener, Handler(Looper.getMainLooper()))
        menu.menuRouter = InputRouter(lifecycleScope, menu::onMenuPress)
        kids.registerWarning()
        lifecycleScope.launch { dual.secondScreens.current.collect { dual.syncDual(); menu.menuModel?.let(menu::publishSecondScreen) } }
        // The game's window resized (a rotation, a fold): the picture screen may be the other display now.
        findViewById<View>(R.id.root).addOnLayoutChangeListener { v, l, t, r, b, ol, ot, or_, ob ->
            if (r - l != or_ - ol || b - t != ob - ot) v.post { dual.recheckPictureOn() }
        }
        // Half-folded from the menu: the first layout already places a skin at the hinge. A re-creation (rotation, process
        // kill) leaves the launch's posture out: it may be long gone.
        padLayout.seedPosture(if (savedInstanceState == null) postureSeedFrom(intent.extras) else null)
        padLayout.padHidden = intent.getBooleanExtra(EXTRA_PAD_HIDDEN, false)
        relayoutPad()
        padLayout.collectPosture()
        // Back as a gesture or a key on Android 16+ (targetSdk 36: predictive back, KEYCODE_BACK does not reach
        // onKeyDown): what the key's press did there, the in-game menu toggles (B inside it). Before 16 the gesture and
        // the key both arrive as KEYCODE_BACK, which onKeyDown consumes, so this never runs twice for one Back.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { backPressed() }
        })
        gameNetplay.onCreate(intent, savedInstanceState)
        // Decided here, not after the launch's async setup, so a stop in between still records the slot.
        // A saved slot (recreated after a process kill) wins over the launch intent's.
        val savedSlot = savedInstanceState?.getInt(SaveSession.KEY_RESUME_SLOT, -1)?.takeIf { it in 0..NxPaths.AUTO_SLOT }
        val launchSlot = intent.getIntExtra(EXTRA_RESUME_SLOT, -1).takeIf { it in 0..NxPaths.AUTO_SLOT }
        // A bundle in a process that already showed a game screen is a recreate() (a driver relaunch), not a kill.
        val afterKill = savedInstanceState != null && !screenShownInProcess
        screenShownInProcess = true
        // A netplay session launches cold: no saved or requested resume slot.
        saves.startFrom(SaveSession.startSlot(afterKill, savedSlot, launchSlot, settings.saveOnQuit, netplay != null))
        val claim = sessions.claim { onSessionHandedOff(moveResume = false) }.also { sessionClaim = it }
        // From the claim to the final release: the menu reads this as "a game screen is alive" (playing, suspended, closing).
        // Not written (storage full): the game still starts, and the menu reads it as it reads a dead process's.
        runCatching {
            liveGameStore.write(LiveGame(
                Process.myPid(), launchId, intent.getStringExtra(EXTRA_GAME_PATH), intent.getStringExtra(EXTRA_CORE_ID) ?: "",
                intentTag ?: "UNKNOWN", saves.resumeSlot, netplay != null,
            ))
        }.onFailure { NxLog.w(TAG_LOG, "could not record the live game", it) }
        launchRecords.keepSwitcherReturnFor(launchId)   // a switcher mark of another launch is not this game's to end on
        kids.kidsReportsInput = settings.kidsEnabled
        lifecycleScope.launch {
            // Kids Mode Locked (a recreation from Recents after Android killed this process, a launch that raced the
            // lock): the game never starts, and its screen goes.
            if (kids.kidsLockedHere()) {
                NxLog.i(TAG_LOG, "Kids Mode is locked: not starting $intentTitle")
                finish()
                return@launch
            }
            if (claim.mustWait) {
                // Also before the battery load and the RA prepare: the old game's quit writes the same saves and stops its client.
                // The watchdog only informs: the emulator never starts before the old game's native destroy.
                NxLog.i(TAG_LOG, "another game screen is alive: waiting for its quit before starting")
                var hint: android.widget.Toast? = null
                val stuck = claim.awaitWithWatchdog(
                    onSlow = {
                        NxLog.w(TAG_LOG, "the previous game screen is slow to close (${SessionHandoff.SLOW_AFTER_MS} ms)")
                        hint = toast("Closing the previous game…")
                    },
                    onStuck = {
                        NxLog.w(TAG_LOG, "the previous game screen has not closed after ${SessionHandoff.STUCK_AFTER_MS} ms")
                        hint?.cancel()
                        fail("The previous game has not closed yet, so this one cannot start. Go back and open it again.")
                    },
                )
                hint?.cancel()
                // Stuck: the dialog is up and Back is the only way on (finish releases this claim); do not start under it.
                if (stuck) return@launch
                NxLog.i(TAG_LOG, "the previous game screen is torn down: starting")
            }
            launchPipeline.start()
            if (launchPipeline.dsLinked && !isDestroyed) {
                wireless.dsRoom.start()
                wireless.ownNetworks.start()
            }
            if (launchPipeline.dsCableAuto && !isDestroyed) wireless.dsCable.watch(launchPipeline.dsCableWithGame)
            launchPipeline.n3dsDownloadPlayDirs?.let { (azahar, config) -> if (!isDestroyed) wireless.watchDownloadPlayPick(azahar, config) }
            if (launchPipeline.ndsDownloadPlay && !isDestroyed) wireless.watchDsDownloadPlay()
        }
    }

    /**
     * A newer game screen claimed the native session, or the menu starts another game ([endForHandoff]): leave through
     * the normal quit (battery save, auto state, RA stop, then finish; onDestroy's native destroy releases the session,
     * and in the game process ends it). Usually stopped here: the auto state is serialized off the GL thread as onStop
     * does, and the thumbnail is skipped when the stopped surface cannot be copied. [moveResume]: the slot file points at
     * the auto state, as after a Quit the player picked.
     */
    private fun onSessionHandedOff(moveResume: Boolean) {
        if (isDestroyed) return
        NxLog.i(TAG_LOG, "another game takes over: quitting $intentTitle")
        quitWithAutoState(chosen = moveResume)
    }

    internal val kids = GameKidsMode(this, dual)

    private fun onKidsLock() {
        if (isDestroyed) return
        NxLog.i(TAG_LOG, "Kids Mode lock: quitting $intentTitle without its auto state")
        quitWithAutoState(chosen = false, autoState = false)
    }

    /**
     * singleTop. In launcher mode launches clear the game task (CLEAR_TASK); sharing the menu's task, the menu (the
     * only launcher) sits under this screen. What does reach this running game is the menu bringing it back, under its
     * own launch id ([GameProcessControl]): nothing to do. Any other launch is ignored, and its launch record is dropped,
     * not leaked.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val id = intent.getLongExtra(EXTRA_LAUNCH_ID, LaunchRecords.NONE)
        if (id != launchId) launchRecords.drop(id)
    }

    override fun onPause() {
        rumbles.forEach { it.pause() }   // no rumble in the background; onResume picks the core's state up again
        // A quit writes the battery save once itself, off the main thread (quitWithAutoState), so nothing here then.
        if (!quitting) saves.writeBatterySaveOnPause()
        gameNetplay.run?.pause()   // netplay: backgrounded: no input goes out; the other side stalls, 30 s ends the session
        syncMotionSensors(foreground = false)
        // Closes the phone mic at once (the paused core stops reading it); the toggle stays as it is for onResume.
        retroView?.microphoneSource = MicSource.SILENCE.native
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        switcher.onResume()   // first: what follows asks whether the core is held
        // The core runs again only with the menu closed (closeMenu resumes it then); a quit never does. Focus held
        // elsewhere: focusResume does, once this window is the top one again.
        if (!corePaused()) {
            if (!quitting) rumbles.forEach { it.resume() }
            gameNetplay.run?.resume()   // netplay: input flows again; with the menu open it stays paused until Continue
        }
        syncMotionSensors(foreground = true)
        shortcuts.onResume()
        dual.syncDual()   // Settings → Second screen may have changed meanwhile
        kids.refreshKidsSettings()
    }

    private var topResumed = true   // the last onTopResumedActivityChanged (API 29+); below that, always the top one
    /** API 29+: multi-resume keeps this activity resumed while another app has the focus; only the top one is told. */
    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        topResumed = isTopResumedActivity
        if (isTopResumedActivity) focusResume() else if (settings.pauseWhenUnfocused) focusPause()
    }

    /** A lost focus's wait before the room is left ([focusPause]). */
    private var roomLeave: Job? = null

    /**
     * The game holds as under the menu (see openMenu); an open menu has already paused it. A 3DS room is kept, the core
     * running for its members under the menu's cap ([GLRetroView.runWhilePaused]): a Download Play child that loses its
     * host cannot get it back. Any other room is left, since its members would time out, but only once the focus has been
     * gone for [ROOM_LEAVE_MS]: a cable plugged in takes it for a moment ([com.nxredux.mobile.LaunchActivity]).
     */
    private fun focusPause() {
        if (focusPaused || quitting) return
        if (!wireless.keepsRoomWhilePaused) roomLeave = lifecycleScope.launch {
            delay(ROOM_LEAVE_MS)
            if (quitting || wireless.keepsRoomWhilePaused) return@launch
            LibretroNetplay.dsLeaveNow()
            wireless.dsRoom.check()   // an open menu pauses the core now that the room is gone
            if (!menuOpen) holdCore()   // which the room kept running until now
        }
        focusPaused = true
        wireless.syncDsMenuCap()
        syncKeepScreenOn()
        syncMotionSensors()
        if (menuOpen) return
        input.releaseAllGameInput()
        holdCore()
    }

    /** Focused again: the game plays on, unless the menu opened meanwhile (closeMenu resumes it then). */
    private fun focusResume() {
        if (!focusPaused) return
        focusPaused = false
        wireless.syncDsMenuCap()
        syncMotionSensors()
        val roomKept = roomLeave?.isActive == true
        roomLeave?.cancel()
        if (roomKept) wireless.recheckDownloadPlayHost()
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) wireless.rejoinSessionRoom()
        syncKeepScreenOn()
        if (corePaused() || quitting || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        releaseCore()
    }

    /**
     * Stops the core for the menu or a focus pause. Netplay: native runs a session at speed 1 whatever frameSpeed says; a
     * local pause stops this device's input instead. The core stops with its rumble latched: still while held, back on release.
     */
    override fun holdCore() {
        if (LibretroNetplay.dsInRoom()) {
            // A DS room keeps the core running (its members expect packets); the player just stops playing.
            input.releaseAllGameInput()
            retroView?.audioEnabled = false
            retroView?.frameSpeed = 1
            rumbles.forEach { it.pause() }
            shortcuts.pushMicSource()
            return
        }
        gameNetplay.run?.takeIf { it.live }?.pause() ?: run { retroView?.frameSpeed = 0 }
        retroView?.audioEnabled = false
        rumbles.forEach { it.pause() }
        shortcuts.pushMicSource()
    }

    /** Plays the core on; a failed netplay start keeps the game paused behind its dialog, an ended Cable Link session for good. */
    private fun releaseCore() {
        gameNetplay.run?.takeIf { it.live }?.resume()
        if (!gameNetplay.startFailed && !gameNetplay.quitOnly) {
            retroView?.frameSpeed = 1
            retroView?.audioEnabled = true
        }
        if (!quitting) rumbles.forEach { it.resume() }
        renderer.onCoreResumed()
        shortcuts.pushMicSource()
    }

    // Test-hook builds only: a GAME test hook's locked test device stays awake whatever the menu does.
    private var testAwake = false

    /**
     * The screen stays on while the game runs (cutscenes and attract screens get no input), not while it is held (the
     * in-game menu, a focus pause): a paused game sleeps on Android's timeout. A live netplay session runs on while held,
     * so it holds the screen too. Screen care lets a running game nobody has touched for a while sleep too.
     */
    private fun syncKeepScreenOn() {
        if (testAwake || gameNetplay.run?.live == true || (!corePaused() && !care.letSleep)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** The opening menu holds the game ([InGameMenuController.openMenu]), as [focusPause] does. */
    internal fun pauseForMenu() {
        wireless.dsRoom.check()   // the menu opened on the watcher's last poll: a presence changed since reaches the open menu now
        syncKeepScreenOn()
        syncMotionSensors()
        holdCore()   // the phone mic closes under the menu too
        wireless.syncDsMenuCap()
        lifecycleScope.launch(Dispatchers.IO) { saves.writeBatterySave(notify = true) }
    }

    /** The menu closed ([InGameMenuController.closeMenu]): the game plays on, unless the focus pause still holds it. */
    internal fun resumeAfterMenu() {
        // the menu can close under the Adjust buttons editor (the second screen's panel, netplay, a state load): it goes
        // with it, unsaved, so the game never plays on under it and a menu opened again is not drawn beneath it
        skinEdit.closeSkinEdit()
        syncKeepScreenOn()
        wireless.syncDsMenuCap()
        if (focusPaused) { syncMotionSensors(); shortcuts.pushMicSource(); return }   // another app has the focus: focusResume plays on later
        syncMotionSensors()
        if (!saveChoiceOpen) releaseCore()
    }

    override fun corePaused(): Boolean = menuOpen || focusPaused || saveChoiceOpen || switcher.holding

    override val switcherHolds: Boolean get() = switcher.holding

    override fun holdForSwitcher() {
        input.releaseAllGameInput()
        holdCore()
        syncKeepScreenOn()
        syncMotionSensors()
    }

    override fun playOnAfterSwitcher() {
        input.releaseAllGameInput()   // pressed during the shrink, let go in the menu
        syncKeepScreenOn()
        syncMotionSensors()
        if (!corePaused() && !quitting) releaseCore()
    }

    override fun showSwitcherSaving(): () -> Unit {
        val id = notifications.push("Saving…", null, QUIT_WRITE_WAIT_MS, SystemClock.elapsedRealtime())
        publishNotifications()
        return { notifications.dismiss(id); publishNotifications() }
    }

    // The resume's save question is up ([SaveSession]): the game stays held under it, whatever gives the focus back
    // or closes the menu meanwhile, until the chosen save is in place.
    private var saveChoiceOpen = false

    override suspend fun askResumeSave(): Boolean {
        saveChoiceOpen = true
        input.releaseAllGameInput()
        holdCore()
        syncKeepScreenOn()
        return dialogs.askResumeSave()
    }

    override fun playOnAfterSaveChoice() {
        if (!saveChoiceOpen) return
        saveChoiceOpen = false
        syncKeepScreenOn()
        syncMotionSensors()
        if (!menuOpen && !focusPaused && !quitting) releaseCore()
    }

    override fun onNds3dLayout(current: Int?, displayMax: Int, sizeChange: Boolean) = res3d.onLayout(current, displayMax, sizeChange)

    internal fun publishNds3d(model: InGameMenuModel) = res3d.publish(model)

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        saves.onUserLeaveHint()
    }

    /**
     * Back from the background (launcher mode's Home, the menu over a shared task): Settings may have changed in the menu
     * meanwhile (Second screen, Bottom screen, System buttons, Pause when unfocused). One call into the menu's process,
     * off the main thread: a killed menu process starts again first, which must not hold the window. Until it lands the
     * old values stand; then what onResume and the focus change read is applied again (System buttons are read per key).
     * A first start reads the file as the launch left it.
     */
    override fun onRestart() {
        super.onRestart()
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { Prefs.refreshGame() }
            if (quitting || isFinishing || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
            care.enabled = settings.screenCare
            dual.syncDual()
            // Both ways: a focus change before the refresh landed acted on the old value.
            val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            when (focusPauseStep(focusPaused, topResumed, settings.pauseWhenUnfocused, resumed)) {
                FocusPauseStep.PAUSE -> focusPause()
                FocusPauseStep.RESUME -> focusResume()
                FocusPauseStep.NONE -> Unit
            }
        }
    }

    override fun onStart() {
        super.onStart()
        saves.onStart()
        if (isNds) input.syncPen()   // restarts the pen tick onStop stopped, if stylus mode is on
        if (isN3ds) input.syncN3dsCursor()
        dual.secondScreens.start()   // the collector shows the presentation again
        care.input()   // back in the foreground: the idle time starts again
        careTicker = lifecycleScope.launch {
            while (true) { delay(CARE_TICK_MS); care.tick(running = !corePaused() && !quitting) }
        }
        // onStop left the DS room; still focus paused, focusResume goes back instead.
        if (!focusPaused) wireless.rejoinSessionRoom()
        // onStop closed the session: back in the foreground, a new one on the same game (background time is not play)
        gameTime?.let { if (!isFinishing && !quitting) { it.resume(); startGameTimeTicker(it) } }
    }

    override fun onStop() {
        // Asked of the link itself, before the leave: a state taken in a room would resume in the middle of a link that is
        // gone. A wireless that is only on (a game that keeps it on while played alone) still gets its resume point.
        // A room the lost focus was about to leave counts as left.
        val leaving = roomLeave?.isActive == true
        roomLeave?.cancel()
        val inRoom = launchPipeline.dsAutoRoute && !leaving && DsPresence.of(LibretroNetplay.dsPresence()) == DsPresence.ROOM
        LibretroNetplay.dsLeaveNow()
        wireless.dsRoom.check()   // an open menu pauses the core now that the room is gone
        wireless.dsMenuCap.sync(false)
        careTicker?.cancel(); careTicker = null
        gameTime?.pause()   // the session ends here: a kill in the background loses nothing, a return opens a new one
        gameTimeTicker?.cancel()
        gameTimeTicker = null
        // Leaving via Home/recents: the process may be killed in the background, so keep the spot. Also when
        // finishing without a quit: sharing the menu's task, a launch of the singleTask menu (app icon, notification)
        // clears this screen. A quit writes its own; a game that never got ready writes nothing (writeAutoStateOnStop);
        // one that failed after starting and leaves through its dialog keeps the last good resume point.
        // API 26–27: onSaveInstanceState already ran; the outcome of the write is recorded in its bundle.
        val saveOnQuit = settings.saveOnQuit
        saves.onStop(
            writeAuto = !quitting && !wii.endedByCore && !relaunching && !(isFinishing && failShown) && !inRoom && saveOnQuit,
            unlinkAuto = !saveOnQuit,
        )
        if (isFinishing) { input.gcClearTriggers(); ra.stopAchievements() }
        input.onStop()   // the pen and 3DS hotkey ticks stop; onStart restarts them
        // A Presentation stays up while its activity is stopped: no second screen in the background.
        dual.onStop()
        super.onStop()
        finishIfWaiting()   // a quit behind the menu now ([finish])
        switcher.onStop()
    }

    /** After a process kill the system recreates this activity with its original intent: what it resumes travels here. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saves.onSaveInstanceState(outState)
        gameNetplay.onSaveInstanceState(outState)
    }

    /**
     * Debug builds: game.json "stopped" once this screen finishes, queued behind any auto-state write ([SaveSession.afterAutoWrites])
     * (a quit wrote its own before finish), with the slot-9 state file when this screen wrote it, else null.
     */
    private fun debugReportStopped() {
        if (debugGame?.get() === this) debugGame = null
        val app = applicationContext
        val auto = if (::dataRoot.isInitialized && ::paths.isInitialized) File(dataRoot, paths.state(NxPaths.AUTO_SLOT)) else null
        val since = debugStartedAt
        SaveSession.afterAutoWrites {
            val written = auto?.takeIf { it.isFile && it.lastModified() >= since }?.absolutePath
            NxTestResults.write(app, "game", "state" to "stopped", "autoState" to written)
        }
    }

    override fun finish() {
        if (!relaunching) markClosing()
        if (switcher.holdFinish(::finish)) return   // a quit into the Game Switcher: again once the menu is ready under it
        // Launcher mode, quit on screen (not a handoff behind the menu, not the GLES relaunch): back to NX Redux's
        // home.
        if (intent.getBooleanExtra(EXTRA_OWN_TASK, false) && !relaunching && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            bringHomeTaskToFront()
            // A quit finishes once the menu covers it (onStop): a task closing on screen slides out, Android's task
            // animation, which no app override reaches; a hidden one just goes. FINISH_WHEN_HIDDEN_MS in case it stays.
            if (quitting && !finishWhenHidden) {
                finishWhenHidden = true
                window.decorView.postDelayed({ finishIfWaiting() }, FINISH_WHEN_HIDDEN_MS)
                return
            }
        }
        val cut = switcher.cutsToMenu
        if (cut && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        super.finish()
        // The fade to black over 150 ms back to the menu; from Android 14 onCreate sets it as the close override.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) @Suppress("DEPRECATION") overridePendingTransition(0, if (cut) 0 else R.anim.launch_return_out)
    }

    /**
     * The menu must not bring this screen back from here on ([canBringBack]): its task would come forward only to finish,
     * and no game would start. A pick of the same game then waits for this process to end and starts fresh.
     */
    private fun markClosing() {
        runCatching { liveGameStore.markClosing(Process.myPid(), launchId) }.onFailure { NxLog.w(TAG_LOG, "could not mark the game closing", it) }
    }

    /** A quit waiting to be hidden ([finish]) finishes now. */
    private fun finishIfWaiting() {
        if (!finishWhenHidden) return
        finishWhenHidden = false
        super.finish()
    }

    override fun onDestroy() {
        kids.unregisterWarning()
        wireless.dsRoom.stop()   // launchPipeline.onDestroy lets the Wi-Fi lock go
        wireless.dsCable.close()
        wireless.ownNetworks.stop()
        renderer.cancelGeometryWatch()
        res3d.cancelTick()
        rumbles.forEach { it.release() }
        motion.onDestroy()
        if (isFinishing || relaunching) endGameTime()   // Back/finish without Quit (quit already ended it), or the GLES relaunch
        // A normal exit or a recreation: this launch did not die on its driver. Abandoned first, so a launch still writing
        // its marker (Back while loading) writes none, or the clear below waits for that write and undoes it.
        driverMarkerClear?.cancel()
        driverMarkerClear = null
        val clearMarker = driverMarker.abandon()
        if (isFinishing) launchRecords.drop(launchId)   // quit before the first frame: the launch never started
        // A quit the system destroyed the screen under (stopped, low memory) before its own finish: the game is over all the same.
        val quitCut = quitting && !isFinishing
        val over = isFinishing || quitting
        if (BuildConfig.TEST_HOOKS && over) debugReportStopped()
        input.gcClearTriggers()   // a latched soft press never outlives the game
        ra.stopAchievements()
        inputManager?.unregisterInputDeviceListener(input.inputDeviceListener)
        dual.hidePresentation()
        launchPipeline.onDestroy()
        // ON_DESTROY goes to the lifecycle observers before this body (API 29+, onActivityPreDestroyed) or from within
        // super.onDestroy() (older): either way GLRetroView's LibretroDroid.destroy() has run by the release below.
        super.onDestroy()
        gameNetplay.onDestroyed()
        sessionClaim?.let { sessions.release(it.token) }
        sessionClaim = null
        screens--
        if (latest?.get() === this) latest = null
        // The game process ends with its last screen's finish (not a recreation: the GLES relaunch, a config change).
        val endsProcess = over && screens == 0 && AppProcess.isGame()
        // Ending the process, the record stays until the process is gone: the menu waits for that before it starts another
        // game, which must never land in this dying process. It reads as stale then (its pid is gone).
        if (!endsProcess) liveGameStore.clear(Process.myPid(), launchId)
        val app = applicationContext
        if (endsProcess) { ending = true; GameHeartbeat.start(app) }   // a finish without Quit (Back) beats from here
        // After the core's last write (destroyed above); a Binder call to the menu process, so not on this thread.
        if (endsProcess || clearMarker) thread(name = if (endsProcess) "game-process-end" else "gpu-marker-clear") {
            // First: it may wait for a marker commit in flight, and its clear must be queued before endProcess waits for the sends.
            if (clearMarker) driverMarker.clear()
            if (endsProcess) {
                // The quit's write is still running (the finish it would end with never comes): the process waits for it.
                if (quitCut && !saves.awaitQuitWrite(QUIT_WRITE_WAIT_MS)) NxLog.w(TAG_LOG, "the quit's save did not end in time")
                endProcess()
            }
        }
        coreWatchdog?.stop()   // last: a hung core also hangs the native destroy above, which it must still catch
        coreWatchdog = null
    }

    /**
     * The game is over: its process goes, and with it everything the core used or leaked. Off the main thread, after the
     * writes still queued (a Home auto state, play time's last session, the netplay shutdown and session copy) and the
     * data use's end (the caller's).
     */
    private fun endProcess() {
        SaveSession.awaitAutoWrites()
        GameTimeService.flush()
        runCatching { NetplayEngine.executor.submit {}.get(PROCESS_END_WAIT_S, TimeUnit.SECONDS) }
        runCatching { PairSaveFiles.writer.submit {}.get(PROCESS_END_WAIT_S, TimeUnit.SECONDS) }   // a Cable Link save's commit
        ProviderPreferences.awaitSends(TimeUnit.SECONDS.toMillis(PROCESS_END_WAIT_S))   // settings applied in the game's last moments
        NxLog.i(TAG_LOG, "the game has ended: ending its process")
        com.nxredux.mobile.DebugLogFile.drain(LOG_DRAIN_MS)
        Process.killProcess(Process.myPid())
    }

    /**
     * The core has been stuck in one frame past its limit ([CoreWatchdog.limitFor]); on the watchdog's thread, since the
     * main thread may be blocked on the core's lock. Nothing in this process can stop the core or take that lock, so the
     * game goes with the process: finished first (a binder call, whatever the main thread is doing) so Android does not
     * recreate it, then the game process ends; the menu (in its own process) comes back to the front and tells the user
     * ([CoreHangNotice]). The battery save was written when the menu last opened and with the last auto state; play time
     * keeps its last minute ([startGameTimeTicker]).
     */
    private fun onCoreHung(stalledMillis: Long) {
        val title = intentTitle ?: "The game"
        NxLog.e(TAG_LOG, "the core has been stuck in one frame for ${stalledMillis / 1000} s: closing $title")
        runCatching { CoreHangNotice.record(applicationContext, title) }
        runCatching { finish() }.onFailure { NxLog.w(TAG_LOG, "could not finish the hung game", it) }
        SystemClock.sleep(HUNG_FINISH_GRACE_MS)   // the finish reaches the system before the process goes
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    /** A foreground kill (crash, OOM) closes the session at the last touch: keep it at most a minute old while started. */
    private fun startGameTimeTicker(rec: GameTimeRecorder) {
        gameTimeTicker?.cancel()
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) { gameTimeTicker = null; return }   // onStart restarts it
        gameTimeTicker = lifecycleScope.launch { while (true) { delay(GameTimeStore.TOUCH_MS); rec.touch() } }
    }

    private fun endGameTime() {
        gameTimeTicker?.cancel(); gameTimeTicker = null
        gameTime?.end(); gameTime = null
    }

    /**
     * The window opens translucent from Android 11 (Theme.NxMobile.Game, values-v30), the menu showing through until
     * this screen's first frame is up, which waits for a resume's picture ([OpeningHold]); a frame after it, it turns
     * opaque on black, so the menu behind can stop.
     */
    private fun opaqueAfterFirstFrame() {
        val hold = OpeningHold(OPENING_HOLD_MS)
        val decor = window.decorView
        decor.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (hold.holds(launchPipeline.coverDue, SystemClock.uptimeMillis())) return false
                decor.viewTreeObserver.removeOnPreDrawListener(this)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) decor.postOnAnimation {
                    decor.postOnAnimation {
                        if (isDestroyed) return@postOnAnimation
                        window.setBackgroundDrawable(android.graphics.Color.BLACK.toDrawable())
                        setTranslucent(false)
                    }
                }
                return true
            }
        })
    }

    /**
     * Vulkan passed the support probe but could not start ([VulkanFallback]): the core is recorded on this
     * phone and the screen is recreated with this launch's extras plus [EXTRA_FORCE_GLES] (the same game, resume slot
     * and launch, which the new screen reports to the launcher). Recreated, not finished and started again: a start from
     * a finishing activity is forced into a new task (the game would leave the menu's task), and singleTop would hand a
     * live one the intent. The old screen's onDestroy (the core's native destroy, the session release) runs before the
     * new onCreate; not finishing, it keeps the launch for it. A Vulkan-only core has no OpenGL ES to start on, so its
     * launch ends with a message and nothing is recorded.
     */
    private fun relaunchOnGles(record: Boolean = true, notice: String = VulkanFallback.NOTICE) {
        // quitting: a quit waiting to be hidden ([finish]) is not finishing yet, and a recreation would start the game again.
        if (isFinishing || quitting || relaunching || failShown) return
        if (CoreRegistry.forId(gameCoreId)?.vulkan?.vulkanOnly == true) return fail(GpuDriverChoice.VULKAN_ONLY_FAIL, START_FAILED)
        relaunching = true
        clearDriverMarker()
        // [record] false: a custom driver failed on a core whose system-driver failure is already recorded.
        if (record) settings.recordVulkanFailure(gameCoreId)
        NxLog.w(TAG_LOG, "Vulkan could not start for $gameCoreId: starting again on OpenGL ES")
        android.widget.Toast.makeText(applicationContext, notice, android.widget.Toast.LENGTH_LONG).show()
        intent = Intent(intent).putExtra(EXTRA_FORCE_GLES, true)
        recreate()
    }

    /**
     * The custom GPU driver ([launchedDriver]) could not start: as [relaunchOnGles], but the new screen runs Vulkan on the
     * system driver ([EXTRA_FORCE_SYSTEM_DRIVER]). The caller has recorded the driver for the game, except on a Vulkan-only
     * core ([GpuDriverChoice.blamesDriver]); the core is not recorded. If that fails too, the relaunch after it goes to
     * OpenGL ES ([GpuDriverChoice.afterStartFailure]).
     */
    private fun relaunchOnSystemDriver() {
        if (isFinishing || quitting || relaunching || failShown) return
        val driver = launchedDriver ?: return relaunchOnGles()
        relaunching = true
        clearDriverMarker()
        NxLog.w(TAG_LOG, "the GPU driver ${driver.name} could not start for $gameCoreId: starting again on the system driver")
        android.widget.Toast.makeText(applicationContext, GpuDriverChoice.named(GpuDriverChoice.SYSTEM_DRIVER_NOTICE, driver.name), android.widget.Toast.LENGTH_LONG).show()
        intent = Intent(intent).putExtra(EXTRA_FORCE_SYSTEM_DRIVER, true)
        recreate()
    }

    /** The game has presented its first frame: this launch's crash marker goes once it has run [GpuDriverCrash.CLEAR_AFTER_MS]. */
    private fun clearDriverMarkerLater() {
        presentedFrame = true
        if (driverMarkerClear != null) return
        driverMarkerClear = lifecycleScope.launch {
            delay(GpuDriverCrash.CLEAR_AFTER_MS)
            driverMarkerClear = null
            if (driverMarker.clear()) NxLog.i(TAG_LOG, "the GPU driver ran ${GpuDriverCrash.CLEAR_AFTER_MS / 1000} s: its launch marker is cleared")
        }
    }

    /**
     * Forgets this launch's crash marker, and the timer that would have. Nothing when it wrote none. On the main thread:
     * only once the launch's [GpuDriverMarkerGuard.mark] has returned (a relaunch comes after the view exists), so it
     * never waits on the marker's commit; the clear itself is applied.
     */
    private fun clearDriverMarker() {
        driverMarkerClear?.cancel()
        driverMarkerClear = null
        driverMarker.clear()
    }

    /** [title]: "Netplay failed" for a netplay session's failures, which may come mid-game. */
    override fun fail(message: String, title: String) {
        NxLog.e(TAG_LOG, message)
        if (relaunching) return   // a late error from the Vulkan attempt: the recreated screen owns the launch now
        // Destroyed without finishing: a recreation, whose new screen owns the launch (and its launch record), and
        // a dialog on this dead window would throw BadTokenException.
        if (isDestroyed && !isFinishing) return
        launchRecords.drop(launchId)   // refused: the launcher must not record it
        if (isFinishing || isDestroyed || failShown) return   // observeErrors can report more than once: one dialog, never a stack
        failShown = true
        // The game never presented a frame: whatever ends this screen now (Back, or a crash in the core's teardown, as
        // mupen64plus_next's retro_deinit after a start that failed before context_reset) is not the driver's crash.
        // The dialog only leaves by finishing, so the launch is abandoned here; off the main thread, as in onDestroy.
        if (!presentedFrame) {
            driverMarkerClear?.cancel()
            driverMarkerClear = null
            if (driverMarker.abandon()) thread(name = "gpu-marker-clear") { driverMarker.clear() }
        }
        rumbles.forEach { it.release() }
        dialogs.showFailure(title, message)
    }

    private val dialogs = GameDialogs(this, input, padLayout)

    /** Opens the game's content and companions, SAF documents or file refs. */
    private val refs by lazy { AndroidRefs(contentResolver) }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // A move to another display arrives as a configuration change: the second screen is never the game's own display.
        dual.secondScreens.refresh()
        // 3DS: the picture's space was the other orientation's, so the layout's sync below ([syncN3dsCore]) sends Large
        // screen's half size (and watches for its frame) until the relayout fills the new space ([onN3dsPictureSpace]).
        if (isN3ds) renderer.forgetN3dsPictureSpace()
        padLayout.applyLayout(newConfig.orientation)   // also re-sizes the menu and the notifications to the game area; syncs the 3DS core
        wii.onConfigurationChanged()
        wiiuMotion.onConfigurationChanged()
        if (retroView != null) {
            // The overlay set follows the window's aspect ratio (768p 4:3 / portrait, 720p wide); the size change re-lays out.
            renderer.updateOverlay(FrontendSettings.parse(frontendValues))
            findViewById<FrameLayout>(R.id.gameContainer).post { renderer.relayoutFrontend() }
        }
    }

    /**
     * The one landscape test for the pad layout ([applyLayout]) and the DS layout ([ndsLayout], its hotkeys): anything not
     * portrait, so the landscape skin layout and the DS landscape layout (with its pad-over-game touch rule) always agree.
     */
    override fun isLandscape(orientation: Int): Boolean =
        orientation != Configuration.ORIENTATION_PORTRAIT

    override fun isLandscape(): Boolean = isLandscape(resources.configuration.orientation)

    private val n3dsSync = N3dsCoreSync(this, input, padLayout, renderer, dual)
    override fun syncN3dsCore() = n3dsSync.syncN3dsCore()
    override fun onN3dsPictureSpace() = n3dsSync.onN3dsPictureSpace()

    /** A running session that allows no option changes ([NetplaySession.locksOptions]); a 3DS link is not one. */
    override val netplayLocks: Boolean get() = netplayNow?.locksOptions == true

    /**
     * On a DS, 3DS or Wii U game where SELECT + Left / Right changes the layout: the tip saying so, until hidden from
     * its button ([LayoutTip]). On a PSP game, [offerPspTip] instead.
     */
    private fun offerLayoutTip() {
        if (PspOptions.appliesTo(gameTag)) return offerPspTip()
        val wiiu = WiiuOptions.appliesTo(gameTag)
        val tipConsole = if (wiiu) DsKind.WIIU else if (isN3ds) DsKind.N3DS else DsKind.DS
        // the tip's buttons are on no pad
        if (padLayout.hiddenAlone()) return
        if (!LayoutTip.due((isN3ds || isNds || wiiu) && !netplayLocks, padLayout.skinShown, input.skinLayouts, LayoutTip.hidden(tipConsole, settings.layoutTipHidden, settings.layoutTipHidden3ds, settings.layoutTipHiddenWiiu))) return
        input.showNotice(LayoutTip.text(wiiu, wireless.downloadPlayRow), NotificationQueue.UNTIL_CLOSED, LayoutTip.ACTION) {
            when (tipConsole) {
                DsKind.WIIU -> settings.layoutTipHiddenWiiu = true
                DsKind.N3DS -> settings.layoutTipHidden3ds = true
                DsKind.DS -> settings.layoutTipHidden = true
            }
        }
    }
    /** On a PSP game: where its Local Wireless is turned on, until hidden from its button. */
    private fun offerPspTip() {
        if (netplayLocks || settings.multiplayerTipHiddenPsp) return
        input.showNotice(LayoutTip.PSP_TEXT, NotificationQueue.UNTIL_CLOSED, LayoutTip.ACTION) { settings.multiplayerTipHiddenPsp = true }
    }

    override val n3dsStackPinned: Boolean get() = !netplayLocks

    /** The intent's tag (onCreate lays out before the launch sets [gameTag]); [gameTag] only without one. */
    override fun layoutTag(): String = intentTag ?: gameTag

    // ------------------------------------------------------------------ frontend (display) settings

    private var hiddenPadSeen = false

    /**
     * Says once a game that the pad is hidden, the first time nothing is left to press: at the start, or when the last
     * controller goes. Not with the menu open, where the player has just chosen it.
     */
    private fun announceHiddenPad() {
        if (hiddenPadSeen || !padLayout.hiddenAlone()) return
        hiddenPadSeen = true
        if (!menuOpen) toast("Touch controls hidden. Back opens the menu.")
    }

    /** Applies frontend [values] (every frontend key) and what a live row change moves. */
    override fun applyFrontend(values: Map<String, String>) {
        val oldSegaSetting = frontendValues[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO
        val oldBottomScreen = frontendValues[BottomScreenOptions.KEY]
        val oldMicButton = AudioOptions.micButtonShown(frontendValues)
        val oldLocalWireless = wireless.localWirelessKey?.let { frontendValues[it] }
        val res3dKeys = res3d.console?.keys.orEmpty()
        val old3d = res3dKeys.map { frontendValues[it] }
        frontendValues = values
        // Display → 3D Resolution (the menu, live): the new value goes at once, not as a size change.
        if (res3d.applies() && res3dKeys.map { values[it] } != old3d) res3d.offer(sizeChange = false)
        // Display → Bottom screen (the menu, live): the picture may move. Posted, as for the Sega pad.
        if (values[BottomScreenOptions.KEY] != oldBottomScreen) findViewById<View?>(R.id.root)?.post { dual.recheckPictureOn() }
        // Audio → Mic button (the menu or the Mic tile, live): the pad's row and the mic follow.
        if (AudioOptions.micButtonShown(values) != oldMicButton) shortcuts.onMicButtonChanged()
        // Multiplayer → Local Wireless (the menu, live).
        if (wireless.localWirelessKey?.let { values[it] } != oldLocalWireless) wireless.switchLocalWireless(values)
        val segaSetting = values[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO
        // In a session the pad is the session's (both phones agreed it): a Controller Type change waits for the next launch.
        if (segaSetting != oldSegaSetting && PadMap.isSegaPadTag(gameTag) && netplayNow == null) applySegaPad(segaSetting)
        if (isN3ds) {
            applyN3dsNewControls(values[N3dsOptions.NEW_CONTROLS])
            syncN3dsCore()   // a layout row changed in the menu, or the hotkey's
        }
        wii.apply(values)
        wiiuMotion.apply(values)
        speed.configure(SpeedSettings.parse(values, canRewind), canRewind)   // applied once the view exists, and on every row change
        val s = FrontendSettings.parse(values)
        padLayout.padLandscapeAlpha.floatValue = s.padLandscapeAlpha
        // Controls → Touch Controls (the menu, live): the pad goes or comes back, and the second screen's picture may move.
        if (s.touchControlsHidden != padLayout.padHidden) {
            padLayout.padHidden = s.touchControlsHidden
            relayoutPadAfterPress()
            // After the relayout: an open menu lists its rows for the pad that is drawn now.
            findViewById<View?>(R.id.root)?.post {
                dual.recheckPictureOn()
                if (menuOpen) menu.onPadLayoutChanged()
            }
        }
        announceHiddenPad()
        val view = retroView ?: return
        view.resamplingQuality = AudioOptions.qualityOf(values)
        view.audioBufferMs = AudioOptions.bufferMsOf(values, gameTag)   // read when the game's audio starts
        view.fillAudioGaps = AudioOptions.fillGapsOf(values)
        view.frameSkip = FrameSkipOptions.skipOf(values, gameTag)
        shortcuts.turboSettings.let { view.setTurboCadence(it.period, it.pressedFrames) }
        view.scaleMode = when (s.scaling) {
            ScreenScaling.NATIVE -> ScaleMode.INTEGER
            // Auto: the viewport is the picture (or its overlay box) as the renderer placed it; the game fits it.
            ScreenScaling.AUTO, ScreenScaling.ASPECT -> ScaleMode.FIT
            ScreenScaling.FULLSCREEN -> ScaleMode.STRETCH
        }
        val shader = renderer.shaderFor(s)
        if (view.shader != shader) view.shader = shader
        renderer.updateOverlay(s)
        // A DS / 3DS layout change: a screen stack starts under a top cutout, the rest below it (the area's size follows).
        padLayout.syncGameTop(resources.configuration.orientation)
        renderer.relayoutFrontend()
        renderer.setHud(s.debugHud)
    }

    /**
     * A Controller Type change mid-game (menu row, Restore Defaults): the pad is resolved again (Auto from the header
     * read at launch), the table and on-screen pad follow, and the core gets it now on the emulation thread
     * (each player's port device). The game keeps running.
     */
    private fun applySegaPad(setting: String) {
        if (!menuOpen) input.releaseAllGameInput()   // game keys held through the old table let go before it changes
        segaPad = SegaPadType.resolve(setting, segaHeader)
        padMap = PadMap.forTag(gameTag, segaPad)
        dropPadProfile()
        // Before the first frame the core may not be loaded (a device set then is overwritten by the launch's ports):
        // the first-frame block sends the setting if it differs from the one the core was launched with.
        if (gameReady) sendSegaPad(setting)
        relayoutPadAfterPress()
    }

    /**
     * A New 3DS Controls change (menu row, Restore Defaults): resolved again (Auto from the title read at launch) and, when
     * that changes what the pad draws, the pad is rebuilt at once. The core needs nothing: ZL, ZR and its right stick are
     * always read.
     */
    private fun applyN3dsNewControls(setting: String?) {
        val resolved = N3dsNewControls.resolve(setting, n3dsTitle)
        if (resolved == n3dsNew) return
        n3dsNew = resolved
        if (!menuOpen) input.releaseAllGameInput()
        input.n3dsPadRight = 0f to 0f
        input.syncN3dsCursor()
        dropPadProfile()
        relayoutPadAfterPress()
    }

    internal fun connectClaimedPorts() = wii.connectClaimedPorts()

    internal fun recenterWiiMotion() = wii.recenterMotion()

    internal fun pressWiiHome() = wii.pressHome()

    override fun padMotion(): PadMotion? = wii.padMotion()

    /** The phone's sensors listen for the game's feed (Wii, 3DS or Wii U) only while it runs ([PhoneMotion.sync]). */
    private fun syncMotionSensors(foreground: Boolean = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) =
        motion.sync(wii.motionFeed() ?: wiiuMotion.motionFeed(), foreground)

    override fun padMic(): PadMic? = shortcuts.padMic()

    /**
     * The keys the menu leaves out: the .cfg's locks, Motion Controls on a Wii or Wii U game without both sensors, both Wii rows
     * for a GameCube disc under the WII tag, and the Rewind rows unless the core can rewind ([canRewind]: an unknown core
     * can't, as the shortcuts have it).
     */
    internal fun menuLocked(): Set<String> {
        val noRewind = if (!canRewind) SpeedOptions.REWIND_KEYS else emptySet()
        // A pad skin sizes and frames the screen: offsets, pad opacity, and DS layouts are hidden; Scaling & Overlay show unavailable.
        val skinned = if (padLayout.skinShown) SKIN_HIDDEN_OPTIONS else emptySet()
        return noRewind + skinned + when {
            wii.gameCube -> lockedOptions + WiiOptions.table.map { it.key }
            isWii && !wii.hasSensors -> lockedOptions + WiiOptions.MOTION
            WiiuOptions.appliesTo(gameTag) -> lockedOptions + WiiuOptions.hiddenMotionRows(wiiuMotion.hasSensors)
            else -> lockedOptions
        }
    }

    /** Sends Controller Type [setting] to the running core on the emulation thread (each player's port device). */
    private fun sendSegaPad(setting: String) {
        if (netplayNow != null) return   // netplay: the pad type is fixed for the session (set at launch)
        val view = retroView
        val changes = SegaPadType.liveChanges(gameCoreId, setting, segaHeader, playerCount)
        val ports = changes.filterIsInstance<SegaPadChange.Port>()
        if (ports.isNotEmpty()) view?.queueEvent {
            ports.forEach { c ->
                runCatching { view.setControllerType(c.port, c.device) }
                    .onFailure { NxLog.w(TAG_LOG, "setting the Sega pad failed", it) }
            }
        }
    }

    override fun relayoutFrontend() = renderer.relayoutFrontend()

    override fun persistGameKey(key: String, value: String, failure: String) =
        persistKey(key, failure, ConfigSource.GAME) { it.saveGameKey(key, value) }

    /**
     * One key written to this console's or game's config ([save], off main and in turn with the other writes); its locks
     * apply once written. The game's config is the one in effect from then on; the console's only when none was.
     */
    private fun persistKey(key: String, failure: String, source: ConfigSource, save: (CoreConfigStore) -> ConfigFile) {
        val store = configStore ?: return
        lifecycleScope.launch {
            val written = configWrites.withLock {
                withContext(Dispatchers.IO) {
                    runCatching { save(store) }
                        .onFailure { NxLog.w(TAG_LOG, "saving $key failed", it) }.getOrNull()
                }
            }
            if (written == null) { toast(failure); return@launch }
            if (source == ConfigSource.GAME || configSource == ConfigSource.NONE) configSource = source
            lockedOptions = written.locked + forcedOptions
        }
    }

    // ------------------------------------------------------------------ core options, cheats, quit

    /**
     * Sets core options on the emulation (GL) thread, where the core reads them; queued, so a later read of the core's
     * options sees them.
     */
    override fun applyOptions(vars: List<Variable>) {
        if (netplayLocks) return   // netplay: no core option changes mid-session (the other device would not follow)
        val view = retroView ?: return
        if (vars.isEmpty()) return
        appliedCoreValues = appliedCoreValues + vars.mapNotNull { v -> v.key?.let { it to v.value.orEmpty() } }
        vars.firstOrNull { it.key == N3dsOptions.STACKED_SMALL_PROPORTION }?.value?.let { renderer.n3dsProportion = it }
        view.queueEvent { runCatching { view.updateVariables(*vars.toTypedArray()) }.onFailure { NxLog.w(TAG_LOG, "setting options failed", it) } }
    }

    override fun onStateLoaded() {
        if (cheats.patchesSupported) retroView?.let(cheats::applyPatches)
    }

    /**
     * Quit: single-shot, then the quit's saves ([SaveSession.writeOnQuit]) and finish. [chosen]: the player picked Quit,
     * or another game in the Game Switcher (the slot file then points at the auto state); [autoState] false keeps the resume point as is.
     */
    internal fun quitWithAutoState(chosen: Boolean, autoState: Boolean = true) {
        if (quitting) return   // single-shot: a second job could serialize after the core is destroyed
        quitting = true
        val chosenAt = SystemClock.elapsedRealtime()
        wireless.syncDsMenuCap()   // the cap must not leave the room mid-quit
        markClosing()
        GameHeartbeat.start(this)   // the menu may be waiting for this process to end: its saves can take a while
        rumbles.forEach { it.release() }
        shortcuts.pushMicSource()   // silence now, so the phone's mic closes before the save, not at the pause
        endGameTime()
        val view = retroView
        input.gcClearTriggers()   // a latched soft press never outlives the game
        // Detached now: its events stop reaching the screen (no toast during the quit). Its native unload takes the core's
        // lock, so it waits off the main thread for the quit's read of the core.
        val ach = ra.achievements
        ach?.detach()
        ra.achievements = null
        if (view == null || !gameReady) { ach?.stop(); finish(); return }   // not running yet: no save to write
        // No frame between the state's serialize and the battery save's read: a game that works in its save memory
        // would leave the two different, and the next resume would ask which to use ([SaveSession.resumeFrom]). A
        // netplay session has no states and ends its own way.
        if (netplayNow == null) holdCore()
        // No auto state (Quit without resume, the Kids Mode lock): the resume point stays, the battery save is written.
        if (!autoState) { saves.writeOnQuit(view, chosen, false, release = { live -> ach?.stop(native = live) }, finish = ::finish); return }
        // The refresh is a blocking call into the menu's process: run apart, so the timeout can stop waiting for it.
        // Not cancellable: onPause skipped its battery save for this quit, so the quit's write must not be lost to a destroy.
        lifecycleScope.launch {
            withContext(NonCancellable) {
                val keep = SaveSession.readFresh(QUIT_SETTINGS_REFRESH_MS, refresh = { CoroutineScope(Dispatchers.IO).async { Prefs.refreshGame() }.await() }) { settings.saveOnQuit }
                // A large state takes seconds to write: past the wait the frozen menu says so. Stopped at the finish, so it
                // never comes up over a screen already leaving; one already up stays to the end.
                val wait = quitSavingWaitMs(chosen, menuOpen, stateWritten = keep && canSaveStates && !saves.resumePending, sinceChosenMs = SystemClock.elapsedRealtime() - chosenAt, noticeAfterMs = QUIT_SAVING_NOTICE_MS)
                val saving = wait?.let { lifecycleScope.launch { delay(it); menu.showQuitSaving() } }
                saves.writeOnQuit(view, chosen, keep, release = { live -> ach?.stop(native = live) }, finish = { saving?.cancel(); finish() })
            }
        }
    }

    internal fun refreshSlots(onLast: ((Int) -> Unit)? = null) = saves.refreshSlots(onLast)

    // Held for the Game Switcher, its resume point may be being written: no slot moves under it, as under a quit.
    override fun saveToSlot(slot: Int) { if (!switcher.holding) saves.saveToSlot(slot) }

    override fun loadFromSlot(slot: Int) { if (!switcher.holding) saves.loadFromSlot(slot) }

    // ------------------------------------------------------------------ netplay

    override fun putFrontendValue(key: String, value: String) { frontendValues = frontendValues + (key to value) }
    override fun addForcedOptions(keys: Set<String>) { graphicsForcedOptions = graphicsForcedOptions + keys }
    override fun leaveLinkSession(kind: NetplayLinkKind): Map<String, String> = wireless.leaveLinkSession(kind)

    /**
     * netplay link: the session ended (the other player left, it dropped, or this player left). Each player ran their own game on their own
     * save (never a copy: [NetplaySession.onCopy]), so from here it is the normal launch of that game: save states, the
     * auto state on Quit and on stop, cheats (loaded now, the saved ones applied), Options and the panel, as [netplayNow]
     * is null. The link engine is idle already (or shutting down after Leave); [netplay] stays for onDestroy (the engine release, the USB cable).
     * Achievements need nothing here: a link session ran them from launch ([NetplaySession.allowsAchievements]). [localCheats]:
     * the cheat load a normal launch starts at once ([LaunchPipeline]), for a session that held it back.
     */
    override fun becomeLocal(localCheats: (() -> Job)?) {
        speed.setSession(netplay = false)   // the shortcuts work again
        shortcuts.onSessionEnded()
        if (canSaveStates) saves.openLocal(dataRoot, paths) { slot -> withMenu { it.showSlot(slot - 1) } }
        localCheats?.let { load ->
            val job = load().also { cheats.cheatsLoad = it }
            lifecycleScope.launch {
                job.join()
                if (!quitting && cheats.cheatSet.hasEnabled()) retroView?.let(cheats::applyCheats)
            }
        }
        dual.refreshDiscs()
        dual.refreshDualPanel()
        // The core kept the launch's DS / 3DS 3D scale through the session: the one for the layout now goes once.
        if (res3d.applies()) res3d.offer(sizeChange = false)
    }

    // ------------------------------------------------------------------ the controllers' host

    override val activity: ComponentActivity get() = this
    override fun screenClass(): ScreenClass = windowShape().screenClass

    // The second display's state, owned by [dual]: read by the layout and picture code.
    override val dualMode: DualMode get() = dual.dualMode
    override val pictureOn: PictureOn get() = dual.pictureOn
    override val n3dsPicture: NdsScreen get() = dual.n3dsPicture
    override fun secondDsRegions(g: FloatArray, map: ScreenMap?): List<NdsRegion>? = dual.secondDsRegions(g, map)
    override fun secondWholeFrame(g: FloatArray): com.nxredux.mobile.options.PxRect? = dual.secondWholeFrame(g)
    override fun secondRegions(g: FloatArray, ds: List<NdsRegion>?): List<ScreenRegion> = dual.secondRegions(g, ds)
    internal fun onN3dsSwapPressed(down: Boolean): Boolean =
        dual.onN3dsSwapPressed(down) || renderer.onSkinN3dsSwap(down) || renderer.onN3dsViewsSwap(down, n3dsSync.n3dsSwapMode)
    override fun mainPanelCoversWindow(): Boolean = dual.mainPanelCoversWindow()
    override fun mainShowsNoPicture(): Boolean = dual.mainShowsNoPicture()
    /** A NAOMI / Atomiswave set (flycast's set table, the launcher's rule): read once, the table only for a DC archive. */
    override val dcArcadeSet: Boolean by lazy {
        val name = intent.getStringExtra(EXTRA_FILE_NAME).orEmpty()
        val tag = CoreRegistry.baseTag(layoutTag())
        tag == "DC" && com.nxredux.mobile.library.Names.isArchive(name) &&
            com.nxredux.mobile.skin.DcGames.isArcadeSet(tag, name, NaomiSetsAsset.get(this))
    }
    override fun onSkinPlaced() = dual.syncPanel()
    override fun onLayoutControllersChanged() {
        dual.recheckPictureOn()
        announceHiddenPad()
    }

    // The in-game menu's view, input and layout, owned by [menu].
    override val menuView: ComposeView? get() = menu.menuView
    override fun menuLayoutParams(orientation: Int, overPanel: Boolean, glass: Boolean): FrameLayout.LayoutParams = menu.menuLayoutParams(orientation, overPanel, glass)
    internal fun backPressed() = if (skinEdit.shown) skinEdit.skinEditBack() else menu.backPressed()

    override val padShortcuts: Map<TouchSlot, TouchShortcut> get() = shortcuts.padShortcuts

    override val padStripUsed: Boolean get() = shortcuts.stripUsed

    override fun onSkinShortcut(action: SkinAction, down: Boolean) = shortcuts.onSkinShortcut(action, down)

    override fun onPadShortcut(slot: TouchSlot, down: Boolean) = shortcuts.onPadShortcut(slot, down)
    override fun cornerPanel(): (() -> Unit)? = dual.cornerPanel()

    override fun showNotice(text: String, ms: Long) { input.showNotice(text, ms) }

    override fun holdTurbo(down: Boolean) = input.holdTurbo(down)

    /**
     * A Reset shortcut or the dual-screen panel's Reset tile: reset always asks first, so the in-game menu opens on its
     * Reset dialog; a menu opened for it closes again on Cancel. Never before the game is ready (nothing to reset yet),
     * in netplay, a link session or the DS wireless (the model refuses too).
     */
    override fun askReset() {
        if (quitting || !gameReady || sessionLocked) return
        val opened = !menuOpen
        if (opened) menu.toggleMenu()
        withMenu { it.openResetDialog(closesOnCancel = opened) }
    }

    /**
     * The Reset dialog's Reset: retro_reset on the emulation thread (the engine clears the rewind buffer and the frame
     * timer with it), waited for off main as a disc change is. A toggled rewind would only run back to the reset
     * point: it ends first; a toggled FF stays.
     */
    internal fun resetGame() {
        if (quitting || !gameReady || netplayNow != null) return
        val view = retroView ?: return
        speed.setToggle(rewind = false)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { view.reset() }.onFailure { NxLog.w(TAG_LOG, "reset failed", it) }
            // A reset console leaves its room as a real one would; on the automatic route it looks for rooms again
            // (only switching Local Wireless on would bring it back otherwise).
            withContext(Dispatchers.Main) { if (launchPipeline.dsAutoRoute && wireless.localWirelessShownOn()) LibretroNetplay.dsRejoin() }
        }
        onGameRestarted()
    }

    override fun onGameRestarted() {
        val view = retroView ?: return
        if (!cheats.patchesSupported) return
        cheats.patchSet = cheats.patchSet.afterReset()
        cheats.publishPatches()
        cheats.applyPatches(view)
    }

    override val adjustingButtons: Boolean get() = skinEdit.shown
    internal val skinEdit = SkinEditOverlay(this, padLayout, menu, saves)

    override fun quitGame(chosen: Boolean, autoState: Boolean) = quitWithAutoState(chosen, autoState)

    override fun openSwitcher() = switcher.open()

    /**
     * The second-screen panel's All options: the in-game menu on its Options page (opened for it when closed). Not while
     * the DS wireless is on: the reduced menu has no Options, and a menu opened in a room starts the cap.
     */
    private fun openMenuPage(block: (InGameMenuModel) -> Unit) {
        if (quitting || !gameReady || wireless.dsWireless || kids.kidsSettingsHidden) return
        if (!menuOpen) menu.toggleMenu()
        withMenu(block)
    }

    internal fun openOptions() = openMenuPage { it.openOptions() }
    internal fun openShaderPicker() = openMenuPage { it.openShaderPicker() }
    override fun relayoutPad() = padLayout.applyLayout(resources.configuration.orientation)

    /**
     * [relayoutPad] for a change a pad press made (a menu row): posted, since the pad view whose press made it is still
     * dispatching it, and the menu router arms that press's repeat only after this returns. The rebuilt pad never sends
     * the press's release, so the repeat is stopped here, or it would keep cycling the row.
     */
    override fun relayoutPadAfterPress() {
        findViewById<FrameLayout>(R.id.root).post {
            if (menuOpen) menu.menuRouter.releaseAll()
            relayoutPad()
        }
    }
    override fun withMenu(block: (InGameMenuModel) -> Unit) = menu.updateModel(block)
    override fun withMenuIf(pred: (InGameMenuModel) -> Boolean, block: (InGameMenuModel) -> Unit) { menu.menuModel?.takeIf(pred)?.let { block(it); menu.menuState.value = it.state } }

    override fun publishMenuShaders() = menu.updateModel(menu::publishShaders)

    override val shaderNative: Boolean get() = ShaderOptions.usesNative(renderer.shaderValues)

    override fun onShaderInputChanged() {
        if (res3d.applies()) res3d.offer(sizeChange = false)
    }

    // SwanStation switches renderer only on a restart, so the launch's renderer is the one drawing.
    override val wholePictureScale: Int?
        get() = res3d.value?.let { n ->
            res3d.console?.handedScale(n, launchCoreValues[Res3dConsole.SWANSTATION_RENDERER],
                appliedCoreValues[Res3dConsole.SWANSTATION_DOWNSAMPLE] ?: launchCoreValues[Res3dConsole.SWANSTATION_DOWNSAMPLE])
        }

    override fun publishMenuFrontend() = menu.updateModel(menu::publishFrontend)
    override fun publishMenuButtonMap() = withMenu(menu::publishButtonMap)
    internal val gameContainer: FrameLayout get() = findViewById(R.id.gameContainer)

    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")   // raw: the key as it came, before SystemButtonKeys.translate
    override fun dispatchKeyEvent(raw: KeyEvent): Boolean {
        kids.kidsInputSeen()
        care.input()
        val event = SystemButtonKeys.translate(this, raw)   // a bound SELECT / START / MENU button as its role, first
        val code = event.keyCode
        // The Adjust buttons editor is touch-driven: Back / B leave it, every other key waits (the menu under it and the
        // paused game get none).
        if (skinEdit.shown) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_BUTTON_B)) skinEdit.skinEditBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        kids.kidsInputSeen()
        care.input()
        return super.dispatchTouchEvent(event)
    }

    /** Sticks go nowhere under the Adjust buttons editor. */
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        kids.kidsInputSeen()
        care.input()
        return skinEdit.shown || super.dispatchGenericMotionEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean = input.onGenericMotionEvent(event)
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = input.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = input.onKeyUp(keyCode, event)
    internal fun superGenericMotionEvent(event: MotionEvent?): Boolean = super.onGenericMotionEvent(event)
    internal fun superKeyDown(keyCode: Int, event: KeyEvent): Boolean = super.onKeyDown(keyCode, event)
    internal fun superKeyUp(keyCode: Int, event: KeyEvent): Boolean = super.onKeyUp(keyCode, event)

    /**
     * [LaunchPipeline]'s view of this screen: the only way in to the state the launch settles, so those setters stay
     * private here. Every member reads or writes this activity's own, so nothing is copied or applied later.
     */
    private inner class LaunchState : LaunchHost {
        private val game = this@GameActivity
        override val lifecycle: Lifecycle get() = game.lifecycle
        override val activity: ComponentActivity get() = game
        override val input get() = game.input
        override val padLayout get() = game.padLayout
        override val renderer get() = game.renderer
        override val dual get() = game.dual
        override val shortcuts get() = game.shortcuts
        override val saves get() = game.saves
        override val wii get() = game.wii
        override val cheats get() = game.cheats
        override val n3dsSync get() = game.n3dsSync
        override val wiiuMotion get() = game.wiiuMotion
        override val res3d get() = game.res3d
        override val gameNetplay get() = game.gameNetplay
        override val speed get() = game.speed
        override val settings get() = game.settings
        override val refs get() = game.refs
        override val gameRumble get() = game.gameRumble
        override val launchRecords get() = game.launchRecords
        override val launchId get() = game.launchId
        override val intentTag get() = game.intentTag
        override val intentTitle get() = game.intentTitle
        override val netplay get() = game.netplay
        override val achievements get() = game.achievements
        override val focusPaused get() = game.focusPaused
        override val gameReady get() = game.gameReady
        override val menuOpen get() = game.menuOpen
        override val quitting get() = game.quitting
        override val isDolphin get() = game.isDolphin
        override val isDc get() = game.isDc
        override val isN3ds get() = game.isN3ds
        override val retroView get() = game.retroView

        override var dataRoot by game::dataRoot
        override var overlayRoots by game::overlayRoots
        override var shaderRoots by game::shaderRoots
        override var paths by game::paths
        override var gameTag by game::gameTag
        override var gameCoreId by game::gameCoreId
        override var playerCount by game::playerCount
        override var rumbles by game::rumbles
        override var canRewind by game::canRewind
        override var canSaveStates by game::canSaveStates
        override var padMap by game::padMap
        override var buttonMap by game::buttonMap
        override var segaPad by game::segaPad
        override var segaHeader by game::segaHeader
        override var n3dsTitle by game::n3dsTitle
        override var n3dsNew by game::n3dsNew
        override var ndsRenderMode by game::ndsRenderMode
        override var ndsFellBack by game::ndsFellBack
        override var launchedDriver by game::launchedDriver
        override var graphicsForcedOptions by game::graphicsForcedOptions
        override var frontendValues by game::frontendValues
        // Read at each use, not bound here: this is built before [wireless].
        override var downloadPlayLayout: Map<String, String>?
            get() = game.wireless.downloadPlayLayout
            set(value) { game.wireless.downloadPlayLayout = value }
        override var configStore by game::configStore
        override var configSource by game::configSource
        override var lockedOptions by game::lockedOptions
        override var storedValues by game::storedValues
        override var launchCoreValues by game::launchCoreValues
        override var restartOnlyOptions by game::restartOnlyOptions
        override var forcedOptions by game::forcedOptions
        override var hiddenValues by game::hiddenValues
        override var descriptorDefaults by game::descriptorDefaults

        override fun onViewCreated(view: GLRetroView) { game.retroView = view }
        override fun onGameReady() { game.gameReady = true }
        override fun startCoreWatchdog(core: CoreDescriptor?, stalledMillis: () -> Long) {
            val limit = { CoreWatchdog.limitFor(core, game.gameReady) }
            game.coreWatchdog = CoreWatchdog(stalledMillis, limit, onHung = { onCoreHung(it) }).also { it.start() }
        }
        override fun startGameTime(rec: GameTimeRecorder) {
            game.gameTime = rec
            // Ready while stopped (onStop already ran): close it at once, as onStop would; onStart resumes it.
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) rec.pause()
            startGameTimeTicker(rec)
        }

        override fun fail(message: String, title: String) = game.fail(message, title)
        override suspend fun confirmNotice(message: String) = game.dialogs.confirmNotice(message)
        override fun relaunchOnGles(record: Boolean, notice: String) = game.relaunchOnGles(record, notice)
        override fun relaunchOnSystemDriver() = game.relaunchOnSystemDriver()
        override fun clearDriverMarkerLater() = game.clearDriverMarkerLater()
        override fun markDriverLaunch(marker: String) = game.driverMarker.mark(marker)
        override fun clearDriverLaunchMarker() { game.driverMarker.clear() }
        override fun quitGame(chosen: Boolean, autoState: Boolean) = game.quitWithAutoState(chosen, autoState)
        override fun toast(msg: String) = game.toast(msg)
        override fun isLandscape() = game.isLandscape()
        override fun screenClass() = game.screenClass()
        override fun relayoutPad() = game.relayoutPad()
        override fun dropPadProfile() = game.dropPadProfile()
        override fun applyFrontend(values: Map<String, String>) = game.applyFrontend(values)
        override fun sendSegaPad(setting: String) = game.sendSegaPad(setting)
        override fun offerLayoutTip() = game.offerLayoutTip()
        override fun ensureNotificationsView() = game.notices.ensureNotificationsView()
        override fun launchNotice(msg: String) = game.notices.launchNotice(msg)
        override fun publishMenuFrontend() = game.publishMenuFrontend()
        override fun publishMenuShaders() = game.publishMenuShaders()
        override fun withMenu(block: (InGameMenuModel) -> Unit) = game.withMenu(block)
        override fun publishNds3d(model: InGameMenuModel) = game.publishNds3d(model)
        override fun prepareAchievements(tag: String, romFileName: String, content: ContentRef, inner: File?) =
            game.ra.prepareAchievements(tag, romFileName, content, inner)
        override fun onAchievementEvent(e: RaEvent) = game.ra.onAchievementEvent(e)
        override fun showCoreMessage(m: GLRetroView.CoreMessage) = game.notices.showCoreMessage(m)
        override fun onCoreTextInput(t: GLRetroView.TextInput) = game.dialogs.onCoreTextInput(t)
    }
}

/** These options with a second-screen [split]'s fixed ones in place of the same keys; unchanged without one. */
internal fun List<Variable>.withN3dsSplit(split: Map<String, String>?): List<Variable> =
    if (split == null) this else filterNot { it.key in split } + split.map { (k, v) -> Variable(k, v) }

internal enum class FocusPauseStep { PAUSE, RESUME, NONE }

/**
 * What a focus pause needs once Pause when unfocused may have changed: one made under the old value ends when the
 * setting is off or the window is the top one again; a playing game that is not the top one pauses when it is on. Not yet
 * [resumed]: no pause; the focus change that follows onResume decides.
 */
internal fun focusPauseStep(focusPaused: Boolean, topResumed: Boolean, pauseWhenUnfocused: Boolean, resumed: Boolean): FocusPauseStep =
    when {
        focusPaused && (!pauseWhenUnfocused || topResumed) -> FocusPauseStep.RESUME
        !focusPaused && pauseWhenUnfocused && !topResumed && resumed -> FocusPauseStep.PAUSE
        else -> FocusPauseStep.NONE
    }

/** The game held in a room, by the menu or another window's focus: the others wait, so the cap counts ([DsMenuCap]). */
internal fun dsHeldInRoom(menuOpen: Boolean, focusPaused: Boolean, quitting: Boolean, inRoom: Boolean): Boolean =
    (menuOpen || focusPaused) && !quitting && inRoom

/**
 * How long from now until a quit's frozen menu says it is saving, [sinceChosenMs] after the quit began; null: never
 * (not the player's own quit from the open menu, or no save state is written). A wait already over is 0.
 */
internal fun quitSavingWaitMs(chosen: Boolean, menuOpen: Boolean, stateWritten: Boolean, sinceChosenMs: Long, noticeAfterMs: Long): Long? =
    if (chosen && menuOpen && stateWritten) (noticeAfterMs - sinceChosenMs).coerceAtLeast(0L) else null

/**
 * A brief notice goes on the in-game overlay only where it will be seen: the overlay exists ([overlayUp]), the screen is
 * in view with nothing over its notices ([shown]), and the screen is not about to go ([leaving]). Else Android's toast, which outlives the screen.
 */
internal fun noticeInGame(overlayUp: Boolean, shown: Boolean, leaving: Boolean): Boolean = overlayUp && shown && !leaving
