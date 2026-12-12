package com.nxredux.mobile.ui

import com.nxredux.mobile.shared.res.nav_icon_file
import com.nxredux.mobile.shared.res.nav_icon_folder
import com.nxredux.mobile.shared.res.nav_icon_up
import com.nxredux.mobile.shared.res.Res
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxDetailListBody
import com.nxredux.mobile.ui.nx.NxDialog
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxTextPrompt
import com.nxredux.mobile.ui.nx.touchOnly
import androidx.compose.ui.unit.dp

/** The list-style picker's hints for the [selected] row: New folder only inside a folder and never when picking a zip. */
internal fun filePickerHints(s: Screen.FilePicker, selected: Int = -1): List<Hint> = buildList {
    // The d-pad's sideways jump between the folder's entries and the actions under them: the way it goes from here.
    val actions = s.rows.indexOfFirst { it is PickerRow.Action || it == PickerRow.NewFolder }
    // The actions sit side by side: from the first, LEFT goes back; from the last, RIGHT does; in between, neither says.
    if (actions >= 0) when {
        selected < actions -> add(Hint(NxButton.RIGHT, "Actions"))
        selected == actions -> add(Hint(NxButton.LEFT, "Folders"))
        selected == s.rows.lastIndex -> add(Hint(NxButton.RIGHT, "Folders"))
    }
    // A says what it does on the selected row.
    when (val row = s.rows.getOrNull(selected)) {
        is PickerRow.Folder, is PickerRow.Volume, PickerRow.Up -> add(Hint(NxButton.A, "Open"))
        is PickerRow.Zip -> add(Hint(NxButton.A, "Use file"))
        is PickerRow.Action -> add(Hint(NxButton.A, if (s.mode is FilePickMode.Export) "Save" else "Use folder"))
        PickerRow.NewFolder -> add(Hint(NxButton.A, "Create"))
        else -> if (row == null) add(Hint(NxButton.A, "Open"))   // a file or Nothing here: no A
    }
    add(Hint(NxButton.B, "Back"))
    // Touch has the Create new folder row; X stays for a pad.
    if (s.dir != null && s.mode != FilePickMode.ImportZip) add(Hint(NxButton.X, "New folder"))
}

/** The picker's rows as list rows: ".." with the up arrow, folders and volumes (they open like folders) with the folder icon, files with the file icon and dimmed, "Nothing here" dimmed; the actions words alone. */
internal fun pickerListRows(rows: List<PickerRow>): List<NxRow> = rows.map {
    val icon = when (it) {
        PickerRow.Up -> Res.drawable.nav_icon_up
        is PickerRow.Folder, is PickerRow.Volume -> Res.drawable.nav_icon_folder
        is PickerRow.File -> Res.drawable.nav_icon_file
        else -> null
    }
    NxRow(it.label, enabled = it != PickerRow.Empty && it !is PickerRow.File, icon = icon)   // a file: shown dimmed, never picked
}

/** How many of [rows] are actions (Use / Save in, New folder), pinned side by side under the scrolling list. */
internal fun pickerPinnedRows(rows: List<PickerRow>): Int = rows.takeLastWhile { it is PickerRow.Action || it == PickerRow.NewFolder }.size

/**
 * The list-style picker, the app's usual list ([NxDetailListBody]) titled with the folder's path from its volume;
 * New folder's prompt ([NxTextPrompt]) and Export's "Replace …?" over it. Buttons go to AppState ([onHint]).
 */
@Composable
fun FilePickerScreen(
    screen: Screen.FilePicker, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    onHint: (NxButton) -> Unit, onDraft: (String) -> Unit, modifier: Modifier = Modifier,
) {
    // The page inset, as the other pages': the title, rows and hint bar's text on it, the pills [nxListInset] outside it.
    val inset = nxPageInset()
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalNxHintBarStart provides nxListInset()) { NxDetailListBody(
            title = screen.title, details = listOfNotNull(screen.status), headline = false,   // a quiet line under the title
            rows = pickerListRows(screen.rows),
            selectedIndex = selectedIndex, hints = filePickerHints(screen, selectedIndex),
            // A file is shown, not picked: a tap on it neither selects nor opens.
            onSelect = { if (screen.rows.getOrNull(it) !is PickerRow.File) onSelect(it) },
            onOpen = { if (screen.rows.getOrNull(it) !is PickerRow.File) onOpen(it) }, onHint = onHint, rowsAtTop = true, pinnedBottom = pickerPinnedRows(screen.rows),
            actionsSideBySide = true,   // the actions as a modal footer: side by side, the first on the accent, the next outlined
            quietRows = true,   // unlit folders in inkName
            fromLine = 0.5f,   // from half the body down, as setup's pages; its actions stay at the bottom
            // Touch only there is no hint bar under the actions: the setup pages' bottom inset keeps them off the edge.
            modifier = Modifier.padding(start = inset.pillStart, end = inset.pillEnd, bottom = if (touchOnly()) setupBlockBottom() else 0.dp),
        ) }
        screen.prompt?.let { NxTextPrompt("New folder", it, onDraft, onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) }) }
        screen.replace?.let { target ->
            NxDialog(
                "Replace ${target.substringAfterLast('/')}?", "The file in this folder is replaced by the new export.",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Replace", onCancel = { onHint(NxButton.B) },
            )
        }
    }
}
