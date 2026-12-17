package com.nxredux.mobile.runner

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import android.content.res.Configuration
import android.view.Gravity
import androidx.compose.ui.platform.LocalWindowInfo
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.ui.nx.LocalControllerConnected
import com.nxredux.mobile.ui.nx.LocalInSkin
import kotlin.math.roundToInt
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.R
import com.nxredux.mobile.cheats.CheatSet
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.cheats.Ps2Patches
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.options.ConfigSource
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_TITLE
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.shortcuts.Shortcuts
import com.nxredux.mobile.ui.nx.GamePanelEvent
import com.nxredux.mobile.ui.nx.HintGlyphs
import com.nxredux.mobile.ui.nx.InGameMenu
import com.nxredux.mobile.ui.nx.LocalInGameTouchOnly
import com.nxredux.mobile.ui.nx.footerModeFor
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.InGameMenuModel
import com.nxredux.mobile.ui.nx.InputRouter
import com.nxredux.mobile.ui.nx.LocalHintGlyphs
import com.nxredux.mobile.ui.nx.LocalPadBelow
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.LocalWindowSize
import com.nxredux.mobile.ui.nx.MenuEffect
import com.nxredux.mobile.ui.nx.MenuState
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxLoadingOverlay
import com.nxredux.mobile.ui.nx.NxTheme
import com.nxredux.mobile.ui.nx.PadProfile
import com.nxredux.mobile.ui.nx.PausedPictureCover
import com.nxredux.mobile.ui.nx.SlotUi
import com.nxredux.mobile.ui.nx.livePreviewRow
import com.nxredux.mobile.ui.nx.nxColorsFor
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What [InGameMenuController] needs from [GameActivity]. The flags ([menuOpen], [quitting], [gameReady]...), the game's
 * config state (the store, its source and locks, the stored values), the cheats, the save slots and the quit stay
 * owned there; the menu reads and sets them through this, and pausing or resuming the game around the menu (which the
 * focus pause shares) is the activity's ([pauseForMenu], [resumeAfterMenu]).
 */
internal interface InGameMenuHost : GameScreenHost {
    val settings: AndroidAppSettings
    var menuOpen: Boolean
    /** Kids Mode hides the game's settings from a kid ([InGameMenuModel.setKidsLocked]); [refreshKidsSettings] asks again. */
    val kidsSettingsHidden: Boolean
    fun refreshKidsSettings()
    val gameReady: Boolean
    val gameTag: String
    val isN3ds: Boolean
    /** Overlays and shaders: app-private ([com.nxredux.mobile.storage.DataRoot.private]). */
    val privateRoot: File
    /** Where shader presets are listed from: the bundled set and the home's own ([Shaders.Roots]). */
    val shaderRoots: Shaders.Roots
    val frontendValues: Map<String, String>
    val rumbles: Array<RumbleMotor>
    val padProfileRevision: State<Int>
    // The save slots' strip and last-used slot, read on IO by the activity ([refreshSlots]).
    val slotsUi: State<List<SlotUi>>
    var lastSlotCache: Int?
    val saveStates: SaveStates?
    /** The core saves states ([CoreDescriptor.saveStates]): without, the root has no Save / Load and Quit only quits. */
    val canSaveStates: Boolean
    // netplay
    val netplay: NetplaySession?
    val netplayNow: NetplaySession?
    val netplayEnded: Boolean
    /** netplay: an ended Cable Link session: the menu stays open with Quit alone. */
    val netplayQuitOnly: Boolean
    /** DS local wireless on the automatic route: the game's radio is up, so the root is Continue, Disconnect, Quit. */
    val dsWireless: Boolean
    /** Where local wireless stands, beside an On Local Wireless row ([InGameMenuModel.setLocalWirelessNow]); null: nothing. */
    val localWirelessNow: String?
    /** Seconds until a menu left open in a DS room leaves it by itself; null when nothing counts down. */
    val dsIdleSeconds: Int?
    // The game's config: the store in use, which layer it is, what is locked, forced or hidden, and its resolved values.
    val configStore: CoreConfigStore?
    var configSource: ConfigSource
    var lockedOptions: Set<String>
    val forcedOptions: Set<String>
    val restartOnlyOptions: Set<String>
    val graphicsForcedOptions: Set<String>
    val hiddenValues: Map<String, Set<String>>
    val descriptorDefaults: Map<String, String>
    var storedValues: Map<String, String>
    /** Hotkey and menu config saves land in order under this lock. */
    val configWrites: Mutex
    // cheats
    val cheatsSupported: Boolean
    var cheatSet: CheatSet
    val cheatsFolder: String
    val cheatsLoad: Job?
    // PS2 and Dolphin patches
    val patchesSupported: Boolean
    /** A GameCube / Wii game with the Patches tab: its 60 FPS and widescreen codes are there, not in Cheats. */
    val dolphinPatchCodes: Boolean
    /** When a GameCube / Wii game's widescreen switches show: a Wii game's launch shape, or [gameCubeSwitches]. */
    val launchNotes: DolphinPatches.LaunchNotes?
    /** A GameCube game's widescreen rows before their first switch this session, recorded by the panels' switches. */
    var gameCubeSwitches: DolphinPatches.GameCubeSwitches
    /** A Save Changes or restore changed the saved patch and cheat lines a fresh start reads (null: none). */
    fun patchRowsSaved(savedPatches: List<String>?, savedCheats: List<String>?)
    var patchSet: Ps2PatchSet
    /** Sends the wanted patch states to the core (the emulation thread): PS2 replaces the last set, Dolphin switches each listed patch. */
    fun applyPatches(view: GLRetroView)
    /** Turns one patch group on or off in the core, the others left as they are. */
    fun applyPatch(view: GLRetroView, name: String, on: Boolean)
    /** Reads the core's list of the game's patch groups when its file changed; publishes it once read. */
    suspend fun refreshPatchList()
    /** The game's button mapping ([MenuEffect.SetButtonMap] changes it while the menu is open). */
    var buttonMap: ButtonMap
    fun padProfile(): PadProfile
    fun menuLocked(): Set<String>
    fun applyFrontend(values: Map<String, String>)
    /** The DS or 3DS Download Play row runs (its client, then the game it received): no Reset. */
    val downloadPlayRow: Boolean
    /** A Download Play client is showing: the menu is Continue / Quit until the game it receives starts. */
    val downloadPlayClientShowing: Boolean
    /** The frontend values a save writes: the player's layout, not a Download Play client's single screen. */
    fun frontendValuesToSave(): Map<String, String>
    fun applyOptions(vars: List<Variable>)
    fun applyCheats(view: GLRetroView)
    fun applyAchievements(model: InGameMenuModel)
    fun toggleMute(id: Int)
    fun refreshSlots()
    fun saveToSlot(slot: Int)
    fun loadFromSlot(slot: Int)
    /** The activity's quit ([GameActivity.quitWithAutoState]): the battery save, the auto state when [autoState], then finish. */
    fun quitGame(chosen: Boolean, autoState: Boolean)
    /** The menu's Leave: a link session ends and plays on; any other session disconnects and quits. */
    fun leaveNetplay()
    /** The menu's Disconnect: this phone leaves the DS room; the game runs on and the menu stays open. */
    fun disconnectDs()
    fun connectClaimedPorts()
    fun onInputDevicesChanged()
    /** The game holds under the opening menu: core, sound, rumble, motion; the battery save is written. */
    fun pauseForMenu()
    /** The menu closed: the game plays on (unless the focus pause holds it, or a failed netplay start). */
    fun resumeAfterMenu()
    /** This console's or game's shortcut overrides in effect (the Shortcuts page's live edits included): what Save Changes writes. */
    val shortcutOverrides: ShortcutOverrides
    /** The overrides changed (the Shortcuts page, Restore defaults): the bound keys follow now. */
    fun applyShortcuts(overrides: ShortcutOverrides)
    /** This console's or game's turbo values in effect, live edits included. */
    val turboOverrides: TurboValues
    /** This console's or game's turbo values replaced by [values]: the game fires with them now. */
    fun applyTurbo(values: TurboValues)
    /**
     * The Shortcuts and Turbo pages' inputs: Controls → Shortcuts and Turbo, [shortcutOverrides], [turboOverrides], the
     * console's hotkeys, whether the core rewinds.
     */
    fun publishShortcuts(model: InGameMenuModel)
    /** The panel's Fast forward / Rewind tiles: running now, and rewinding (null: no Rewind tile) ([SpeedController.tiles]). */
    fun speedTiles(): Pair<Boolean, Boolean?>
    /** A Fast forward / Rewind tile's toggles ([SpeedController.setToggle]). */
    fun setSpeedToggle(ff: Boolean?, rewind: Boolean?)
    /** The panel's Mic tile: null where this isn't a mic console or a session is on, else whether the pad's mic button shows. */
    fun micTile(): Boolean?
    /** The Mic tile's toggle: the pad's mic button [shown] or hidden. */
    fun setMicButton(shown: Boolean)
    /** The Reset dialog's Reset: the game restarts ([GLRetroView.reset]); a toggled rewind ends, a toggled FF stays. */
    fun resetGame()
    /** The menu's Adjust buttons: the skin layout editor over the paused game, back to the menu as it was after. */
    fun adjustButtons()
    /** The biggest DS / 3DS 3D scale the displays in use reach (null: unknown, neither): the 3D Resolution rows' scales. */
    val nds3dDisplayMax: Int?
    /** How the running DS or 3DS game is shown (null: neither): Console Settings lists only the layout rows in use. */
    val ndsView: com.nxredux.mobile.options.NdsView?
    /** The DS / 3DS 3D Resolution rows' live state ([InGameMenuModel.setNds3d]): the scale in use, software rendering. */
    fun publishNds3d(model: InGameMenuModel)
}

/**
 * The in-game pause menu: opening and closing it over the game, its view, model and input ([menuRouter]), the effects
 * its rows ask for ([handle]), and Core Options: the live read ([withCoreOptions]), Save Changes and Restore Defaults.
 */
internal class InGameMenuController(
    private val host: InGameMenuHost,
    private val input: GameInputRouter,
    private val padLayout: PadLayoutController,
    private val renderer: FrontendRenderer,
    private val dual: DualScreenController,
) {

    private val activity get() = host.activity
    private val resources get() = host.activity.resources
    private val intent get() = host.activity.intent
    private fun <T : android.view.View> findViewById(id: Int): T = host.activity.findViewById(id)
    private val lifecycleScope get() = host.lifecycleScope

    var menuView: ComposeView? = null
    // The open menu's content, hosted here or on the second display ([placeMenu]): (on the second, its window size there).
    private var menuContent: (@Composable (Boolean, DpSize?) -> Unit)? = null
    // The picture's dim while the menu is in the dual-screen panel ([placeMenu]).
    private var menuDim: (@Composable () -> Unit)? = null
    /** [menuDim] over the skin's top screen while the menu sits in its bottom one ([PadLayoutController.menuBottomGlass]); else null. */
    private var menuCoverView: android.view.View? = null
    // Where the open menu was last put; null while closed.
    private var menuPlacement: MenuPlacement? = null
    var menuModel: InGameMenuModel? = null
        private set
    val menuState = mutableStateOf<MenuState?>(null)
    // The quit's save is taking long: the frozen menu says so. Never cleared: the screen ends with the quit.
    private val quitSaving = mutableStateOf(false)

    private var menuListingJob: Job? = null   // openMenu's overlay / preset re-list (main thread only)
    lateinit var menuRouter: InputRouter   // set in onCreate

    private var optionsGeneration = 0   // bumped per live option change; drops stale re-reads
    // NdsRenderer.APPLY_ON_RESTART values set in the menu: kept from the running core, shown and saved (next launch).
    private val pendingRestartOptions = mutableMapOf<String, String>()

    /** Tells the in-game menu whether a second display is attached (its Bottom screen row) and whether an app holds it. */
    fun publishSecondScreen(model: InGameMenuModel) {
        model.setSecondScreen(dual.secondScreens.current.value != null, dual.screenTaken())
        menuState.value = model.state
    }

    /** The panel's Fast forward and Rewind tiles show the live state (a shortcut's toggle, the buffer running out). */
    fun publishSpeed(model: InGameMenuModel) {
        val (ff, rewind) = host.speedTiles()
        model.setSpeedTiles(ff, rewind)
        model.setMicTile(host.micTile())
        menuState.value = model.state
    }

    /** Back (the key's press, the gesture): the open in-game menu reads it as B, else it opens. */
    fun backPressed() { if (host.menuOpen) onMenuPress(NxButton.B) else toggleMenu() }

    fun toggleMenu() { if (host.quitting) return; if (host.menuOpen) closeMenu() else openMenu() }

    /** The frozen menu shows "Saving…" until the screen goes ([GameActivity.quitWithAutoState]); nothing with no menu open. */
    fun showQuitSaving() { quitSaving.value = true }

    private fun openMenu() {
        if (host.menuOpen) return
        dual.menuOpening()
        host.menuOpen = true
        val model = InGameMenuModel(
            gameTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Paused",
            slotCount = SaveStates.SLOT_COUNT,
            // The cached pointer. Only a menu opened before the launch's first read lands reads it here: a
            // one-line file, and the model takes its slot only at construction.
            initialSlot = (host.lastSlotCache ?: host.saveStates?.lastSlot()?.also { host.lastSlotCache = it } ?: 1) - 1,
        ).also {
            it.setStatus(host.configSource); it.cheatsAvailable = host.cheatsSupported; it.patchesAvailable = host.patchesSupported
            it.dolphinPatchCodes = host.dolphinPatchCodes; it.launchNotes = host.launchNotes
            it.saveOnQuit = host.settings.saveOnQuit; it.saveStates = host.canSaveStates; it.refresh()
            it.screen = activity.screenClass()   // the DS / 3DS layout rows: this window's values and defaults
            it.wideWindow = activity.windowShape().wide
            it.displayMax3d = host.nds3dDisplayMax   // the DS / 3DS 3D Resolution rows' scales
            it.ndsView = host.ndsView                 // the DS / 3DS layout row in use, and the DS inset rows only in Picture in picture
            // the DS / 3DS layout rows a shown pad skin ignores here, shown unavailable; a controller hides the skin, so
            // with one the rows apply
            it.layoutLocked = lockedLayoutRows()
            // netplay: the root is "Leave netplay?" only (a link session's: Continue / Disconnect / Quit); Continue / Quit
            // once the session has ended. An ended link
            // session's game is a local one ([InGameMenuHost.netplayNow] null): the normal root.
            if (host.netplayNow != null) {
                it.netplay = true; it.netplayLink = host.netplay?.endsAsLocalGame == true; it.netplayEnded = host.netplayEnded; it.netplayQuitOnly = host.netplayQuitOnly; it.refresh()
            }
            it.setDsWireless(host.dsWireless)   // a DS game's wireless on the automatic route: Continue, Disconnect, Quit
            it.setDownloadPlayClient(host.downloadPlayClientShowing)
            it.setDownloadPlayRow(host.downloadPlayRow)
            it.setLocalWirelessNow(host.localWirelessNow)
            it.setIdleSeconds(host.dsIdleSeconds)
            it.setKidsLocked(host.kidsSettingsHidden)   // Kids Mode without Parent mode: no Options for a kid
        }
        host.refreshKidsSettings()
        if (host.retroView != null) {
            // Re-listed on every open so a bundled tree swapped in since launch, or a shader added to the home, is
            // picked up; on IO, the menu showing the cached lists until then (unchanged, as they almost always are,
            // nothing redraws).
            val tag = host.gameTag
            menuListingJob?.cancel()
            menuListingJob = lifecycleScope.launch {
                val (found, presets) = withContext(Dispatchers.IO) {
                    runCatching { Overlays.sets(host.privateRoot, tag) }.getOrNull() to runCatching { Shaders.presets(host.shaderRoots) }.getOrNull()
                }
                if (found != null && found != renderer.overlaySets) {
                    // The shown overlay may have been added/removed on disk: re-resolve it against the new list.
                    renderer.overlaySets = found   // the Overlay value is unchanged (its default is None whatever the files)
                    host.applyFrontend(host.frontendValues)
                    menuModel?.takeIf { it === model }?.let {
                        it.setFrontend(host.frontendValues, renderer.overlayNames(), host.menuLocked(), host.gameTag, overlayAvailable = !renderer.ndsSplit)
                        menuState.value = it.state
                    }
                }
                if (presets != null && presets != renderer.presetNames) {
                    renderer.presetNames = presets   // same for the presets, bundled and the user's
                    menuModel?.takeIf { it === model }?.let { it.setShaders(renderer.shaderValues, renderer.presetNames, renderer.shaderParams); menuState.value = it.state }
                }
            }
        }
        // Unconditional: the menu can open while the game is still loading, and must still show the loaded config.
        model.setFrontend(host.frontendValues, renderer.overlayNames(), host.menuLocked(), host.gameTag, overlayAvailable = !renderer.ndsSplit)
        host.publishNds3d(model)
        model.setShaders(renderer.shaderValues, renderer.presetNames, renderer.shaderParams)
        model.setCheats(host.cheatSet.entries, host.cheatsFolder, host.cheatSet.expected)
        model.setPatches(host.patchSet)
        // The core lists the patches once the game itself has booted, after the BIOS, and again for another disc.
        if (host.patchesSupported) lifecycleScope.launch { host.refreshPatchList() }
        host.publishShortcuts(model)
        publishButtonMap(model)
        model.setPadDrawn(padDrawn())   // Adjust buttons: only over a drawn skin or its bare buttons
        model.setControllerConnected(padLayout.controllerConnected.value)
        publishPlayers(model)
        publishSecondScreen(model)
        publishSpeed(model)
        host.applyAchievements(model)
        model.setPanelHeader(dual.panelHeader())
        // Over the dual-screen panel: the menu's panel opens on the tab it showed (a tab change has no effect to handle).
        if (dual.mainPanelShown()) model.panelEvent(GamePanelEvent.SelectTab(dual.dualPanelTab))
        menuModel = model
        // Multi-disc content (an m3u, a multi-disc PBP): the core reports its discs through the disk-control interface.
        dual.refreshDiscs()
        dual.syncPanelClock()
        menuState.value = model.state
        input.menuAxes.reset()
        input.menuHat.reset()
        input.stickRouter.onMenuToggled()
        host.refreshSlots()
        input.releaseAllGameInput()
        host.pauseForMenu()   // the core, its sound, rumble and motion hold; the battery save is written
        // The accent and the Secondary accent, as the Settings pages; read on every open, so a change made since launch shows.
        val colors = host.settings.let { nxColorsFor(it.accent, it.secondaryAccent) }
        menuContent = { onSecond, windowOverride ->
            NxTheme(colors = colors) {
                // No controller: hints show the on-screen pad's own labels (Sega C, PS ○); one attached: the A/B art.
                // Keyed on the profile's revision: a live Controller Type change redraws them with the menu open.
                val connected = padLayout.controllerConnected.value
                val hintGlyphs = remember(connected, host.padProfileRevision.value) {
                    if (connected) HintGlyphs.STANDARD else HintGlyphs.forPad(host.padProfile())
                }
                // Shortcuts' bind rows and Adjust buttons come and go with a controller (the on-screen pad binds nothing).
                LaunchedEffect(connected) { menuModel?.let { it.setPadDrawn(padDrawn()); it.setControllerConnected(connected); menuState.value = it.state } }
                // In a pad skin's glass (here, not on the second display): laid out for the glass's shape, as the main menu
                // in the skin (HandheldShell). The page title's gutter follows the app's: the narrow one in portrait; a
                // clip-on controller's empty room below the game counts as a pad below.
                // The window decides the two panes, as Settings' ([com.nxredux.mobile.ui.settingsSplit]): portrait never splits. In a pad
                // skin's glass the glass is the menu's window (a landscape skin's tall glass: one column, not two panes).
                val frame = menuFrame(padLayout, onSecond, windowOverride)
                val skinGlass = frame.skinGlass
                val portraitLayout = frame.portrait
                val padBelow = skinGlass != null || portraitLayout && padLayout.portraitBandPx() > 0
                val density = LocalDensity.current
                val window = frame.window
                CompositionLocalProvider(
                    LocalHintGlyphs provides hintGlyphs, LocalPortrait provides portraitLayout, LocalPadBelow provides padBelow,
                    LocalWindowSize provides window, LocalInSkin provides (skinGlass != null), LocalControllerConnected provides connected,
                    // No controller and no skin round the menu (its picture full screen): no pad to press hints with.
                    LocalInGameTouchOnly provides (footerModeFor(connected, padVisible = skinGlass != null) == FooterMode.BUTTONS),
                ) {
                // In the glass: the camera cutout reaches into it only as far as it runs past the glass's top (and
                // a bottom one past its bottom), so the part outside is taken off before the menu pads by it.
                val outside = skinGlass?.let { g ->
                    val windowH = (findViewById<FrameLayout>(R.id.root).height.takeIf { it > 0 } ?: activity.windowShape().heightPx).toFloat()
                    with(density) { PaddingValues(top = g.y.coerceAtLeast(0f).toDp(), bottom = (windowH - g.y - g.height).coerceAtLeast(0f).toDp()) }
                }
                // in the glass: clipped to its rounded corners, as the frame's hole is cut
                val glassCorner = if (skinGlass != null) with(density) { (padLayout.skinMenuGlass()?.corner ?: 0f).toDp() } else 0.dp
                Box((if (outside != null) Modifier.consumeWindowInsets(outside) else Modifier).clip(RoundedCornerShape(glassCorner))) {
                menuState.value?.let { s ->
                    InGameMenu(
                        state = s,
                        slots = host.slotsUi.value,
                        onSelect = { i -> if (!host.quitting) menuModel?.let { it.select(i); menuState.value = it.state } },
                        onActivate = { i -> act { it.activate(i) } },
                        onDismiss = { onMenuPress(NxButton.B) },
                        onChange = { d -> onMenuPress(if (d > 0) NxButton.RIGHT else NxButton.LEFT) },
                        onPress = ::onMenuPress,
                        onInfoTruncated = { info, t -> if (!host.quitting) menuModel?.let { it.setInfoTruncated(info, t); menuState.value = it.state } },
                        // Two panes on a wide area (the unfolded Fold, a phone in landscape), as Settings.
                        onSplit = { split -> menuModel?.split = split },
                        onParentTap = { kind, i -> act { it.tapParent(kind, i) } },
                        // A row of the Options preview beside the root's Options row: the page opens on it.
                        onPreviewTap = { i -> act { it.tapPreview(i) } },
                        // The game panel beside the root list (the model caches it until its inputs change).
                        panel = menuModel?.panelState(),
                        onPanelEvent = { ev -> act { it.panelEvent(ev) } },
                        // Not in netplay: the header over Continue / Leave only.
                        panelBeside = menuModel?.panelBeside ?: true,
                        // In the dual-screen panel's place: opaque, as the panel it replaces.
                        opaque = menuModel?.inPanel == true || (!onSecond && dual.mainPanel.value != null),
                        // An options row's switch, segment, picker or info icon, and the popup over it.
                        onOption = { ev -> act { it.optionEvent(ev) } },
                    )
                }
                // Over the whole menu, its Quit dialog too; in a skin's glass it is clipped as the menu is.
                if (quitSaving.value) NxLoadingOverlay("Saving…", Modifier.matchParentSize())
                }
                }
            }
        }
        // The paused picture's cover, lifted while a row that changes the picture is highlighted.
        menuDim = {
            NxTheme(colors = colors) { PausedPictureCover(dimmed = menuState.value?.let { !livePreviewRow(it) } ?: true) }
        }
        padLayout.skinStripHidden = true   // the skin's strip shortcuts (SAVE, LOAD, ...) go while the menu is up
        placeMenu()
    }

    /**
     * Puts the open menu where it belongs ([DualScreenController.menuHost]): with the dual-screen panel on its own display,
     * in the panel's place under its header, the picture's display only dimmed; else over the picture, on the second
     * display when the picture is there, or over the game here (in a pad skin's glass, its frame round it). Called on
     * open and whenever the second display, the panel or the picture's place changes.
     */
    fun placeMenu() {
        val content = menuContent ?: return
        if (!host.menuOpen) return
        // In the panel's place: beside the picture on another display, or in the skin's bottom screen (the fold board's
        // panel glass, a DS / 3DS touch screen; the picture on the top screen): the menu alone there, no tabs, as on a dual screen.
        val inPanel = dual.menuHost() == MenuHost.PANEL || padLayout.menuBottomGlass() != null
        val second = dual.menuOnSecond()
        val placement = MenuPlacement(second, inPanel, dual.presentation, padLayout.menuBottomGlass()?.rect, padLayout.menuTopGlass()?.rect)
        if (menuPlacement == placement) return
        menuModel?.takeIf { it.inPanel != inPanel }?.let { it.setInPanel(inPanel); menuState.value = it.state }
        val root = findViewById<FrameLayout>(R.id.root)
        menuView?.let { root.removeView(it) }
        menuView = null
        menuCoverView?.let { root.removeView(it) }
        menuCoverView = null
        padLayout.skinUnderMenu = false
        if (second) {
            // The second display's window is its own size (and scaled density): the menu's window is what it gets there.
            dual.showMenuOnSecond { BoxWithConstraints(Modifier.fillMaxSize()) { content(true, DpSize(maxWidth, maxHeight)) } }
            // the picture here, under the menu's wash
            if (inPanel) menuDim?.let { addMenuView(root, it) }
        } else {
            dual.showMenuOnSecond(menuDim.takeIf { inPanel })
            // in the skin's panel glass: the picture on the top screen paused under its cover, as a dual screen's picture display
            if (inPanel && padLayout.menuBottomGlass() != null) menuDim?.let { addPictureCover(root, it) }
            addMenuView(root) { content(false, null) }
        }
        menuPlacement = placement
        dual.syncMainPanelHost()
        padLayout.updatePadVisibility()
    }

    /** [cover] ([menuDim]) over the skin's top screen ([PadLayoutController.menuTopGlass]), the paused game there; nothing without one. */
    private fun addPictureCover(root: FrameLayout, cover: @Composable () -> Unit) {
        val g = padLayout.menuTopGlass()?.rect ?: return
        val view = ComposeView(activity).apply { setContent { cover() } }
        menuCoverView = view
        val x = g.x.roundToInt(); val y = g.y.roundToInt()
        root.addView(view, FrameLayout.LayoutParams((g.x + g.width).roundToInt() - x, (g.y + g.height).roundToInt() - y, Gravity.TOP or Gravity.START).apply { leftMargin = x; topMargin = y })
    }

    /** [content] as [menuView] over the game here, where the menu would sit (in the skin: its frame round it). */
    private fun addMenuView(root: FrameLayout, content: @Composable () -> Unit) {
        val overlay = ComposeView(activity).apply { setContent { content() } }
        menuView = overlay
        padLayout.skinUnderMenu = !dual.mainPanelCoversWindow()   // in the skin (not over the dual-screen panel): its frame round the menu
        root.addView(overlay, menuLayoutParams(resources.configuration.orientation, overPanel = dual.mainPanelCoversWindow(), glass = true))
    }

    /**
     * Portrait: confine the modal to the top game area so the bottom controls stay visible and can drive
     * the menu (the whole height when the band is dropped). Landscape: cover the whole screen. Re-applied by
     * [applyLayout] (rotation, controller change) while the menu is open. [overPanel]: the menu takes the place of the
     * dual-screen panel, which fills the window (no pad below): the whole window too. [glass]: the menu's own (not the
     * notifications'): over a pad skin it sits in the skin's screen glass, the frame and the pad round it ([PadLayoutController.skinMenuRoom]).
     */
    fun menuLayoutParams(orientation: Int, overPanel: Boolean = false, glass: Boolean = false): FrameLayout.LayoutParams {
        if (overPanel) return FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        if (glass) padLayout.skinMenuRoom()?.let { g ->
            val x = g.x.roundToInt(); val y = g.y.roundToInt()
            return FrameLayout.LayoutParams((g.x + g.width).roundToInt() - x, (g.y + g.height).roundToInt() - y, Gravity.TOP or Gravity.START).apply { leftMargin = x; topMargin = y }
        }
        return if (orientation == Configuration.ORIENTATION_PORTRAIT) {
            // Down to a clip-on controller's room (else the bottom): the window's height less it, from the one window reading.
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, activity.windowShape().heightPx - padLayout.portraitBandPx(), Gravity.TOP)
        } else {
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
    }

    /** A pad skin or its bare buttons are drawn now. */
    private fun padDrawn(): Boolean = padLayout.skinShown || padLayout.bareShown

    private fun lockedLayoutRows(): Set<String> = padLayout.dsSkinWanted().let { on ->
        com.nxredux.mobile.options.N3dsOptions.lockedLayoutRows(on, activity.screenClass()) + com.nxredux.mobile.options.NdsOptions.lockedLayoutRows(on, activity.screenClass()) +
            com.nxredux.mobile.options.WiiuOptions.lockedLayoutRows(on, activity.screenClass())
    }

    /** The pad came or went under the open menu (Touch Controls): the rows a skin leaves out or ignores, and Adjust buttons, follow it. */
    fun onPadLayoutChanged() {
        val model = menuModel ?: return
        model.layoutLocked = lockedLayoutRows()
        model.setFrontend(host.frontendValues, renderer.overlayNames(), host.menuLocked(), host.gameTag, overlayAvailable = !renderer.ndsSplit)
        model.setPadDrawn(padDrawn())
        menuState.value = model.state
    }

    fun closeMenu() {
        if (!host.menuOpen || host.netplayQuitOnly) return   // an ended Cable Link session: only Quit leaves
        host.menuOpen = false
        menuRouter.releaseAll()
        input.stickRouter.onMenuToggled()
        // The dual-screen panel comes back on the tab the menu's panel left.
        menuState.value?.panelTab?.takeIf { dual.mainPanelShown() && it != dual.dualPanelTab }?.let { dual.dualPanelTab = it; dual.refreshDualPanel() }
        menuView?.let { findViewById<FrameLayout>(R.id.root).removeView(it) }
        menuView = null
        menuCoverView?.let { findViewById<FrameLayout>(R.id.root).removeView(it) }
        menuCoverView = null
        dual.showMenuOnSecond(null)
        menuContent = null
        menuDim = null
        menuPlacement = null
        padLayout.skinStripHidden = false   // the skin's strip shortcuts back
        padLayout.skinUnderMenu = false
        dual.syncMainPanelHost()
        menuModel = null
        menuState.value = null
        dual.syncPanelClock()
        padLayout.updatePadVisibility()
        dual.menuClosed()
        host.resumeAfterMenu()   // the game plays on, unless another app has the focus (focusResume then)
    }

    /**
     * A raw key while the menu is open: the Shortcuts or Button Mapping page's press to bind takes it
     * ([InGameMenuModel.takesKey]) before the menu's routing, as MainActivity's Controls → Shortcuts does; a repeat it
     * takes is dropped. True when taken.
     */
    fun captureKey(keyCode: Int, down: Boolean, repeat: Boolean): Boolean {
        if (host.quitting) return false
        val model = menuModel ?: return false
        if (!model.takesKey(keyCode, down)) return false
        if (repeat) return true
        val effect = model.captureKey(keyCode, down)
        menuState.value = model.state
        handle(effect)
        return true
    }

    /** Menu navigation from the InputRouter (hardware/on-screen). */
    fun onMenuPress(button: NxButton) = act { it.press(button) }

    /** One step on the menu's model, its new state published, then its effect handled. */
    private fun act(step: (InGameMenuModel) -> MenuEffect?) {
        if (host.quitting) return   // frozen until finish()
        val model = menuModel ?: return
        val effect = step(model)
        menuState.value = model.state   // publish before handling: Close/Quit clear the menu state
        dual.previewOnTouch(model.touchPreview)
        handle(effect)
    }

    fun handle(effect: MenuEffect?) {
        if (host.quitting) return   // a quit is in flight: nothing may resume, save or re-quit before finish()
        when (effect) {
            null -> Unit
            MenuEffect.Close -> closeMenu()
            MenuEffect.Quit -> host.quitGame(chosen = true, autoState = true)
            // Quit's "Quit": the battery save as ever, the resume point on disk left as it is.
            MenuEffect.QuitWithoutResume -> {
                // A live link session's Quit: the other side is told now, as Disconnect would, not left to time out.
                if (host.netplayNow != null && host.netplay?.endsAsLocalGame == true && !host.netplayEnded) host.leaveNetplay()
                host.quitGame(chosen = true, autoState = false)
            }
            MenuEffect.LeaveNetplay -> host.leaveNetplay()
            MenuEffect.DisconnectDs -> host.disconnectDs()
            is MenuEffect.SaveSlot -> host.saveToSlot(effect.slot)
            is MenuEffect.LoadSlot -> host.loadFromSlot(effect.slot)
            is MenuEffect.ToggleMute -> host.toggleMute(effect.id)
            MenuEffect.OpenCoreOptions -> {
                // Always answer the request, even without a view: the model blocks further opens while one is pending.
                if (host.retroView == null) {
                    menuModel?.let { it.showCoreOptions(emptyList(), host.lockedOptions + host.graphicsForcedOptions + host.restartOnlyOptions + dualForcedOptions()); menuState.value = it.state }
                } else {
                    // The split's (or half-folding's) held options show locked: a live change would turn the frame under the cuts.
                    withCoreOptions { all -> menuModel?.showCoreOptions(all ?: emptyList(), host.lockedOptions + host.graphicsForcedOptions + host.restartOnlyOptions + dualForcedOptions()) }
                }
            }
            is MenuEffect.SetOption -> {
                val generation = ++optionsGeneration
                if (effect.key in NdsRenderer.APPLY_ON_RESTART) {
                    // Never pushed live (a GL <-> software switch can't happen mid-game): shown and saved, used at the next launch.
                    pendingRestartOptions[effect.key] = effect.value
                    host.toast("Render mode applies when the game restarts")
                } else {
                    host.applyOptions(listOf(Variable(effect.key, effect.value)))
                    input.n3dsCoreValues(mapOf(effect.key to effect.value))
                }
                // Re-read so core-driven visibility changes (and the value the core accepted) show up. A read
                // overtaken by a newer change is dropped, so it can't revert that change on screen.
                withCoreOptions { all ->
                    if (all != null && generation == optionsGeneration) menuModel?.updateOptions(all)
                }
            }
            is MenuEffect.SetFrontend -> {
                host.applyFrontend(host.frontendValues + (effect.key to effect.value))
                // Wii Controller and New 3DS Controls rename the Button Mapping rows.
                menuModel?.let { publishButtonMap(it); menuState.value = it.state }
            }
            is MenuEffect.SetShader -> renderer.applyShader(renderer.shaderValues + (effect.key to effect.value))
            is MenuEffect.SetShaders -> renderer.applyShader(renderer.shaderValues + effect.entries)
            is MenuEffect.SetCheat -> {
                if (host.launchNotes is DolphinPatches.GameCubeSwitches) {
                    host.cheatSet.entries.getOrNull(effect.index)?.let { host.gameCubeSwitches = host.gameCubeSwitches.code(effect.index, it.desc, it.enabled) }
                }
                host.cheatSet = host.cheatSet.toggle(effect.index, effect.enabled)
                // A toggle during load must not reach retro_cheat_reset before retro_load_game; the first-frame block re-applies the full set.
                if (host.gameReady) host.retroView?.let(host::applyCheats)
                // The set is the one owner: the open menu's panel (a toggle from the dual-screen panel) and that panel follow it.
                menuModel?.let { it.launchNotes = host.launchNotes; it.setCheats(host.cheatSet.entries, host.cheatsFolder, host.cheatSet.expected); menuState.value = it.state }
                dual.refreshDualPanel()
            }
            is MenuEffect.SetPatch -> {
                if (host.launchNotes is DolphinPatches.GameCubeSwitches) host.gameCubeSwitches = host.gameCubeSwitches.group(effect.name, host.patchSet.isOn(effect.name))
                host.patchSet = host.patchSet.toggle(effect.name, effect.on)
                if (host.gameReady) host.retroView?.let { host.applyPatch(it, effect.name, effect.on) }
                menuModel?.let { it.launchNotes = host.launchNotes; it.setPatches(host.patchSet); menuState.value = it.state }
                dual.refreshDualPanel()
            }
            is MenuEffect.ChangeDisc -> host.retroView?.let { view ->
                dual.discs = dual.discs?.let { effect.index to it.second }
                // The menu panel's Swap disc says so, as the dual-screen panel's does; the Disc row shows it in place.
                if (effect.toast) dual.discs?.let { (index, count) -> dual.discToast(index, count) }
                dual.refreshDualPanel()
                lifecycleScope.launch(Dispatchers.IO) {
                    runCatching { view.changeDisk(effect.index) }.onFailure { NxLog.w(TAG_LOG, "disc change failed", it) }
                }
            }
            MenuEffect.SaveForConsole -> saveOptions(game = false)
            MenuEffect.SaveForGame -> saveOptions(game = true)
            MenuEffect.RestoreDefaults -> restoreOptions()
            is MenuEffect.ShortcutsChanged -> host.applyShortcuts(effect.overrides)
            is MenuEffect.TurboChanged -> host.applyTurbo(effect.values)
            // The menu released every held game input on opening, so nothing is held under the old map.
            is MenuEffect.SetButtonMap -> host.buttonMap = effect.map
            // A tile: the game runs with it on, so the menu closes.
            is MenuEffect.SetSpeed -> { host.setSpeedToggle(effect.ff, effect.rewind); closeMenu() }
            is MenuEffect.SetMicButton -> { host.setMicButton(effect.shown); closeMenu() }
            MenuEffect.ResetGame -> { host.resetGame(); closeMenu() }
            MenuEffect.AdjustButtons -> host.adjustButtons()
            MenuEffect.UseTopScreen -> { dual.useTakenScreen(); closeMenu() }
            is MenuEffect.SetPlayer -> input.slots?.let { s ->
                val benchedBefore = s.outOfPlay
                s.assign(effect.slot, effect.key?.let(::DeviceKey)).forEach { port ->
                    input.releasePort(port)
                    // The rumble follows the pad now in the slot (none: silent; port 0 falls back to the phone).
                    val id = (s.slots()[port] as? SlotView.Playing)?.key?.let { k -> input.keysById.entries.firstOrNull { it.value == k }?.key }
                    host.rumbles.getOrNull(port)?.useDevice(id)
                }
                host.connectClaimedPorts()   // a slot filled here is connected; one emptied stays so (no unplug prompt)
                if (s.outOfPlay != benchedBefore) {
                    // Empty benched the pad that was there (for this session only), or a benched pad was chosen: the
                    // layout again as on a connect or disconnect (a benched pad does not hide the on-screen pad,
                    // [layoutControllerNames]), which republishes the panel.
                    host.onInputDevicesChanged()
                } else {
                    menuModel?.let(::publishPlayers)
                    dual.refreshDualPanel()
                }
            }
        }
    }

    /** The 3DS options the second-screen split or the video views hold for the session: a save keeps their stored values. */
    private fun dualForcedOptions(): Set<String> =
        if (!host.isN3ds) emptySet()
        else DualScreen.n3dsForcedOptions(dual.dualMode, halfFolded = false)?.keys.orEmpty() +
            if (renderer.n3dsViews) DualScreen.N3DS_VIEWS_CORE.keys else emptySet()

    /**
     * Reads the core's options on the emulation thread, then runs [then] on the main thread and redraws.
     * [then] gets null when the read failed.
     */
    private fun withCoreOptions(then: (List<CoreOption>?) -> Unit) {
        val view = host.retroView ?: return
        lifecycleScope.launch {
            // Values kept from the running core until a restart show (and save) as set, not as the core runs.
            val all = view.readCoreOptions()
                ?.let { CoreOptionFilter.withHiddenValues(CoreOptionFilter.withPending(it, pendingRestartOptions), host.hiddenValues) }
            then(all)
            menuModel?.let { menuState.value = it.state }
        }
    }

    private fun saveOptions(game: Boolean) {
        val store = host.configStore
        // The menu has already popped to Options; say so rather than silently doing nothing.
        if (store == null || host.retroView == null) { host.toast("Could not save options"); return }
        withCoreOptions { all ->
            // A failed read must never be written. An empty one (a core without options) still saves the
            // frontend keys; render() keeps every existing line it isn't given.
            if (all == null) { host.toast("Could not save options"); return@withCoreOptions }
            lifecycleScope.launch {
                // A game save before the cheat load lands would write an empty nx_cheats and wipe the saved list.
                if (game) host.cheatsLoad?.join()
                // Under the hotkey saves' lock, and with the frontend values read once it is held: a hotkey pressed
                // meanwhile has already applied its value, so this write keeps it instead of bringing back the old one.
                var savedRows: Pair<List<String>?, List<String>?> = null to null
                val written = host.configWrites.withLock {
                    // A key Graphics API forced for this launch keeps its stored value: the running one is the session's only.
                    // Shortcuts: only the rows overridden here (overrides inherit), never a full snapshot of what
                    // fires, so a later Controls → Shortcuts change still reaches the others; a row given back to the
                    // default loses its line ([Shortcuts.droppedOnSave]). The button mapping likewise: a game writes its own
                    // lines only while it differs from the console file's ([ButtonMap.gameConfig]).
                    // The turbo values as the shortcuts: only those set here ([TurboValues.droppedOnSave]).
                    val overrides = host.shortcutOverrides
                    val turbo = host.turboOverrides
                    val edited = host.buttonMap
                    val playedAs = if (host.padProfile().kind == PadProfile.Kind.GC) "GC" else host.gameTag
                    val running = all.map { it.key to it.value }.let { if (host.patchesSupported) Ps2Patches.withoutRetired(it) else it }
                    val values = CoreConfig.valuesToSave(running, host.storedValues, host.graphicsForcedOptions + dualForcedOptions()) + host.frontendValuesToSave().toList() +
                        ShaderOptions.activeParamEntries(renderer.shaderValues, renderer.shaderParams) + Shortcuts.toConfig(overrides) + TurboValues.toConfig(turbo) +
                        if (game) listOf(FrontendOptions.CHEATS to CheatSet.encode(host.cheatSet.enabledKeys())) else emptyList()
                    // Null while Dolphin's list is not read yet: the stored line stays.
                    val patchValues = host.patchSet.savedKeys()?.takeIf { game && host.patchesSupported }?.let { listOf(FrontendOptions.PATCHES to CheatSet.encode(it)) }.orEmpty()
                    // What a fresh start will read; before Dolphin's list the stored line stays, and the set still holds that line's names.
                    val patchLine = host.patchSet.savedKeys() ?: (host.patchSet.enabled.toList() + host.patchSet.savedOff.map { Ps2PatchSet.OFF_PREFIX + it })
                    savedRows = if (game) patchLine to host.cheatSet.enabledKeys() else null to null
                    val dropShortcuts = Shortcuts.droppedOnSave(overrides)
                    val dropTurbo = TurboValues.droppedOnSave(turbo)
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val (consoleFile, gameFile) = store.read()
                            val consoleMap = ButtonMap.fromFiles(null, consoleFile, host.gameTag)
                            val stored = if (game) ButtonMap.fromFiles(gameFile, consoleFile, host.gameTag) else consoleMap
                            val map = ButtonMap.toSave(edited, stored, host.gameTag, playedAs)
                            val mapLines = if (game) ButtonMap.gameConfig(map, consoleMap) else ButtonMap.toConfig(map)
                            val dropMap = ButtonMap.droppedOnSave(mapLines)
                            val drop = { key: String -> dropShortcuts(key) || dropTurbo(key) || dropMap(key) }
                            if (game) store.saveGame(values + mapLines + patchValues, drop) else store.saveConsole(values + mapLines, drop).also { store.deleteGame() }
                        }.onFailure { NxLog.w(TAG_LOG, "saving options failed", it) }.getOrNull()
                    }
                }
                if (written == null) host.toast("Could not save options") else {
                    host.configSource = if (game) ConfigSource.GAME else ConfigSource.CONSOLE
                    host.lockedOptions = written.locked + host.forcedOptions
                    if (host.dolphinPatchCodes) rowsSaved(savedRows)
                }
                val model = menuModel ?: return@launch
                if (written != null) {
                    model.setStatus(host.configSource)
                    model.showMessage("Save Changes", if (game) "Saved for game." else "Saved for console.")
                }
                menuState.value = model.state
            }
        }
    }

    /** Deletes the config file in use and falls back one layer (game → console → defaults), applied live. */
    private fun restoreOptions() {
        val store = host.configStore
        // The menu has already popped to Options; say so rather than silently doing nothing. Nothing restored: the
        // model's dropped shortcut overrides and button map come back.
        if (store == null || host.retroView == null) { host.toast("Could not save options"); menuModel?.let(::republishEdits); return }
        withCoreOptions { all ->
            if (all == null) { host.toast("Could not save options"); menuModel?.let(::republishEdits); return@withCoreOptions }
            lifecycleScope.launch {
                val restored = host.configWrites.withLock {   // after any hotkey save in flight, not interleaved with it
                    withContext(Dispatchers.IO) {
                        runCatching {
                            when (host.configSource) {
                                ConfigSource.GAME -> store.deleteGame()
                                ConfigSource.CONSOLE -> store.deleteConsole()
                                ConfigSource.NONE -> Unit
                            }
                            val (console, game) = store.read()
                            CoreConfig.resolve(host.descriptorDefaults, console, game, host.forcedOptions, host.hiddenValues) to
                                ButtonMap.fromFiles(game, console, host.gameTag)
                        }.onFailure { NxLog.w(TAG_LOG, "restoring options failed", it) }.getOrNull()
                    }
                }
                val next = restored?.first
                if (next == null) {
                    host.toast("Could not save options")
                } else {
                    // The renderer is never switched live; the restored config picks it at the next launch.
                    pendingRestartOptions.clear()
                    val dualForced = dualForcedOptions()   // the split's; leaving it puts the restored ones back
                    host.applyOptions(all.mapNotNull { o ->
                        if (o.key in NdsRenderer.APPLY_ON_RESTART) return@mapNotNull null
                        // A forced option keeps what the launch set (picodrive_input1 follows Controller Type through applyFrontend).
                        if (o.key in host.forcedOptions || o.key in host.graphicsForcedOptions || o.key in dualForced) return@mapNotNull null
                        val target = next.values[o.key] ?: o.defaultValue
                        if (target.isNotEmpty() && target != o.value) Variable(o.key, target) else null
                    })
                    host.configSource = next.source
                    host.lockedOptions = next.locked
                    host.storedValues = next.values
                    input.n3dsCoreValues(mapOf(N3dsOptions.DEADZONE to (next.values[N3dsOptions.DEADZONE] ?: "")))
                    host.applyFrontend(FrontendOptions.fromConfig(next.values, host.gameTag))
                    renderer.applyShader(ShaderOptions.fromConfig(next.values))
                    host.applyShortcuts(Shortcuts.fromConfig(next.values))   // the layer fallen back to's, none for defaults
                    host.applyTurbo(TurboValues.fromConfig(next.values))
                    host.buttonMap = restored.second
                    if (host.dolphinPatchCodes) rowsSaved(Ps2Patches.savedFrom(next.values, next.source) to CheatSet.savedFrom(next.values, next.source))
                }
                val model = menuModel ?: return@launch
                host.publishShortcuts(model)   // the model dropped its overrides; a failed restore puts the ones in effect back
                publishButtonMap(model)
                if (next != null) {
                    model.setFrontend(host.frontendValues, renderer.overlayNames(), host.menuLocked(), host.gameTag, overlayAvailable = !renderer.ndsSplit)
                    model.setShaders(renderer.shaderValues, renderer.presetNames, renderer.shaderParams)
                    model.setStatus(host.configSource)
                    model.showMessage("Save Changes", if (next.source == ConfigSource.CONSOLE) "Restored console config." else "Restored defaults.")
                }
                menuState.value = model.state
            }
        }
    }

    /** The Patches tab's notes follow what a fresh start will read, in the menu's panel and the dual-screen one. */
    private fun rowsSaved(saved: Pair<List<String>?, List<String>?>) {
        host.patchRowsSaved(saved.first, saved.second)
        menuModel?.let { it.launchNotes = host.launchNotes; it.setPatches(host.patchSet); menuState.value = it.state }
        dual.refreshDualPanel()
    }

    private fun republishEdits(model: InGameMenuModel) {
        host.publishShortcuts(model)
        publishButtonMap(model)
        menuState.value = model.state
    }

    /** The game's button mapping, with the Wii controller, New 3DS controls or GameCube pad its rows are named for. */
    fun publishButtonMap(model: InGameMenuModel) {
        val profile = host.padProfile()
        model.setButtonMap(host.buttonMap, profile.wiiPad, profile.n3dsNew, gameCube = profile.kind == PadProfile.Kind.GC)
    }

    /** The Players tab's data in the open menu. */
    fun publishPlayers(model: InGameMenuModel) {
        val (slotRows, padRows) = input.playerRows() ?: return
        model.setPlayers(slotRows, padRows)
        menuState.value = model.state
    }
}

/** The window, orientation and pad skin glass the in-game menu lays out for ([menuFrame]). */
internal data class MenuFrame(val window: DpSize, val portrait: Boolean, val skinGlass: PxRect?)

/**
 * What the in-game menu lays out for: on the second display ([onSecond]) its window there ([secondWindow]); here a pad
 * skin's glass when one is shown, else the window. The dual-screen panel the menu takes the place of reads the same, so
 * its page inset is the menu's.
 */
@Composable
internal fun menuFrame(padLayout: PadLayoutController, onSecond: Boolean, secondWindow: DpSize?): MenuFrame {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val container = LocalWindowInfo.current.containerSize
    // the skin's state, not the view: the frame follows a skin that goes or comes under the open menu
    val glass = if (onSecond || !padLayout.skinShownState.value) null else padLayout.skinMenuRoom()
    val portrait = DualMenu.menuPortrait(glass, onSecond, config.orientation == Configuration.ORIENTATION_PORTRAIT)
    val window = secondWindow.takeIf { onSecond } ?: glass?.let { g -> with(density) { DpSize(g.width.toDp(), g.height.toDp()) } }
        ?: with(density) { DpSize(container.width.toDp(), container.height.toDp()) }
    return MenuFrame(window, portrait, glass)
}
