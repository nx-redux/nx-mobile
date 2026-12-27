package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.pad.NxButton

/**
 * A first-setup folder step in the onboarding steps' shape ([SetupBlockPage]): the page title ("Setup · Step n of m") its
 * crumb, the [headline] and its [lines], the choices as [rows]. A or a tap on the selected row chooses it ([onRow]); B
 * goes back when [canGoBack]. With [button] the last row (a Skip), or both of two (a real choice), are the buttons
 * under them ([setupButtons]); a lone row always is one.
 * [lineBreaks]: a line each. [values]: a row's grey text on its right, by index.
 */
@Composable
fun SetupStepScreen(
    title: String, headline: String, lines: List<String>, rows: List<String>, canGoBack: Boolean,
    selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit, modifier: Modifier = Modifier,
    button: Boolean = false, lineBreaks: Boolean = false, values: List<String?> = emptyList(),
) {
    val hints = listOfNotNull(if (canGoBack) Hint(NxButton.B, "Back") else null, Hint(NxButton.A, "Choose"))
    // A lone row only moves on (Pick folder, OK): the button.
    val touchRows = rows.mapIndexed { i, label -> NxSettingRow(label, value = values.getOrNull(i)) }
    SetupBlockPage(title, headline, lines, touchRows, setupButtons(touchRows, button || rows.size == 1), selected, hints, onSelect, onRow, onHint, modifier, lineBreaks = lineBreaks)
}

/** First setup's Permissions page ([Screen.PermissionsStep]): each permission with its status, Continue under them. */
@Composable
fun PermissionsStepScreen(
    screen: Screen.PermissionsStep, title: String, canGoBack: Boolean, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
) {
    fun status(granted: Boolean?) = if (granted == true) "Allowed" else "Not allowed"
    val rows = permissionRows(screen).map {
        when (it) {
            PermissionRow.ALL_FILES -> NxSettingRow("All files access", value = status(screen.allFiles))
            PermissionRow.NOTIFICATIONS -> NxSettingRow("Notifications", value = status(screen.notifications))
            PermissionRow.CONTINUE -> NxSettingRow("Continue")
        }
    }
    val hints = listOfNotNull(if (canGoBack) Hint(NxButton.B, "Back") else null, Hint(NxButton.A, "Choose"))
    SetupBlockPage(
        title, "Permissions",
        listOf(
            "All files access lets NX Redux read your library faster, sync ROMs with a handheld and use its own folder picker. " +
                "Notifications show artwork and sync progress.",
        ),
        rows, buttons = 1, selected, hints, onSelect, onRow, onHint,
    )
}

/**
 * The home folder pick (first setup, or a lost home). With storages to choose ([Screen.PickFolder.volumes]: All files
 * access) the app makes its NXRedux folder on the one chosen. Without them the pick is Android's own picker, which
 * refuses a volume's root and Download, so the page says so.
 */
@Composable
fun PickFolderScreen(
    screen: Screen.PickFolder, homeFolder: String, title: String, canGoBack: Boolean, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit,
    onHint: (NxButton) -> Unit,
) =
    if (screen.volumes.isNotEmpty()) SetupStepScreen(
        title, "Where should NX Redux keep its folder?",
        listOf(
            "NX Redux makes an $homeFolder folder there, with Roms and Bios inside. Your saves and save states live in it too, so uninstalling the app keeps them.",
            "Already have ROMs somewhere else? Add that folder in the next step. Nothing in it is moved.",
        ),
        pickFolderRows(screen), canGoBack, selected, onSelect, onRow, onHint, values = storageValues(screen.volumes),
    ) else SetupStepScreen(
        title, "Pick a home folder",
        listOf("An empty folder, or one NX Redux used before. Roms and Bios are made inside it. Not the storage root, the SD card root or Download."),
        pickFolderRows(screen), canGoBack, selected, onSelect, onRow, onHint,
    )

/** The home pick's rows: a storage each; without storages, Pick folder alone. */
internal fun pickFolderRows(s: Screen.PickFolder): List<String> =
    if (s.volumes.isEmpty()) listOf("Pick folder") else s.volumes.map { it.name }

/** Settings' Home folder ([Screen.HomeStorage]): the storage to keep the home on, then what is left to move by hand. */
@Composable
fun HomeStorageScreen(screen: Screen.HomeStorage, text: Pair<String, List<String>>, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit) =
    SetupStepScreen(
        "Home folder", text.first, text.second, homeStorageRows(screen), canGoBack = screen.made == null, selected, onSelect, onRow, onHint,
        lineBreaks = true, values = if (screen.made == null) storageValues(screen.volumes) else emptyList(),
    )

/** A finished Import BIOS ([Screen.BiosImportResult]): what went where as plain lines, and Done, the only thing to pick. */
@Composable
fun BiosImportResultScreen(screen: Screen.BiosImportResult, selected: Int, onSelect: (Int) -> Unit, onDone: () -> Unit, onHint: (NxButton) -> Unit) =
    SetupStepScreen(
        "Import BIOS", screen.summary.headline(), screen.summary.lines(), listOf("Done"), canGoBack = true, selected, onSelect,
        onRow = { onDone() }, onHint = onHint, button = true, lineBreaks = true,
    )

/** First setup, after the home pick: offer an existing ROMs folder as an extra source (scanned in place). [note]: a line above it ([AppState.setupNote]). */
@Composable
fun AddFirstExtraScreen(title: String, canGoBack: Boolean, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit, note: String? = null) =
    SetupStepScreen(
        title, "Add a ROMs folder?",
        listOfNotNull(
            note,
            "Already keep ROMs somewhere else? Add that folder too. It is scanned in place and nothing is moved. " +
                "You can add more folders later in Settings.",
        ),
        listOf("Add folder", "Skip"), canGoBack, selected, onSelect, onRow, onHint, button = true,
    )

/** First setup's last folder step: [ask]'s "Add N Android games to Consoles?" with the games listed, a line each. */
@Composable
fun AndroidGamesStepScreen(
    ask: AndroidGamesAsk, title: String, canGoBack: Boolean, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
) {
    val lines = listOf(ask.question, "") + ask.shown(AndroidGamesAsk.MAX_LINES)
    SetupStepScreen(title, ask.title, lines, listOf("Yes", "Not now"), canGoBack, selected, onSelect, onRow, onHint, button = true, lineBreaks = true)
}

/**
 * First setup's summary of the ROMs folder just added ([Screen.FolderSummary]): what was found, a line per console, and
 * where the unassigned games are, and Continue. The home's page adds its Move choice as a row (its On / Off on the right):
 * B stops a running move, and Continue with Move on asks first ([folderMoveAsk]): A moves, B goes back. An added ROMs
 * folder has no Move: it is only read.
 */
@Composable
fun FolderSummaryScreen(
    screen: Screen.FolderSummary, title: String, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
    note: String? = null,
) {
    val rows = folderSummaryRows(screen)
    val hints = if (screen.progress != null) listOf(Hint(NxButton.B, "Stop")) else listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Choose"))
    val details = folderSummaryDetails(screen) + listOfNotNull(note)
    Box(Modifier.fillMaxSize()) {
        SetupBlockPage(
            title, details.first(), details.drop(1), rows.map { NxSettingRow(it.row.label, value = it.row.secondary) },
            buttons = if (rows.lastOrNull()?.kind == SummaryRowKind.CONTINUE) 1 else 0, selected, hints, onSelect, onRow, onHint, lineBreaks = true,
        )
        if (screen.confirmMove) folderMoveAsk(screen)?.let { (ask, text) ->
            NxDialog(ask, text, onConfirm = { onHint(NxButton.A) }, confirmLabel = "Move", onCancel = { onHint(NxButton.B) })
        }
    }
}
