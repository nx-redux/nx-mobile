package com.nxredux.mobile.runner

import com.nxredux.mobile.options.PxRect
import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import com.nxredux.mobile.R
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.ui.skinlayout.SkinEditorState
import com.nxredux.mobile.ui.skinlayout.SkinLayoutEdit
import com.nxredux.mobile.ui.skinlayout.SkinLayoutEditor
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.theme.nxColorsFor

/** What [SkinEditOverlay] needs from [GameActivity]: the open menu it sits over, the settings it saves to, the pad's relayout. */
internal interface SkinEditHost : GameScreenHost {
    val menuOpen: Boolean
    val settings: AndroidAppSettings
    fun relayoutPad()
}

/** The in-game menu's Adjust buttons: the skin layout editor over the paused game. Main thread. */
internal class SkinEditOverlay(
    private val host: SkinEditHost,
    private val padLayout: PadLayoutController,
    private val menu: InGameMenuController,
    private val saves: SaveSession,
) {
    private val activity get() = host.activity
    /** The editor is up: Back and B leave it, every other key and stick waits ([GameActivity.dispatchKeyEvent]). */
    val shown: Boolean get() = skinEditView != null

    /** The Adjust buttons editor over the paused game ([adjustButtons]) and its state; null while it isn't up. */
    private var skinEditView: ComposeView? = null
    private var skinEditState: SkinEditorState? = null

    /**
     * The menu's Adjust buttons: the paused frame grabbed, then the skin layout editor for the layout being played over
     * everything, the menu hidden under it. The game stays paused; Save and Cancel both come back to the menu as it was.
     */
    fun adjustButtons() {
        if (!host.menuOpen || host.quitting || skinEditView != null) return
        val edit = padLayout.skinEdit() ?: run { host.toast("No button layout fits this screen"); return }
        val picture = { saves.captureThumbnail(fullSize = true) { frame -> showSkinEdit(edit, frame) } }
        // Bare buttons lie over the game as it stands, both screens of a DS / 3DS game: the display's own picture, in its place.
        if (edit.bare) saves.captureDisplay { frame, at -> if (frame != null) showSkinEdit(edit, frame, at) else picture() } else picture()
    }

    /** The editor for [edit], [frame] behind it (black without one), at [frameAt] when it is a whole display's; only over the open menu (it closes with it). */
    private fun showSkinEdit(edit: PadLayoutController.SkinEdit, frame: Bitmap?, frameAt: PxRect? = null) {
        if (!host.menuOpen || host.quitting || skinEditView != null) { frame?.recycle(); return }
        val root = activity.findViewById<FrameLayout>(R.id.root)
        // the layout drawn now: the bare buttons are the overlay's, edited apart from the skin's
        val state = SkinLayoutEdit.state(host.settings, edit.consoleId, edit.placement, edit.w, edit.h, overlay = edit.bare, minTouchPx = activity.resources.displayMetrics.density * MIN_TOUCH_DP, useStick = edit.useStick)
        val colors = nxColorsFor(host.settings.accent, host.settings.secondaryAccent)
        val title = CoreRegistry.consoles.firstOrNull { it.id == edit.consoleId }?.displayName ?: "Adjust buttons"
        val picture = edit.picture.asImageBitmap()
        val parts = edit.parts?.asImageBitmap()
        val backdrop = frame?.asImageBitmap()
        menu.menuRouter.releaseAll()
        val view = ComposeView(activity).apply {
            setContent {
                NxTheme(colors = colors) {
                    BoxWithConstraints(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                        // a new window size (a turn, a fold) is another layout: the edit ends unsaved
                        if (constraints.maxWidth != edit.w || constraints.maxHeight != edit.h) {
                            androidx.compose.runtime.LaunchedEffect(Unit) { closeSkinEdit() }
                            return@BoxWithConstraints
                        }
                        SkinLayoutEditor(
                            state, picture, parts, edit.bare, backdrop, title,
                            onSave = { saved ->
                                SkinLayoutEdit.save(host.settings, edit.consoleId, edit.placement.spec.id, saved)
                                closeSkinEdit()
                                host.relayoutPad()
                            },
                            onClose = ::closeSkinEdit,
                            backdropAt = frameAt,
                        )
                    }
                }
            }
        }
        skinEditView = view
        skinEditState = state
        menu.menuView?.visibility = View.INVISIBLE
        // last: over the game, the pad, the menu and the notifications
        root.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    /** The editor goes (saved or not) and the menu shows again as it was (none when the menu closed: [GameActivity.resumeAfterMenu]). */
    fun closeSkinEdit() {
        val view = skinEditView ?: return
        skinEditView = null
        skinEditState = null
        val root = activity.findViewById<FrameLayout>(R.id.root)
        root.post { root.removeView(view) }   // not from inside its own touch or composition
        menu.menuView?.visibility = View.VISIBLE
    }

    /** Back or B over the editor: while "Discard changes?" shows they keep editing; else a cancel (asking first when changed). */
    fun skinEditBack() {
        val e = skinEditState ?: return closeSkinEdit()
        if (e.confirmDiscard) e.keepEditing() else if (e.requestCancel()) closeSkinEdit()
    }
}
