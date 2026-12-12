package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import com.nxredux.mobile.ui.nx.LocalInSkin
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.LocalPadBelow
import com.nxredux.mobile.ui.nx.NxListFooter
import com.nxredux.mobile.ui.nx.NxOptionsSidePad
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nxredux.mobile.ui.nx.nxHighlight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NxListPitch
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.nxTextScale
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.ui.nx.NxHintBar
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.nxredux.mobile.ui.nx.NxSettingRow
import org.jetbrains.compose.resources.DrawableResource
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NX_EDIT_HINTS
import com.nxredux.mobile.ui.nx.padAHint
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.nxPadRings
import com.nxredux.mobile.ui.nx.nxPadRing
import com.nxredux.mobile.ui.nx.NxPadRingRoom
import com.nxredux.mobile.ui.nx.NxSettingEvent
import com.nxredux.mobile.ui.nx.NxSettingsList
import com.nxredux.mobile.ui.nx.NxSignInPrompt
import com.nxredux.mobile.ui.nx.NxTextPrompt

/**
 * An onboarding step ([Screen.Onboarding]) as Settings' rows block: the step count its crumb, its headline and lines, its
 * touch rows ([Screen.Onboarding.touchRows], their controls' taps to [onSetting]), from the bottom. A or a tap on the
 * selected row chooses it ([onRow]); B goes back, except on the steps that have nothing before them. With
 * [Screen.Onboarding.prompt] the RetroAchievements sign-in prompt is over it ([onDraftUser], [onDraftPassword]).
 */
@Composable
fun OnboardingScreen(
    screen: Screen.Onboarding, selected: Int, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
    onDraftUser: (String) -> Unit, onDraftPassword: (String) -> Unit, modifier: Modifier = Modifier,
    onSetting: (NxSettingEvent) -> Unit = {},
    onDraftKey: (String) -> Unit = {},
    editing: Int = -1,   // the row the pad is changing ([AppState.rowEdit], [rowEditIndex]); -1 none
) {
    // A value row says what A does to it (Toggle, Choose, Change); the last page: START finishes too, as Press Start does.
    val hints = if (editing >= 0) NX_EDIT_HINTS else listOfNotNull(
        if (screen.canGoBack) Hint(NxButton.B, "Back") else null,
        screen.touchRows?.getOrNull(selected)?.padAHint ?: Hint(NxButton.A, "Choose"),
        if (screen.step == OnboardingStep.DONE) Hint(NxButton.START, "Start") else null,
    )
    if (screen.step == OnboardingStep.WELCOME) {
        OnboardingWelcomePage(screen, onRow, modifier)
        return
    }
    screen.touchRows?.mapIndexed { i, r -> if (i == editing) r.copy(editing = true) else r }?.let { rows ->
        val picture = screen.shot?.let(::onboardingPicture)
        SetupBlockPage(
            screen.title, screen.details.firstOrNull().orEmpty(), screen.details.drop(1), rows, setupButtons(rows, button = true),
            selected, hints, onSelect, onRow, onHint, modifier, onSetting, picture?.first, pictureAspect = picture?.second ?: LAYOUT_PICTURE_AR,
        )
    }
    if (screen.artSignIn) NxSignInPrompt(
        screen.draftUser, screen.draftPassword, onDraftUser, onDraftPassword,
        onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) }, caption = "Sign in to ScreenScraper",
    )
    if (screen.artKey) {
        NxTextPrompt("SteamGridDB API key", screen.draftKey, onDraftKey, onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) })
    }
    if (screen.prompt) NxSignInPrompt(
        screen.draftUser, screen.draftPassword, onDraftUser, onDraftPassword,
        onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) }, note = RA_PASSWORD_NOTE,
    )
}

/**
 * A setup page (onboarding's steps, first setup's folder steps): the step group (the [counter], [headline], [lines] and
 * touch [rows], [picture] (a layout's) under the rows) and the last [buttons] rows (Continue, Skip, Pick folder; two for
 * a real choice: Add folder / Skip) as words pinned to the bottom ([SetupButtons]), in the same place on every step. The
 * rows keep the touch rows' selected plate; the buttons are a modal footer's ([SetupButtons]). Either way
 * up the group's top sits on a fixed line ([SETUP_LINE] of the body) and grows down, so the counter, title and rows are
 * level from step to step; a group that would come within [SETUP_BUTTON_GAP] of the button moves up instead, and past
 * the top its rows scroll under the rows block's fades.
 * [lineBreaks]: each line on its own (a list). [onMore]: an info icon after the first line, a tap on it this (the
 * page's fuller text, in the app's message dialog). [pinButtons]: the buttons stay at the bottom over the menu pad too.
 */
@Composable
internal fun SetupBlockPage(
    counter: String, headline: String, lines: List<String>, rows: List<NxSettingRow>, buttons: Int,
    selected: Int, hints: List<Hint>, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
    modifier: Modifier = Modifier, onSetting: (NxSettingEvent) -> Unit = {}, picture: DrawableResource? = null, lineBreaks: Boolean = false,
    onMore: (() -> Unit)? = null, pinButtons: Boolean = false, pictureAspect: Float = LAYOUT_PICTURE_AR,
) {
    val shown = buttons.coerceIn(0, rows.size)
    val list = rows.dropLast(shown)
    val density = LocalDensity.current
    // The words' line box and the room a 48 dp tap target leaves round it, above and below.
    val word = NxTextSizes.listLabel(NxListPitch) * nxTextScale()
    val extra = ((SETUP_BUTTON_TAP - with(density) { (word * SETUP_WORD_LINE).toDp() }) / 2).coerceAtLeast(0.dp)
    // The group to the button's pill (its word's line box and 4 dp each side), as seen: what the list (~6 dp under its last
    // row) or the lines (~8 dp) leave and the tap target's room above the pill come off SETUP_BUTTON_GAP; past nothing,
    // the group overlaps the target's empty top.
    val gap = SETUP_BUTTON_GAP - (if (list.isEmpty() && picture == null) 8.dp else 6.dp) - extra * 2 + 4.dp
    val listSelected = selected.takeIf { it < list.size } ?: -1
    // The menu pad under the page (setup's pad step) leaves a short body: the buttons go under the rows, scrolling with
    // them (the list keeps a selected one in view), so the head and the rows keep their room.
    val scrollActions = !pinButtons && LocalPadBelow.current && shown > 0 && list.isNotEmpty()
    // Bled out past the list's start by its side pad and the pad ring's room twice (the pill sits a ring's room left of its
    // box, the ring round it another), so the list, which clips its footer to its own width, keeps the whole pill.
    val plateStart = settingsPlateStart()
    // On a narrow page edge (a pad skin's glass) the pill and its pad ring would reach past the page and be cut: the
    // words step in by what is missing, as the pinned buttons below do.
    val ringStep = (NxPadRingRoom * 2 - plateStart).coerceAtLeast(0.dp)
    val actionsFooter = NxListFooter(bleedStart = NxOptionsSidePad + NxPadRingRoom * 2, height = { SETUP_SCROLLED_BUTTON_GAP + SETUP_BUTTON_TAP }) {
        // The word on the rows' text edge: the list's side pad back out ([nxListInset] is it plus the rows' own inset).
        Box(Modifier.padding(top = SETUP_SCROLLED_BUTTON_GAP, start = NxPadRingRoom * 2 + ringStep)) {
            SetupButtons(rows.takeLast(shown).map { it.label }, list.size, selected, word, onSelect, onRow)
        }
    }
    val gutter = settingsPlateEnd()   // the right side's plate edge
    // The rows block's list (its fades, its row pitch) and the hints on the rows' text edge, as Settings' ([settingsSectionStart]).
    CompositionLocalProvider(LocalSettingsBlock provides SettingsBlockMode(crumb = counter), LocalNxHintBarStart provides settingsSectionStart()) {
        Column(modifier.fillMaxSize()) {
            // Sideways a picture takes a column of its own at the right, fitted to its height; upright it scrolls under the rows.
            val side = picture != null && !LocalPortrait.current
            Row(Modifier.weight(1f).fillMaxWidth()) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    // The line, from the body's top; the group's room starts [SETTINGS_ROWS_TOP] down it.
                    val line = maxHeight * SETUP_LINE - SETTINGS_ROWS_TOP
                    // At most the Settings rows block's width ([SETTINGS_FRAME_MAX]), from the start gutter: the lines wrap in it and a
                    // row's control stays near its label; the button on the rows' left edge under it.
                    Column(
                        Modifier.fillMaxHeight().padding(start = plateStart, end = gutter, top = SETTINGS_ROWS_TOP, bottom = setupBlockBottom())
                            .widthIn(max = SETTINGS_FRAME_MAX).fillMaxWidth(),
                    ) {
                        SetupGroupRoom(line, if (shown > 0) (-gap).coerceAtLeast(0.dp) else 0.dp, Modifier.weight(1f).fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                SetupHeader(counter, headline)
                                // The gaps as seen (glyph to glyph, or plate): the line boxes add ~16 dp under the title (the
                                // lines drawn 4 dp up into it) and ~4 dp under the lines, so their spacers are that much less.
                                if (lines.isNotEmpty()) Box(Modifier.offset(y = -4.dp)) { SettingsDetailLines(lines, separator = if (lineBreaks) "\n" else " ", onMore = onMore) }
                                if (list.isNotEmpty() || picture != null) {
                                    Spacer(Modifier.height(if (lines.isNotEmpty()) SETUP_ROWS_GAP - 16.dp else SETUP_ROWS_GAP - 12.dp))
                                    Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                                        NxSettingsList(
                                            list, if (scrollActions) selected.coerceAtMost(list.size) else listSelected, onSelect, onRow, onSetting,
                                            footer = if (scrollActions) actionsFooter else picture?.takeIf { !side }?.let { layoutPictureFooter(it, pictureAspect) },
                                        )
                                    }
                                }
                            }
                        }
                        if (shown > 0 && !scrollActions) {
                            Spacer(Modifier.height(gap.coerceAtLeast(0.dp)))
                            // The word's line box on the block's bottom ([SETUP_BLOCK_BOTTOM] up),
                            // its tap target's room below it hanging into that inset.
                            // The words on the rows' text edge ([nxListInset] in): their pill boxes start at the block's edge, an inset before them.
                            // On a narrow page edge (the Fold's panel between the pad's clusters) the pill and its pad ring would
                            // reach past the page and be cut: the words step in by what is missing.
                            Box(Modifier.offset(y = extra).padding(start = ringStep)) {
                                SetupButtons(rows.takeLast(shown).map { it.label }, list.size, selected, word, onSelect, onRow)
                            }
                        }
                    }
                }
                if (side) BoxWithConstraints(
                    Modifier.weight(1f).fillMaxHeight().padding(top = SETTINGS_ROWS_TOP, bottom = setupBlockBottom(), end = gutter),
                    contentAlignment = Alignment.Center,
                ) { FramedPictureFit(picture, pictureAspect, maxWidth, maxHeight) }
            }
            NxHintBar(hints, onHint = onHint)
        }
    }
}

/**
 * A setup page's buttons, in a modal footer's language ([NxModalAction]): the first is the page's main action on the
 * accent pill ([nxHighlight], its on-pill text) whether or not the pad is on it (a lone Skip too: the page's only
 * action), the others outlined. The pad's place ([first] + its place is
 * [selected]) is the modal's white ring round the button ([nxPadRing], shown only where there is a pad). Each word
 * stays on its text edge, the pill reaching [nxListInset] past it either side (the ring's room hangs outside it), so the
 * words keep their places and spacing; a tap target [SETUP_BUTTON_TAP] tall. A tap selects and opens it.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun SetupButtons(
    labels: List<String>, first: Int, selected: Int, size: TextUnit, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
) {
    val colors = LocalNxColors.current
    val inset = nxListInset()
    val pill = nxHighlight()
    val rings = nxPadRings()
    // A button that does not fit beside the one before it goes to the next line, rather than its word being cut.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SETUP_BUTTON_SPACE - inset * 2),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { i, text ->
            val index = first + i
            val main = i == 0
            // The main button gives way when the row runs out (a long folder name in the picker's Use …): it ends in "…",
            // the others keep their whole words.
            Box(
                (if (main) Modifier.weight(1f, fill = false) else Modifier)
                    .heightIn(min = SETUP_BUTTON_TAP).clickable { onSelect(index); onOpen(index) },
                contentAlignment = Alignment.CenterStart,
            ) {
                val ink = if (main) colors.onAccent else colors.listText
                val shape = RoundedCornerShape(50)
                val ground = if (main) Modifier.background(pill, shape) else Modifier.border(1.dp, colors.inkRing, shape)
                // The ring's room outside the pill, so the pill (and the word) keep the place they have without it.
                Row(
                    Modifier.offset(x = -NxPadRingRoom).nxPadRing(rings && index == selected).then(ground)
                        .padding(horizontal = inset, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text, color = ink,
                        fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * SETUP_WORD_LINE, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Above buttons scrolled under the rows: with the tap target's own room round the pill and the list's under its last row, ~24 dp as seen. */
private val SETUP_SCROLLED_BUTTON_GAP = 4.dp
/** A setup button's tap target's height. */
private val SETUP_BUTTON_TAP = 48.dp
/** Between two setup buttons' words. */
private val SETUP_BUTTON_SPACE = 32.dp
/** A setup button word's line box as a share of its size. */
private const val SETUP_WORD_LINE = 1.25f

/**
 * The step group's room above the button: the group (its one child) placed with its top on [line] (from the room's top),
 * or as low as it fits when it is taller than the room below the line, [overlap] past the room's bottom allowed (the
 * button's tap target's empty top). The child gets the whole room as its most, so a taller group scrolls its rows.
 */
@Composable
private fun SetupGroupRoom(line: Dp, overlap: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, c ->
        val over = overlap.roundToPx()
        val group = measurables.first().measure(c.copy(minHeight = 0, maxHeight = c.maxHeight + over))
        val lowest = (c.maxHeight + over - group.height).coerceAtLeast(0)
        val y = minOf(line.roundToPx().coerceAtLeast(0), lowest)
        layout(c.maxWidth, c.maxHeight) { group.place(0, y) }
    }
}

/** Where a setup page's step group starts, either way up: this share of the body down. */
private const val SETUP_LINE = 0.5f
/** The least room between the step group and the button under it, as seen. */
private val SETUP_BUTTON_GAP = 24.dp
/** A setup page's lines (or title) down to its first row. */
private val SETUP_ROWS_GAP = 24.dp

/**
 * How many of [rows]' last are a setup page's buttons: none without [button]; the two last when they are plain actions
 * and the page is just them, or they follow rows with a value (a real choice: Add folder / Skip, Yes / Not now; the
 * artwork step's Fetch now / Skip under its accounts); else the last alone (Continue, Skip, Pick folder).
 */
internal fun setupButtons(rows: List<NxSettingRow>, button: Boolean): Int {
    if (!button || rows.isEmpty()) return 0
    val plain = rows.takeLastWhile { it.choices.isEmpty() && it.value == null && it.enabled }.size   // an action: no value, not a dimmed line
    return if (plain == 2 && (rows.size == 2 || rows[rows.size - 3].value != null)) 2 else 1
}

/**
 * Setup's blocks' bottom inset inside the screen slot. App already pads the shell by the system bars (the gesture bar
 * included) and HandheldShell puts the slot above the on-screen pad, so this is all that is added here.
 */
private val SETUP_BLOCK_BOTTOM = 32.dp

/**
 * The blocks' bottom inset here ([SETUP_BLOCK_BOTTOM]): half of it inside a pad skin's frame, as the side inset
 * ([com.nxredux.mobile.ui.nx.PAGE_INSET_FRAMED]), the frame and its bezel being a margin already.
 */
@Composable
internal fun setupBlockBottom(): Dp = if (LocalInSkin.current) SETUP_BLOCK_BOTTOM / 2 else SETUP_BLOCK_BOTTOM
