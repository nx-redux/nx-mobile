package com.nxredux.mobile.ui

import com.nxredux.mobile.moonlight.MacroParse
import com.nxredux.mobile.moonlight.MacroScript
import com.nxredux.mobile.moonlight.PadButton
import com.nxredux.mobile.moonlight.PadButtons
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random

/** What a button's (or the Add row's) menu offers ([moonlightKeysActions]). */
enum class MoonlightKeysAction(val label: String) {
    EDIT("Edit"), MOVE_UP("Move up"), MOVE_DOWN("Move down"), DELETE("Delete"),
    ADD("Add button"), HELP("How macros are written"), RESET("Reset to the default buttons"),
}

/** The question a [MoonlightKeysModal.Confirm] asks. */
enum class MoonlightKeysConfirm { DELETE, RESET }

/** What lies over the Bottom screen page; every one takes the pad while it is up. */
sealed interface MoonlightKeysModal {
    data class Menu(val actions: List<MoonlightKeysAction>, val position: Int, val index: Int = 0) : MoonlightKeysModal

    /**
     * The two prompts of adding ([position] null) or editing a button, one after the other: its [label], then its
     * [script] ([MacroScript]). B on the script returns to the label; on the label it cancels.
     */
    data class Edit(val position: Int?, val step: Field, val label: String, val script: String) : MoonlightKeysModal {
        enum class Field { LABEL, SCRIPT }

        val draft: String get() = if (step == Field.LABEL) label else script
        val title: String get() = if (step == Field.LABEL) "Button label" else "Keys or macro"
    }

    data class Confirm(val what: MoonlightKeysConfirm, val position: Int = -1) : MoonlightKeysModal

    /** How a script is written, as plain lines. */
    data object Help : MoonlightKeysModal
}

/** The menu rows of the row at [position] among [count] buttons: a button's, or (at [count]) the Add row's. */
fun moonlightKeysActions(position: Int, count: Int): List<MoonlightKeysAction> =
    if (position >= count) listOf(MoonlightKeysAction.ADD, MoonlightKeysAction.HELP, MoonlightKeysAction.RESET)
    else buildList {
        add(MoonlightKeysAction.EDIT)
        if (position > 0) add(MoonlightKeysAction.MOVE_UP)
        if (position < count - 1) add(MoonlightKeysAction.MOVE_DOWN)
        add(MoonlightKeysAction.DELETE)
        add(MoonlightKeysAction.HELP)
    }

/** The page's row count: every button and the Add row after them. */
internal fun moonlightKeysRows(buttons: List<PadButton>): Int = buttons.size + 1

/** The words of [MoonlightKeysModal.Help]: label and value pairs, a blank label a plain line. */
internal val MOONLIGHT_KEYS_HELP: List<Pair<String, String>> = listOf(
    "" to "A button sends keys or runs a macro. Steps are separated by commas.",
    "Keys" to "Ctrl+C  ·  Alt+Tab  ·  Win+D  ·  Esc  ·  F11",
    "Hold" to "down:Shift, A, up:Shift",
    "Text" to "\"hello\"  types it, whatever the PC's layout",
    "Pause" to "250ms  ·  1.5s",
    "Mouse" to "click  ·  rclick  ·  mclick  ·  dclick",
    "Keyboard" to "@keyboard  opens Android's keyboard",
    "" to "A plus key is Plus, a comma key is Comma.",
)

/**
 * Tools → Moonlight → Bottom screen (and Settings → Moonlight → Keys and macros): the buttons of the bottom screen's Keys
 * tab, one row each and an Add row. A edits (a label, then the keys or macro in [MacroScript]'s words, checked before it
 * saves), X adds, MENU moves or deletes, Y explains the words. Edits go to [pad] at once.
 */
internal class MoonlightKeysController(
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val notice: (String) -> Unit,
    private val pad: PadButtons,
) {
    /** Where B leaves to: the Moonlight PC list, or Settings. */
    private var leave: () -> Unit = {}

    fun open(leave: () -> Unit) {
        this.leave = leave
        val buttons = pad.buttons.value
        screen.value = Screen.MoonlightKeys(buttons)
        selection.value = ListSelection(0, moonlightKeysRows(buttons))
    }

    private fun current(): Screen.MoonlightKeys? = screen.value as? Screen.MoonlightKeys

    private fun setModal(m: MoonlightKeysModal?) { current()?.let { screen.value = it.copy(modal = m) } }

    private fun refresh(select: Int? = null) {
        val s = current() ?: return
        val buttons = pad.buttons.value
        screen.value = s.copy(buttons = buttons)
        val count = moonlightKeysRows(buttons)
        selection.value = ListSelection(select ?: selection.value.index, count).clampedTo(count)
    }

    fun back(s: Screen.MoonlightKeys) {
        when (val m = s.modal) {
            null -> leave()
            is MoonlightKeysModal.Edit ->
                if (m.step == MoonlightKeysModal.Edit.Field.SCRIPT) setModal(m.copy(step = MoonlightKeysModal.Edit.Field.LABEL)) else setModal(null)
            else -> setModal(null)
        }
    }

    /** A tap on a row of an open menu moves its highlight. */
    fun selectModal(index: Int) {
        (current()?.modal as? MoonlightKeysModal.Menu)?.let { setModal(it.copy(index = index.coerceIn(0, it.actions.lastIndex))) }
    }

    /** The prompt's text for its current field. */
    fun draft(text: String) {
        val s = current() ?: return
        val m = s.modal as? MoonlightKeysModal.Edit ?: return
        screen.value = s.copy(modal = when (m.step) {
            MoonlightKeysModal.Edit.Field.LABEL -> m.copy(label = text.take(PadButton.MAX_LABEL))
            MoonlightKeysModal.Edit.Field.SCRIPT -> m.copy(script = text.take(PadButton.MAX_SCRIPT))
        })
    }

    /** The buttons of the page; false for another screen. */
    fun onButton(s: Screen, button: NxButton): Boolean {
        if (s !is Screen.MoonlightKeys) return false
        val modal = s.modal
        if (modal != null) { onModalButton(s, modal, button); return true }
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> activate(s)
            NxButton.B -> back(s)
            NxButton.MENU -> setModal(MoonlightKeysModal.Menu(moonlightKeysActions(selection.value.index, s.buttons.size), selection.value.index))
            NxButton.X -> startEdit(null, s)
            NxButton.Y -> setModal(MoonlightKeysModal.Help)
            else -> Unit
        }
        return true
    }

    private fun activate(s: Screen.MoonlightKeys) {
        val row = selection.value.index
        startEdit(row.takeIf { it < s.buttons.size }, s)
    }

    private fun startEdit(position: Int?, s: Screen.MoonlightKeys) {
        val b = position?.let { s.buttons.getOrNull(it) }
        setModal(MoonlightKeysModal.Edit(position.takeIf { b != null }, MoonlightKeysModal.Edit.Field.LABEL, b?.label.orEmpty(), b?.script.orEmpty()))
    }

    private fun onModalButton(s: Screen.MoonlightKeys, modal: MoonlightKeysModal, button: NxButton) {
        when (modal) {
            is MoonlightKeysModal.Menu -> when (button) {
                NxButton.UP -> setModal(modal.copy(index = (modal.index - 1).coerceAtLeast(0)))
                NxButton.DOWN -> setModal(modal.copy(index = (modal.index + 1).coerceAtMost(modal.actions.lastIndex)))
                NxButton.B -> setModal(null)
                NxButton.A -> modal.actions.getOrNull(modal.index)?.let { menuAction(s, modal.position, it) }
                else -> Unit
            }
            is MoonlightKeysModal.Edit -> when (button) {
                NxButton.A -> confirmEdit(s, modal)
                NxButton.B -> back(s)
                else -> Unit
            }
            is MoonlightKeysModal.Confirm -> when (button) {
                NxButton.A -> confirmed(modal)
                NxButton.B -> setModal(null)
                else -> Unit
            }
            MoonlightKeysModal.Help -> if (button == NxButton.A || button == NxButton.B) setModal(null)
        }
    }

    private fun menuAction(s: Screen.MoonlightKeys, position: Int, action: MoonlightKeysAction) {
        when (action) {
            MoonlightKeysAction.EDIT -> startEdit(position, s)
            MoonlightKeysAction.ADD -> startEdit(null, s)
            MoonlightKeysAction.MOVE_UP -> move(s, position, -1)
            MoonlightKeysAction.MOVE_DOWN -> move(s, position, +1)
            MoonlightKeysAction.DELETE -> setModal(MoonlightKeysModal.Confirm(MoonlightKeysConfirm.DELETE, position))
            MoonlightKeysAction.HELP -> setModal(MoonlightKeysModal.Help)
            MoonlightKeysAction.RESET -> setModal(MoonlightKeysModal.Confirm(MoonlightKeysConfirm.RESET))
        }
    }

    private fun move(s: Screen.MoonlightKeys, position: Int, by: Int) {
        val to = position + by
        if (position !in s.buttons.indices || to !in s.buttons.indices) return setModal(null)
        val list = s.buttons.toMutableList()
        list.add(to, list.removeAt(position))
        pad.set(list)
        setModal(null)
        refresh(select = to)
    }

    private fun confirmEdit(s: Screen.MoonlightKeys, edit: MoonlightKeysModal.Edit) {
        when (edit.step) {
            MoonlightKeysModal.Edit.Field.LABEL -> {
                if (edit.label.isBlank()) { error.value = "Give the button a name"; return }
                setModal(edit.copy(label = edit.label.trim(), step = MoonlightKeysModal.Edit.Field.SCRIPT))
            }
            MoonlightKeysModal.Edit.Field.SCRIPT -> {
                val script = edit.script.trim()
                (MacroScript.parse(script) as? MacroParse.Error)?.let { error.value = it.message; return }
                val list = s.buttons.toMutableList()
                val at = edit.position
                if (at != null && at in list.indices) {
                    list[at] = list[at].copy(label = edit.label, script = script)
                } else {
                    if (list.size >= PadButton.MAX_BUTTONS) { error.value = "At most ${PadButton.MAX_BUTTONS} buttons"; return }
                    list += PadButton(newId(list), edit.label, script)
                }
                pad.set(list)
                setModal(null)
                refresh(select = at ?: list.lastIndex)
                notice("Saved ${edit.label}")
            }
        }
    }

    private fun confirmed(c: MoonlightKeysModal.Confirm) {
        val s = current() ?: return
        when (c.what) {
            MoonlightKeysConfirm.DELETE -> {
                val removed = s.buttons.getOrNull(c.position)
                pad.set(s.buttons.filterIndexed { i, _ -> i != c.position })
                setModal(null)
                refresh()
                removed?.let { notice("Deleted ${it.label}") }
            }
            MoonlightKeysConfirm.RESET -> {
                pad.reset()
                setModal(null)
                refresh(select = 0)
                notice("The default buttons are back")
            }
        }
    }

    private fun newId(existing: List<PadButton>): String {
        while (true) {
            val id = "b" + Random.nextLong(0, Long.MAX_VALUE).toString(36).take(6)
            if (existing.none { it.id == id }) return id
        }
    }
}
