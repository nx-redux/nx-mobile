package com.nxredux.mobile.ui

import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetList
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.WidgetWidth
import com.nxredux.mobile.widgets.firstSize
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.moved
import com.nxredux.mobile.widgets.resized
import com.nxredux.mobile.widgets.shownWidth
import com.nxredux.mobile.widgets.widgetWidths
import kotlinx.coroutines.flow.MutableStateFlow

/** The Edit menu's items in order ([WidgetEdit.Menu.item]). */
internal val WIDGET_MENU = listOf("Move", "Size", "Remove")

/** The Add tile's place in the flow while editing: a Half one row tall, after the last widget. */
private val ADD_TILE = PlacedWidget(-1, "", WidgetWidth.HALF, 1)

/** An app in Add widget: its package [id] and [label], its [widgets] by label, and [icon] the launchable app id its icon is drawn from. */
data class WidgetApp(val id: String, val label: String, val widgets: List<WidgetProvider>, val icon: String? = null)

/** [providers] as Add widget lists them: one entry per app, the apps by label and each app's widgets by label, case aside. */
internal fun widgetApps(providers: List<WidgetProvider>): List<WidgetApp> =
    providers.groupBy { it.app }.map { (id, widgets) -> WidgetApp(id, widgets.first().appLabel, widgets.sortedBy { it.label.lowercase() }) }
        .sortedBy { it.label.lowercase() }

/** A size as Add widget shows it: the width's label and the rows, `Half × 1`. */
internal fun widgetSizeText(width: WidgetWidth, rows: Int): String = "${width.label} × $rows"

/** The cells the page lays out on [columns]: [items], then in Edit ([editing]) the Add tile. */
internal fun widgetPageCells(items: List<PlacedWidget>, columns: Int, editing: Boolean): List<WidgetCell> =
    flowWidgets(if (editing) items + ADD_TILE else items, columns)

/**
 * The ring's next cell from [from] on the d-pad [button], blocks as [cells] place them: LEFT / RIGHT the neighbour on
 * the same line, UP / DOWN the block on the line above / below under the ring's left column. Null past the edge.
 */
internal fun widgetStep(cells: List<WidgetCell>, from: Int, button: NxButton): Int? {
    val at = cells.getOrNull(from) ?: return null
    return when (button) {
        NxButton.LEFT -> cells.getOrNull(from - 1)?.takeIf { it.row == at.row }?.index
        NxButton.RIGHT -> cells.getOrNull(from + 1)?.takeIf { it.row == at.row }?.index
        NxButton.UP -> cells.filter { it.row < at.row }.maxOfOrNull { it.row }?.let { lineBlock(cells, it, at.column) }
        NxButton.DOWN -> cells.filter { it.row > at.row }.minOfOrNull { it.row }?.let { lineBlock(cells, it, at.column) }
        else -> null
    }
}

/** The block on the line at [row] that covers [column]; a shorter line, its last one before it (a line starts at column 0). */
private fun lineBlock(cells: List<WidgetCell>, row: Int, column: Int): Int {
    val line = cells.filter { it.row == row }
    return (line.firstOrNull { column in it.column until it.column + it.span } ?: line.last { it.column <= column }).index
}

/**
 * The Widgets page's widgets and pad: the stored list ([AppSettings.widgetList], every change saved at once), the ring
 * (the shared selection: [Screen.Widgets.items], one more in Edit for the Add tile) and Edit mode. [onAdd] opens the
 * Add widget screen ([openPicker]), listed through [loader]; [showPage] shows the Widgets tab the menu's own way.
 */
internal class WidgetsController(
    private val settings: AppSettings,
    private val host: WidgetHost,
    private val launcher: AppLauncher?,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val loader: ScreenLoader,
    private val showPage: () -> Unit,
    private val onAdd: () -> Unit,
) {
    /** The page's column count and one column's width in dp, as it last laid out; 2 columns until it does. */
    var columns = 2
        private set
    var cellWidthDp = 0f
        private set

    /** The Edit step and ring of the Widgets page Add widget opened over: B or a cancelled add go back to them. */
    private var pickerFrom: Pair<WidgetEdit?, Int>? = null
    private var pickerColumns = 0   // the picker's panel columns; 0 until it lays out
    private var adding = false   // the platform's add is under way: another pick waits for it

    init {
        if (settings.showWidgetsPage) host.setListening(true)   // off, the host is never started
    }

    fun onColumns(columns: Int, cellWidthDp: Float) {
        this.columns = columns.coerceAtLeast(1)
        this.cellWidthDp = cellWidthDp
    }

    fun items(): List<PlacedWidget> = WidgetList.decode(settings.widgetList)

    /** The page opens: widgets the system no longer has (their app uninstalled) leave the list, their ids freed. */
    fun onOpen() {
        val (kept, gone) = items().partition { host.known(it.id) }
        if (gone.isEmpty()) return
        gone.forEach { host.remove(it.id) }
        save(kept)
    }

    /**
     * A press on the page [s]; false when the menu's own handling is to have it (L1 / R1, LEFT / RIGHT past the edge, the
     * global buttons). In Edit every press is the page's, so nothing slides it away.
     */
    fun onButton(s: Screen.Widgets, button: NxButton, repeat: Boolean): Boolean {
        val at = selection.value.index
        when (val edit = s.edit) {
            null -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                    val next = widgetStep(widgetPageCells(s.items, columns, editing = false), at, button)
                        ?: return button == NxButton.UP || button == NxButton.DOWN
                    selection.value = selection.value.copy(index = next)
                }
                NxButton.A -> s.items.getOrNull(at).let { w -> if (w == null) onAdd() else host.appOf(w.provider)?.let { launcher?.launch(it) } }
                NxButton.Y -> enterEdit(null)   // locked: nothing, not the menu's Y either
                else -> return false
            }
            WidgetEdit.Browse -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT ->
                    widgetStep(widgetPageCells(s.items, columns, editing = true), at, button)?.let { selection.value = selection.value.copy(index = it) }
                NxButton.A -> openCell(s, at)
                NxButton.B -> leaveEdit(s)
                else -> Unit
            }
            WidgetEdit.Handles -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                    widgetStep(widgetPageCells(s.items, columns, editing = true), at, button)?.let { selection.value = selection.value.copy(index = it) }
                    screen.value = s.copy(edit = WidgetEdit.Browse)
                }
                NxButton.A -> openCell(s, at)
                NxButton.B -> screen.value = s.copy(edit = WidgetEdit.Browse)
                else -> Unit
            }
            is WidgetEdit.Menu -> when (button) {
                NxButton.UP -> screen.value = s.copy(edit = WidgetEdit.Menu((edit.item - 1).mod(WIDGET_MENU.size)))
                NxButton.DOWN -> screen.value = s.copy(edit = WidgetEdit.Menu((edit.item + 1).mod(WIDGET_MENU.size)))
                NxButton.A -> menuPick(s, edit.item)
                NxButton.B -> screen.value = s.copy(edit = WidgetEdit.Browse)
                else -> Unit
            }
            WidgetEdit.Move -> when (button) {
                NxButton.LEFT, NxButton.UP -> reorder(s, -1)
                NxButton.RIGHT, NxButton.DOWN -> reorder(s, 1)
                NxButton.A, NxButton.B -> screen.value = s.copy(edit = WidgetEdit.Browse)
                else -> Unit
            }
            WidgetEdit.Size -> when (button) {
                NxButton.LEFT -> resize(s, -1, 0)
                NxButton.RIGHT -> resize(s, 1, 0)
                NxButton.UP -> resize(s, 0, -1)
                NxButton.DOWN -> resize(s, 0, 1)
                NxButton.A, NxButton.B -> screen.value = s.copy(edit = WidgetEdit.Browse)
                else -> Unit
            }
        }
        return true
    }

    /**
     * A long press or Y: Edit, widget [index] selected ([select]); null (empty space, Y) Browse with the ring where it
     * was. Locked ([AppSettings.lockWidgets]): nothing.
     */
    fun enterEdit(index: Int?) {
        val s = screen.value as? Screen.Widgets ?: return
        if (settings.lockWidgets) return
        if (index != null && index in s.items.indices) return select(s, index)
        if (s.edit != null) return   // the page's own long press under a widget's: the widget selected stays
        val count = s.items.size + 1
        screen.value = s.copy(edit = WidgetEdit.Browse)
        selection.value = ListSelection(selection.value.index, count).clampedTo(count)
    }

    /** A tap on cell [index] in Edit: a widget selected with its handles, the ring on it; the Add tile opens Add widget. */
    fun select(index: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit != null) select(s, index)
    }

    private fun select(s: Screen.Widgets, index: Int) {
        val count = s.items.size + 1
        selection.value = ListSelection(index, count).clampedTo(count)
        if (index in s.items.indices) screen.value = s.copy(edit = WidgetEdit.Handles)
        else { screen.value = s.copy(edit = WidgetEdit.Browse); onAdd() }
    }

    /** Widget [index] dragged to [width] and [rows], each held to what is offered; its shown width keeps the stored share. */
    fun resizeTo(index: Int, width: WidgetWidth, rows: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        val w = s.items.getOrNull(index) ?: return
        if (s.edit == null) return
        val kept = if (width == shownWidth(w.width, columns) || width !in widgetWidths(columns)) w.width else width
        val sized = w.copy(width = kept, rows = rows.coerceIn(1, WIDGET_MAX_ROWS))
        if (sized != w) changed(s, s.items.toMutableList().also { it[index] = sized }, index)
    }

    /** The widget at [from] dragged into [to]'s place, the others shifting, the ring with it. */
    fun moveTo(from: Int, to: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit == null || from == to || from !in s.items.indices || to !in s.items.indices) return
        changed(s, s.items.toMutableList().also { it.add(to, it.removeAt(from)) }, to)
    }

    /** The remove button on widget [index]. */
    fun removeAt(index: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit == null || index !in s.items.indices) return
        selection.value = selection.value.copy(index = index)
        remove(s)
    }

    /** A tap off the widgets in Edit: Handles and Browse leave Edit, a pad step goes back to Browse. */
    fun done() {
        val s = screen.value as? Screen.Widgets ?: return
        when (s.edit) {
            null -> Unit
            WidgetEdit.Browse, WidgetEdit.Handles -> leaveEdit(s)
            else -> screen.value = s.copy(edit = WidgetEdit.Browse)
        }
    }

    /** A tap on the open Edit menu's [item]: as A on it. */
    fun pickMenuItem(item: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit is WidgetEdit.Menu) menuPick(s, item)
    }

    /** The bottom row's hints for [s]: A only where it does something (a widget whose app has no launcher entry has none), Y unless locked. */
    fun hints(s: Screen.Widgets): List<Hint> = when (s.edit) {
        null -> listOfNotNull(
            if (s.items.isEmpty()) Hint(NxButton.A, "Add widget")
            else s.items.getOrNull(selection.value.index)?.takeIf { launcher != null && host.appOf(it.provider) != null }?.let { Hint(NxButton.A, "Open") },
            Hint(NxButton.Y, "Edit").takeUnless { settings.lockWidgets },
        )
        WidgetEdit.Browse, WidgetEdit.Handles -> listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Done"))
        is WidgetEdit.Menu -> listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Back"))
        WidgetEdit.Move -> listOf(Hint(NxButton.A, "Done"), Hint(NxButton.LEFT, "Move"))
        WidgetEdit.Size -> listOf(Hint(NxButton.A, "Done"), Hint(NxButton.LEFT, "Width"), Hint(NxButton.UP, "Height"))
    }

    /** Add widget: a row per app that offers widgets, none open, the selection on the first; the page's Edit step and ring kept for the way back. */
    fun openPicker() {
        val from = screen.value as? Screen.Widgets ?: return
        val ring = selection.value.index
        loader.start {
            val apps = widgetApps(host.providers()).map { it.copy(icon = host.appOf(it.widgets.first().provider)) }
            pickerFrom = from.edit to ring
            screen.value = Screen.WidgetPicker(apps)
            selection.value = ListSelection(0, apps.size)
        }
    }

    /** Add widget laid out its open app's panel [columns] wide; until it does, the page's columns. */
    fun onPickerColumns(columns: Int) { pickerColumns = columns.coerceAtLeast(0) }

    /** Where [s]'s open app places its widgets, each at the size it would be added at ([pickerCells]). */
    fun openCells(s: Screen.WidgetPicker): List<WidgetCell> =
        s.open?.let { s.apps.getOrNull(it) }?.let { pickerCells(it.widgets, pickerColumns.takeIf { c -> c > 0 } ?: columns, ::firstSizeOf) }.orEmpty()

    /** The picker's pad: the d-pad through the rows and the open app's widgets ([pickerMove]), A opens, closes or picks, B backs out a step. */
    fun onPickerButton(button: NxButton) {
        val s = screen.value as? Screen.WidgetPicker ?: return
        when (button) {
            NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                val sel = selection.value
                selection.value = sel.copy(index = pickerMove(s.apps, s.open, openCells(s), sel.index, button))
            }
            NxButton.A -> pick(selection.value.index)
            NxButton.B -> pickerBack()
            else -> Unit
        }
    }

    /** The picker's item [index]: an app's row opens it (closing any other) or, open, closes it; a widget is added. */
    fun pick(index: Int) {
        val s = screen.value as? Screen.WidgetPicker ?: return
        when (val item = pickerItems(s.apps, s.open).getOrNull(index) ?: return) {
            is PickerItem.App -> showOpen(s, item.app.takeIf { it != s.open }, item.app)
            is PickerItem.Widget -> add(s.apps[item.app].widgets[item.widget])
        }
    }

    /** An open app closes, the ring on its row; with none open, back to the Widgets page as it was. */
    fun pickerBack() {
        val s = screen.value as? Screen.WidgetPicker ?: return
        val open = s.open
        if (open != null) showOpen(s, null, open) else backToPage()
    }

    private fun showOpen(s: Screen.WidgetPicker, open: Int?, ring: Int) {
        val items = pickerItems(s.apps, open)
        screen.value = s.copy(open = open)
        selection.value = ListSelection(items.indexOf(PickerItem.App(ring)), items.size)
    }

    /** The size a new [provider] starts at; a Half one row tall until the page has laid out its columns. */
    fun firstSizeOf(provider: WidgetProvider): Pair<WidgetWidth, Int> =
        if (cellWidthDp <= 0f) WidgetWidth.HALF to 1
        else firstSize(provider.minWidthDp, provider.minHeightDp, cellWidthDp, WIDGET_ROW_HEIGHT.toFloat(), columns)

    /**
     * [provider] added at the end of the flow, saved, the page shown in Edit (out of it when locked) with the ring on it to size or move at once;
     * a refused or cancelled add leaves the list alone and goes back to the page ([pageAgain]). Anything else on screen by
     * the time the platform answers stays; a Widgets page showing then takes the new widget in place, so its next edit
     * keeps it.
     */
    private fun add(provider: WidgetProvider) {
        if (adding || pickerFrom == null) return
        adding = true
        host.add(provider.provider) { id ->
            adding = false
            if (screen.value !is Screen.WidgetPicker) pickerFrom = null
            if (id == null) { backToPage(); return@add }
            val (width, rows) = firstSizeOf(provider)
            val items = items() + PlacedWidget(id, provider.provider, width, rows)
            val fromPicker = pickerFrom != null
            pickerFrom = null
            save(items)
            if (fromPicker) return@add pageAgain(WidgetEdit.Browse.takeUnless { settings.lockWidgets }, items.lastIndex)
            (screen.value as? Screen.Widgets)?.let { s ->
                screen.value = s.copy(items = items)
                selection.value = ListSelection(selection.value.index, items.size + if (s.edit != null) 1 else 0)
            }
        }
    }

    private fun backToPage() {
        val (edit, ring) = pickerFrom ?: return
        pickerFrom = null
        pageAgain(edit, ring)
    }

    /**
     * The Widgets page shown again as the menu builds it now (its tabs as they are), in [edit] with the ring on [ring];
     * gone from the menu's loop meanwhile, the menu shows where it lands instead.
     */
    private fun pageAgain(edit: WidgetEdit?, ring: Int) {
        showPage()
        val s = screen.value as? Screen.Widgets ?: return
        val count = s.items.size + if (edit != null) 1 else 0
        screen.value = s.copy(edit = edit)
        selection.value = ListSelection(ring, count).clampedTo(count)
    }

    private fun openCell(s: Screen.Widgets, at: Int) {
        if (at >= s.items.size) onAdd() else screen.value = s.copy(edit = WidgetEdit.Menu(0))
    }

    private fun menuPick(s: Screen.Widgets, item: Int) = when (item) {
        0 -> screen.value = s.copy(edit = WidgetEdit.Move)
        1 -> screen.value = s.copy(edit = WidgetEdit.Size)
        else -> remove(s)
    }

    private fun leaveEdit(s: Screen.Widgets) {
        screen.value = s.copy(edit = null)
        selection.value = selection.value.clampedTo(s.items.size)
    }

    /** The selected widget swapped [step] places on, the ring with it; at either end nothing moves. */
    private fun reorder(s: Screen.Widgets, step: Int) {
        val at = selection.value.index
        val items = moved(s.items, at, step)
        if (items === s.items) return
        changed(s, items, at + step)
    }

    private fun resize(s: Screen.Widgets, widthStep: Int, rowStep: Int) {
        val at = selection.value.index
        val w = s.items.getOrNull(at) ?: return
        changed(s, s.items.toMutableList().also { it[at] = resized(w, columns, widthStep, rowStep) }, at)
    }

    /** The selected widget gone at once (one step to add again), the ring on its neighbour, back to the ring. */
    private fun remove(s: Screen.Widgets) {
        val at = selection.value.index
        val w = s.items.getOrNull(at) ?: return
        host.remove(w.id)
        val items = s.items - w
        changed(s.copy(edit = WidgetEdit.Browse), items, minOf(at, items.lastIndex).coerceAtLeast(0))
    }

    /** [s] in Edit showing [items], saved, the ring on [at] (the Add tile counted). */
    private fun changed(s: Screen.Widgets, items: List<PlacedWidget>, at: Int) {
        save(items)
        screen.value = s.copy(items = items)
        selection.value = ListSelection(at, items.size + 1)
    }

    private fun save(items: List<PlacedWidget>) { settings.widgetList = WidgetList.encode(items) }
}
