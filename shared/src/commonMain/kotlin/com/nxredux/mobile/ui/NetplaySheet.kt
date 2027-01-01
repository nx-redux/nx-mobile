package com.nxredux.mobile.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.usb.NetplayLink
import com.nxredux.mobile.ui.components.CentredNote
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.LocalFooterMode
import com.nxredux.mobile.ui.components.NX_SCROLL_HINT
import com.nxredux.mobile.ui.components.NxModalActionRow
import com.nxredux.mobile.ui.components.NxNotePlace
import com.nxredux.mobile.ui.components.NxPadRingRoom
import com.nxredux.mobile.ui.components.NxPillButton
import com.nxredux.mobile.ui.components.NxPillWeight
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxSegments
import com.nxredux.mobile.ui.components.NxSegmentsLook
import com.nxredux.mobile.ui.components.SLIDE_PANEL_EDGE
import com.nxredux.mobile.ui.components.SLIDE_PANEL_GUTTER
import com.nxredux.mobile.ui.components.SlidePanel
import com.nxredux.mobile.ui.components.SlidePanelHeader
import com.nxredux.mobile.ui.components.SlidePanelWordList
import com.nxredux.mobile.ui.components.StepScroll
import com.nxredux.mobile.ui.components.nxListLabelSize
import com.nxredux.mobile.ui.components.nxPadRing
import com.nxredux.mobile.ui.components.nxPadRings
import com.nxredux.mobile.ui.components.nxScrollFade
import com.nxredux.mobile.ui.components.nxStepScroll
import com.nxredux.mobile.ui.components.rememberStepScroll
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.LocalNxFontWeights
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxDialogBody
import com.nxredux.mobile.ui.theme.nxModalSmall
import kotlinx.coroutines.flow.Flow

private fun connectionLabel(link: NetplayLink?): String = when (link) {
    NetplayLink.USB -> NetplayText.USB_CABLE
    NetplayLink.CABLE_LINK_WIFI -> NetplayText.CABLE_LINK_TAB
    NetplayLink.WIFI, null -> NetplayText.WIFI
}

/**
 * The Netplay side panel sliding in from the right edge ([SlidePanel]). Kept mounted while closed so [SlidePanel]
 * animates both in and out. [scrollSteps]: the host's UP and DOWN for a page of text (the host's wait, the Join anyway
 * question, an error), which then says Scroll beside its buttons while the text is longer than the panel, as a dialog does.
 */
@Composable
fun NetplaySheet(
    page: NetplayPage?, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit,
    onConnection: (NetplayLink) -> Unit = {}, onEmulator: (Int) -> Unit = {},
    scrollSteps: Flow<Int>? = null,
) {
    val onDismiss: () -> Unit = {
        when (page) {
            is NetplayPage.Hosting, is NetplayPage.Progress -> Unit
            is NetplayPage.Error -> onButton(NxButton.A)
            is NetplayPage.Role, is NetplayPage.Hosts, is NetplayPage.JoinAnyway, is NetplayPage.FilesDiffer -> onButton(NxButton.B)
            null -> Unit
        }
    }
    SlidePanel(page, onDismiss) { p ->
        NetplayDrawerBody(
            p,
            onButton = { if (page != null) onButton(it) },
            onSelect = { if (page != null) onSelect(it) },
            onConnection = { if (page != null) onConnection(it) },
            onEmulator = { if (page != null) onEmulator(it) },
            scrollSteps = scrollSteps,
        )
    }
}

@Composable
private fun ColumnScope.NetplayDrawerBody(
    page: NetplayPage, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit,
    onConnection: (NetplayLink) -> Unit, onEmulator: (Int) -> Unit, scrollSteps: Flow<Int>?,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val title = when (page) {
        is NetplayPage.Role -> page.title
        is NetplayPage.Hosting -> page.title
        is NetplayPage.Hosts -> NetplayText.SELECT_HOST
        is NetplayPage.JoinAnyway, is NetplayPage.FilesDiffer -> NetplayText.TITLE
        is NetplayPage.Progress -> page.title
        is NetplayPage.Error -> NetplayText.TITLE
    }
    val subtitle = NetplayText.TITLE.takeIf { title != NetplayText.TITLE }
    val ringPad = (SLIDE_PANEL_GUTTER - NxPadRingRoom).coerceAtLeast(0.dp)
    val contentInset = Modifier.padding(horizontal = NxPadRingRoom)

    SlidePanelHeader(title = title, subtitle = subtitle)

    Column(Modifier.weight(1f).fillMaxWidth().padding(start = ringPad, end = ringPad, bottom = SLIDE_PANEL_EDGE)) {
        when (page) {
            is NetplayPage.Role -> {
                val rows = page.rows
                val focus = rows.getOrNull(page.selected).takeIf { page.pad && nxPadRings() }
                val scroll = rememberScrollState()
                Column(Modifier.weight(1f).fillMaxWidth().nxScrollFade(scroll).verticalScroll(scroll).padding(top = 12.dp)) {
                    page.hint?.let {
                        Text(it, contentInset, color = colors.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxModalSmall())
                        Spacer(Modifier.height(8.dp))
                    }
                    if (page.needWifi && page.connection != NetplayLink.USB) {
                        Text(NetplayText.NEED_WIFI, contentInset, color = colors.hint, fontFamily = font, fontSize = nxDialogBody())
                        Spacer(Modifier.height(8.dp))
                    }
                    if (NetplayRoleRow.CONNECTION in rows) {
                        SheetTabs(
                            NetplayText.CONNECTION, page.connections.map(::connectionLabel), page.connections.indexOf(page.connection),
                            ring = focus == NetplayRoleRow.CONNECTION, onPick = { i -> page.connections.getOrNull(i)?.let(onConnection) },
                        )
                        if (page.connection == NetplayLink.CABLE_LINK_WIFI) SheetNote(NetplayText.CABLE_LINK_NOTE)
                        if (NetplayRoleRow.EMULATOR in rows) Spacer(Modifier.height(10.dp))
                    }
                    if (NetplayRoleRow.EMULATOR in rows) {
                        SheetTabs(NetplayText.EMULATOR, page.emulators.orEmpty(), page.pick, ring = focus == NetplayRoleRow.EMULATOR, onPick = onEmulator)
                        if (page.pick == 0) SheetNote(NetplayText.AUTO_NOTE)
                    }
                }
                val actions = listOf(NetplayRoleRow.HOST, NetplayRoleRow.JOIN)
                NxModalActionRow(listOf(NetplayText.HOST, NetplayText.JOIN), actions.indexOf(focus)) { i ->
                    onSelect(rows.indexOf(actions[i])); onButton(NxButton.A)
                }
                if (NetplayRoleRow.WIFI in rows) {
                    NxPillButton(
                        NetplayText.WIFI_SETTINGS, NxPillWeight.QUIET, Modifier.padding(horizontal = 4.dp).fillMaxWidth(),
                        padRing = focus == NetplayRoleRow.WIFI,
                    ) {
                        onSelect(rows.indexOf(NetplayRoleRow.WIFI)); onButton(NxButton.A)
                    }
                }
            }
            is NetplayPage.Hosting -> {
                val scroll = rememberStepScroll(steps = scrollSteps)
                Column(
                    Modifier.weight(1f).fillMaxWidth().then(contentInset),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // A short panel or a large font: these scroll, the wait under them always whole.
                    Column(Modifier.weight(1f, fill = false).nxStepScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                        // Room for a long device name over two lines: the address ends the text, so a cut would take it.
                        Text(
                            page.address, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold,
                            fontSize = NxTextSizes.headline(nxListLabelSize()), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(page.medium, color = colors.listText, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(12.dp))
                    // The page is a wait from end to end (for a player, then for the saves), whatever the status says.
                    CentredNote(page.status, place = NxNotePlace.PANEL, wait = true)
                }
                TextPageButtons("Cancel", NxPillWeight.SECOND, scroll, scrollSteps) { onButton(NxButton.B) }
            }
            is NetplayPage.Hosts -> {
                if (page.hosts.isEmpty()) {
                    CentredNote(
                        page.emptyText,
                        Modifier.weight(1f).fillMaxWidth().then(contentInset), NxNotePlace.PANEL, wait = page.searching,
                    )
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth().then(contentInset).padding(top = 10.dp)) {
                        SlidePanelWordList(
                            page.hosts.map { NxRow("${it.game} (${it.ip})") }, page.selected,
                            onSelect = onSelect, onOpen = { i -> onSelect(i); onButton(NxButton.A) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            is NetplayPage.JoinAnyway -> Question(page.text, "Join", scrollSteps, contentInset, onButton)
            is NetplayPage.FilesDiffer -> Question(page.text, NetplayText.CONTINUE, scrollSteps, contentInset, onButton)
            is NetplayPage.Progress -> {
                // Every Progress page is a step on its way (reading, connecting, copying, starting).
                CentredNote(page.line, Modifier.weight(1f).fillMaxWidth().then(contentInset), NxNotePlace.PANEL, wait = true)
                if (page.line != NetplayText.STARTING) {
                    NxPillButton("Cancel", NxPillWeight.SECOND, Modifier.padding(horizontal = 4.dp).fillMaxWidth(), padRing = false) {
                        onButton(NxButton.B)
                    }
                }
            }
            is NetplayPage.Error -> {
                val scroll = rememberStepScroll(steps = scrollSteps)
                Column(Modifier.weight(1f).fillMaxWidth().then(contentInset).nxStepScroll(scroll).padding(top = 14.dp)) {
                    Text(page.text, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())
                }
                TextPageButtons("OK", NxPillWeight.MAIN, scroll, scrollSteps) { onButton(NxButton.A) }
            }
        }
    }
}

/** A text page's one button; the Scroll word beside it only while the text scrolls ([sheetScrollWord]). */
@Composable
private fun TextPageButtons(label: String, weight: NxPillWeight, scroll: StepScroll, steps: Flow<Int>?, onTap: () -> Unit) {
    Row(Modifier.padding(horizontal = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        NxPillButton(label, weight, Modifier.weight(1f), padRing = false, onClick = onTap)
        sheetScrollWord(scroll, steps).forEach {
            NxPillButton(it, NxPillWeight.SECOND, Modifier.weight(1f), padRing = false) { scroll.onScrollHint() }
        }
    }
}

/**
 * The Scroll word a text page's buttons end with, as a dialog's ([NxModal]): only with a pad to scroll it with
 * ([steps], and the pad's hints showing) and while the text is longer than the panel.
 */
@Composable
private fun sheetScrollWord(scroll: StepScroll, steps: Flow<Int>?): List<String> =
    if (steps != null && LocalFooterMode.current == FooterMode.HINTS && scroll.canScroll) listOf(NX_SCROLL_HINT.label) else emptyList()

/**
 * One choice of a few, as a segmented control under its [caption] ([NxSegments] in its modal look: a raised track, the
 * picked one ([picked]) on the ink's pill). [ring]: the pad is on it (LEFT / RIGHT move).
 */
@Composable
private fun SheetTabs(caption: String, labels: List<String>, picked: Int, ring: Boolean, onPick: (Int) -> Unit) {
    val colors = LocalNxColors.current
    Text(caption, Modifier.padding(horizontal = NxPadRingRoom), color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall())
    Spacer(Modifier.height(4.dp))
    NxSegments(labels, picked, NxTextSizes.buttonCompact, id = caption, modifier = Modifier.fillMaxWidth().nxPadRing(ring), look = NxSegmentsLook.MODAL, onPick = onPick)
}

/** A line about the pick above it, in its own faint box. */
@Composable
private fun SheetNote(text: String) {
    val colors = LocalNxColors.current
    Spacer(Modifier.height(4.dp))
    Text(
        text, Modifier.padding(horizontal = NxPadRingRoom).fillMaxWidth().border(1.dp, colors.inkLine, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall(),
    )
}

/** A question to read, over [yes] (A) and Back (B). */
@Composable
private fun ColumnScope.Question(text: String, yes: String, scrollSteps: Flow<Int>?, inset: Modifier, onButton: (NxButton) -> Unit) {
    val scroll = rememberStepScroll(steps = scrollSteps)
    Column(Modifier.weight(1f).fillMaxWidth().then(inset).nxStepScroll(scroll).padding(top = 14.dp)) {
        Text(text, color = LocalNxColors.current.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())
    }
    NxModalActionRow(listOf(yes, "Back") + sheetScrollWord(scroll, scrollSteps), focus = -1, spare = 2) {
        when (it) { 0 -> onButton(NxButton.A); 1 -> onButton(NxButton.B); else -> scroll.onScrollHint() }
    }
}
