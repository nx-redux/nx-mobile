package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.moonlight.MoonlightApp
import com.nxredux.mobile.moonlight.MoonlightHost
import com.nxredux.mobile.moonlight.MoonlightHostState
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_add
import com.nxredux.mobile.shared.res.nav_icon_key
import com.nxredux.mobile.shared.res.nav_icon_layout
import com.nxredux.mobile.shared.res.nav_icon_pc
import com.nxredux.mobile.ui.nx.*
import org.jetbrains.compose.resources.DrawableResource

/** A row's second line: [text] in the [tone] that tells whether the PC is there. */
internal data class MoonlightLine(val text: String, val tone: NxTone)

/** A PC's status as its row says it: whether it answers, whether this device may stream from it, and where it is. */
internal fun moonlightHostLine(host: MoonlightHost): MoonlightLine {
    val where = host.address?.let { " · $it" }.orEmpty()
    return when {
        host.state == MoonlightHostState.UNKNOWN -> MoonlightLine("Refreshing…", NxTone.DIM)
        host.state == MoonlightHostState.OFFLINE -> MoonlightLine("Offline", NxTone.DIM)
        !host.paired -> MoonlightLine("Online$where · Not paired", NxTone.WARNING)
        host.runningAppId != 0 -> MoonlightLine("Online$where · Session in progress", NxTone.SUCCESS)
        else -> MoonlightLine("Online$where", NxTone.SUCCESS)
    }
}

/** An app's status line: running first, then hidden, then what it supports; null for a plain one. */
internal fun moonlightAppLine(app: MoonlightApp, runningAppId: Int): MoonlightLine? = when {
    app.id == runningAppId -> MoonlightLine("Running", NxTone.SUCCESS)
    app.hidden -> MoonlightLine("Hidden", NxTone.DIM)
    app.hdr -> MoonlightLine("HDR", NxTone.DIM)
    else -> null
}

/** The hint under the PC list for the row at [row]: what A does there. */
internal fun moonlightHostHint(hosts: List<MoonlightHost>, row: Int): String {
    val host = hosts.getOrNull(row) ?: return when (row) { hosts.size -> "Add PC"; hosts.size + 1 -> "Edit keys"; hosts.size + 2 -> "Open"; else -> "Open" }
    return when {
        host.state != MoonlightHostState.ONLINE -> "Options"
        !host.paired -> "Pair"
        else -> "Open"
    }
}

/**
 * Tools -> Moonlight, drawn with NX Redux's own components: the PC list (a rich row per PC, then Add PC) or one PC's
 * apps with their box art, and the menus, the PIN, the address prompt and the confirms over them. A tap selects and a
 * second one opens ([onOpen]); MENU or a long press opens the row's menu.
 */
@Composable
fun MoonlightScreen(
    screen: Screen.Moonlight, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    onModalSelect: (Int) -> Unit, onDraft: (String) -> Unit, modifier: Modifier = Modifier,
    /** A stream is connected: the apps page says how to get back to its controls (Y). */
    streaming: Boolean = false,
    onHint: (NxButton) -> Unit,
) {
    val host = screen.host
    if (host == null) MoonlightHostsPage(screen, selectedIndex, onSelect, onOpen, modifier, onHint)
    else MoonlightAppsPage(screen, host, selectedIndex, onSelect, onOpen, modifier, streaming, onHint)
    MoonlightModalLayer(screen, onModalSelect, onDraft, onHint)
}

@Composable
private fun MoonlightHostsPage(
    screen: Screen.Moonlight, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier, onHint: (NxButton) -> Unit,
) {
    val back = Hint(NxButton.B, "Back")
    if (screen.hosts.isEmpty()) {
        NxEmptyState(
            "Looking for PCs", "Moonlight finds PCs running Sunshine on this network. Make sure Sunshine is running, or add a PC by its address.",
            listOf(Hint(NxButton.A, "Add PC"), Hint(NxButton.Y, "Bottom screen"), back), onHint, modifier,
        )
        return
    }
    NxRichListBody(
        title = "Moonlight",
        rows = remember(screen.hosts) {   // not per d-pad move
            screen.hosts.map { h ->
                val line = moonlightHostLine(h)
                NxRichRow(h.name, line.text, subtitleTone = line.tone, placeholder = Res.drawable.nav_icon_pc)
            } + NxRichRow("Add PC", "By its IP address or name", placeholder = Res.drawable.nav_icon_add) +
                NxRichRow("Bottom screen", "Edit the key buttons and macros", placeholder = Res.drawable.nav_icon_key) +
                NxRichRow("Trackpad and keys", "Mouse and keys for the stream", placeholder = Res.drawable.nav_icon_layout)
        },
        selectedIndex = selectedIndex,
        hints = buildList {
            add(Hint(NxButton.A, moonlightHostHint(screen.hosts, selectedIndex)))
            if (selectedIndex < screen.hosts.size) { add(Hint(NxButton.MENU, "Options")); add(Hint(NxButton.X, "Add PC")) }
            add(Hint(NxButton.Y, "Bottom screen"))
            add(back)
        },
        onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint,
        onLongPress = { i -> if (i < screen.hosts.size) { onSelect(i); onHint(NxButton.MENU) } },   // long press = MENU on that PC
    )
}

@Composable
private fun MoonlightAppsPage(
    screen: Screen.Moonlight, host: MoonlightHost, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    modifier: Modifier, streaming: Boolean, onHint: (NxButton) -> Unit,
) {
    val apps = remember(screen.apps, screen.showHidden) { screen.apps?.let { moonlightVisibleApps(it.apps, screen.showHidden) }.orEmpty() }
    val running = host.runningAppId
    val loaded = screen.apps?.loaded == true
    NxRichListBody(
        title = subPageTitle(ToolKind.MOONLIGHT, host.name),
        rows = remember(apps, running) {
            apps.map { a ->
                val line = moonlightAppLine(a, running)
                NxRichRow(a.name, line?.text, thumbnail = a.art, subtitleTone = line?.tone ?: NxTone.DIM)
            }
        },
        selectedIndex = selectedIndex,
        hints = buildList {
            if (apps.isNotEmpty()) {
                // Another app running: A opens the menu (starting one means quitting that), so MENU says nothing more.
                add(Hint(NxButton.A, if (running != 0) "Options" else "Start"))
                if (running == 0) add(Hint(NxButton.MENU, "Options"))
            }
            if (streaming) add(Hint(NxButton.Y, "Controls"))
            add(Hint(NxButton.B, "Back"))
        },
        onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint,
        emptyText = if (!loaded) "Loading apps…" else "This PC has no apps to stream",
        onLongPress = { i -> onSelect(i); onHint(NxButton.MENU) },
    )
}

@Composable
private fun MoonlightModalLayer(screen: Screen.Moonlight, onModalSelect: (Int) -> Unit, onDraft: (String) -> Unit, onHint: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    when (val m = screen.modal) {
        null -> Unit
        is MoonlightModal.HostMenu -> {
            val line = moonlightHostLine(m.host)
            MoonlightModalList("${m.host.name} · ${line.text.substringBefore(" · ")}", m.actions.map { it.label }, m.index, onHint, onModalSelect)
        }
        is MoonlightModal.AppMenu -> MoonlightModalList(m.app.name, m.actions.map { it.label }, m.index, onHint, onModalSelect)
        is MoonlightModal.Pin -> NxModal(caption = "Pairing with ${m.host.name}", kind = ModalKind.WAIT, onButton = onHint, scrimDismisses = false) {
            Text("Enter this PIN on the PC:", color = colors.listText, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Spacer(Modifier.height(12.dp))
            Text(m.pin, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxModalText() * 2f, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text("On a PC running Sunshine, open its web UI and type it under PIN.", color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        }
        is MoonlightModal.Add -> NxTextPrompt("PC address", m.draft, onDraft, onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) })
        is MoonlightModal.Confirm -> when (m.what) {
            MoonlightConfirm.DELETE -> NxDialog(
                "Delete PC", "Are you sure you want to delete ${m.host.name}?", onConfirm = { onHint(NxButton.A) }, confirmLabel = "Delete", onCancel = { onHint(NxButton.B) },
            )
            MoonlightConfirm.QUIT -> NxDialog(
                "Quit session", "Are you sure you want to quit the running app? All unsaved data will be lost.",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Quit", onCancel = { onHint(NxButton.B) },
            )
            MoonlightConfirm.QUIT_AND_START -> NxDialog(
                "Quit and start ${m.app?.name.orEmpty()}", "Starting it quits the running app first. All unsaved data in it will be lost.",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Start", onCancel = { onHint(NxButton.B) },
            )
        }
        is MoonlightModal.Details -> NxModal(caption = m.title, kind = ModalKind.INFO, onButton = onHint) {
            m.lines.forEach { (label, value) ->
                Text(if (label.isEmpty()) value else "$label: $value", color = colors.listText, fontFamily = font, fontSize = nxDialogBody())
                Spacer(Modifier.height(4.dp))
            }
        }
        is MoonlightModal.Busy -> NxModal(caption = m.text, kind = ModalKind.WAIT, onButton = onHint, scrimDismisses = false) {
            Text("Please wait…", color = colors.hint, fontFamily = font, fontSize = nxDialogBody(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
        }
    }
}

@Composable
internal fun MoonlightModalList(caption: String, labels: List<String>, index: Int, onButton: (NxButton) -> Unit, onSelect: (Int) -> Unit) {
    val rowHeight = 28.dp * nxTextScale()   // the rows grow with their text (Appearance → Text size)
    NxModal(caption = caption, kind = ModalKind.MENU, onButton = onButton) {
        NxList(labels.map { NxRow(it) }, index, onSelect = onSelect, onOpen = { onButton(NxButton.A) },
            modifier = Modifier.height(rowHeight * minOf(labels.size, MODAL_ROWS)), rowHeightOverride = rowHeight, pillPaddingOverride = 12.dp, textSizeOverride = nxModalText())
    }
}
