package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import com.nxredux.mobile.sync.DeviceSyncController
import com.nxredux.mobile.sync.DeviceSyncPage
import com.nxredux.mobile.sync.DeviceSyncText
import com.nxredux.mobile.sync.SyncLink
import com.nxredux.mobile.sync.SyncRole
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxDetailListBody
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxProgressBody
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxRowKind
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.NxSettingsSingleRow
import com.nxredux.mobile.ui.components.nxListInset
import com.nxredux.mobile.ui.pad.NxButton
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Apps → Device Sync, in the Settings root's look ([SettingsRootScreen]), in the tool and setup's sync step alike:
 * bottom-left the small [SyncSetup.title] (the tool's name, or setup's step count), its head ("Sync with your handheld"
 * bold, what it syncs and the link's hint, [SettingsWordHead]), then the choices as large words: Sync ROMs with its
 * state (where available), the links, and in setup Skip (Continue after a sync) last ([onSetupTap] for their taps, with
 * [syncSetupRows]' indices). Done and the messages are the same page with their lines as the description; the
 * waiting, searching and syncing pages keep the tool page's bodies. State straight from the [controller].
 */
@Composable
fun DeviceSyncScreen(
    controller: DeviceSyncController, onHint: (NxButton) -> Unit, modifier: Modifier = Modifier,
    setup: SyncSetup? = null, onSetupTap: (index: Int, open: Boolean) -> Unit = { _, _ -> },
) {
    val page by controller.page.collectAsState()
    val title = setup?.title ?: DeviceSyncText.TITLE
    Box(modifier.fillMaxSize()) {
        when (val p = page) {
            is DeviceSyncPage.Ready -> {
                val skip = setup?.inSetup == true
                val all = syncSetupRows(p, skip = skip)
                val off = if (p.romsAvailable) 1 else 0   // Sync ROMs, first in [syncSetupRows], is a row, not a word
                val words = all.drop(off).map {
                    when (it) {
                        is SyncSetupRow.Link -> DeviceSyncText.linkLabel(it.link)
                        else -> if (setup?.synced == true) "Continue" else "Skip"
                    }
                }
                val focus = setup?.focus ?: SyncFocus.LINK
                val at = syncSetupIndex(p, focus, skip = skip)
                val lines = listOf(if (p.roms) DeviceSyncText.HEADLINE_ROMS else DeviceSyncText.HEADLINE, DeviceSyncText.hint(p.link))
                val roms: (@Composable () -> Unit)? = if (!p.romsAvailable) null else ({ SyncRomsRow(p.roms, lit = focus == SyncFocus.ROMS) { open -> onSetupTap(0, open) } })
                SyncPage(
                    title, lines, words, if (focus == SyncFocus.ROMS) -1 else at - off,
                    listOf(Hint(NxButton.A, when (focus) { SyncFocus.LINK -> "Start"; SyncFocus.ROMS -> "Toggle"; SyncFocus.SKIP -> "Choose" }), Hint(NxButton.B, "Back")),
                    onHint, onTap = { onSetupTap(it + off, true) }, extra = roms,
                )
            }
            DeviceSyncPage.NoWifi -> message(title, listOf(DeviceSyncText.NO_WIFI), listOf(Hint(NxButton.B, "Back")), onHint)
            DeviceSyncPage.WaitingForCable -> NxProgressBody(title, DeviceSyncText.WAITING_CABLE, null, listOf(Hint(NxButton.B, "Back")),
                detail = DeviceSyncText.WAITING_CABLE_DETAIL, onHint = onHint)
            // The own IP under the status line, not in the detail: the detail is cut at three lines, and the sentence alone
            // can take them all on a narrow screen.
            is DeviceSyncPage.Searching -> NxProgressBody(title, "${DeviceSyncText.SEARCHING}\n${DeviceSyncText.ownIp(p.ownIp, p.link)}", null,
                listOf(Hint(NxButton.B, "Cancel")), detail = DeviceSyncText.searchingDetail(p.link), onHint = onHint)
            is DeviceSyncPage.Confirm -> message(title, listOf(DeviceSyncText.confirmPeer(p.peerIp), DeviceSyncText.thisDevice(p.ownIp, p.link)),
                listOf(Hint(NxButton.A, "Sync"), Hint(NxButton.B, "Cancel")), onHint)
            is DeviceSyncPage.Syncing -> {
                val details = listOfNotNull(
                    DeviceSyncText.syncingWith(p.peerIp, p.link),
                    p.step?.let { DeviceSyncText.step(it, p.steps, p.console) },
                    if (p.role == SyncRole.CLIENT && p.step != null && p.total > 0) DeviceSyncText.files(p.done, p.total) else null,
                )
                NxDetailListBody(
                    title = title, details = details, rows = p.lines.asReversed().map { NxRow(it) }, selectedIndex = -1,   // newest first, nothing selected
                    hints = listOf(Hint(NxButton.B, "Stop")), onSelect = {}, onOpen = {}, onHint = onHint, rowKind = NxRowKind.OPTIONS,
                )
                if (p.confirmStop) NxDialog(DeviceSyncText.STOP_TITLE, DeviceSyncText.STOP_BODY,
                    onConfirm = { onHint(NxButton.A) }, confirmLabel = "Stop", onCancel = { onHint(NxButton.B) })
            }
            is DeviceSyncPage.Done -> if (setup?.inSetup == true) {
                // Setup: Continue as the page's one word.
                SyncPage(title, listOf(DeviceSyncText.done(p.received, p.sent)) + p.notes, listOf("Continue"), 0,
                    listOf(Hint(NxButton.A, "Continue"), Hint(NxButton.B, "Back")), onHint, onTap = { onHint(NxButton.A) })
            } else message(title, listOf(DeviceSyncText.done(p.received, p.sent)) + p.notes,
                listOf(Hint(NxButton.A, if (setup != null) "Continue" else "Sync again"), Hint(NxButton.B, "Back")), onHint)
            is DeviceSyncPage.Failed -> message(title, listOfNotNull(p.reason, p.detail), listOf(Hint(NxButton.A, "Retry"), Hint(NxButton.B, "Back")), onHint)
        }
    }
}

/**
 * A Device Sync page in the Settings root's look: [title], the head ("Sync with your handheld", [lines]), [extra] (the
 * Sync ROMs row) and [words].
 */
@Composable
private fun SyncPage(
    title: String, lines: List<String>, words: List<String>, selected: Int, hints: List<Hint>,
    onHint: (NxButton) -> Unit, onTap: (Int) -> Unit = {}, extra: (@Composable () -> Unit)? = null,
) = SettingsRootScreen(
    title, words, emptyList(), selected, onTap, hintBar = true, onHint = onHint,
    headline = DeviceSyncText.ASK, description = lines, hints = hints, extra = extra,
)

/**
 * Sync ROMs as a Settings options row (an Off / On switch) above the words, its text on the words' edge, [lit] while the
 * pad is on it. A tap selects it ([onTap] false); A, or a tap on the switch's other side, flips it ([onTap] true).
 */
@Composable
private fun SyncRomsRow(on: Boolean, lit: Boolean, onTap: (open: Boolean) -> Unit) {
    val row = NxSettingRow("Sync ROMs", choices = listOf("Off", "On"), index = if (on) 1 else 0)
    Box(Modifier.offset(x = -nxListInset()).widthIn(max = SETTINGS_FRAME_MAX).padding(bottom = 12.dp)) {
        // One row, not a lazy list: the Settings root this sits in scrolls on a short screen, and a lazy list measured
        // inside a vertical scroll throws.
        NxSettingsSingleRow(
            row, lit, onSelect = { onTap(false) }, onOpen = { onTap(true) },
            onEvent = { e -> if (e is NxSettingEvent.Choose && e.index != row.index) onTap(true) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A page that only says something: its [lines] as the head's description, no words. */
@Composable
private fun message(title: String, lines: List<String>, hints: List<Hint>, onHint: (NxButton) -> Unit) =
    SyncPage(title, lines, emptyList(), -1, hints, onHint)

/** Where setup's sync page has the selection: the Sync ROMs row, the link the page shows, or Skip. */
enum class SyncFocus { ROMS, LINK, SKIP }

/**
 * Device Sync's page state: its [title], where the selection is, and whether it is setup's sync step ([inSetup]: a
 * headline and the Skip row, which reads Continue once a sync ended there, [synced]).
 */
data class SyncSetup(val title: String, val synced: Boolean, val focus: SyncFocus, val inSetup: Boolean = true)

sealed interface SyncSetupRow {
    data object Roms : SyncSetupRow
    data class Link(val link: SyncLink) : SyncSetupRow
    data object Skip : SyncSetupRow
}

/** Device Sync's Ready rows on [page]: Sync ROMs where ROM sync is available, the links, and in setup ([skip]) Skip. */
fun syncSetupRows(page: DeviceSyncPage.Ready, skip: Boolean = true): List<SyncSetupRow> =
    listOfNotNull(SyncSetupRow.Roms.takeIf { page.romsAvailable }) + SyncLink.entries.map { SyncSetupRow.Link(it) } + listOfNotNull(SyncSetupRow.Skip.takeIf { skip })

/** The row [focus] is on, on [page]. */
fun syncSetupIndex(page: DeviceSyncPage.Ready, focus: SyncFocus, skip: Boolean = true): Int = syncSetupRows(page, skip).indexOfFirst {
    when (focus) {
        SyncFocus.ROMS -> it == SyncSetupRow.Roms
        SyncFocus.LINK -> it == SyncSetupRow.Link(page.link)
        SyncFocus.SKIP -> it == SyncSetupRow.Skip
    }
}.coerceAtLeast(0)
