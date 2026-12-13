package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.nxModalText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.DialogCheck
import com.nxredux.mobile.ui.nx.ModalKind
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxDialog
import com.nxredux.mobile.ui.nx.NxList
import com.nxredux.mobile.ui.nx.NxModal
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxTextPrompt
import com.nxredux.mobile.ui.nx.nxListContentHeight
import com.nxredux.mobile.ui.nx.nxMenuModalOverhead
import com.nxredux.mobile.ui.nx.nxModalCaptionLine

/**
 * NX Redux's context menu in the shared modal frame: the game's name (or the submenu's title) as caption, one row per action
 * (or per choice once a submenu is open), with no hints (A selects, B goes back). The options menu names its groups
 * ([groupNameRows]) in small grey over each group's first row, in each column. A prompt (Rename,
 * New collection, a collection's Rename or Delete confirm) replaces it.
 */
@Composable
fun ContextMenuOverlay(menu: ContextMenu, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit, onOpen: () -> Unit, onDraft: (String) -> Unit, onColumns: (Int) -> Unit = {}) {
    when (val p = menu.prompt) {
        // The pad's focus ([ContextMenu.promptFocus]) lights the button it is on; a tap still answers by the button's own key.
        is MenuPrompt.Rename -> { NxTextPrompt("Rename", p.draft, onDraft, onConfirm = { onButton(NxButton.A) }, onCancel = { onButton(NxButton.B) }, buttonFocus = menu.promptFocus); return }
        is MenuPrompt.RenameCollection -> { NxTextPrompt("Rename collection", p.draft, onDraft, onConfirm = { onButton(NxButton.A) }, onCancel = { onButton(NxButton.B) }, buttonFocus = menu.promptFocus); return }
        is MenuPrompt.DeleteCollection -> {
            NxDialog(
                "Delete collection", "Delete '${p.name}'? The games stay in your library.",
                onConfirm = { onButton(NxButton.A) }, confirmLabel = "Delete", onCancel = { onButton(NxButton.B) },
            )
            return
        }
        is MenuPrompt.HideApp -> {
            NxDialog(
                "Hide ${p.label}?", hideAppText(p.inTools, p.pinned),
                onConfirm = { onButton(NxButton.A) }, confirmLabel = "Hide", onCancel = { onButton(NxButton.B) },
                check = DialogCheck("Don't show this again", p.dontAsk) { onButton(NxButton.X) },
            )
            return
        }
        is MenuPrompt.NewCollection -> { NxTextPrompt("New collection name", p.draft, onDraft, onConfirm = { onButton(NxButton.A) }, onCancel = { onButton(NxButton.B) }, buttonFocus = menu.promptFocus); return }
        null -> Unit
    }
    val sub = menu.sub
    val named = if (sub == null) groupNameRows(menu.items) else emptySet()
    val rows = if (sub != null) {
        sub.labels.mapIndexed { i, l -> NxRow(l, secondary = if (i == sub.current) "•" else null) }
    } else {
        menu.items.mapIndexed { i, item -> NxRow(item.label, header = item.kind.group.label.takeIf { i in named }) }
    }
    val selected = sub?.index ?: menu.index
    val rowHeight = MENU_ROW * nxTextScale()   // the rows grow with their text (Appearance → Text size)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = menuColumns(rows.size, maxWidth >= MENU_TWO_COLUMN_MIN_SCREEN)
        LaunchedEffect(columns) { onColumns(columns) }
        DisposableEffect(Unit) { onDispose { onColumns(1) } }
        // What the screen leaves the list once the modal's frame and caption are counted: a tall screen shows a long
        // menu whole rather than scrolling it.
        val density = LocalDensity.current
        val overhead = nxMenuModalOverhead(nxModalCaptionLine())
        val available = if (constraints.hasBoundedHeight) with(density) { (maxHeight - overhead).roundToPx() } else 0
        val cap = with(density) { menuListCapPx(available, rowHeight.roundToPx()).toDp() }
        NxModal(caption = sub?.title ?: menu.caption, kind = ModalKind.MENU, onButton = onButton, maxWidth = if (columns == 2) 640.dp else 420.dp) {
            if (columns == 1) {
                MenuList(rows, selected, rowHeight, cap, Modifier, onSelect, onOpen)
            } else {
                // Column-major, the options menu breaking between groups ([menuColumnBreak]), a submenu in half; only the
                // column holding the selection lights a row.
                val first = if (sub != null) menuColumnRows(rows.size, columns) else menuColumnBreak(menu.items)
                // Outside the focus key below, so a column the selection leaves stays scrolled where it was.
                val states = remember(sub?.title, first) { List(2) { LazyListState() } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MENU_COLUMN_GAP)) {
                    listOf(rows.take(first), rows.drop(first)).forEachIndexed { c, column ->
                        val offset = c * first
                        // A column cut inside a group (no group boundary fits) still names the group it goes on with.
                        val part = if (named.isEmpty() || column.isEmpty() || column[0].header != null) column
                        else listOf(column[0].copy(header = menu.items[offset].kind.group.label)) + column.drop(1)
                        val local = (selected - offset).takeIf { it in part.indices } ?: -1
                        // keyed on focus: NxPillGlide would glide to/from -1 through visible rows; a fresh list puts the pill in place (none when unfocused).
                        key(local >= 0) {
                            MenuList(part, local, rowHeight, cap, Modifier.weight(1f), { onSelect(offset + it) }, onOpen, states[c])
                        }
                    }
                }
            }
        }
    }
}

/**
 * One menu list (the menu, or one of its columns): as tall as its rows and their group names, up to [cap]
 * ([menuListCapPx]). Past that it scrolls under the scroll fade, the selection (and a group's name over it) kept in
 * view clear of it.
 */
@Composable
private fun MenuList(
    rows: List<NxRow>, selected: Int, rowHeight: Dp, cap: Dp, modifier: Modifier, onSelect: (Int) -> Unit, onOpen: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val content = nxListContentHeight(rows, rowHeight)
    NxList(
        rows, selected, onSelect = onSelect, onOpen = { onOpen() }, modifier = modifier.height(minOf(content, cap)), listState = listState,
        rowHeightOverride = rowHeight, pillPaddingOverride = 12.dp, textSizeOverride = nxModalText(), scrollFade = content > cap,
    )
}

/** Narrowest a column reads well. */
private val MENU_COLUMN_MIN = 160.dp
private val MENU_COLUMN_GAP = 12.dp
/** The screen width two columns need: both columns, the gap, and the modal's side margins, panel and card padding (48 + 16 + 32). */
private val MENU_TWO_COLUMN_MIN_SCREEN = MENU_COLUMN_MIN * 2 + MENU_COLUMN_GAP + 96.dp
