package com.nxredux.mobile.ui.ingame

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.nxredux.mobile.ui.components.CentredNote
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NxHelpText
import com.nxredux.mobile.ui.components.NxNotePlace
import com.nxredux.mobile.ui.components.NxOptionsInnerPad
import com.nxredux.mobile.ui.components.NxOptionsSidePad
import com.nxredux.mobile.ui.components.NxOverlayExit
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.NxSettingInfoPopup
import com.nxredux.mobile.ui.components.NxSettingParagraph
import com.nxredux.mobile.ui.components.NxSettingPicker
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.NxSettingsList
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.components.nxTapOrHold
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.nxHighlight

/**
 * An options page as the Settings list's touch rows ([NxSettingsList], each row mapped by [asSettingRow]): every row
 * its name and description, an option its control on the right. The menu's own, to fit over a paused game: the row
 * pitch, the room above the rows ([rootListTopPad]), the intro held above the list, and its taps ([optionRowTap]). No
 * description box: an empty page shows its [MenuPage.footer] in the middle; a page with rows shows no footer (no config
 * status line).
 */
@Composable
internal fun OptionsBody(
    page: MenuPage,
    rowHeight: Dp,
    onSelect: (Int) -> Unit,
    onActivate: (Int) -> Unit,
    onOption: (OptionEvent) -> Unit,
    onInfoTruncated: (String, Boolean) -> Unit,
    modifier: Modifier,
    listState: LazyListState,
) {
    if (page.rows.isEmpty()) {
        CentredNote(page.footer, modifier.fillMaxWidth().padding(horizontal = 28.dp), NxNotePlace.IN_GAME_MENU)
        return
    }
    val tapOpens = LocalNxTapOpens.current
    val editing = LocalMenuEditing.current
    val topPad = if (LocalMenuTabsAbove.current) 0.dp else rootListTopPad(rowHeight)
    val rows = remember(page.rows, page.selected, editing) { page.rows.mapIndexed { i, r -> r.asSettingRow(editing = editing && i == page.selected) } }
    Column(modifier.fillMaxWidth().padding(top = topPad)) {
        // The page's intro: plain text above the rows, as Settings' paragraphs; never selected, tapped or scrolled.
        if (page.intro.isNotEmpty()) Box(Modifier.padding(horizontal = NxOptionsSidePad)) { NxSettingParagraph(page.intro) }
        NxSettingsList(
            rows, page.selected, onSelect, onActivate,
            onEvent = { onOption(it.asOptionEvent()) },
            modifier = Modifier.weight(1f, fill = false),
            onTruncated = onInfoTruncated,
            listState = listState,
            rowHeight = rowHeight, topPad = 0.dp,
            rowTap = { i, selected ->
                val row = page.rows.getOrNull(i)
                val own = row?.let { optionRowTap(it, i, onSelect, onOption) }
                if (own != null) own() else nxTap(i, selected, tapOpens(i), onSelect, onActivate)
            },
        )
    }
}

/**
 * [this] options row as the Settings list draws it: an option its choices with the value as the menu words it
 * ([MenuRow.Option.valueLabel]), a submenu a `›` (a shader preset, used by A and not opened, none), an action its word
 * alone. [editing]: the pad is changing it.
 */
internal fun MenuRow.asSettingRow(editing: Boolean = false): NxSettingRow = when (this) {
    is MenuRow.Option -> NxSettingRow(
        label, info, detail, choices, index, enabled = enabled, editing = editing, opensList = opensList, shown = valueLabel,
    )
    is MenuRow.Submenu -> NxSettingRow(label, info, detail, opens = !usesPreset)
    is MenuRow.Action -> NxSettingRow(label, info, word = true)
    is MenuRow.Slot -> NxSettingRow(label, info)
}

/** A Settings row's touch as the menu's ([InGameMenuModel.optionEvent]). */
private fun NxSettingEvent.asOptionEvent(): OptionEvent = when (this) {
    is NxSettingEvent.Choose -> OptionEvent.Choose(row, index)
    is NxSettingEvent.OpenPicker -> OptionEvent.OpenPicker(row)
    is NxSettingEvent.Info -> OptionEvent.Info(row)
}

/**
 * What a tap on options row [index] does, when not the lists' tap ([nxTap], null): a switch flips, a picker opens, a
 * segmented or value-only row is selected (its segments take their own taps). A visual setting keeps the lists' tap,
 * which enters adjust mode as A does; its control still acts on its own.
 */
internal fun optionRowTap(row: MenuRow, index: Int, onSelect: (Int) -> Unit, onOption: (OptionEvent) -> Unit): (() -> Unit)? {
    if (row !is MenuRow.Option || row.visual || !row.enabled) return null
    return when (row.control) {
        NxSettingControl.SWITCH -> { { onOption(OptionEvent.Choose(index, 1 - row.index.coerceIn(0, 1))) } }
        NxSettingControl.PICKER -> { { onOption(OptionEvent.OpenPicker(index)) } }
        NxSettingControl.SEGMENTED, NxSettingControl.VALUE, NxSettingControl.SWATCHES -> { { onSelect(index) } }
    }
}

/**
 * An action in the options list (Reset Parameters, Save Changes' saves): the word alone in inkDim, or on the accent
 * pill in its on-accent ink while [selected], in the Options page's words' size and weight ([menuWordSize], SemiBold);
 * no plate, no `›`. The word stays on the rows' text edge ([NxOptionsInnerPad]), the pill from the list's edge as a
 * row's plate; the row the pill and [ACTION_ROW_AIR] above and below, so actions in a run (Save Changes') sit close, a
 * pill's height apart.
 */
@Composable
internal fun ActionWordRow(label: String, selected: Boolean, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val size = menuWordSize()
    Box(
        Modifier.fillMaxWidth().nxTapOrHold(onTap, null).padding(vertical = ACTION_ROW_AIR),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.then(if (selected) Modifier.background(nxHighlight(), RoundedCornerShape(50)) else Modifier).padding(horizontal = NxOptionsInnerPad, vertical = 4.dp)) {
            Text(
                label, color = if (selected) colors.onAccent else colors.inkDim, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.01).em,   // as the Options page's words beside it
                fontSize = size, lineHeight = size * 1.25f, maxLines = 1,
            )
        }
    }
}

/** The room above and below an action row's pill ([ActionWordRow]). */
private val ACTION_ROW_AIR = 2.dp

/** The popup over the menu ([MenuState.popup], null none): the value picker or a row's help note; each fades out. */
@Composable
internal fun MenuPopupView(popup: MenuPopup?, onOption: (OptionEvent) -> Unit) {
    NxOverlayExit(popup as? MenuPopup.Picker) { picker ->
        NxSettingPicker(
            picker.title, picker.choices, picker.current, picker.cursor,
            onPick = { onOption(OptionEvent.Pick(it)) }, onDismiss = { onOption(OptionEvent.ClosePopup) },
        )
    }
    NxSettingInfoPopup((popup as? MenuPopup.Info)?.let { NxHelpText(it.title, it.text, it.scrollSeq, it.scrollDir) }, onClose = { onOption(OptionEvent.ClosePopup) })
}
