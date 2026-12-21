package com.nxredux.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.usb.NetplayLink
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalNxFontWeights
import com.nxredux.mobile.ui.nx.ModalActionWeight
import com.nxredux.mobile.ui.nx.NX_SCROLL_HINT
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxList
import com.nxredux.mobile.ui.nx.NxModalAction
import com.nxredux.mobile.ui.nx.NxModalActionRow
import com.nxredux.mobile.ui.nx.NxModalControlHeight
import com.nxredux.mobile.ui.nx.NxPadRingRoom
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_EDGE
import com.nxredux.mobile.ui.nx.SLIDE_PANEL_GUTTER
import com.nxredux.mobile.ui.nx.SlidePanel
import com.nxredux.mobile.ui.nx.SlidePanelHeader
import com.nxredux.mobile.ui.nx.StepScroll
import com.nxredux.mobile.ui.nx.nxDialogBody
import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxModalSmall
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.nxPadRing
import com.nxredux.mobile.ui.nx.nxPadRings
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.nxStepScroll
import com.nxredux.mobile.ui.nx.pinned
import com.nxredux.mobile.ui.nx.rememberStepScroll
import kotlinx.coroutines.flow.Flow

private val NETPLAY_HOST_ROW = 34.dp
private val NETPLAY_HOST_WORD_SIZE = 20.sp

private fun connectionLabel(link: NetplayLink?): String = when (link) {
    NetplayLink.USB -> NetplayText.USB_CABLE
    NetplayLink.CABLE_LINK_WIFI -> NetplayText.CABLE_LINK_TAB
    NetplayLink.WIFI, null -> NetplayText.WIFI
}

/**
 * The Netplay side panel sliding in from the right edge ([SlidePanel]), matching the context menu, Game Settings,
 * Details, and Art panels. Kept mounted while closed so [SlidePanel] animates both in and out. [scrollSteps]: the host's
 * UP and DOWN for a page that is a text (the Join anyway question, an error), which then says Scroll beside its buttons
 * while the text is longer than the panel, as a dialog does.
 */
@Composable
fun NetplaySheet(
    page: NetplayPage?, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit,
    onConnection: (NetplayLink) -> Unit = {}, onEmulator: (Int) -> Unit = {},
    scrollSteps: Flow<Int>? = null,
) {
    var last by remember { mutableStateOf(page) }
    if (page != null) last = page
    val onDismiss: () -> Unit = {
        when (page) {
            is NetplayPage.Hosting, is NetplayPage.Progress -> Unit
            is NetplayPage.Error -> onButton(NxButton.A)
            is NetplayPage.Role, is NetplayPage.Hosts, is NetplayPage.JoinAnyway -> onButton(NxButton.B)
            null -> Unit
        }
    }
    SlidePanel(visible = page != null, onDismiss = onDismiss) {
        last?.let { p ->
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
        is NetplayPage.JoinAnyway -> NetplayText.TITLE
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
                    NxModalAction(
                        NetplayText.WIFI_SETTINGS, ModalActionWeight.QUIET, ring = focus == NetplayRoleRow.WIFI,
                        modifier = Modifier.padding(horizontal = 4.dp).fillMaxWidth(),
                    ) {
                        onSelect(rows.indexOf(NetplayRoleRow.WIFI)); onButton(NxButton.A)
                    }
                }
            }
            is NetplayPage.Hosting -> {
                Column(
                    Modifier.weight(1f).fillMaxWidth().then(contentInset),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        page.address, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold,
                        fontSize = nxModalText() * 1.25f, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(page.medium, color = colors.listText, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(page.status, color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center)
                }
                NxModalAction("Cancel", ModalActionWeight.SECOND, ring = false, modifier = Modifier.padding(horizontal = 4.dp).fillMaxWidth()) {
                    onButton(NxButton.B)
                }
            }
            is NetplayPage.Hosts -> {
                if (page.hosts.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().then(contentInset), contentAlignment = Alignment.Center) {
                        Text(page.empty, color = colors.hint, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center)
                    }
                } else {
                    val listState = rememberLazyListState()
                    Box(Modifier.weight(1f).fillMaxWidth().then(contentInset).padding(top = 10.dp)) {
                        NxList(
                            page.hosts.map { NxRow("${it.game} (${it.ip})") }, page.selected,
                            onSelect = onSelect, onOpen = { i -> onSelect(i); onButton(NxButton.A) },
                            modifier = Modifier.fillMaxSize(),
                            listState = listState,
                            rowHeightOverride = NETPLAY_HOST_ROW,
                            pillPaddingOverride = 0.dp,
                            endPadOverride = 0.dp,
                            textSizeOverride = NETPLAY_HOST_WORD_SIZE.pinned(),
                            restInk = colors.inkDim,
                            wordInk = colors.accent,
                            scrollFade = true,
                        )
                    }
                }
            }
            is NetplayPage.JoinAnyway -> {
                val scroll = rememberStepScroll(steps = scrollSteps)
                Column(Modifier.weight(1f).fillMaxWidth().then(contentInset).nxStepScroll(scroll).padding(top = 14.dp)) {
                    Text(page.text, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())
                }
                NxModalActionRow(listOf("Join", "Back") + sheetScrollWord(scroll, scrollSteps), focus = -1) {
                    when (it) { 0 -> onButton(NxButton.A); 1 -> onButton(NxButton.B); else -> scroll.onScrollHint() }
                }
            }
            is NetplayPage.Progress -> {
                Box(Modifier.weight(1f).fillMaxWidth().then(contentInset), contentAlignment = Alignment.Center) {
                    Text(page.line, color = colors.listText, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center)
                }
                if (page.line != NetplayText.STARTING) {
                    NxModalAction("Cancel", ModalActionWeight.SECOND, ring = false, modifier = Modifier.padding(horizontal = 4.dp).fillMaxWidth()) {
                        onButton(NxButton.B)
                    }
                }
            }
            is NetplayPage.Error -> {
                val scroll = rememberStepScroll(steps = scrollSteps)
                Column(Modifier.weight(1f).fillMaxWidth().then(contentInset).nxStepScroll(scroll).padding(top = 14.dp)) {
                    Text(page.text, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())
                }
                // OK alone as it always is; the Scroll word beside it only while the text scrolls.
                Row(Modifier.padding(horizontal = 4.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    NxModalAction("OK", ModalActionWeight.MAIN, ring = false, modifier = Modifier.weight(1f)) { onButton(NxButton.A) }
                    sheetScrollWord(scroll, scrollSteps).forEach {
                        NxModalAction(it, ModalActionWeight.SECOND, ring = false, modifier = Modifier.weight(1f)) { scroll.onScrollHint() }
                    }
                }
            }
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

/** A tab track's corners, and its plate's inside the track's 4 dp. */
private val SheetTrackCorner = 12.dp
private val SheetPlateCorner = 8.dp

/**
 * One choice of a few, as a segmented control under its [caption]: a raised track ([modalCard] over the drawer's
 * [modalPanel]), the picked one ([picked]) highlighted in [inkFaint]. [ring]: the pad is on it (LEFT / RIGHT move).
 */
@Composable
private fun SheetTabs(caption: String, labels: List<String>, picked: Int, ring: Boolean, onPick: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val plate = RoundedCornerShape(SheetPlateCorner)
    Text(caption, Modifier.padding(horizontal = NxPadRingRoom), color = colors.hint, fontFamily = font, fontSize = nxModalSmall())
    Spacer(Modifier.height(4.dp))
    Row(
        Modifier.fillMaxWidth().nxPadRing(ring, SheetTrackCorner).background(colors.modalCard, RoundedCornerShape(SheetTrackCorner)).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == picked
            Box(
                Modifier.weight(1f).heightIn(min = NxModalControlHeight - 8.dp).clip(plate)
                    .then(if (on) Modifier.background(colors.inkFaint, plate) else Modifier).clickable { onPick(i) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (on) colors.listText else colors.hint, fontFamily = LocalNxFontWeights.current,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, fontSize = nxModalButton(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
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
