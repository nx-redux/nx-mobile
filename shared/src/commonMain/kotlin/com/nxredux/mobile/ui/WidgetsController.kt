package com.nxredux.mobile.ui

import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetList
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.firstSize
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.moved
import com.nxredux.mobile.widgets.resized
import com.nxredux.mobile.widgets.shownSpan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs

/** The ring's index while no widget is selected. */
internal const val NO_WIDGET = -1

/**
 * Whether widget [index] takes touches: outside Edit only the selected one ([ring]), so a first tap on any other
 * selects it before it acts, as a game tile's first tap does ([com.nxredux.mobile.ui.components.nxTap]); in Edit none (the
 * veil takes them).
 */
internal fun widgetTakesTouches(edit: WidgetEdit?, ring: Int, index: Int): Boolean = edit == null && ring == index

/** The Edit menu's items in order ([WidgetEdit.Menu.item]). */
internal val WIDGET_MENU = listOf("Move", "Size", "Remove")

/** An app in Add widget: its package [id] and [label], its [widgets] by label, and [icon] the launchable app id its icon is drawn from. */
data class WidgetApp(val id: String, val label: String, val widgets: List<WidgetProvider>, val icon: String? = null)

/** [providers] as Add widget lists them: one entry per app, the apps by label and each app's widgets by label, case aside. */
internal fun widgetApps(providers: List<WidgetProvider>): List<WidgetApp> =
    providers.groupBy { it.app }.map { (id, widgets) -> WidgetApp(id, widgets.first().appLabel, widgets.sortedBy { it.label.lowercase() }) }
        .sortedBy { it.label.lowercase() }

/** A size as Add widget shows it: columns by rows, `2 × 1`. */
internal fun widgetSizeText(columns: Int, rows: Int): String = "$columns × $rows"

/**
 * The ring's next cell from [from] on the d-pad [button], blocks as [cells] place them. Of the blocks wholly on that
 * side, those level with the ring (overlapping it across the move) come first: the nearest edge to edge, then the one
 * whose start lines up best with the ring's. With none level, the nearest on that side, so a block in a hole's shadow
 * stays reachable. Null only with nothing on that side (for LEFT / RIGHT, the page's edge).
 */
internal fun widgetStep(cells: List<WidgetCell>, from: Int, button: NxButton): Int? {
    val at = cells.getOrNull(from) ?: return null
    // Along the move: the gap from the ring's edge to a block's facing edge, null when the block isn't wholly on that side.
    val gap: (WidgetCell) -> Int? = when (button) {
        NxButton.LEFT -> { c -> (at.column - (c.column + c.span)).takeIf { it >= 0 } }
        NxButton.RIGHT -> { c -> (c.column - (at.column + at.span)).takeIf { it >= 0 } }
        NxButton.UP -> { c -> (at.row - (c.row + c.rows)).takeIf { it >= 0 } }
        NxButton.DOWN -> { c -> (c.row - (at.row + at.rows)).takeIf { it >= 0 } }
        else -> return null
    }
    val across = button == NxButton.LEFT || button == NxButton.RIGHT
    fun start(c: WidgetCell) = if (across) c.row else c.column
    fun end(c: WidgetCell) = if (across) c.row + c.rows else c.column + c.span
    // Across the move: whether a block's span shares a unit with the ring's, and how far apart they lie when not.
    fun level(c: WidgetCell) = start(c) < end(at) && start(at) < end(c)
    fun apart(c: WidgetCell) = maxOf(0, start(c) - end(at), start(at) - end(c))
    val onSide = cells.mapNotNull { c -> gap(c)?.let { c to it } }
    val level = onSide.filter { level(it.first) }
    val pool = level.ifEmpty { onSide }
    return pool.minWithOrNull(compareBy({ it.second }, { apart(it.first) }, { abs(start(it.first) - start(at)) }, { it.first.index }))?.first?.index
}

/**
 * Whether the Widgets page keeps its bottom hints row (and the room under the flow): a locked page with widgets has
 * nothing to hint, an empty one still adds its first.
 */
internal fun widgetsPageHasHintsRow(locked: Boolean, widgetCount: Int): Boolean = !locked || widgetCount == 0

/**
 * The Widgets page's widgets and pad: the stored list ([AppSettings.widgetList], every change saved at once), the ring
 * (the shared selection over [Screen.Widgets.items]; [NO_WIDGET] outside Edit while none is selected) and Edit mode.
 * [onAdd] opens the Add widget screen ([openPicker]), listed through [loader]; [showPage] shows the Widgets tab the
 * menu's own way. [padRing]: a pad is there to move the ring (a controller or the on-screen pad), so the page opens
 * with it on a widget; touch alone opens it on none.
 */
internal class WidgetsController(
    private val settings: AppSettings,
    private val host: WidgetHost,
    private val launcher: AppLauncher?,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val loader: ScreenLoader,
    private val showPage: () -> Unit,
    private val padRing: () -> Boolean = { true },
    private val onAdd: () -> Unit,
) {
    /** The page's grid columns as it last laid out; 0 until it does. */
    private var reported = 0

    /** The columns the pad and sizes step on: the page's, 2 until it lays out. */
    val columns: Int get() = if (reported > 0) reported else 2

    /** The Edit step and ring of the Widgets page Add widget opened over: B or a cancelled add go back to them. */
    private var pickerFrom: Pair<WidgetEdit?, Int>? = null
    private var pickerColumns = 0   // the picker's panel columns; 0 until it lays out
    private var adding = false   // the platform's add is under way: another pick is ignored until it answers

    init {
        if (settings.showWidgetsPage) host.setListening(true)   // off, the host is never started
    }

    fun onColumns(columns: Int) { reported = columns.coerceAtLeast(0) }

    fun items(): List<PlacedWidget> = WidgetList.decode(settings.widgetList)

    /**
     * The page opens: widgets the system no longer has (their app uninstalled) leave the list, their ids freed; ids the
     * host holds that the list doesn't (a line the list could not read, an add the process died in) are freed too, so
     * no unseen widget stays bound and updating. Not while an add is under way: its id is not on the list yet.
     */
    fun onOpen() {
        val (kept, gone) = items().partition { host.known(it.id) }
        gone.forEach { host.remove(it.id) }
        if (gone.isNotEmpty()) save(kept)
        if (!adding) {
            val listed = kept.mapTo(HashSet()) { it.id }
            host.boundIds().filter { it !in listed }.forEach { host.remove(it) }
        }
    }

    /**
     * The ring on the page [s] as the menu shows it: [kept] (a rebuild in place, none kept as none outside Edit), else
     * the first widget with a pad, else none.
     */
    fun ringOn(s: Screen.Widgets, kept: Int?): ListSelection {
        val count = s.items.size
        val at = when {
            kept == NO_WIDGET && s.edit == null -> NO_WIDGET
            kept != null -> kept.coerceIn(0, (count - 1).coerceAtLeast(0))
            padRing() -> 0
            else -> NO_WIDGET
        }
        return ListSelection(at, count)
    }

    /**
     * A press on the page [s]; false when the menu's own handling is to have it (L1 / R1, LEFT / RIGHT past the edge,
     * the global buttons). In Edit every press is the page's, so nothing slides it away. Outside Edit with no widget
     * selected, the d-pad and A select the first one and do nothing more.
     */
    fun onButton(s: Screen.Widgets, button: NxButton, repeat: Boolean): Boolean {
        val at = selection.value.index
        val dpad = button == NxButton.UP || button == NxButton.DOWN || button == NxButton.LEFT || button == NxButton.RIGHT
        if (s.edit == null && at == NO_WIDGET && s.items.isNotEmpty() && (dpad || button == NxButton.A)) {
            selection.value = ListSelection(0, s.items.size)
            return true
        }
        when (val edit = s.edit) {
            null -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                    val next = step(s, button)
                        ?: return button == NxButton.UP || button == NxButton.DOWN
                    selection.value = selection.value.copy(index = next)
                }
                NxButton.A -> s.items.getOrNull(at).let { w -> if (w == null) onAdd() else host.appOf(w.provider)?.let { launcher?.launch(it) } }
                NxButton.Y -> enterEdit(null)   // locked: nothing, not the menu's Y either
                else -> return false
            }
            WidgetEdit.Browse -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT ->
                    step(s, button)?.let { selection.value = selection.value.copy(index = it) }
                NxButton.A -> openMenu(s, at)
                NxButton.X -> onAdd()
                NxButton.B -> leaveEdit(s)
                else -> Unit
            }
            WidgetEdit.Handles -> when (button) {
                NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                    step(s, button)?.let { selection.value = selection.value.copy(index = it) }
                    screen.value = s.copy(edit = WidgetEdit.Browse)
                }
                NxButton.A -> openMenu(s, at)
                NxButton.X -> onAdd()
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
        screen.value = s.copy(edit = WidgetEdit.Browse)
        selection.value = selection.value.clampedTo(s.items.size)
    }

    /** A tap on widget [index]: the ring on it; in Edit it is selected with its handles. */
    fun select(index: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit != null) select(s, index)
        else if (index in s.items.indices) selection.value = ListSelection(index, s.items.size)
    }

    /** Whether widget [index] of the page showing takes touches now ([widgetTakesTouches]). */
    fun takesTouches(index: Int): Boolean =
        (screen.value as? Screen.Widgets)?.let { widgetTakesTouches(it.edit, selection.value.index, index) } == true

    private fun select(s: Screen.Widgets, index: Int) {
        if (index !in s.items.indices) return
        selection.value = ListSelection(index, s.items.size)
        screen.value = s.copy(edit = WidgetEdit.Handles)
    }

    /** The floating Add widget button, shown in every Edit step: Add widget. */
    fun addFromEdit() {
        if ((screen.value as? Screen.Widgets)?.edit != null) onAdd()
    }

    /**
     * Widget [index] dragged to [columns] (1..the grid's) and [rows] (1..[WIDGET_MAX_ROWS]); at its shown span it keeps
     * the stored columns, so one wider than this screen stays so elsewhere.
     */
    fun resizeTo(index: Int, columns: Int, rows: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        val w = s.items.getOrNull(index) ?: return
        if (s.edit == null) return
        val wide = columns.coerceIn(1, this.columns).let { if (it == w.shownSpan(this.columns)) w.columns else it }
        val sized = w.copy(columns = wide, rows = rows.coerceIn(1, WIDGET_MAX_ROWS))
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

    /** A tap off the widgets: no widget selected; in Edit, Handles and Browse leave it, a pad step goes back to Browse. */
    fun done() {
        val s = screen.value as? Screen.Widgets ?: return
        when (s.edit) {
            null -> selection.value = ListSelection(NO_WIDGET, s.items.size)
            WidgetEdit.Browse, WidgetEdit.Handles -> leaveEdit(s)
            else -> screen.value = s.copy(edit = WidgetEdit.Browse)
        }
    }

    /** A tap on the open Edit menu's [item]: as A on it. */
    fun pickMenuItem(item: Int) {
        val s = screen.value as? Screen.Widgets ?: return
        if (s.edit is WidgetEdit.Menu) menuPick(s, item)
    }

    /** The bottom row's hints for [s] with the ring on widget [at]: A only where it does something (a widget whose app has no launcher entry has none), Y unless locked. */
    fun hints(s: Screen.Widgets, at: Int): List<Hint> = when (s.edit) {
        null -> listOfNotNull(
            if (s.items.isEmpty()) Hint(NxButton.A, "Add widget")
            else s.items.getOrNull(at)?.takeIf { launcher != null && host.appOf(it.provider) != null }?.let { Hint(NxButton.A, "Open") },
            Hint(NxButton.Y, "Edit").takeUnless { settings.lockWidgets },
        )
        WidgetEdit.Browse, WidgetEdit.Handles -> listOfNotNull(
            Hint(NxButton.A, "Select").takeIf { s.items.isNotEmpty() }, Hint(NxButton.X, "Add widget"), Hint(NxButton.B, "Done"),
        )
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

    /** The columns and rows a new [provider] starts at ([firstSize]) on the page's grid. */
    fun firstSizeOf(provider: WidgetProvider): Pair<Int, Int> = firstSize(provider, reported)

    /**
     * [provider] added at the end of the flow, saved, the page shown in Edit (out of it when locked) with the ring on
     * it to size or move at once; a refused or cancelled add leaves the list alone and goes back to the page
     * ([pageAgain]). Anything else on screen by the time the platform answers stays; a Widgets page showing then takes
     * the new widget in place, so its next edit keeps it.
     */
    private fun add(provider: WidgetProvider) {
        if (adding || pickerFrom == null) return
        adding = true
        host.add(provider.provider) { id ->
            adding = false
            if (screen.value !is Screen.WidgetPicker) pickerFrom = null
            if (id == null) { backToPage(); return@add }
            val (columns, rows) = firstSizeOf(provider)
            val items = items() + PlacedWidget(id, provider.provider, columns, rows)
            val fromPicker = pickerFrom != null
            pickerFrom = null
            save(items)
            if (fromPicker) return@add pageAgain(WidgetEdit.Browse.takeUnless { settings.lockWidgets }, items.lastIndex)
            (screen.value as? Screen.Widgets)?.let { s ->
                screen.value = s.copy(items = items)
                selection.value = ListSelection(selection.value.index, items.size)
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
        screen.value = s.copy(edit = edit)
        selection.value = ListSelection(ring, s.items.size).clampedTo(s.items.size)
    }

    /** Where the ring goes from its widget on [s] on the d-pad [button] ([widgetStep]); null where it stays. */
    private fun step(s: Screen.Widgets, button: NxButton): Int? = widgetStep(flowWidgets(s.items, columns), selection.value.index, button)

    private fun openMenu(s: Screen.Widgets, at: Int) {
        if (at in s.items.indices) screen.value = s.copy(edit = WidgetEdit.Menu(0))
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

    private fun resize(s: Screen.Widgets, columnStep: Int, rowStep: Int) {
        val at = selection.value.index
        val w = s.items.getOrNull(at) ?: return
        changed(s, s.items.toMutableList().also { it[at] = resized(w, columns, columnStep, rowStep) }, at)
    }

    /** The selected widget gone at once (one step to add again), the ring on its neighbour, back to the ring. */
    private fun remove(s: Screen.Widgets) {
        val at = selection.value.index
        val w = s.items.getOrNull(at) ?: return
        host.remove(w.id)
        val items = s.items - w
        changed(s.copy(edit = WidgetEdit.Browse), items, minOf(at, items.lastIndex).coerceAtLeast(0))
    }

    /** [s] in Edit showing [items], saved, the ring on [at]. */
    private fun changed(s: Screen.Widgets, items: List<PlacedWidget>, at: Int) {
        save(items)
        screen.value = s.copy(items = items)
        selection.value = ListSelection(at, items.size)
    }

    private fun save(items: List<PlacedWidget>) { settings.widgetList = WidgetList.encode(items) }
}
