package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.nx.DialogCheck
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxDialog
import com.nxredux.mobile.ui.nx.NxList
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxTextPrompt
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_EDGE
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_GUTTER
import com.nxredux.mobile.ui.nx.SlidePanel
import com.nxredux.mobile.ui.nx.SlidePanelHeader
import com.nxredux.mobile.ui.nx.pinned

private val DRAWER_ROW = 34.dp
private val DRAWER_WORD_SIZE = 20.sp

/**
 * Context menu sliding in from the right edge ([SlidePanel]), matching the Details, Game Settings, and Netplay panels:
 * shared [SlidePanelHeader] with optional Quick · More word tabs ([MenuTabRow]), and a minimal word-only list.
 * Prompts (Rename, New collection, Delete confirm, Hide app confirm) replace the drawer as modals.
 */
@Composable
fun ContextMenuOverlay(
    menu: ContextMenu?,
    onButton: (NxButton) -> Unit,
    onSelect: (Int) -> Unit,
    onOpen: () -> Unit,
    onDraft: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onColumns: (Int) -> Unit = {},
) {
    when (val p = menu?.prompt) {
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
    var last by remember { mutableStateOf(menu) }
    if (menu != null) last = menu
    SlidePanel(visible = menu != null, onDismiss = { onButton(NxButton.B) }) {
        last?.let { m -> ContextDrawerBody(m, onSelect, onOpen) }
    }
}

@Composable
private fun ColumnScope.ContextDrawerBody(
    menu: ContextMenu,
    onSelect: (Int) -> Unit,
    onOpen: () -> Unit,
) {
    val colors = LocalNxColors.current
    val sub = menu.sub
    val tabs = remember(menu.items) { contextMenuTabs(menu.items) }
    val activeTab = if (sub == null && tabs.size > 1) tabs.indexOfFirst { menu.index in it.indices }.coerceAtLeast(0) else -1

    SlidePanelHeader(
        title = menu.caption,
        subtitle = sub?.title ?: menu.entry?.system?.displayName,
        badge = if (sub == null) menu.entry?.game?.badge else null,
        tabs = if (activeTab >= 0) {
            {
                MenuTabRow(
                    tabs.map { it.label }, activeTab, onTab = { onSelect(tabs[it].indices.first()) },
                    gutter = SLIDE_PANEL_GUTTER,
                    hints = { room -> DrawerShoulderHints(room) },
                )
            }
        } else null,
    )

    val shownIndices = when {
        sub != null -> sub.labels.indices.toList()
        activeTab >= 0 -> tabs[activeTab].indices
        else -> menu.items.indices.toList()
    }
    val rows = when {
        sub != null -> sub.labels.mapIndexed { i, l -> NxRow(l, secondary = if (i == sub.current) "•" else null) }
        else -> shownIndices.map { i -> val item = menu.items[i]; NxRow(item.label, chevron = item.kind.opensView) }
    }
    val localSelected = when {
        sub != null -> sub.index
        activeTab >= 0 -> shownIndices.indexOf(menu.index).coerceAtLeast(0)
        else -> menu.index
    }

    Box(Modifier.weight(1f).fillMaxWidth().padding(start = SLIDE_PANEL_GUTTER, end = SLIDE_PANEL_GUTTER, top = 10.dp, bottom = SLIDE_PANEL_EDGE)) {
        key(sub?.title, activeTab) {
            val listState = rememberLazyListState()
            NxList(
                rows, localSelected,
                onSelect = { local -> onSelect(if (sub != null) local else shownIndices[local]) },
                onOpen = { onOpen() },
                modifier = Modifier.fillMaxSize(),
                listState = listState,
                rowHeightOverride = DRAWER_ROW,
                pillPaddingOverride = 0.dp,
                endPadOverride = 0.dp,
                textSizeOverride = DRAWER_WORD_SIZE.pinned(),
                restInk = colors.inkDim,
                wordInk = colors.accent,
                scrollFade = true,
            )
        }
    }
}
