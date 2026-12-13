package com.nxredux.mobile.runner

import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.BatteryManager
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.R
import com.nxredux.mobile.achievements.sortedBy
import com.nxredux.mobile.cheats.CheatSet
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.gametime.GameTimeService
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.layout.CoreFrame
import com.nxredux.mobile.launcher.TopScreenCover
import com.nxredux.mobile.launcher.TopScreenTaken
import com.nxredux.mobile.options.BottomScreenOptions
import com.nxredux.mobile.options.FrontendSettings
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsScreen
import com.nxredux.mobile.options.NdsSettings
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.options.WiiuOptions
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_ART_PATH
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_GAME_PATH
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_TITLE
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.skin.PanelSpot
import com.nxredux.mobile.skin.PlacedGlass
import com.nxredux.mobile.skin.SkinDual
import com.nxredux.mobile.ui.nx.GamePanel
import com.nxredux.mobile.ui.nx.GamePanelEvent
import com.nxredux.mobile.ui.nx.GamePanelHeader
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.ui.nx.GamePanelModel
import com.nxredux.mobile.ui.nx.GamePanelState
import com.nxredux.mobile.ui.nx.GamePanelTab
import com.nxredux.mobile.ui.nx.InGameMenuModel
import com.nxredux.mobile.ui.nx.LocalControllerConnected
import com.nxredux.mobile.ui.nx.LocalInSkin
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxOptionText
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.LocalWindowSize
import com.nxredux.mobile.ui.nx.MenuEffect
import com.nxredux.mobile.ui.nx.NxTheme
import com.nxredux.mobile.ui.nx.PanelPill
import com.nxredux.mobile.ui.nx.nxColorsFor
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.ScreenRect
import com.swordfish.libretrodroid.ScreenRegion
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin
import android.media.AudioManager
import com.nxredux.mobile.options.ShaderBrowse
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.ui.nx.QuickSetting
import com.nxredux.mobile.ui.nx.Shortcut
import kotlin.math.roundToInt

/**
 * What [DualScreenController] needs from [GameActivity]: the activity (the presentation, the panel's window, the
 * orientation lock), the game's state and flags (owned there: read, never copied), and the in-game menu, which the panel
 * shares its effects and data with.
 */
internal interface DualScreenHost : GameScreenHost {
    val settings: AndroidAppSettings
    val frontendValues: Map<String, String>
    /** The config's resolved values (launch, or the last restore): the 3DS swap values leaving split puts back. */
    val storedValues: Map<String, String>
    val gameReady: Boolean
    val resumePending: Boolean
    val menuOpen: Boolean
    val isNds: Boolean
    val isN3ds: Boolean
    val netplayNow: NetplaySession?
    /** The netplay session ended and the game plays on alone (or, Cable Link, stopped on Quit). */
    val netplayEnded: Boolean
    /** A DS or 3DS game's wireless, or PSP's ad hoc, on the automatic route: played as a session. */
    val dsWireless: Boolean
    /** Where a DS or 3DS game's wireless stands ("linked with 1 device"); null where it says nothing. */
    val localWirelessNow: String?
    /** A netplay session or a DS game's wireless: the panel hides what would break it (touch, speed, Reset, slots, Cheats, Players). */
    val sessionLocked: Boolean
    /** Kids Mode hides the game's settings from a kid: no Settings tab. */
    val kidsSettingsHidden: Boolean
    val achievements: AchievementsBridge?
    /** The game's cheats (toggled through [handleMenuEffect]), whether the core takes any, and their folder: the Cheats tab. */
    val cheatsSupported: Boolean
    val cheatSet: CheatSet
    val cheatsFolder: String
    /** The game's patch switches (toggled through [handleMenuEffect]) and whether it has the Patches tab. */
    val patchesSupported: Boolean
    val patchSet: Ps2PatchSet
    /** A GameCube / Wii game's 60 FPS and widescreen codes are in the Patches tab, not Cheats ([InGameMenuHost.dolphinPatchCodes]). */
    val dolphinPatchCodes: Boolean
    val launchNotes: DolphinPatches.LaunchNotes?
    /** The in-game menu's view while it is open (the panel on main takes its place). */
    val menuView: ComposeView?
    fun layoutTag(): String
    fun menuLayoutParams(orientation: Int, overPanel: Boolean, glass: Boolean): FrameLayout.LayoutParams
    fun isLandscape(): Boolean
    fun syncN3dsCore()
    /** The panel's Players and Cheats rows act as the in-game menu's own effects ([MenuEffect]). */
    fun handleMenuEffect(effect: MenuEffect)
    /** The touch buttons the panel shows a tile for ([GamePanelModel.panelTouchActions]). */
    fun panelTouchActions(): List<ShortcutAction>
    /** A touch button's tile pressed or let go; Save and Load on [slot] (null: the last used one). */
    fun onPanelTouch(action: ShortcutAction, down: Boolean, slot: Int?)
    /** The save-state slot last saved to or loaded; null until read. */
    val lastSlotCache: Int?
    /** The frontend keys the game's layout holds (the in-game menu shows them locked). */
    fun menuLocked(): Set<String>
    /** The panel's All options: the in-game menu, on its Options page. */
    fun openOptions()
    /** The Settings tab's Shader row: the in-game menu opens on its shader picker. */
    fun openShaderPicker()
    /** The save-state slots as the in-game menu shows them; empty where the game has none. */
    val slotsUi: androidx.compose.runtime.State<List<com.nxredux.mobile.ui.nx.SlotUi>>
    /** Runs [block] on the open in-game menu, if any, and redraws it. */
    fun withMenu(block: (InGameMenuModel) -> Unit)
    /** The open in-game menu moves to the display it belongs on now ([menuOnSecond]). */
    fun placeMenu()
    /** The Fast forward / Rewind tiles' live state ([SpeedController.tiles]); null rewind: no Rewind tile. */
    fun speedTiles(): Pair<Boolean, Boolean?>
    /** The fast-forward speed (its Max fast forward option), shown on the Fast forward tile. */
    fun ffSpeed(): Int
    /** The Mic tile's state (the pad's mic button shown): null where this isn't a mic console. */
    fun micTile(): Boolean?
    /** The Reset tile: reset always asks first, so the in-game menu opens on its Reset dialog. */
    fun askReset()
    /** Screen care: a touch on the second display. */
    fun careInput()
    /** Screen care: the second display's window came; it takes the current offset and dim. */
    fun careAdopt(layer: CareLayer)
}

/**
 * The second display (DualScreen): its presentation and surface, which display the picture is on, the landscape lock,
 * the 3DS core's split options, and the game panel (on the second display, or on main while the picture is on the
 * second one) with the data it shares with the in-game menu's panel: the discs, the play time and the header's clock.
 */
internal class DualScreenController(
    private val owner: DualScreenHost,
    private val input: GameInputRouter,
    private val padLayout: PadLayoutController,
    private val renderer: FrontendRenderer,
) {

    private val activity get() = owner.activity
    private val resources get() = owner.activity.resources
    private val intent get() = owner.activity.intent
    private val isFinishing get() = owner.activity.isFinishing
    private val isDestroyed get() = owner.activity.isDestroyed
    private var requestedOrientation: Int
        get() = owner.activity.requestedOrientation
        set(value) { owner.activity.requestedOrientation = value }
    private fun <T : View> findViewById(id: Int): T = owner.activity.findViewById(id)
    private val lifecycle get() = owner.lifecycle
    private val lifecycleScope get() = owner.lifecycleScope
    private fun menuLayoutParams(orientation: Int, overPanel: Boolean = false, glass: Boolean = false) = owner.menuLayoutParams(orientation, overPanel, glass)

    /** The display an app the player opened holds ([GameActivity.EXTRA_LEAVE_DISPLAY]); let go of by [useTakenScreen]. */
    private var leave = Display.INVALID_DISPLAY
    val secondScreens by lazy {
        leave = intent.getIntExtra(GameActivity.EXTRA_LEAVE_DISPLAY, Display.INVALID_DISPLAY)
        SecondScreens(activity, hostDisplay = ::gameDisplayId, taken = { it == leave })
    }

    /** An app holds a display the game would use as its second screen. */
    fun screenTaken(): Boolean =
        leave != Display.INVALID_DISPLAY && activity.getSystemService(android.hardware.display.DisplayManager::class.java)?.getDisplay(leave) != null

    /**
     * Use top screen: the game takes the app's display after all, and the menu takes it back once the game ends. A cover
     * in front of the app stops it and its sound under the game's picture; the game keeps the front, or it would pause as
     * unfocused.
     */
    fun useTakenScreen() {
        if (leave == Display.INVALID_DISPLAY) return
        TopScreenCover.cover(activity, leave, front = activity, quiet = true)
        leave = Display.INVALID_DISPLAY
        TopScreenTaken.mark(activity)
        secondScreens.refresh()
    }

    /** The display the game's window is on now (a monitor or DeX: not the default one). */
    private fun gameDisplayId(): Int =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) activity.display?.displayId ?: Display.DEFAULT_DISPLAY
        else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay.displayId
    var presentation: SecondScreenPresentation? = null
        private set
    private var secondSurface: SecondSurface? = null   // the presentation's surface
    private var pushedSecondSurface: SecondSurface? = null   // what the GL thread was last handed ([pushSecondSurface])
    var dualMode = DualMode.OFF
        private set
    private var panelUp = false                  // the panel is flipped up over the DS/3DS screen (session only)
    // The panel is flipped up over the DS / 3DS touch screen on the skin's two-screen board, no second display (session only).
    private var boardPanelUp = false

    /** The DS / 3DS touch screen on the skin's two-screen board with no second display ([PadLayoutController.boardTouchGlass]). */
    private fun boardTouchGlass(): PlacedGlass? = padLayout.boardTouchGlass().takeIf { dualMode == DualMode.OFF }

    /** The Panel pill's tap: the panel over the touch screen, in the board's glass or on the dual screen ([panelUp]). */
    private fun flipPanelUp() {
        if (boardTouchGlass() != null) { boardPanelUp = true; syncPanel() } else { panelUp = true; syncDual() }
    }

    /** The Game pill's tap (or the game running again): the touch screen back, wherever the panel was flipped up. */
    private fun flipPanelDown() {
        if (boardPanelUp) { boardPanelUp = false; syncPanel() }
        if (panelUp) { panelUp = false; syncDual() }
    }
    var pictureOn = PictureOn.MAIN       // the wider display: the picture there, touch things on the other
        private set
    var n3dsPicture = NdsScreen.TOP      // the 3DS screen on the picture screen while split (session only)
        private set
    private var orientationBeforeDual: Int? = null   // requestedOrientation before the second screen locked landscape
    // The game panel on the second display (PANEL, PANEL_UP), or on main while the picture is on the second one: its tab
    // and what it draws ([panelState], rebuilt by [refreshDualPanel] while it is up).
    var dualPanelTab = GamePanelTab.SHORTCUTS
    /** The achievement the panel's Achievements tab shows in full in place of its list; null for the list. */
    private var dualAchievement: Int? = null
    private val dualPanel = mutableStateOf<GamePanelState?>(null)
    private var panelWasShown = false            // at the last syncPanel: it re-reads the discs as the panel comes up
    // The game panel's data, shared by the in-game menu's panel and the dual-screen one.
    var discs: Pair<Int, Int>? = null    // the core's (current disc 0-based, count), once asked ([refreshDiscs])
    private var playTotalMs = 0L                 // this game's total play time before this launch ([readPlayTotal], once)
    var panelClockJob: Job? = null       // the header's minute tick while a panel shows ([syncPanelClock])
    // The header's clock text and battery level, read once a minute (the first header of each minute) for every refresh.
    private var panelClockMinute = -1L
    private var panelClock = ""
    private var panelBattery: Int? = null
    // The panel (or the Panel pill) in the game's own window, while the picture is on the second display.
    private var mainPanelHost: FrameLayout? = null
    val mainPanel = mutableStateOf<(@Composable () -> Unit)?>(null)
    private val mainPanelPill = mutableStateOf(false)
    // Where the panel is ([SkinDual.panelSpot]), and the skin glass it fills on main ([PanelSpot.SKIN_GLASS]).
    private var panelSpot = PanelSpot.NONE
    private val mainPanelGlass = mutableStateOf<PlacedGlass?>(null)
    @Volatile var n3dsSwapBeforeSplit: Map<String, String>? = null   // 3DS swap values the split replaced (GL thread)
    private var presentationShape: DisplayShape? = null   // the second display's size and density the window was made for

    /**
     * 3DS entering split (or half-folding, [GameActivity.syncN3dsCore]): notes the swap values the core runs now (an unsaved
     * menu change included), queued ahead of the split's own, so leaving split can put them back. A launch straight into
     * split noted the stored ones instead; values already noted (the other of the two holds them) are kept.
     */
    fun captureN3dsSwap() {
        val view = owner.retroView ?: return
        if (owner.netplayNow?.locksOptions == true) return   // no core option changes mid-session, so none to undo
        view.queueEvent {
            if (n3dsSwapBeforeSplit != null) return@queueEvent
            n3dsSwapBeforeSplit = runCatching {
                LibretroDroid.getVariables().filter { it.key in DualScreen.N3DS_SWAP_KEYS && it.value != null }
                    .associate { it.key!! to it.value!! }
            }.onFailure { NxLog.w(TAG_LOG, "reading the 3DS swap options failed", it) }.getOrNull()
        }
    }

    /**
     * 3DS leaving split (or its pad skin): the swap values from before it ([captureN3dsSwap]) and the orientation's
     * proportion are back.
     */
    fun restoreN3dsScreen() {
        val view = owner.retroView ?: return
        if (owner.netplayNow?.locksOptions == true) return
        val stored = owner.storedValues
        val proportion = N3dsOptions.stackedSmallProportion(
            owner.frontendValues, owner.isLandscape(), renderer.ndsControllerMode(), activity.screenClass(), false, renderer.n3dsPictureSpace,
        )
        renderer.n3dsProportion = proportion
        view.queueEvent {
            val vars = DualScreen.n3dsSwapRestore(n3dsSwapBeforeSplit, stored).map { (k, v) -> Variable(k, v) } +
                Variable(N3dsOptions.STACKED_SMALL_PROPORTION, proportion)
            n3dsSwapBeforeSplit = null
            runCatching { view.updateVariables(*vars.toTypedArray()) }.onFailure { NxLog.w(TAG_LOG, "restoring the 3DS screen options failed", it) }
        }
    }

    /** The GL thread draws on the second display: split, and the picture there with the panel on main ([pictureOn]). */
    private fun secondDraws(mode: DualMode = dualMode, picture: PictureOn = pictureOn): Boolean =
        mode == DualMode.SPLIT || (picture == PictureOn.SECOND && (mode == DualMode.PANEL || mode == DualMode.PANEL_UP))

    /** Where the open in-game menu draws: in the panel while it is up on the other display from the picture ([DualMenu]). */
    fun menuHost(): MenuHost = DualMenu.menuHost(dualMode, panelShown())

    /**
     * The in-game menu draws on the second display: in the panel there (the picture here), or over the picture there
     * (the DS / 3DS picture screen while split).
     */
    /** The second display's size while the whole picture is drawn there, before any frame (the launch's 3D scale); else null. */
    fun secondPictureDisplay(): Pair<Int, Int>? =
        presentationShape?.takeIf { dualMode != DualMode.OFF && pictureOn == PictureOn.SECOND }?.let { it.width to it.height }

    // A shader preview over the touch screen ([previewOnTouch]): its strip on this display, over the touch screen it shades.
    fun menuOnSecond(): Boolean = !previewLowered && DualMenu.menuOnSecond(menuHost(), dualMode, pictureOn, presentation != null)

    /** Shows [content] as the in-game menu on the second display; null takes it away. */
    fun showMenuOnSecond(content: (@Composable () -> Unit)?) { presentation?.showMenu(content) }

    /** The second display's surface while the GL thread draws on it (split, or the picture there); else null. */
    fun drawnSecondSurface(): SecondSurface? = pushedSecondSurface?.takeIf { it == secondSurface && secondDraws() }

    /** The panel fills the game's window on main (the picture is on the second display). */
    fun mainPanelShown(): Boolean = mainPanel.value != null

    /** The panel fills the game's whole window on main (not a skin's glass): it hides the pad, the menu opens over it. */
    fun mainPanelCoversWindow(): Boolean = mainPanel.value != null && mainPanelGlass.value == null

    /** Main shows no game picture: the panel modes with the picture on the second display. */
    fun mainShowsNoPicture(): Boolean =
        presentation != null && pictureOn == PictureOn.SECOND && (dualMode == DualMode.PANEL || dualMode == DualMode.PANEL_UP)

    /**
     * The DS/3DS screens cut for the second display, in px of its surface: split, the screen not on main; with the picture
     * there, its DS screen alone (panel up, [DualScreen.ndsPanelUp]). Empty when it draws nothing, has no surface, or (split) the DS frame
     * is not the plain stack; null when it draws the whole frame instead ([secondRegions]). [g]: the game geometry.
     */
    fun secondDsRegions(g: FloatArray, map: ScreenMap?): List<NdsRegion>? {
        val surface = secondSurface
        if (!secondDraws() || surface == null || surface.width <= 0 || surface.height <= 0) return emptyList()
        val sw = surface.width.toFloat()
        val sh = surface.height.toFloat()
        val dsFrame = owner.isNds && (map != null || NdsLayout.isDsFrame(g[0].roundToInt(), g[1].roundToInt()))
        val wiiuFrame = isWiiu && WiiuLayout.isWiiuFrame(g[0].roundToInt(), g[1].roundToInt())
        return when {
            // Not the plain DS stack (no frame yet, or another layout): main draws it whole, so nothing is cut for here.
            dualMode == DualMode.SPLIT && owner.isNds -> if (!dsFrame) emptyList() else splitScreen(sw, sh).withMap(map)
            dualMode == DualMode.SPLIT && owner.isN3ds -> splitScreen(sw, sh).withMap(map)
            dualMode == DualMode.SPLIT && isWiiu -> if (!wiiuFrame) emptyList() else splitScreen(sw, sh)
            dualMode == DualMode.PANEL_UP && wiiuFrame -> DualScreen.wiiuScreen(sw, sh, WiiuOptions.settings(owner.frontendValues).big)
            dualMode == DualMode.PANEL_UP && dsFrame -> DualScreen.ndsPanelUp(sw, sh, NdsSettings.parse(owner.frontendValues)).withMap(map)
            else -> null
        }
    }

    private val isWiiu: Boolean get() = WiiuOptions.appliesTo(owner.layoutTag())

    /** Split: the screen the picture display shows (the DS's or Wii U's big screen, the 3DS's picture screen). */
    private fun splitPicture(): NdsScreen = when {
        owner.isN3ds -> n3dsPicture
        isWiiu -> WiiuOptions.settings(owner.frontendValues).big
        else -> NdsSettings.parse(owner.frontendValues).big
    }

    /** Split: the DS / 3DS / Wii U screen not on main, placed on a [sw] x [sh] second surface (sources of the plain stack). */
    private fun splitScreen(sw: Float, sh: Float): List<NdsRegion> = when {
        owner.isNds -> DualScreen.ndsScreen(sw, sh, DualScreen.splitMain(splitPicture(), pictureOn).other)
        isWiiu -> DualScreen.wiiuScreen(sw, sh, DualScreen.splitMain(splitPicture(), pictureOn).other)
        else -> DualScreen.n3dsScreen(sw, sh, DualScreen.splitMain(splitPicture(), pictureOn).other)
    }

    /**
     * Split with the picture on the second display, the DS / 3DS screen drawn there (px of its surface), the frame taken
     * as the plain stack a game starts with: known before any frame, for the resume cover. Null otherwise, or before the
     * surface is there.
     */
    fun splitPictureScreens(): List<NdsRegion>? {
        if (dualMode != DualMode.SPLIT || pictureOn != PictureOn.SECOND || presentation == null || !DualScreenConsole.appliesTo(owner.layoutTag())) return null
        val surface = secondSurface?.takeIf { it.width > 0 && it.height > 0 } ?: return null
        return splitScreen(surface.width.toFloat(), surface.height.toFloat())
    }

    /** The second display's mode is not the one [dualModeNow] wants yet (its window or display still coming or going). */
    fun dualSettling(): Boolean = dualModeNow() != dualMode

    /** The second display's layer for a resume's screenshot, over its surface ([SecondScreenPresentation.coverLayer]). */
    fun coverLayer(): FrameLayout? = presentation?.coverLayer

    /** Called once the second display's window, surface, mode or picture screen may have changed (the resume cover follows). */
    var onSecondChanged: (() -> Unit)? = null

    /**
     * What the second display draws (dst 0..1 of its surface): the DS/3DS screens cut for it ([ds], from [secondDsRegions]),
     * or with the picture there and nothing cut, the whole frame fitted (3DS panel up, a regular game). Empty when it draws
     * nothing or has no surface. [g]: the game geometry.
     */
    fun secondRegions(g: FloatArray, ds: List<NdsRegion>?): List<ScreenRegion> {
        val surface = secondSurface ?: return emptyList()
        val sw = surface.width.toFloat()
        val sh = surface.height.toFloat()
        return ds?.map { NdsOptions.shaded(it, owner.frontendValues).toScreenRegion(sw, sh) } ?: listOfNotNull(wholeFrameRegion(sw, sh, g))
    }

    /**
     * The whole core frame fitted at the game's aspect on a [w] x [h] surface, shaded, taking touch as the main screen's
     * whole picture does: the core decides what a touch means (Wii's pointer; the touch screen within Azahar's or
     * melonDS's own frame). Null before the first frame.
     */
    private fun wholeFrameRegion(w: Float, h: Float, g: FloatArray): ScreenRegion? {
        val dst = wholeFrame(w, h, g) ?: return null
        return ScreenRegion(
            src = ScreenRect(0f, 0f, 1f, 1f),
            dst = dst.normalisedIn(w, h),
            shaded = true,
            touch = true,
        )
    }

    /** The whole core frame placed on a [w] x [h] surface by Screen Scaling (px of it); null before the first frame or with no room. */
    private fun wholeFrame(w: Float, h: Float, g: FloatArray): PxRect? {
        if (g[0] <= 0f || g[1] <= 0f) return null
        val frame = CoreFrame(g[0], g[1], g[2], rotated = abs(sin(g[3])) > 0.5f)
        val s = FrontendSettings.parse(owner.frontendValues)
        return DualScreen.scaledFrame(w, h, frame, s.scaling, s.offsetX, s.offsetY).takeIf { it.width > 0f && it.height > 0f }
    }

    /**
     * Where the second display draws the whole frame (px of its surface) when it does ([secondDsRegions] null: the 3DS
     * picture there with the panel on main); null otherwise. [g]: the game geometry.
     */
    fun secondWholeFrame(g: FloatArray): PxRect? {
        val surface = secondSurface ?: return null
        if (!secondDraws() || secondDsRegions(g, renderer.screenMap) != null) return null
        return wholeFrame(surface.width.toFloat(), surface.height.toFloat(), g)
    }

    /**
     * 3DS SWAP (the skin's SWAP, SELECT + L, a pad's left-stick click) [down] or up: split, a press swaps the displays and the core
     * never sees it (Azahar's own swap would turn its frame under the fixed cuts); panel up, the picture screen with it, so
     * closing the panel finds the same one. False otherwise: Azahar's key.
     */
    fun onN3dsSwapPressed(down: Boolean): Boolean {
        if (!owner.isN3ds || (dualMode != DualMode.SPLIT && dualMode != DualMode.PANEL_UP)) return false
        if (down) swapN3dsDisplays()
        return true
    }

    /** 3DS split: SWAP moves the bottom screen to the other display (an in-session state; the core's layout stays). */
    private fun swapN3dsDisplays() {
        n3dsPicture = n3dsPicture.other
        renderer.relayoutFrontend()
    }

    /** What the second display is for now: a qualifying display, the setting on, and the game (DS/3DS split, else the panel). */
    fun dualModeNow(): DualMode {
        val tag = owner.layoutTag()
        return DualScreen.mode(
            secondScreens.current.value != null, owner.settings.secondScreen,
            DualScreenConsole.appliesTo(tag), panelUp,
        )
    }

    /**
     * Follows the second display, the setting and the panel: shows or dismisses the presentation, sets the 3DS core's
     * screen options for the new mode, and lays both displays out again.
     */
    fun syncDual() {
        val wanted = if (isFinishing || isDestroyed) DualMode.OFF else dualModeNow()
        val geometry = owner.retroView?.getGameGeometry()
        val display = secondScreens.current.value.takeIf { wanted != DualMode.OFF }
        // A different display, or the same one at a new size or density: a new window.
        if (presentation?.display?.displayId != display?.displayId || (display != null && shapeOf(display) != presentationShape)) {
            hidePresentation()
            display?.let(::showPresentation)
        }
        // No window on the second display (it went before it showed): nothing is moved onto it, both screens stay here.
        val mode = if (display != null && presentation == null) DualMode.OFF else wanted
        val picture = if (display == null || presentation == null) PictureOn.MAIN else pictureOnNow(display, mode)
        val old = dualMode
        val oldPicture = pictureOn
        val changed = mode != old
        val moved = picture != oldPicture
        dualMode = mode
        pictureOn = picture
        if (changed || moved) NxLog.i(TAG_LOG, "second screen: $mode, picture on $picture")
        if (changed) lockLandscape(mode != DualMode.OFF)
        // Under a panel on the second display nothing is drawn there; with the picture there, the panel is on main.
        pushSecondSurface()
        syncPanel()
        if ((changed || moved) && owner.isN3ds) {
            // Split and panel up set Azahar's layout and swap options; the other modes put the user's back.
            val forcedBefore = DualScreen.n3dsCoreOptions(old) != null
            val forced = DualScreen.n3dsCoreOptions(mode) != null
            // Under video views the core stays at its unswapped Default and SWAP is the app's: nothing to note or put back.
            if (forced && !forcedBefore && !renderer.n3dsViews) captureN3dsSwap()
            owner.syncN3dsCore()
            if (forcedBefore && !forced && !renderer.n3dsViews) restoreN3dsScreen()
        }
        // A new mode builds the pad again too: the skin comes or goes with it ([SkinDual.skinAllowed]).
        if (changed) padLayout.applyLayout(activity.resources.configuration.orientation)
        renderer.relayoutFrontend(geometry)
        owner.placeMenu()
        onSecondChanged?.invoke()
    }

    /**
     * Which display is the picture screen for [display]: the game's window as landscape (it is locked so while dual)
     * against the display's real size as it is turned now, unless a bottom screen is chosen (the console's Bottom screen,
     * else Settings → Second screen's). [mode]: the mode being set, not the last one (under a skin it decides Auto).
     */
    private fun pictureOnNow(display: Display, mode: DualMode = dualMode): PictureOn {
        val root = findViewById<View>(R.id.root)
        val dm = resources.displayMetrics
        val w = if (root.width > 0) root.width else dm.widthPixels
        val h = if (root.height > 0) root.height else dm.heightPixels
        val real = android.graphics.Point().also { @Suppress("DEPRECATION") display.getRealSize(it) }
        val bottom = BottomScreen.resolve(owner.frontendValues[BottomScreenOptions.KEY], owner.settings.bottomScreen)
        return DualScreen.pictureOn(maxOf(w, h), minOf(w, h), real.x, real.y, bottom, skin = padLayout.dsSkinWanted(mode))
    }

    /**
     * Either display's size changed: a new picture screen lays both out again ([syncDual]).
     */
    fun recheckPictureOn() {
        if (dualMode == DualMode.OFF) return
        val display = presentation?.display ?: return
        if (pictureOnNow(display) != pictureOn) syncDual()
    }

    /** While the second screen is in use the main display stays landscape, either way up; then the previous orientation is back. */
    private fun lockLandscape(lock: Boolean) {
        if (lock) {
            if (orientationBeforeDual == null) orientationBeforeDual = requestedOrientation
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            orientationBeforeDual?.let { requestedOrientation = it }
            orientationBeforeDual = null
        }
    }

    private fun showPresentation(display: Display) {
        val p = SecondScreenPresentation(activity, display)
        p.onSurface = { surface, width, height ->
            secondSurface = surface?.let { SecondSurface(it, width, height) }
            pushSecondSurface(force = true)   // a null waits for the GL thread to drop its EGL surface, before the Surface goes
            renderer.relayoutFrontend()
            onSecondChanged?.invoke()
            if (surface != null) findViewById<View>(R.id.root).post { recheckPictureOn() }   // the display may have turned or resized
        }
        p.theme = panelTheme()
        p.onPanelPill = { panelUp = true; syncDual() }
        p.onInput = { owner.careInput() }
        p.onTouch = { x, y, down ->
            owner.retroView?.let { view ->
                val point = view.mapSecondaryTouch(x, y)
                if (down && point != null) view.sendPointer(point.x, point.y, true) else view.sendPointer(0f, 0f, false)
            }
        }
        // The system dismisses the window itself when the display's metrics change (or it goes): drop it, and look again.
        p.setOnDismissListener {
            if (presentation !== p) return@setOnDismissListener   // hidePresentation's own dismiss
            forgetPresentation(p)
            findViewById<View>(R.id.root).post { syncDual() }
        }
        // The display can go between the listener's report and here.
        try {
            presentationShape = shapeOf(display)
            presentation = p
            p.show()
            p.careLayer?.let { owner.careAdopt(it) }
        } catch (e: WindowManager.InvalidDisplayException) {
            NxLog.w(TAG_LOG, "second screen ${display.displayId} went before its window showed", e)
            presentation = null
            presentationShape = null
        }
    }

    @Suppress("DEPRECATION")   // the display's own metrics, not a window's
    private fun shapeOf(display: Display): DisplayShape =
        android.util.DisplayMetrics().also { display.getRealMetrics(it) }.let { DisplayShape(it.widthPixels, it.heightPixels, it.densityDpi) }

    /**
     * Hands the GL thread the second surface while it draws there ([secondDraws]: split, or the picture there), else takes
     * it away, waiting for the GL thread to drop its EGL surface. Only a change is sent: nothing held, nothing to drop (no
     * wait). A view not running yet gets the surface from the on-ready path. [force] (a surfaceChanged) sends an unchanged
     * surface again: that clears the GL thread's dropped state after an EGL failure.
     */
    fun pushSecondSurface(force: Boolean = false) {
        val view = owner.retroView ?: return
        val want = secondSurface?.takeIf { secondDraws() }
        if ((want == pushedSecondSurface && !force) || (want != null && !view.isAttachedToWindow)) return
        // The second surface's frames are stamped to show at a steady time from a presentation deadline: the shorter of its
        // display's and this one's, the least latency. The Retroid Pocket Nova composes its DisplayPort output on the
        // built-in 120 Hz cadence, so its 60 Hz deadline only added delay; a display with its own clock shows the frame
        // at its next refresh from the stamp either way.
        val second = presentation?.display?.presentationDeadlineNanos ?: 0L
        val own = view.display?.presentationDeadlineNanos ?: 0L
        val deadline = if (want == null) 0L else listOf(second, own).filter { it > 0 }.minOrNull() ?: 0L
        view.setSecondarySurface(want?.surface, want?.width ?: 0, want?.height ?: 0, deadline)
        pushedSecondSurface = want
    }

    /** The GL thread stops drawing on the second surface (waiting for it), and nothing is cut for it. */
    private fun dropSecondSurface() {
        secondSurface = null
        pushSecondSurface()
        owner.retroView?.secondaryRegions = emptyList()
        renderer.secondNdsRegions = emptyList()
        input.positionPen()
    }

    /**
     * [p] is no longer the second display's window: nothing is drawn on it, and a finger held on it lifts in the core (its
     * own up never comes once it is dismissed).
     */
    private fun forgetPresentation(p: SecondScreenPresentation) {
        presentation = null
        presentationShape = null
        dropSecondSurface()
        p.releaseTouch()
        owner.placeMenu()   // a menu that was on that display comes back here
        onSecondChanged?.invoke()
    }

    /** The app's theme (accent, option text size) for the panel, on either display. */
    private fun panelTheme(): @Composable (@Composable () -> Unit) -> Unit {
        val colors = nxColorsFor(owner.settings.accent, owner.settings.secondaryAccent)
        val optionText = owner.settings.optionTextSize.ofListLabel
        return { content -> NxTheme(colors) { CompositionLocalProvider(LocalNxOptionText provides optionText) { content() } } }
    }

    /**
     * The panel follows the mode, on the touch screen ([pictureOn]'s other display): the panel over it in PANEL and
     * PANEL_UP (its discs and play time re-read), the Panel pill over the DS/3DS screen in SPLIT.
     */
    fun syncPanel() {
        val p = presentation
        val onMain = pictureOn == PictureOn.SECOND
        // A skin's glass holds it on main: the fold board's panel glass, or the landscape skin's screen ([SkinDual]).
        // The DS / 3DS two-screen board: its touch screen holds the panel while flipped up, else the Panel pill on its corner.
        val board = boardTouchGlass()
        if (board == null) boardPanelUp = false
        val glass = SkinDual.panelGlass(padLayout.skinPlacement().takeIf { padLayout.skinShown }, dualMode, pictureOn)
            ?: board?.takeIf { boardPanelUp }
        val spot = SkinDual.panelSpot(dualMode, pictureOn, p != null, glass)
        panelSpot = spot
        val shown = panelShown()
        // the board's Game pill is its own, at the window's corner ([syncBoardPill]), not in the panel
        val content = if (shown) panelContent(gamePill = dualMode == DualMode.PANEL_UP, onSecond = spot == PanelSpot.SECOND_DISPLAY) else null
        p?.showPanelPill(dualMode == DualMode.SPLIT && !onMain)
        p?.showPanel(content.takeIf { spot == PanelSpot.SECOND_DISPLAY })
        val wasCovering = mainPanelCoversWindow()
        val oldGlass = mainPanelGlass.value
        showMainPanel(
            content.takeIf { spot == PanelSpot.SKIN_GLASS || spot == PanelSpot.WINDOW },
            pill = p != null && dualMode == DualMode.SPLIT && onMain, glass = glass.takeIf { spot == PanelSpot.SKIN_GLASS },
        )
        placeMainPanelPill()
        syncBoardPill(board != null)
        val inGlass = mainPanelGlass.value
        // The panel's shortcuts stand in for the skin's strip under it (a one-screen game on the fold board).
        padLayout.panelSkinGlass = inGlass
        // The pad went from under the fingers (a panel over the window), or the panel came or moved in a glass beside it:
        // nothing it held may stick.
        if ((mainPanelCoversWindow() && !wasCovering) || (inGlass != null && inGlass.rect != oldGlass?.rect)) input.releaseAllGameInput()
        if (wasCovering != mainPanelCoversWindow()) {
            padLayout.updatePadVisibility()
            owner.menuView?.layoutParams = menuLayoutParams(resources.configuration.orientation, overPanel = mainPanelCoversWindow(), glass = true)
            renderer.relayoutFrontend()   // the main picture stops or starts drawing; the 3D Resolution follows
        }
        // Re-read as it comes up; while up, each RA event, player, disc and setting change refreshes it.
        if (shown && !panelWasShown) {
            refreshDiscs()
        }
        panelWasShown = shown
        if (shown) refreshDualPanel() else dualPanel.value = null
        syncPanelClock()
        owner.placeMenu()   // an open menu follows the skin's bottom and top screens (a relayout, the board gone)
    }

    /** The panel is up, on either display (PANEL, PANEL_UP). */
    fun panelShown(): Boolean = panelSpot != PanelSpot.NONE

    /**
     * The panel ([content]) over the whole game window on main, opaque and taking every touch there; or only the Panel
     * [pill] at the top, the game's touches passing it by. Above the game and the pad, below the in-game menu and the
     * notifications.
     */
    private fun showMainPanel(content: (@Composable () -> Unit)?, pill: Boolean, glass: PlacedGlass? = null) {
        mainPanel.value = content
        mainPanelGlass.value = glass.takeIf { content != null }
        mainPanelPill.value = pill && content == null
        if (content == null && !pill) { mainPanelHost?.visibility = View.GONE; return }
        val host = mainPanelHost ?: FrameLayout(activity).also { host ->
            val theme = panelTheme()
            host.addView(ComposeView(activity).apply {
                setContent {
                    theme {
                        val panel = mainPanel.value
                        when {
                            // in a skin's glass: no cutout to keep clear of (the skin's frame does that)
                            panel != null && mainPanelGlass.value != null ->
                                Box(Modifier.fillMaxSize().background(LocalNxColors.current.background)) { panel() }
                            // a side cutout is in the panel's page inset, as the in-game menu's that takes its place
                            panel != null -> Box(Modifier.fillMaxSize().background(LocalNxColors.current.background)
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Vertical))) { panel() }
                            // Bottom-right, where the panel's Game pill sits (clear of a cutout on those sides): the
                            // two switch pills land on one spot.
                            // Not beside the corner buttons: their row carries it ([cornerPanel]).
                            mainPanelPill.value && !padLayout.cornerShown.value -> PanelPill(
                                "Panel", Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End + WindowInsetsSides.Bottom)).padding(10.dp),
                            ) { flipPanelUp() }
                        }
                    }
                }
            }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            mainPanelHost = host
        }
        host.isClickable = content != null   // the panel's empty parts swallow touches; the pill alone lets them through
        val inGlass = mainPanelGlass.value
        // a skin's glass: the panel fills it, clipped to its rounded corners
        host.clipToOutline = inGlass != null
        host.outlineProvider = inGlass?.let { g ->
            object : android.view.ViewOutlineProvider() {
                override fun getOutline(view: View, outline: android.graphics.Outline) = outline.setRoundRect(0, 0, view.width, view.height, g.corner)
            }
        } ?: android.view.ViewOutlineProvider.BACKGROUND
        host.layoutParams = if (inGlass != null) {
            FrameLayout.LayoutParams(inGlass.rect.width.roundToInt(), inGlass.rect.height.roundToInt(), Gravity.TOP or Gravity.START).apply {
                leftMargin = inGlass.rect.x.roundToInt(); topMargin = inGlass.rect.y.roundToInt()
            }
        } else if (content != null) {
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        } else {
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
        }
        placeMainPanelHost()
        syncMainPanelHost()
    }

    /**
     * The Panel pill alone under a pad skin (a DS split, its touch screen in the skin's screen): at that screen's
     * bottom-right corner, not the window's (over the skin's right-hand buttons); else the window's, as without a skin.
     */
    private fun placeMainPanelPill() {
        val host = mainPanelHost ?: return
        if (mainPanel.value != null || !mainPanelPill.value) return
        val root = findViewById<View>(R.id.root)
        val main = DualScreen.splitMain(splitPicture(), pictureOn)
        val g = SkinDual.splitGlass(padLayout.skinPlacement()?.takeIf { padLayout.skinShown }, main)
        host.layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply {
            if (g != null && root.width > 0) {
                rightMargin = (root.width - (g.x + g.width)).roundToInt().coerceAtLeast(0)
                bottomMargin = (root.height - (g.y + g.height)).roundToInt().coerceAtLeast(0)
            }
        }
        placeMainPanelHost()
    }

    /**
     * Where the main panel's host sits among the root's children: the panel right above gameContainer (under the pad,
     * which it hides anyway); the Panel pill alone, or a panel in a skin's glass, right above the skin's view, and still
     * under the menu and the notifications. Moved only when its place changed.
     */
    fun placeMainPanelHost() {
        val host = mainPanelHost ?: return
        val root = findViewById<FrameLayout>(R.id.root)
        val pillOnly = mainPanel.value == null && mainPanelPill.value
        val inGlass = mainPanel.value != null && mainPanelGlass.value != null
        val current = root.indexOfChild(host)
        // The other children's places as if the host were out of the root.
        fun without(i: Int) = if (current in 0 until i) i - 1 else i
        val game = without(root.indexOfChild(findViewById(R.id.gameContainer)))
        // in a skin's glass: right above the skin's view (which would take its touches), under the menu and the notifications
        val skin = padLayout.skinView?.let { without(root.indexOfChild(it)) } ?: -1
        val target = when {
            inGlass || pillOnly -> maxOf(game, skin) + 1
            else -> game + 1
        }
        if (current == target) return
        if (current >= 0) root.removeView(host)
        root.addView(host, target)
    }

    /**
     * The main panel's host shows with the panel or the pill; but not under the open in-game menu, which then draws the
     * same header and panel in its place (with the list beside it), so the touch screen never shows two.
     */
    fun syncMainPanelHost() {
        boardPillHost?.visibility = if (owner.menuOpen) View.GONE else View.VISIBLE   // the board's pill under no open menu
        val host = mainPanelHost ?: return
        val shown = if (mainPanel.value != null) !owner.menuOpen || menuOnSecond() else mainPanelPill.value
        host.visibility = if (shown) View.VISIBLE else View.GONE
    }

    /** The DS / 3DS board's switch pill ([syncBoardPill]); null off the board. */
    private var boardPillHost: ComposeView? = null
    /** Its word: Panel while the touch screen shows the game, Game while the panel is flipped up over it. */
    private val boardPillGame = mutableStateOf(false)
    /** How far the board's side groups moved in from the window's edge, px ([com.nxredux.mobile.skin.SkinPlacement.sideIn]): the pill follows. */
    private val boardPillIn = mutableStateOf(0f)

    /**
     * On the skin's two-screen board ([boardTouchGlass]) the Panel pill, and the Game pill once the panel is up over the
     * touch screen, at one spot: the window's bottom-right, outside the touch screen, over the skin's shell. Not stepped
     * past a corner camera cutout: that would put it over the skin's small caps. [on]: the board is up; else the pill goes.
     */
    private fun syncBoardPill(on: Boolean) {
        val root = findViewById<FrameLayout>(R.id.root)
        if (!on) { boardPillHost?.let { root.removeView(it) }; boardPillHost = null; return }
        boardPillGame.value = boardPanelUp
        boardPillIn.value = padLayout.skinPlacement()?.sideIn ?: 0f
        if (boardPillHost == null) {
            val theme = panelTheme()
            val view = ComposeView(activity).apply {
                setContent {
                    theme {
                        PanelPill(
                            if (boardPillGame.value) "Game" else "Panel",
                            // as far in from the window's bottom as from its right, the side groups' move in included
                            Modifier.padding(start = 10.dp, top = 10.dp).padding(with(LocalDensity.current) {
                                val m = 10.dp + boardPillIn.value.toDp()
                                PaddingValues(end = m, bottom = m)
                            }),
                        ) { if (boardPillGame.value) flipPanelDown() else flipPanelUp() }
                    }
                }
            }
            boardPillHost = view
            root.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
        }
        placeBoardPill(root)
        syncMainPanelHost()
    }

    /**
     * The board's pill right over the skin's view (which would take its touches) and the panel in its glass, under the
     * menu and the notifications: a new layout adds the skin's view again, over a pill added before it.
     */
    private fun placeBoardPill(root: FrameLayout) {
        val pill = boardPillHost ?: return
        val current = root.indexOfChild(pill)
        fun without(i: Int) = if (current in 0 until i) i - 1 else i
        val under = listOfNotNull(padLayout.skinView, mainPanelHost).map { root.indexOfChild(it) }.filter { it >= 0 }.maxOrNull()?.let { without(it) } ?: return
        val target = under + 1
        if (current == target) return
        if (current >= 0) root.removeView(pill)
        root.addView(pill, target)
    }

    /**
     * The game panel, live on [dualPanel], touch-only; [gamePill]: the DS/3DS Game pill; [onSecond]: on the second
     * display's window. Where the in-game menu opens in its place ([MenuHost.PANEL]), on the menu's page inset, with the
     * window, orientation and skin the menu reads ([menuFrame]); else (one screen's skin glass) without them.
     */
    private fun panelContent(gamePill: Boolean, onSecond: Boolean): @Composable () -> Unit {
        val menuPage = menuHost() == MenuHost.PANEL
        return {
            dualPanel.value?.let { state ->
                if (!menuPage) {
                    GamePanel(state.copy(showGamePill = gamePill), ::onGamePanelEvent)
                } else BoxWithConstraints(Modifier.fillMaxSize()) {
                    val frame = menuFrame(padLayout, onSecond, DpSize(maxWidth, maxHeight))
                    // The menu's controller flag too: it picks the page inset ([nxPageInset]), so the panel's sides are the menu's.
                    CompositionLocalProvider(
                        LocalWindowSize provides frame.window, LocalPortrait provides frame.portrait, LocalInSkin provides (frame.skinGlass != null),
                        LocalControllerConnected provides padLayout.controllerConnected.value,
                    ) {
                        GamePanel(state.copy(showGamePill = gamePill), ::onGamePanelEvent, menuInset = true)
                    }
                }
            }
        }
    }

    /**
     * The dual-screen panel's state: the header ([panelHeader], with the achievement count while there is a set), the tabs
     * that apply, the Shortcuts (the touch buttons' tiles, Swap disc for a multi-disc game, Fast forward, Rewind and Reset, all outside netplay;
     * in a session the session's card, then only the Mic, and Swap disc on the DS wireless), this game's achievements in the menu's order, the cheats (the
     * host's set: one owner, as the menu's), and the Players tab's rows.
     */
    private fun panelState(): GamePanelState {
        val b = owner.achievements?.takeIf { it.available }
        val summary = b?.summary()
        val list = if (b != null && summary != null) b.list().sortedBy(owner.settings.raSortOrder) else emptyList()
        val players = input.playerRows()
        val tabs = GamePanelModel.tabs(
            raAvailable = list.isNotEmpty(),
            players = !owner.sessionLocked && players != null && GamePanelModel.playersShown(players.first, players.second),
            cheats = owner.cheatsSupported && !owner.sessionLocked, settings = !owner.kidsSettingsHidden,
            patches = owner.patchesSupported && !owner.sessionLocked,
        )
        val cheats = owner.cheatSet
        val (disc, count) = discs ?: (0 to 0)
        val (ff, rewind) = owner.speedTiles()
        return GamePanelState(
            header = panelHeader().copy(ra = summary.takeIf { GamePanelTab.ACHIEVEMENTS in tabs }),
            tabs = tabs,
            // A tab that went away (Players, with the second pad gone) leaves Shortcuts shown when it comes back.
            tab = GamePanelModel.resolveTab(dualPanelTab, tabs).also { dualPanelTab = it },
            shortcuts = GamePanelModel.shortcuts(
                count, disc, owner.netplayNow != null, ff, rewind, owner.micTile(),
                touch = owner.panelTouchActions(), slot = panelSlotNow(), ffSpeed = owner.ffSpeed(),
            ).filter { !owner.sessionLocked || it.shortcut == Shortcut.SWAP_DISC || it.shortcut == Shortcut.MIC },   // the DS wireless keeps the mic
            slots = if (!owner.sessionLocked) owner.slotsUi.value else emptyList(),
            session = GamePanelModel.session(owner.netplayNow, owner.netplayEnded, owner.dsWireless, owner.localWirelessNow),
            slot = panelSlotNow(),
            quick = quickSettings(),
            achievements = list,
            badges = b?.badges.orEmpty(),
            // Touch is the only way in here: a tap opens one in full, a Back button on it comes back (no B to press).
            achievementDetail = dualAchievement?.let { id -> list.firstOrNull { it.id == id } },
            mutedAchievements = b?.muted.orEmpty(),
            achievementsOpen = true, achievementBack = true,
            players = players?.first.orEmpty(),
            playerPads = players?.second.orEmpty(),
            cheats = GamePanelModel.cheatTabRows(cheats.entries, owner.dolphinPatchCodes),
            noCheatsText = GamePanelModel.noCheatsText(owner.cheatsFolder, cheats.expected),
            patches = GamePanelModel.patchTabRows(owner.patchSet, cheats.entries, owner.dolphinPatchCodes, owner.launchNotes),
            patchesText = GamePanelModel.patchesText(
                owner.patchSet, GamePanelModel.patchCodes(cheats.entries, owner.dolphinPatchCodes).map { it.value }, owner.dolphinPatchCodes,
            ).orEmpty(),
            patchesReset = owner.patchSet.needsReset(),
            showGamePill = dualMode == DualMode.PANEL_UP,
            gamePillCorner = padLayout.cornerShown.value,   // the Panel pill was the corner buttons' (a controller attached)
        )
    }

    /**
     * The Settings tab's rows: the volume, then the picture options a player changes mid-game (Screen Scaling, Screen
     * Sharpness), each as in effect now and applied through the in-game menu's own effects (a key the game's layout
     * holds is dimmed), and the shader in use, which opens the in-game menu's picker.
     */
    private fun quickSettings(): List<QuickSetting> = buildList {
        val audio = activity.getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        add(QuickSetting.Volume("Volume", audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max))
        val locked = owner.menuLocked()
        for (key in listOf(FrontendOptions.SCALING, FrontendOptions.SHARPNESS)) {
            val o = FrontendOptions.table.firstOrNull { it.key == key } ?: continue
            val labels = o.valueLabels.ifEmpty { o.values.map { v -> v.lowercase().replaceFirstChar { it.uppercase() } } }
            add(GamePanelModel.quickChoice(key, o.label, o.values, owner.frontendValues[key] ?: o.default, labels, enabled = key !in locked))
        }
        // Chosen in the in-game menu's picker: far too many presets to step through on a row.
        add(QuickSetting.Shader(ShaderOptions.PRESET_LABEL, ShaderBrowse.label(ShaderOptions.preset(renderer.shaderValues) ?: ShaderOptions.NONE, renderer.presetNames)))
    }

    /** The in-game menu flipped the panel up ([menuOpening]): closing it flips the panel back ([menuClosed]). */
    private var menuRaisedPanel = false

    /**
     * The in-game menu is about to open: on a DS / 3DS split the panel comes up over the touch screen, so the menu draws
     * in the panel's place there, as on every other console, and never over the picture's screen.
     */
    fun menuOpening() {
        if (dualMode != DualMode.SPLIT || panelUp) return
        panelUp = true
        menuRaisedPanel = true
        syncDual()
    }

    /** The panel was up over the touch screen and a shader preview took it down ([previewOnTouch]). */
    private var previewLowered = false

    /**
     * A shader preview over a DS / 3DS touch screen it shades ([InGameMenuModel.touchPreview]): a panel up over the touch
     * screen goes down while it shows, so the touch screen is back here with the shader, the strip over it ([menuOnSecond]:
     * [placeMenu] follows the flip); up again after it.
     */
    fun previewOnTouch(on: Boolean) {
        when {
            on && panelUp -> { panelUp = false; previewLowered = true; syncDual() }
            !on && previewLowered -> { previewLowered = false; if (owner.menuOpen) { panelUp = true; syncDual() } }
        }
    }

    /** The in-game menu closed: a panel it flipped up gives the touch screen back. */
    fun menuClosed() {
        // Closed from the preview: the panel it took down stays down unless the player had raised it before the menu.
        if (previewLowered) { previewLowered = false; if (!menuRaisedPanel) { panelUp = true; syncDual() } }
        if (!menuRaisedPanel) return
        menuRaisedPanel = false
        if (panelUp) { panelUp = false; syncDual() }
    }

    /** The Panel pill for the corner buttons' row, while it shows: its tap flips the panel up over the touch screen. */
    fun cornerPanel(): (() -> Unit)? = if (mainPanelPill.value) ({ flipPanelUp() }) else null

    /** The slot picked on the panel's strip; null: the last used one ([panelSlotNow]). */
    private var panelSlot: Int? = null

    /** The slot the panel's Save and Load use: the one picked on its strip, else the last used one (null: not read yet). */
    private fun panelSlotNow(): Int? = panelSlot ?: owner.lastSlotCache

    /** A save or load moved the last used slot, or the strip was read again: the panel's pick gives way to it. */
    fun onSlotsChanged(lastMoved: Boolean) {
        if (lastMoved) panelSlot = null
        refreshDualPanel()
    }

    /** Rebuilds [dualPanel] while the dual-screen panel is up; nothing otherwise ([syncPanel] builds it as it comes up). */
    fun refreshDualPanel() {
        if (panelShown()) dualPanel.value = panelState()
    }

    /**
     * A touch on the dual-screen panel: Swap disc, a touch button's tile, the Players and Cheats rows as the in-game menu's own effects
     * (the menu, if open over the game, follows), a tab, the Game pill flipping the DS/3DS screen back, a Fast forward /
     * Rewind toggle, or Reset (the in-game menu's dialog). An achievement's row opens nothing here: this panel has no details.
     */
    private fun onGamePanelEvent(e: GamePanelEvent) {
        if (owner.quitting) return
        when (e) {
            GamePanelEvent.SwapDisc -> swapDisc()
            is GamePanelEvent.SelectSlot -> { panelSlot = e.slot; refreshDualPanel() }
            is GamePanelEvent.SetVolume -> {
                val audio = activity.getSystemService(AudioManager::class.java)
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (e.value.coerceIn(0f, 1f) * max).roundToInt(), 0)
                refreshDualPanel()
            }
            // A held key never changes (a stale tap on its dimmed row); a shader key goes the shader's way, as in the menu.
            is GamePanelEvent.SetQuick -> if (e.key !in owner.menuLocked()) {
                owner.handleMenuEffect(if (ShaderOptions.isShaderKey(e.key)) MenuEffect.SetShader(e.key, e.value) else MenuEffect.SetFrontend(e.key, e.value))
                refreshDualPanel()
            }
            GamePanelEvent.OpenOptions -> owner.openOptions()
            GamePanelEvent.OpenShaders -> owner.openShaderPicker()
            // Hidden in a session; a stale press there does nothing, a release always lands.
            is GamePanelEvent.Touch -> if (!owner.sessionLocked || !e.down) {
                owner.onPanelTouch(e.action, e.down, panelSlotNow())
                // A held action runs the game: a panel flipped up over the DS/3DS screen gives the screen back, as for FF.
                if (e.down && (panelUp || boardPanelUp) && (e.action == ShortcutAction.HOLD_FF || e.action == ShortcutAction.HOLD_REWIND)) flipPanelDown()
            }
            // A tab tap (the Achievements tab's own too) leaves an achievement's details for the list.
            is GamePanelEvent.SelectTab -> { dualPanelTab = e.tab; dualAchievement = null; refreshDualPanel() }
            is GamePanelEvent.SetPlayer -> owner.handleMenuEffect(MenuEffect.SetPlayer(e.slot, e.key))
            is GamePanelEvent.SetCheat -> owner.handleMenuEffect(MenuEffect.SetCheat(e.index, e.on))
            is GamePanelEvent.SetPatch -> when (val t = GamePanelModel.patchTarget(e.index, owner.patchSet, owner.cheatSet.entries, owner.dolphinPatchCodes)) {
                is GamePanelModel.PatchTarget.Group -> owner.handleMenuEffect(MenuEffect.SetPatch(t.name, e.on))
                is GamePanelModel.PatchTarget.Code -> owner.handleMenuEffect(MenuEffect.SetCheat(t.index, e.on))
                null -> Unit
            }
            GamePanelEvent.ShowGame -> flipPanelDown()
            // Hidden in netplay; a stale tap there does nothing. The tiles follow through the speed's onTiles.
            is GamePanelEvent.SetFastForward, is GamePanelEvent.SetRewind -> GamePanelModel.speedEffect(e)?.takeIf { !owner.sessionLocked }?.let {
                owner.handleMenuEffect(it)
                // The game runs with it on: a panel flipped up over the DS/3DS screen gives the screen back.
                flipPanelDown()
            }
            is GamePanelEvent.SetMicButton -> if (owner.micTile() != null) owner.handleMenuEffect(MenuEffect.SetMicButton(e.shown))
            GamePanelEvent.Reset -> if (!owner.sessionLocked) owner.askReset()
            is GamePanelEvent.OpenAchievement -> { dualAchievement = e.id; refreshDualPanel() }
            GamePanelEvent.CloseAchievement -> { dualAchievement = null; refreshDualPanel() }
        }
    }

    /**
     * The panel's Swap disc: the next disc through the same core call as the menu's Disc row (on the emulation thread),
     * a "Disc N of M" toast on the picture's display, and the menu's Disc row (if open) following.
     */
    private fun swapDisc() {
        val view = owner.retroView ?: return
        if (!owner.gameReady || owner.resumePending || owner.netplayNow != null) return
        val (current, count) = discs ?: return
        if (count < 2) return
        val next = GamePanelModel.nextDisc(current, count)
        discs = next to count
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { view.changeDisk(next) }.onFailure { NxLog.w(TAG_LOG, "disc change failed", it) }
        }
        discToast(next, count)
        owner.withMenu { it.setDiscs(next, count) }
        refreshDualPanel()
    }

    /** The Swap disc toast ("Disc N of M") on the picture's display. */
    fun discToast(index: Int, count: Int) = pictureToast(GamePanelModel.discToast(index, count))

    /** The game's picture is on the second display. */
    fun pictureOnSecond(): Boolean = presentation != null && pictureOn == PictureOn.SECOND

    /** [text] as a toast on the display showing the game's picture. */
    fun pictureToast(text: String) {
        val p = presentation
        if (p != null && pictureOn == PictureOn.SECOND) p.toast(text) else owner.toast(text)
    }

    /**
     * Asks the core for its discs (disk-control interface: an m3u, a multi-disc PBP) on IO and hands them to the open
     * menu and the dual-screen panel. Not before the game runs, nor in netplay (no disc swaps there).
     */
    fun refreshDiscs() {
        val view = owner.retroView?.takeIf { owner.gameReady && owner.netplayNow == null } ?: return
        lifecycleScope.launch {
            val (count, current) = withContext(Dispatchers.IO) {
                runCatching { view.getAvailableDisks() to view.getCurrentDisk() }
                    .onFailure { NxLog.w(TAG_LOG, "disc query failed", it) }.getOrNull()
            } ?: return@launch
            discs = current to count
            owner.withMenu { it.setDiscs(current, count) }
            refreshDualPanel()
        }
    }

    /**
     * Reads this game's total play time from the store on IO, once as the game starts (no running count: the header shows
     * the total before this launch), then refreshes the headers. A game with no library path (game time not recorded) keeps 0.
     */
    fun readPlayTotal() {
        val path = intent.getStringExtra(EXTRA_GAME_PATH) ?: return
        lifecycleScope.launch {
            val total = try {
                val data = withContext(Dispatchers.IO) { GameTimeService.data(activity) } ?: return@launch
                data.byPath()[path]?.totalMs ?: 0L
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                NxLog.w(TAG_LOG, "could not read play time", e)
                return@launch
            }
            playTotalMs = total
            refreshPanelHeader()
        }
    }

    /**
     * Both panels' header: the title, the launcher's box art (null: the console logo), the total play time before this
     * launch ([readPlayTotal]), the clock and the battery (read at the first header of each minute: the minute tick, a
     * panel coming up; other refreshes reuse them). The achievement count is each panel's own.
     */
    fun panelHeader(): GamePanelHeader {
        val now = System.currentTimeMillis()
        // A file ref as it is: the process's image loader ([com.nxredux.mobile.ui.NxImages]) reads it by path.
        val art = intent.getStringExtra(EXTRA_ART_PATH)
        val minute = now / 60_000L
        if (minute != panelClockMinute) {
            panelClockMinute = minute
            panelClock = android.text.format.DateFormat.getTimeFormat(activity).format(java.util.Date(now))   // the phone's 12/24-hour setting
            panelBattery = batteryPercent()
        }
        return GamePanelHeader(intent.getStringExtra(EXTRA_TITLE) ?: "Paused", art, owner.layoutTag(), playTotalMs, null, panelClock, panelBattery)
    }

    /** The battery level from the sticky battery broadcast (no receiver is kept); null when it can't be read. */
    private fun batteryPercent(): Int? {
        val i = ContextCompat.registerReceiver(activity, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
            ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) level * 100 / scale else null
    }

    /** The header again (clock, battery, the play total once read) in the open menu and the dual-screen panel. */
    private fun refreshPanelHeader() {
        owner.withMenu { it.setPanelHeader(panelHeader()) }
        refreshDualPanel()
    }

    /** While the menu is open or the dual-screen panel up (and the screen started), the header refreshes on each minute. */
    fun syncPanelClock() {
        val want = (owner.menuOpen || panelShown()) && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!want) { panelClockJob?.cancel(); panelClockJob = null; return }
        if (panelClockJob?.isActive == true) return
        panelClockJob = lifecycleScope.launch {
            while (true) {
                delay(60_000L - System.currentTimeMillis() % 60_000L)
                refreshPanelHeader()
            }
        }
    }

    /** Stops drawing on the second display, then closes its window. */
    fun hidePresentation() {
        val p = presentation ?: return
        forgetPresentation(p)
        p.onSurface = { _, _, _ -> }
        p.onTouch = { _, _, _ -> }
        runCatching { p.dismiss() }.onFailure { NxLog.w(TAG_LOG, "dismissing the second screen failed", it) }
    }
}

/** The second display's surface and its size in px. */
internal data class SecondSurface(val surface: Surface, val width: Int, val height: Int)

/** A display's real size in px and its density: a change needs a new window on it. */
private data class DisplayShape(val width: Int, val height: Int, val densityDpi: Int)
