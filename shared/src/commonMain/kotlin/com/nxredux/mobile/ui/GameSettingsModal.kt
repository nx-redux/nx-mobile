package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFontWeights
import com.nxredux.mobile.ui.nx.NxSettingEvent
import com.nxredux.mobile.ui.nx.NxSettingsList
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_EDGE
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_GUTTER
import com.nxredux.mobile.ui.nx.SlidePanel
import com.nxredux.mobile.ui.nx.SlidePanelHeader
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.pinned
import kotlinx.coroutines.flow.StateFlow

/**
 * A game's own Game Settings ([gameSettingsModal]) sliding in from the right edge ([SlidePanel]), matching the context
 * menu, Details, and Netplay panels: shared [SlidePanelHeader] and [NxSettingsList] scrolling underneath.
 * Kept mounted while closed so [SlidePanel] animates both in and out; [selection] and [rowEdit] are read only while visible.
 */
@Composable
internal fun GameSettingsModal(
    screen: Screen.EmulatorOptions?,
    selection: State<ListSelection>,
    rowEdit: StateFlow<RowEdit?>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onClose: () -> Unit,
    onSetting: (NxSettingEvent) -> Unit = {}, onTruncated: (String, Boolean) -> Unit = { _, _ -> },
) {
    var last by remember { mutableStateOf(screen) }
    var lastSelected by remember { mutableIntStateOf(0) }
    if (screen != null) last = screen
    SlidePanel(visible = screen != null, onDismiss = onClose) {
        val current = screen ?: last ?: return@SlidePanel
        val selected = if (screen != null) selection.value.index.also { lastSelected = it } else lastSelected
        val edit by rowEdit.collectAsState()
        val editing = if (screen != null) rowEditIndex(screen, edit, selected) else -1
        val rows = remember(current.rows, editing) {   // not per d-pad move
            current.rows.mapIndexed { i, r -> emulatorTouchRow(r).let { if (i == editing) it.copy(editing = true) else it } }
        }
        val listSide = (SLIDE_PANEL_GUTTER - nxListInset()).coerceAtLeast(0.dp)
        SlidePanelHeader(
            title = emulatorOptionsTitle(current),
            subtitle = "Game Settings",
            badge = current.game?.game?.badge,
        )
        val guide = when {
            current.turbo -> "Press A to bind, X for None, Y for default"
            current.buttonMapping -> "Press A on a button to rebind it"
            else -> null
        }
        if (guide != null) {
            Text(
                guide, color = LocalNxColors.current.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal,
                fontSize = NxTextSizes.menuInfo.pinned(), lineHeight = NxTextSizes.menuInfoLine.pinned(),
                modifier = Modifier.fillMaxWidth().padding(start = SLIDE_PANEL_GUTTER, end = SLIDE_PANEL_GUTTER, top = 10.dp, bottom = 2.dp),
            )
        }
        NxSettingsList(
            rows, selected,
            // Ignore taps on headers/notices and while sliding out (screen == null).
            onSelect = { i -> if (screen != null && current.rows.getOrNull(i)?.selectable == true) onSelect(i) },
            onOpen = { i -> if (screen != null && current.rows.getOrNull(i)?.selectable == true) onOpen(i) },
            onEvent = { e -> if (screen != null && current.rows.getOrNull(e.row)?.selectable == true) onSetting(e) },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(start = listSide, end = listSide, top = 8.dp, bottom = SLIDE_PANEL_EDGE),
            onTruncated = onTruncated,
        )
    }
}
