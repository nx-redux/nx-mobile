package com.nxredux.mobile.ui

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintTouch
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
import com.nxredux.mobile.ui.components.NxChoiceDialog
import com.nxredux.mobile.ui.components.NxDetailListBody
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxPillButton
import com.nxredux.mobile.ui.components.NxPillWeight
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.NxSettingsPage
import com.nxredux.mobile.ui.components.NxSignInPrompt
import com.nxredux.mobile.ui.components.NxTextPrompt
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.nxTileFrame
import com.nxredux.mobile.ui.components.nxTileGround
import com.nxredux.mobile.ui.components.nxTileKeepRect
import com.nxredux.mobile.ui.components.valueHints
import com.nxredux.mobile.ui.games.toolIcon
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier


/** The Artwork page's label above its words, as "Settings" above Settings' ([SettingsRootScreen]). */
internal const val ARTWORK_TITLE = "Artwork & Metadata"

/**
 * Apps → Artwork and its pages: the Artwork page in the Settings root's look ([SettingsRootScreen]), the pages under it
 * in the tool-page shape (title, detail lines, whole rows with scroll arrows). The state is in the screen ([ArtworkScreenController] republishes it). One page:
 * the body ([ArtworkPageBody]) with its dialogs ([ArtworkDialogs]) over it; the wide stage draws them apart ([ArtworkStageScreen]).
 */
@Composable
fun ArtworkScreen(
    screen: Screen, state: AppState, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onHint: (NxButton) -> Unit, modifier: Modifier = Modifier,
    split: Boolean = false,   // in the rows block ([LocalSettingsBlock]), whose first line names the tool
) {
    val truncated by state.settingInfoTruncated.collectAsState()   // Settings' selected row's cut-off line: its X Info hint
    Box(modifier.fillMaxSize()) {
        // The Settings root's look: the actions as its large words, the details as status lines at the top, the key card
        // above them; a tap on a word opens it at once.
        if (screen is Screen.Artwork) SettingsRootScreen(
            ARTWORK_TITLE, screen.rows.map { it.label }, screen.details, if (screen.tipFocus >= 0) -1 else selectedIndex,
            onTap = state::artworkWordTap, hintBar = true, onHint = onHint, hints = artworkPageHints(screen),
            top = artworkKeyCard(screen, state),
        )
        else ArtworkPageBody(
            screen, selectedIndex, onSelect, onOpen, onHint, split = split,
            onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated, truncated = truncated,
        )
        ArtworkDialogs(screen, state, onHint)
    }
}

/** The Artwork page's hints: the root's, or on the key card A presses its lit button and LEFT / RIGHT choose. */
internal fun artworkPageHints(s: Screen.Artwork): List<Hint> =
    if (s.tipFocus < 0) SETTINGS_ROOT_HINTS
    else listOf(Hint(NxButton.A, SGDB_TIP_BUTTONS[s.tipFocus]), Hint(NxButton.LEFT, "Choose"), Hint(NxButton.B, "Back"))

/** [s]'s key card ([ArtworkKeyCard]) for [SettingsRootScreen]'s top, or null while it is not shown. */
private fun artworkKeyCard(s: Screen.Artwork, state: AppState): (@Composable () -> Unit)? =
    if (!s.tip) null else { { ArtworkKeyCard(s.tipFocus, state::artworkTipTap, state::artworkTipLink) } }

/** [text] with its first [link] drawn as a link in [accent], underlined, a tap calling [onLink]; plain without one. */
private fun linked(text: String, link: String, accent: Color, onLink: () -> Unit): AnnotatedString = buildAnnotatedString {
    val at = text.indexOf(link)
    if (at < 0) { append(text); return@buildAnnotatedString }
    append(text.substring(0, at))
    withLink(LinkAnnotation.Clickable(link, TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))) { onLink() }) {
        append(link)
    }
    append(text.substring(at + link.length))
}

/** Under this width the card's buttons go under its text. */
private val KEY_CARD_STACKED = 460.dp

/**
 * The Artwork page's SteamGridDB key card: the accent's icon tile, [SGDB_TIP_TITLE] over [SGDB_TIP_DESCRIPTION] (its
 * [SGDB_TIP_LINK] a link, [onLink], touch only), and [SGDB_TIP_BUTTONS] as the modal's pills ([NxPillButton]). [focus]: the button the pad is
 * on (-1: none), lit in the accent and the card ringed as a selected tile ([nxTileFrame]). A tap on a button calls [onButton] with its index.
 */
@Composable
internal fun ArtworkKeyCard(focus: Int, onButton: (Int) -> Unit, onLink: () -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val focused = focus >= 0
    // On a short screen the page scrolls: the card comes into view when the pad reaches it.
    val inView = remember { BringIntoViewRequester() }
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    LaunchedEffect(focused, bounds) {
        if (focused && bounds != IntSize.Zero) with(density) {
            inView.bringIntoView(nxTileKeepRect(bounds.width, bounds.height, HOME_RING_OUT.dp.toPx(), NX_SCROLL_FADE.toPx()))
        }
    }
    val description = remember(colors.accent) { linked(SGDB_TIP_DESCRIPTION, SGDB_TIP_LINK, colors.accent, onLink) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        val stacked = maxWidth < KEY_CARD_STACKED
        val buttons = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                SGDB_TIP_BUTTONS.forEachIndexed { i, label ->
                    NxPillButton(label, if (i == 0) NxPillWeight.SECOND else NxPillWeight.QUIET, lit = i == focus, padRing = false) { onButton(i) }
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().onSizeChanged { bounds = it }.bringIntoViewRequester(inView).nxTileFrame(focused, ringGround = colors.background).nxTileGround().padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(colors.accentFaint), contentAlignment = Alignment.Center) {
                    Icon(painterResource(toolIcon(ToolKind.ARTWORK)), null, tint = colors.accent, modifier = Modifier.size(18.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(SGDB_TIP_TITLE, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardTitle(small = true))
                    Text(description, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.cardSmall, modifier = Modifier.padding(top = 2.dp))
                }
                if (!stacked) buttons()
            }
            if (stacked) Box(Modifier.align(Alignment.End)) { buttons() }
        }
    }
}

/**
 * An Artwork page without its dialogs. [split]: on the wide stage ([ArtworkStageScreen]), titled without the tool's
 * name; [focused] = false: the root's preview, with no hints (Settings' controls take no taps there).
 * [onSetting], [onTruncated] and [truncated]: Settings' touch rows, as Settings' pages ([SettingsScreen]).
 */
@Composable
internal fun ArtworkPageBody(
    screen: Screen, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onHint: (NxButton) -> Unit,
    modifier: Modifier = Modifier, split: Boolean = false, focused: Boolean = true,
    onSetting: (NxSettingEvent) -> Unit = {}, onTruncated: (String, Boolean) -> Unit = { _, _ -> }, truncated: String? = null,
) {
    fun hints(h: List<Hint>) = if (focused) h else emptyList()
    when (screen) {
        is Screen.ArtworkConsoles -> NxDetailListBody(
            toRow = true,
            title = toolPageTitle(screen, split).orEmpty(), details = emptyList(),
            rows = screen.rows.map { NxRow(it.name, secondary = "${it.missing} missing", state = true) },
            selectedIndex = selectedIndex, hints = hints(listOf(Hint(NxButton.A, "Fetch"), Hint(NxButton.B, "Back"))),
            onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint, rowsAtTop = true,
        )
        is Screen.ArtworkProgress -> ArtworkProgressBody(screen, selectedIndex, onSelect, onOpen, onHint, modifier, split, focused)
        is Screen.ArtworkSettings -> {
            val rows = remember(screen.rows) { screen.rows.map(::artworkSettingTouchRow) }   // not per d-pad move
            val touch = rows.getOrNull(selectedIndex)
            NxSettingsPage(
                toolPageTitle(screen, split), rows, selectedIndex,
                hints = hints(artworkSettingsHints(screen.rows.getOrNull(selectedIndex), touch, touch != null && nxShowsInfo(touch, truncated))),
                onSelect = onSelect, onOpen = onOpen, onEvent = onSetting, modifier = modifier,
                onTruncated = onTruncated, onHint = onHint, preview = !focused,
            )
        }
        is Screen.ArtworkReset -> NxDetailListBody(
            toRow = true,
            title = toolPageTitle(screen, split).orEmpty(), details = listOf(if (screen.running) RESET_RUNNING_LINE else RESET_LINE),
            rows = resetRows(screen).map { row ->
                if (row == ResetRow.Gap) NxRow("", spacer = true)
                else NxRow(row.label, enabled = resetEnabled(screen, row), secondary = resetSizeText(screen, row))
            },
            selectedIndex = selectedIndex, headline = false,
            hints = hints(listOf(Hint(NxButton.A, "Delete"), Hint(NxButton.B, "Back"))), onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint,
        )
        else -> Unit
    }
}

/**
 * An Artwork page's open dialog or prompt (Settings' sign-in, key prompt and logout, Clear unused images and Optimize images
 * confirms; Reset's and Progress's confirms): over the page, or over the whole wide stage ([SettingsStage]'s over).
 */
@Composable
internal fun ArtworkDialogs(screen: Screen, state: AppState, onHint: (NxButton) -> Unit) {
    when (screen) {
        is Screen.ArtworkSettings -> {
            if (screen.signingIn) {
                NxSignInPrompt(
                    screen.draftUser, screen.draftPassword, state::artworkDraftUser, state::artworkDraftPassword,
                    onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) }, caption = "Sign in to ScreenScraper",
                )
            }
            if (screen.confirmLogout) {
                NxDialog(
                    "Log out of ScreenScraper?", "Art fetches use the anonymous quota until you log in again.",
                    onConfirm = { onHint(NxButton.A) }, confirmLabel = "Logout", onCancel = { onHint(NxButton.B) },
                )
            }
            if (screen.confirmClearCache) {
                NxDialog(
                    "Clear unused images?", "Delete cached pictures you aren't using? They download again when you change art.",
                    onConfirm = { onHint(NxButton.A) }, confirmLabel = "Delete", onCancel = { onHint(NxButton.B) }, cancelLabel = "Cancel",
                )
            }
            if (screen.confirmOptimize) {
                val size = screen.rows.firstOrNull { it.kind == ArtworkSettingKind.OPTIMIZE }?.secondary.orEmpty()
                NxDialog(
                    OPTIMIZE_CONFIRM_TITLE, optimizeConfirmText(size),
                    onConfirm = { onHint(NxButton.A) }, confirmLabel = "Optimize", onCancel = { onHint(NxButton.B) }, cancelLabel = "Cancel",
                )
            }
            if (screen.editingKey) {
                NxTextPrompt(
                    "SteamGridDB API key", screen.draftKey, state::artworkDraftKey,
                    onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) },
                )
            }
        }
        is Screen.ArtworkReset -> if (screen.confirm) {
            val row = screen.kind?.let(ResetRow::Kind) ?: ResetRow.All
            // Delete and Cancel; the pad's choice is held in the screen.
            NxChoiceDialog(
                resetConfirmTitle(screen.kind), resetConfirmText(resetSizeText(screen, row).orEmpty(), screen.kind, screen.stillOn),
                RESET_CHOICES, screen.choice,
                onChoose = state::artworkResetChoose, onCancel = { onHint(NxButton.B) },
            )
        }
        is Screen.ArtworkProgress -> if (screen.confirmCancel) {
            NxDialog(
                "Cancel fetch?", "Games already fetched keep their details.",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Stop", onCancel = { onHint(NxButton.B) },
            )
        }
        else -> Unit
    }
}

/**
 * Artwork on Settings' wide stage ([artworkSplitView], [SettingsStage]): its words and status lines on the left (the
 * page as it stands, [AppState.artworkStagePage]). On the Artwork page the words have the focus and the right frame
 * previews the highlighted word's page ([AppState.artworkPreview]; empty for Fetch missing details), undimmed and
 * without hints, a tap opening it on that row ([AppState.artworkPreviewTap]). On a page the right frame is that page
 * and its word drops to the open grey with a "›" ([AppState.artworkWord]; Reset artwork's is Settings); a tap on a
 * word opens it in place ([AppState.artworkWordTap]). The dialogs cover the whole stage.
 */
@Composable
internal fun ArtworkStageScreen(state: AppState, s: Screen, selection: State<ListSelection>) {
    // Keyed on the job too: beside a running fetch the open page stays the same screen, the words' counts move on.
    val job = state.artworkJob?.collectAsState()?.value
    val words = remember(s, job) { state.artworkStagePage(s) }
    val root = s is Screen.Artwork
    // Read where it is drawn (the word block, the preview), so a d-pad move on the root does not recompose the stage.
    // No word lit while the pad is on the key card, so no preview either.
    val current = { if (root) (if (words.tipFocus >= 0) -1 else selection.value.index) else words.rows.indexOfFirst { it.action == state.artworkWord(s) }.coerceAtLeast(0) }
    val truncated by state.settingInfoTruncated.collectAsState()   // Settings' selected row's cut-off line: its X Info hint
    SettingsStage(
        title = ARTWORK_TITLE, words = words.rows.map { it.label }, lines = words.details, current = current, root = root,
        onWordTap = state::artworkWordTap, blockPage = true, onHint = state::onButton,
        preview = {
            val action = words.rows.getOrNull(current())?.action
            state.artworkCountsMoved?.collectAsState()?.value   // read to draw again; the key below holds it
            // Fetch by console's rows count the whole library: again when it changed, not on each step of a running fetch.
            val moved = if (action == ArtworkAction.FETCH_BY_CONSOLE) state.artworkConsolesKey() else job
            val preview = remember(s, action, moved) { action?.let(state::artworkPreview) }
            // No selection, undimmed, no hints: the highlighted word is the one accent word, as Settings' preview.
            preview?.let { ArtworkPageBody(it, -1, onSelect = state::artworkPreviewTap, onOpen = state::artworkPreviewTap, onHint = {}, split = true, focused = false) }
        },
        page = {
            WithIndex(selection) {
                ArtworkPageBody(
                    s, it, state::select, { state.openSelected() }, state::onButton, split = true,
                    onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated, truncated = truncated,
                )
            }
        },
        over = { ArtworkDialogs(s, state, state::onButton) },
        rootHints = if (root) artworkPageHints(words) else SETTINGS_ROOT_HINTS, top = artworkKeyCard(words, state),
    )
}

@Composable
private fun ArtworkProgressBody(
    screen: Screen.ArtworkProgress, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onHint: (NxButton) -> Unit, modifier: Modifier, split: Boolean, focused: Boolean,
) {
    val phase = screen.job.phase
    val hints = if (focused) artworkProgressHints(phase) else emptyList()   // the stage's preview: no hints, no touch buttons
    NxDetailListBody(
        toRow = true,
        title = toolPageTitle(screen, split).orEmpty(),
        details = listOfNotNull(progressHeader(screen.job, screen.starting), artworkSummary(screen.job).takeIf { it.isNotEmpty() && !screen.starting }),
        // An ended job's list only keeps the games to look at; the summary says the rest.
        rows = remember(screen.job) { artworkProgressRows(screen.job).map { NxRow(it.name, secondary = itemStatusText(it.status, it.reason), state = true) } },   // not per d-pad move
        selectedIndex = selectedIndex, hints = hints, onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint,
    )
}

/** Rows whose secondary (today's requests) is their description, not a value. */
private val ART_DESCRIBED_KINDS = setOf(ArtworkSettingKind.SS_LOGOUT)

/**
 * A Settings row as a touch row, as Settings' ([settingsTouchRow]): the On/Off rows (Replace existing art, 2D box art,
 * Wheel, Mix, SteamGridDB's kinds) a switch; ScreenScraper's logout its count as the line; an unset key row
 * its Not set (once set it is a Remove row, no value); Reset artwork `›`. A dimmed row is drawn disabled, its
 * [ArtworkSettingRow.hint] as the line under its name. A group label and a gap as the list's.
 */
internal fun artworkSettingTouchRow(row: ArtworkSettingRow): NxSettingRow {
    if (row.kind == ArtworkSettingKind.SECTION) return NxSettingRow(row.label, section = true)
    if (row.kind == ArtworkSettingKind.GAP) return NxSettingRow("", spacer = true)
    val text = artworkSettingInfo(row)
    val switch = row.kind.toggle && row.enabled
    return NxSettingRow(
        row.label, info = row.hint ?: text.line, detail = text.detail,
        choices = if (switch) ART_ON_OFF else emptyList(), index = if (switch) (if (row.secondary == "On") 1 else 0) else -1,
        value = if (!switch && row.kind !in ART_DESCRIBED_KINDS) row.secondary else null,
        opens = row.kind == ArtworkSettingKind.RESET, enabled = row.enabled,
    )
}

private val ART_ON_OFF = listOf("Off", "On")

/**
 * [row]'s description, from the user guide's Artwork page: a line for a status (today's requests, the allowance left),
 * its fuller text behind the info icon; the rest compact ([quiet]), why a row is dimmed in its fuller text.
 */
internal fun artworkSettingInfo(row: ArtworkSettingRow): SettingText = when (row.kind) {
    ArtworkSettingKind.REPLACE -> quiet(
        "Fetch art again for games that already have it",
        "Fetch art again for games that already have it. Fetch missing details then reads Fetch all details.",
    )
    ArtworkSettingKind.BOX2D -> quiet("Also fetch the flat 2D cover, beside the 3D box")
    ArtworkSettingKind.WHEEL -> quiet("Also fetch the game's logo")
    ArtworkSettingKind.MIX -> quiet(
        "Fetch the handheld's mix picture",
        "Fetch ScreenScraper's mix picture. When it has none, the app makes one from the screenshot, box and wheel.",
    )
    ArtworkSettingKind.SQUARE -> quiet("Also fetch SteamGridDB's square art, for square tiles")
    ArtworkSettingKind.LANDSCAPE -> quiet(
        "Also fetch SteamGridDB's landscape art",
        "Also fetch SteamGridDB's landscape art. It stands in for a missing screenshot.",
    )
    ArtworkSettingKind.PORTRAIT -> quiet("Also fetch SteamGridDB's portrait art")
    ArtworkSettingKind.HERO -> quiet(
        "Also fetch SteamGridDB's hero art",
        "Also fetch SteamGridDB's hero art, the wide banner shown behind a game list.",
    )
    ArtworkSettingKind.FETCH_INFO -> quiet(
        "Download a game's missing artwork and look up its synopsis, genre, release year and publisher on ScreenScraper when it's highlighted on the top screen.",
    )
    ArtworkSettingKind.SS_LOGIN -> quiet(
        "Log in for your own daily allowance",
        "ScreenScraper works without an account, on a shared allowance. A free ScreenScraper account gives you your own " +
            "daily allowance, which goes much further. Login is dimmed while art is downloading.",
    )
    ArtworkSettingKind.SS_LOGOUT -> SettingText(
        row.secondary.orEmpty(),
        "Your requests used today. Logout asks first: fetches then use the anonymous allowance again. Logout is dimmed " +
            "while art is downloading.",
    )
    ArtworkSettingKind.SGDB_KEY -> quiet(
        "Only used with your own free key",
        "SteamGridDB is only used with your own free key from steamgriddb.com. A key is checked before it is saved: if " +
            "SteamGridDB turns it down, it is not saved.",
    )
    ArtworkSettingKind.SS_SIGNUP -> quiet("Opens screenscraper.fr in the browser")
    ArtworkSettingKind.SGDB_GET -> quiet("Opens steamgriddb.com in the browser")
    ArtworkSettingKind.CLEAR_CACHE -> quiet(
        "Delete pictures kept for Change art",
        "Delete the pictures kept for Change art that you aren't using. They download again when you change art.",
    )
    ArtworkSettingKind.OPTIMIZE -> quiet(
        "Shrink art to save space",
        "Resize art and save it as WebP. Press A again while " +
            "it runs to stop after the current image. Dimmed while art is downloading.",
    )
    ArtworkSettingKind.RESET -> quiet(
        "Delete art the app fetched",
        "Delete art the app fetched, one kind or all of it, for every console. Art you added yourself is kept.",
    )
    ArtworkSettingKind.SGDB_REMOVE, ArtworkSettingKind.SECTION, ArtworkSettingKind.GAP -> SettingText("")
}

/**
 * Artwork Settings' hints for the highlighted row, as Settings' ([settingsHints]): an On/Off row A Toggle
 * ([valueHints]); a dimmed row Back only; the rest A Select, or the row's own word ([ArtworkSettingRow.action]: Stop
 * while Optimize images runs). X Info while its description is cut off or says more ([info]).
 */
internal fun artworkSettingsHints(row: ArtworkSettingRow?, touch: NxSettingRow?, info: Boolean): List<Hint> {
    val back = Hint(NxButton.B, "Back")
    val x = if (info) listOf(Hint(NxButton.X, "Info")) else emptyList()
    return when {
        row == null || !row.selectable -> listOf(back)
        !row.enabled -> listOf(back) + x
        touch?.control == NxSettingControl.SWITCH -> listOf(back) + touch.valueHints + x
        else -> listOf(back, Hint(NxButton.A, row.action ?: "Select")) + x
    }
}

/**
 * The fetch progress page's hints: Y Pause / Resume and X Cancel while it runs, A Done once it has ended (it clears the
 * job), B Back. On touch Pause, Cancel and Done are buttons under the details, above the list.
 */
internal fun artworkProgressHints(phase: JobPhase): List<Hint> = buildList {
    when (phase) {
        JobPhase.RUNNING -> add(Hint(NxButton.Y, "Pause", HintTouch.Button(primary = true)))
        JobPhase.PAUSED -> add(Hint(NxButton.Y, "Resume", HintTouch.Button(primary = true)))
        JobPhase.DONE, JobPhase.CANCELLED -> add(Hint(NxButton.A, "Done", HintTouch.Button(primary = true)))
        JobPhase.IDLE -> Unit
    }
    if (phase == JobPhase.RUNNING || phase == JobPhase.PAUSED) add(Hint(NxButton.X, "Cancel", HintTouch.Button(primary = false)))
    add(Hint(NxButton.B, "Back"))
}
