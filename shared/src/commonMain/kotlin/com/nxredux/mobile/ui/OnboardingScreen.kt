package com.nxredux.mobile.ui

import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.Flow
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.LocalNxHintBarAlignEnd
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import com.nxredux.mobile.ui.nx.LocalPortrait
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
    pictureScroll: Flow<Int>? = null, onPictureView: (PictureView) -> Unit = {},   // a layout page's pad steps through its picture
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
            pictureScroll = pictureScroll, onPictureView = onPictureView,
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
 * a real choice: Add folder / Skip) as words in the bottom row ([SetupBottomRow]), at its start where the hints leave it
 * empty, so they stay put on every step and apart from the rows, which scroll. The group's top sits on a fixed line
 * ([SETUP_LINE] of the body) and grows down, so the counter, title and rows are level from step to step; a group too
 * tall moves up instead, and past the top its rows scroll under the rows block's fades.
 * [lineBreaks]: each line on its own (a list). [onMore]: an info icon after the first line, a tap on it this (the
 * page's fuller text, in the app's message dialog).
 */
@Composable
internal fun SetupBlockPage(
    counter: String, headline: String, lines: List<String>, rows: List<NxSettingRow>, buttons: Int,
    selected: Int, hints: List<Hint>, onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit,
    modifier: Modifier = Modifier, onSetting: (NxSettingEvent) -> Unit = {}, picture: DrawableResource? = null, lineBreaks: Boolean = false,
    onMore: (() -> Unit)? = null, pictureAspect: Float = LAYOUT_PICTURE_AR,
    pictureScroll: Flow<Int>? = null, onPictureView: (PictureView) -> Unit = {},
) {
    val shown = buttons.coerceIn(0, rows.size)
    val list = rows.dropLast(shown)
    val word = NxTextSizes.listLabel(NxListPitch) * nxTextScale()
    val listSelected = selected.takeIf { it < list.size } ?: -1
    val plateStart = settingsPlateStart()
    // On a narrow page edge (a pad skin's glass) the pill and its pad ring would reach past the page and be cut: the
    // words step in by what is missing.
    val ringStep = (NxPadRingRoom * 2 - plateStart).coerceAtLeast(0.dp)
    val gutter = settingsPlateEnd()   // the right side's plate edge
    // The rows block's list (its fades, its row pitch) and the hints on the rows' text edge, as Settings' ([settingsSectionStart]).
    CompositionLocalProvider(LocalSettingsBlock provides SettingsBlockMode(crumb = counter), LocalNxHintBarStart provides settingsSectionStart()) {
        BoxWithConstraints(modifier.fillMaxSize()) { val pageWidth = maxWidth; Column(Modifier.fillMaxSize()) {
            // Sideways on a page wide enough for two columns a picture takes one of its own at the right, fitted to its
            // height; otherwise (upright, a skin's small glass, a small screen) it scrolls under the rows, which keep
            // the width their segments need.
            val side = picture != null && !LocalPortrait.current && pageWidth >= SETUP_SIDE_PICTURE_MIN_WIDTH
            Row(Modifier.weight(1f).fillMaxWidth()) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                    // The line, from the body's top; the group's room starts [SETTINGS_ROWS_TOP] down it.
                    val line = maxHeight * SETUP_LINE - SETTINGS_ROWS_TOP
                    // At most the Settings rows block's width ([SETTINGS_FRAME_MAX]), from the start gutter: the lines wrap in it and a
                    // row's control stays near its label.
                    Column(
                        Modifier.fillMaxHeight().padding(start = plateStart, end = gutter, top = SETTINGS_ROWS_TOP, bottom = SETUP_BLOCK_GAP)
                            .widthIn(max = SETTINGS_FRAME_MAX).fillMaxWidth(),
                    ) {
                        SetupGroupRoom(line, Modifier.weight(1f).fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                SetupHeader(counter, headline)
                                // The gaps as seen (glyph to glyph, or plate): the line boxes add ~16 dp under the title (the
                                // lines drawn 4 dp up into it) and ~4 dp under the lines, so their spacers are that much less.
                                if (lines.isNotEmpty()) Box(Modifier.offset(y = -4.dp)) { SettingsDetailLines(lines, separator = if (lineBreaks) "\n" else " ", onMore = onMore) }
                                if (list.isNotEmpty() || picture != null) {
                                    Spacer(Modifier.height(if (lines.isNotEmpty()) SETUP_ROWS_GAP - 16.dp else SETUP_ROWS_GAP - 12.dp))
                                    Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                                        // One per page ([counter] is the step's): setup swaps its steps in place, so a page
                                        // never opens scrolled where the one before it was.
                                        val listState = remember(counter) { LazyListState() }
                                        // The pad's steps through the picture under the rows: a third of the room a step. Each
                                        // its own job: a scroll the list starts (keeping a newly selected row in view) cancels
                                        // a step under way, and that must not end the collecting.
                                        LaunchedEffect(listState, pictureScroll) {
                                            pictureScroll?.collect { dir -> launch { listState.animateScrollBy(dir * listState.layoutInfo.viewportSize.height / 3f) } }
                                        }
                                        LaunchedEffect(listState, list.size) {
                                            snapshotFlow {
                                                val last = list.lastIndex
                                                val first = listState.firstVisibleItemIndex
                                                PictureView(more = listState.canScrollForward, past = first > last || first == last && listState.firstVisibleItemScrollOffset > 0)
                                            }.collect(onPictureView)
                                        }
                                        NxSettingsList(
                                            list, listSelected, onSelect, onRow, onSetting,
                                            footer = picture?.takeIf { !side }?.let { layoutPictureFooter(it, pictureAspect) }, listState = listState,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (side) BoxWithConstraints(
                    Modifier.weight(1f).fillMaxHeight().padding(top = SETTINGS_ROWS_TOP, bottom = SETUP_BLOCK_GAP, end = gutter),
                    contentAlignment = Alignment.BottomCenter,   // down to the bottom row, level with the buttons
                ) { FramedPictureFit(picture, pictureAspect, maxWidth, maxHeight) }
            }
            SetupBottomRow(rows.takeLast(shown).map { it.label }, list.size, selected, word, onSelect, onRow, hints, onHint, start = plateStart + ringStep)
        } }
    }
}

/** How a setup page's list shows the picture under its rows: [more] of it below, [past] its last row scrolled out of view. */
data class PictureView(val more: Boolean = false, val past: Boolean = false)

/**
 * A setup page's bottom row: its buttons ([labels], rows [first] on; [SetupButtons]) at its start, [start] in, and the
 * [hints] at its end in what they leave, from its start without buttons (one that no longer fits is left out, as the bar
 * does, the page's end margin kept); touch only, the buttons alone. Inside the screen's frame ([ScreenEdges], drawn over every page), so a button
 * and its pad ring never run under it. The folder picker's actions sit in it too.
 */
@Composable
internal fun SetupBottomRow(
    labels: List<String>, first: Int, selected: Int, size: TextUnit, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    hints: List<Hint>, onHint: (NxButton) -> Unit, start: Dp,
) {
    val end = LocalNxHintBarEnd.current ?: LocalNxHintBarStart.current ?: nxPageInset().end
    Row(
        Modifier.fillMaxWidth().heightIn(min = SETUP_BUTTON_TAP).padding(bottom = setupBottom()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (labels.isNotEmpty()) Box(Modifier.padding(start = start)) { SetupButtons(labels, first, selected, size, onSelect, onOpen) }
        // The buttons hold the row's start, so beside them the hints keep its end.
        CompositionLocalProvider(
            LocalNxHintBarStart provides if (labels.isNotEmpty()) SETUP_BAR_GAP else LocalNxHintBarStart.current, LocalNxHintBarEnd provides end,
            LocalNxHintBarAlignEnd provides labels.isNotEmpty(),
        ) { NxHintBar(hints, Modifier.weight(1f), onHint = onHint) }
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

/** A setup button's tap target's height. */
private val SETUP_BUTTON_TAP = 48.dp
/** Between two setup buttons' words. */
private val SETUP_BUTTON_SPACE = 32.dp
/** A setup button word's line box as a share of its size. */
private const val SETUP_WORD_LINE = 1.25f

/**
 * The step group's room above the bottom row: the group (its one child) placed with its top on [line] (from the room's
 * top), or as low as it fits when it is taller than the room below the line. The child gets the whole room as its most,
 * so a taller group scrolls its rows.
 */
@Composable
private fun SetupGroupRoom(line: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, c ->
        val group = measurables.first().measure(c.copy(minHeight = 0))
        val lowest = (c.maxHeight - group.height).coerceAtLeast(0)
        val y = minOf(line.roundToPx().coerceAtLeast(0), lowest)
        layout(c.maxWidth, c.maxHeight) { group.place(0, y) }
    }
}

/** Where a setup page's step group starts, either way up: this share of the body down. */
private const val SETUP_LINE = 0.5f
/** A setup page's lines (or title) down to its first row. */
private val SETUP_ROWS_GAP = 16.dp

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

/** The narrowest setup page that puts a layout picture in a column of its own: each half keeps a row's segments whole. */
private val SETUP_SIDE_PICTURE_MIN_WIDTH = 600.dp

/** Between the step group (or a side picture) and the bottom row. */
private val SETUP_BLOCK_GAP = 4.dp

/** A setup page's bottom row off the screen's bottom edge: the screen's frame ([screenFrame]) and a little more. */
@Composable
private fun setupBottom(): Dp = screenFrame() + 4.dp

/** Between the buttons and the first hint the bottom row has room for. */
private val SETUP_BAR_GAP = 16.dp
