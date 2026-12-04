package com.nxredux.mobile.moonlight

import kotlinx.coroutines.flow.StateFlow

/*
 * The bottom screen while a stream runs: a trackpad with mouse buttons under it and a pad of keyboard buttons and
 * macros. The panel (ui/nx/StreamPanel) draws it and talks to the stream through [StreamInput]; the buttons live in a
 * [PadButtons] store, edited in NX Redux's menu (Tools -> Moonlight -> Bottom screen) and read by the panel.
 */

/** A mouse button, numbered as Moonlight's wire protocol is (MouseButtonPacket.BUTTON_*). */
enum class MouseButton(val id: Int) { LEFT(1), MIDDLE(2), RIGHT(3), X1(4), X2(5) }

/**
 * What the bottom screen sends into the stream in progress. Fire and forget: with no stream ([streaming] false) every
 * call does nothing. Called from the main thread.
 */
interface StreamInput {
    /** A stream is connected and takes input. */
    val streaming: StateFlow<Boolean>

    /** Moves the PC's mouse by ([dx], [dy]) in stream pixels. */
    fun mouseMove(dx: Int, dy: Int)

    fun mouseButton(button: MouseButton, down: Boolean)

    /** Scrolls by [vertical] (positive up) and [horizontal] (positive right), in 1/120 notches (120 = one notch). */
    fun scroll(vertical: Int, horizontal: Int)

    /** A key by its Windows virtual-key code ([MacroScript]'s key names). Modifier flags follow the keys held. */
    fun key(vk: Int, down: Boolean)

    /** Types [text] on the PC, whatever its layout. */
    fun text(text: String)

    /** Opens or closes Android's keyboard over the stream. */
    fun toggleKeyboard()
}

/** One button on the Keys tab: its [label] and what it does ([script], in [MacroScript]'s grammar). */
data class PadButton(val id: String, val label: String, val script: String) {
    companion object {
        /** A button's label and script are kept to these lengths. */
        const val MAX_LABEL = 16
        const val MAX_SCRIPT = 400
        const val MAX_BUTTONS = 48
    }
}

/** The Keys tab's buttons, in order. */
interface PadButtons {
    val buttons: StateFlow<List<PadButton>>

    /** Replaces the whole list (the editor's add / edit / move / delete). */
    fun set(buttons: List<PadButton>)

    /** Puts [DEFAULT_PAD_BUTTONS] back. */
    fun reset()
}

/** What a fresh install offers on the Keys tab: the keys a streamed PC wants most from a handheld. */
val DEFAULT_PAD_BUTTONS: List<PadButton> = listOf(
    PadButton("esc", "Esc", "Esc"),
    PadButton("tab", "Tab", "Tab"),
    PadButton("enter", "Enter", "Enter"),
    PadButton("win", "Win", "Win"),
    PadButton("alttab", "Alt+Tab", "Alt+Tab"),
    PadButton("altf4", "Alt+F4", "Alt+F4"),
    PadButton("copy", "Copy", "Ctrl+C"),
    PadButton("paste", "Paste", "Ctrl+V"),
    PadButton("undo", "Undo", "Ctrl+Z"),
    PadButton("taskmgr", "Task Mgr", "Ctrl+Shift+Esc"),
    PadButton("desktop", "Desktop", "Win+D"),
    PadButton("keyboard", "Keyboard", "@keyboard"),
)

/** How the trackpad answers a finger. */
data class TrackpadSettings(
    /** Pointer speed: 1 is one stream pixel per finger pixel before acceleration. */
    val speed: Float = 1f,
    /** A quick tap clicks (one finger left, two right, three middle). */
    val tapToClick: Boolean = true,
    /** Two fingers up scroll the page up (as a phone does) instead of down (as a mouse wheel does). */
    val naturalScroll: Boolean = false,
) {
    companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 3f
    }
}

/** The bottom screen's two tabs. */
enum class StreamPanelTab(val label: String) { TRACKPAD("Trackpad"), KEYS("Keys") }

/** What the panel reads: the buttons, the trackpad's settings and the tab it opens on. */
interface StreamPanelPrefs {
    val trackpad: StateFlow<TrackpadSettings>
    val startTab: StreamPanelTab
    /** Remembers the tab last used (read back as [startTab] next time). */
    fun rememberTab(tab: StreamPanelTab)
}
