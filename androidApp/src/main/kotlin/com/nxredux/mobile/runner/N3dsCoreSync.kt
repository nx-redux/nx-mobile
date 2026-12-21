package com.nxredux.mobile.runner

import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.options.N3dsOptions
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.Variable

/** What [N3dsCoreSync] needs from [GameActivity]: the game and window state it reads, the core options it sends. */
internal interface N3dsCoreSyncHost {
    val isN3ds: Boolean
    val frontendValues: Map<String, String>
    /** A running session that allows no option changes. */
    val netplayLocks: Boolean
    fun isLandscape(): Boolean
    fun screenClass(): ScreenClass
    fun applyOptions(vars: List<Variable>)
}

/**
 * What the 3DS core is told about the screens' layout: its layout and touch-screen proportion for the row in use, the
 * half-folded swap pin, and the cursor in stylus mode. Main thread.
 */
internal class N3dsCoreSync(
    private val host: N3dsCoreSyncHost,
    private val input: GameInputRouter,
    private val padLayout: PadLayoutController,
    private val renderer: FrontendRenderer,
    private val dual: DualScreenController,
) {
    /**
     * 3DS: the core's layout from the row in use (orientation, controller) and the cursor kept shown in stylus mode.
     * A value the core has is not sent again.
     */
    fun syncN3dsCore() {
        if (!host.isN3ds) return
        val screen = host.screenClass()
        if (renderer.n3dsViews) {
            // The core keeps its Default: a layout, proportion, rotation or fold is the app's to draw, at once.
            renderer.n3dsComposeLayout = N3dsOptions.coreLayoutFor(host.frontendValues, host.isLandscape(), renderer.ndsControllerMode(), screen, n3dsSkinStack())
            renderer.n3dsProportion = n3dsProportion(screen = screen)
            host.applyOptions(listOf(
                Variable(N3dsOptions.CURSOR_VISIBLE, N3dsOptions.cursorVisible(input.n3dsHotkeys.stylus)),
                // Stylus mode steers the core's pointer with the right stick, which is the C-stick alone outside it.
                Variable(N3dsOptions.ANALOG_FUNCTION, N3dsOptions.analogFunction(input.n3dsHotkeys.stylus)),
            ))
            renderer.relayoutFrontend()
            return
        }
        val options = listOf(
            Variable(N3dsOptions.LAYOUT, N3dsOptions.coreLayoutFor(host.frontendValues, host.isLandscape(), renderer.ndsControllerMode(), screen, n3dsSkinStack())),
            // Large screen halves the touch screen (portrait: fills the height left), Stacked keeps both alike: a layout
            // change updates it too.
            Variable(N3dsOptions.STACKED_SMALL_PROPORTION, n3dsProportion(screen = screen)),
            Variable(N3dsOptions.CURSOR_VISIBLE, N3dsOptions.cursorVisible(input.n3dsHotkeys.stylus)),
            Variable(N3dsOptions.ANALOG_FUNCTION, N3dsOptions.analogFunction(input.n3dsHotkeys.stylus)),
        ).withN3dsSplit(DualScreen.n3dsForcedOptions(dual.dualMode, n3dsSkinStack()))
        // Half-folded pins the swap (the app's SWAP moves the screens across the hinge): the user's values are noted as it
        // starts and put back when flat again. A second screen's split holds them meanwhile, and puts back none while
        // half-folded ([DualScreenController.restoreN3dsScreen]).
        val pinned = n3dsHalfFoldedPin(dual.dualMode)
        if (pinned && !n3dsSwapPinnedHalfFolded) dual.captureN3dsSwap()
        // Azahar reports the new frame size some frames after its layout changes (a hotkey or menu cycle, a rotation, a
        // second screen's split or its restore): lay out again when it arrives, if the view's geometry flow has not.
        // Large screen and Stacked share the core layout and differ only in the touch screen's proportion, so either counts.
        // A fold or unfold moves the screens' regions at once, ahead of the new frame: the picture is held until it comes.
        val layout = options.filter { it.key == N3dsOptions.LAYOUT || it.key == N3dsOptions.STACKED_SMALL_PROPORTION }.associate { it.key to it.value }
        val halfFolded = n3dsSkinStack()
        if (lastN3dsLayout != null && layout != lastN3dsLayout) renderer.watchGeometry(holdPicture = halfFolded != lastN3dsHalfFolded)
        lastN3dsLayout = layout
        lastN3dsHalfFolded = halfFolded
        host.applyOptions(options)
        if (!pinned && n3dsSwapPinnedHalfFolded && DualScreen.n3dsCoreOptions(dual.dualMode) == null) dual.restoreN3dsScreen()
        n3dsSwapPinnedHalfFolded = pinned
    }

    /**
     * Half-folded with no second screen in use pins the core's swap ([DualScreen.n3dsForcedOptions]); never under netplay,
     * whose core options stay as the session launched them.
     */
    fun n3dsHalfFoldedPin(mode: DualMode): Boolean = n3dsSkinStack() && mode == DualMode.OFF && !host.netplayLocks

    /** The core's swap was last pinned by half-folding ([syncN3dsCore]): flat again puts the user's values back. */
    var n3dsSwapPinnedHalfFolded = false
    /** The player's Swap Screen Mode (Toggle / Hold), which the app's SWAP follows under video views. */
    var n3dsSwapMode = "Toggle"

    /**
     * A 3DS under a pad skin cuts its screens from the Stacked frame: the core is then Stacked with equal screens
     * ([N3dsOptions.coreLayoutFor]), whatever layout the player saved. Every layout ([PadLayoutController.applyLayout])
     * calls [syncN3dsCore]. A second screen's split still wins ([withN3dsSplit]). Not under netplay, which keeps the
     * player's layout (drawn whole in the skin).
     */
    fun n3dsSkinStack(): Boolean = host.isN3ds && padLayout.skinShown && !host.netplayLocks


    /**
     * The 3DS touch screen's proportion for the row in use ([N3dsOptions.stackedSmallProportion]): Large screen in portrait
     * fills the height left in the picture's space when it is known ([FrontendRenderer.n3dsPictureSpace]).
     */
    fun n3dsProportion(landscape: Boolean = host.isLandscape(), screen: ScreenClass = host.screenClass()): String =
        N3dsOptions.stackedSmallProportion(host.frontendValues, landscape, renderer.ndsControllerMode(), screen, n3dsSkinStack(), renderer.n3dsPictureSpace)

    /**
     * The 3DS was laid out flat: a Large screen in portrait whose space now gives another proportion than the core has
     * ([FrontendRenderer.n3dsProportion]) sends it, as a layout switch ([syncN3dsCore]): the new frame is watched for and
     * the 3D scale held until it comes. Not while a second screen's split or the half-folded pin holds the core's options,
     * nor under netplay (no option changes mid-session).
     */
    fun onN3dsPictureSpace() {
        if (!host.isN3ds || host.netplayLocks || DualScreen.n3dsForcedOptions(dual.dualMode, n3dsSkinStack()) != null) return
        val proportion = n3dsProportion()
        if (proportion != renderer.n3dsProportion) NxLog.i(TAG_LOG, "3DS proportion ${renderer.n3dsProportion} -> $proportion " +
            "(layout ${N3dsOptions.appLayoutFor(host.frontendValues, host.isLandscape(), renderer.ndsControllerMode(), host.screenClass())}, ${host.screenClass()}, space ${renderer.n3dsPictureSpace})")
        if (renderer.n3dsViews) {
            if (proportion != renderer.n3dsProportion) { renderer.n3dsProportion = proportion; renderer.relayoutFrontend() }
            return
        }
        if (proportion == renderer.n3dsProportion) return
        lastN3dsLayout = lastN3dsLayout?.plus(N3dsOptions.STACKED_SMALL_PROPORTION to proportion)
        renderer.watchGeometry(why = "3DS Large screen proportion $proportion sent")
        host.applyOptions(listOf(Variable(N3dsOptions.STACKED_SMALL_PROPORTION, proportion)))
    }

    /** The core layout and touch-screen proportion last sent for the 3DS ([syncN3dsCore]); null before the first. */
    private var lastN3dsLayout: Map<String?, String?>? = null
    /** Whether that layout was the half-folded one: a change between the two holds the picture for the new frame. */
    private var lastN3dsHalfFolded = false
}
