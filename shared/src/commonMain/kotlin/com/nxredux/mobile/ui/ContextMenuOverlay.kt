package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.components.DialogCheck
import com.nxredux.mobile.ui.components.DrawerShoulderHints
import com.nxredux.mobile.ui.components.MenuTabRow
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxTextPrompt
import com.nxredux.mobile.ui.components.SLIDE_PANEL_EDGE
import com.nxredux.mobile.ui.components.SLIDE_PANEL_GUTTER
import com.nxredux.mobile.ui.components.SlidePanel
import com.nxredux.mobile.ui.components.SlidePanelHeader
import com.nxredux.mobile.ui.components.SlidePanelWordList
import com.nxredux.mobile.ui.pad.NxButton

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
    SlidePanel(menu, onDismiss = { onButton(NxButton.B) }) { m -> ContextDrawerBody(m, onSelect, onOpen) }
}

@Composable
private fun ColumnScope.ContextDrawerBody(
    menu: ContextMenu,
    onSelect: (Int) -> Unit,
    onOpen: () -> Unit,
) {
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
            SlidePanelWordList(
                rows, localSelected,
                onSelect = { local -> onSelect(if (sub != null) local else shownIndices[local]) },
                onOpen = { onOpen() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
