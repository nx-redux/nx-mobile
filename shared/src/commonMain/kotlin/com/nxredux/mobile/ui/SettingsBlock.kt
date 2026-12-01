package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.PageInset
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalNxHintBarHidden
import com.nxredux.mobile.ui.nx.hintBarDrawn
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.rememberNxRowSnapFling
import com.nxredux.mobile.ui.nx.LocalNxFontWeights
import com.nxredux.mobile.ui.nx.nxListLabel
import com.nxredux.mobile.ui.nx.nxOptionsLabelSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.alpha
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.NX_DISABLED_ALPHA
import com.nxredux.mobile.ui.nx.NxKeepSelectedInView
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.openedLabel
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.nxKeepRoom
import com.nxredux.mobile.ui.nx.nxTap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nx_logo
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.pinned
import org.jetbrains.compose.resources.painterResource
import com.nxredux.mobile.ui.nx.nxDescSize
import com.nxredux.mobile.ui.nx.splitWindow

/** The window classes the Settings block's geometry follows. */
enum class SettingsSizeClass { PHONE_UPRIGHT, PHONE_LANDSCAPE, TABLET }

/** A tablet-class window (its short side at least 600 dp, either way up); else a phone, upright when taller than wide. */
fun settingsSizeClass(widthDp: Float, heightDp: Float): SettingsSizeClass = when {
    minOf(widthDp, heightDp) >= 600f -> SettingsSizeClass.TABLET
    heightDp > widthDp -> SettingsSizeClass.PHONE_UPRIGHT
    else -> SettingsSizeClass.PHONE_LANDSCAPE
}

/**
 * The Settings blocks' edges on the start and end sides: the focus plates' (a highlight's edge, [PageInset.pillStart] /
 * [PageInset.pillEnd]), [nxListInset] outside the page inset the words sit on. Never a word's or a row label's x.
 */
@Composable
internal fun settingsPlateStart(): Dp = nxPageInset().pillStart

@Composable
internal fun settingsPlateEnd(): Dp = nxPageInset().pillEnd

/** A section word's size on every screen, upright or not (before Appearance → Text size). */
val SETTINGS_SECTION_SIZE: TextUnit = 26.sp

/** The small NX mark's size (the top screen's, [com.nxredux.mobile.ui.nx.TopMark]), and the Settings root's status lines' inset from the top. */
val SETTINGS_MARK = 48.dp
val SETTINGS_MARK_TOP = 16.dp

/** The wide rows pane's most width ([settingsFrameWidth]). */
val SETTINGS_FRAME_MAX = 560.dp

/** The least gap between the section block's right edge and the wide rows pane. */
val SETTINGS_FRAME_GAP = 24.dp

/** The wide rows pane's least width: past this the pane keeps it, reaching into the gap rather than vanishing. */
val SETTINGS_FRAME_MIN = 280.dp

/**
 * The wide rows pane's width: [SETTINGS_FRAME_MAX], or less when the room between the section block's right edge
 * ([sectionRight], from the stage's left) plus [SETTINGS_FRAME_GAP] and the right [gutter] is narrower, never under
 * [SETTINGS_FRAME_MIN] (nor the stage inside the gutter). Never sized by the page, so its left edge is the same on every page.
 */
fun settingsFrameWidth(stageWidth: Dp, sectionRight: Dp, gutter: Dp): Dp =
    minOf(SETTINGS_FRAME_MAX, stageWidth - gutter - sectionRight - SETTINGS_FRAME_GAP)
        .coerceAtLeast(minOf(SETTINGS_FRAME_MIN, stageWidth - gutter)).coerceAtLeast(0.dp)

/**
 * A Layouts group's picture width on a phone, the whole room it has: upright ([SettingsSizeClass.PHONE_UPRIGHT]) the
 * window inside the [gutter] on both sides; on its side (the wide stage) from the section block's right edge
 * ([sectionRight]) plus [SETTINGS_FRAME_GAP] to the right gutter, wider than the rows pane. A tablet-class window: null
 * (the rows' width). Never below zero.
 */
fun settingsLayoutPictureWidth(sizeClass: SettingsSizeClass, windowWidth: Dp, sectionRight: Dp, gutter: Dp): Dp? = when (sizeClass) {
    SettingsSizeClass.PHONE_UPRIGHT -> (windowWidth - gutter * 2).coerceAtLeast(0.dp)
    SettingsSizeClass.PHONE_LANDSCAPE -> (windowWidth - gutter - sectionRight - SETTINGS_FRAME_GAP).coerceAtLeast(0.dp)
    SettingsSizeClass.TABLET -> null
}

/** The wide rows pane's left edge from the stage's left: its right edge at the [gutter] ([settingsFrameWidth]). */
fun settingsFrameLeft(stageWidth: Dp, sectionRight: Dp, gutter: Dp): Dp =
    stageWidth - gutter - settingsFrameWidth(stageWidth, sectionRight, gutter)

/**
 * A page's content's bottom inset with no hint bar row under it: its end (a word block's last word, a list's last row)
 * rests on the line the main menu's tab words and a hint bar's words sit on (the middle of a
 * [com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT] row), so no band of nothing is left under it.
 */
internal val SETTINGS_CONTENT_BOTTOM = 16.dp

/**
 * Whether a page draws a hint bar's row at its foot: asked for ([hintBar]) and drawn under [footer] and [hidden]
 * ([hintBarDrawn], the bar's own test); an empty bar keeps its row too (a pane whose hints the other pane shows).
 */
internal fun settingsBarRow(hintBar: Boolean, footer: FooterMode, hidden: Boolean): Boolean =
    hintBar && hintBarDrawn(footer, hidden, always = false)

/**
 * A page's content's bottom inset: none above a bar's row ([barRow]), whose own room is the gap, so the content ends
 * right on it; else [SETTINGS_CONTENT_BOTTOM]. Inside a pad skin the same.
 */
internal fun settingsContentBottom(barRow: Boolean): Dp = if (barRow) 0.dp else SETTINGS_CONTENT_BOTTOM

/** [settingsContentBottom] for content above the page's own hint bar ([settingsBarRow]). */
@Composable
internal fun pageContentBottom(): Dp =
    settingsContentBottom(settingsBarRow(hintBar = true, LocalFooterMode.current, LocalNxHintBarHidden.current))


/** The label line ("Settings") above the first section: [NxTextSizes.menuInfo], this far above it. */
private val SETTINGS_LABEL_GAP = 6.dp

/** A section's line box as a share of its size. */
private const val SETTINGS_SECTION_LINE = 1.2f

/**
 * Where the section words start: the page inset ([nxPageInset]), so they line up with the row labels of a Settings page
 * (whose plates reach [nxListInset] outside it) and with every other screen's words.
 */
@Composable
internal fun settingsSectionStart(): Dp = nxPageInset().start

/** The size class of the screen's area ([splitWindow]: a skin's glass, else the window). */
@Composable
internal fun settingsSizeClass(): SettingsSizeClass = splitWindow().let { settingsSizeClass(it.width.value, it.height.value) }

/**
 * The Settings section block: [SettingsWordBlock] titled "Settings" ([SETTINGS_TITLE]) over the [sections]' labels.
 * A tap on a section calls [onTap] with its index.
 */
@Composable
fun SettingsSectionBlock(
    sections: List<SettingsSection>, current: Int, rowsFocused: Boolean,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier,
    markAll: Boolean = false,   // every word with its open mark: the size probe ([WithSettingsWordBlockWidth]), so the block is as wide open
) = SettingsWordBlock(SETTINGS_TITLE, sections.map { it.label }, current, rowsFocused, onTap, modifier, markAll = markAll)

/**
 * A block of large words, as the Settings root's: [title] in hint at 13 sp, 6 dp above the [words]; the words at
 * [SETTINGS_SECTION_SIZE], one per 1.2 line, the [current] one in the accent (while [rowsFocused], the
 * [inkOpen][com.nxredux.mobile.ui.nx.NxColors.inkOpen] ink and a "›" after it, [openedLabel]) and the rest inkDim. No Back
 * word: B (or the back gesture) goes back. No pill, no underline, no plate; it does not scroll itself. A tap on a word calls
 * [onTap] with its index. [markAll]: every word with its open mark (the size probe, [WithSettingsWordBlockWidth], so the
 * block is as wide open). Where a page scrolls it ([SettingsRootScreen] on a short screen), the [current] word is kept in view. [headline] and [description]: a tool's head between the title and the words, as a setup
 * page's ([SettingsWordHead]); [extra] under it, above the words (Device Sync's Sync ROMs row).
 */
@Composable
fun SettingsWordBlock(
    title: String, words: List<String>, current: Int, rowsFocused: Boolean,
    onTap: (Int) -> Unit, modifier: Modifier = Modifier, markAll: Boolean = false,
    headline: String? = null, description: List<String> = emptyList(), extra: (@Composable () -> Unit)? = null,
) {
    val colors = LocalNxColors.current
    val wordStyle = settingsWordStyle()
    Column(modifier) {
        Text(
            title, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = settingsSmallSize(),
            maxLines = 1, softWrap = false, modifier = Modifier.padding(bottom = SETTINGS_LABEL_GAP),
        )
        // Nothing under the head (a page that only says something): no gap left below its last line.
        if (headline != null || description.isNotEmpty()) SettingsWordHead(headline, description, gap = words.isNotEmpty() || extra != null)
        extra?.invoke()
        // The current word kept in view where the page scrolls (a short screen), clear of the fade with the word past it
        // in view ([nxKeepRoom]); nothing to do where it all shows.
        val inView = remember { BringIntoViewRequester() }
        val wordSize = remember { mutableStateOf(IntSize.Zero) }
        val fadePx = with(LocalDensity.current) { NX_SCROLL_FADE.roundToPx() }
        LaunchedEffect(current, words.size, wordSize.value) {
            val (w, h) = wordSize.value
            if (h <= 0) return@LaunchedEffect
            // Above the first word is the block's head, not a word: the fade alone.
            val (b, a) = nxKeepRoom(h, if (current > 0) h else 0, if (current < words.lastIndex) h else null, fadePx, Int.MAX_VALUE)
            inView.bringIntoView(Rect(0f, -b.toFloat(), w.toFloat(), (h + a).toFloat()))
        }
        words.forEachIndexed { i, word ->
            val color = when {
                i != current -> colors.inkDim
                rowsFocused -> colors.inkOpen
                else -> colors.accent
            }
            // The open word points at its page beside it ("Display ›"), as the in-game menu's open word.
            SettingsWord(openedLabel(word, (rowsFocused && i == current) || markAll), color, wordStyle, if (i == current) Modifier.bringIntoViewRequester(inView).onSizeChanged { wordSize.value = it } else Modifier) { onTap(i) }
        }
    }
}

/**
 * A tool's head in its word block (RetroAchievements, Cheats & Patches): [headline] bold in ink at a setup page's title
 * size ([SETUP_TITLE_SIZE], up to two lines), then [description] one line each in the hint grey at a row description's
 * size, as a setup page's lines; [SETTINGS_HEAD_GAP] above the words ([gap]).
 */
@Composable
internal fun SettingsWordHead(headline: String?, description: List<String>, gap: Boolean = true) {
    val colors = LocalNxColors.current
    val scale = nxTextScale()
    Column(Modifier.padding(bottom = if (gap) SETTINGS_HEAD_GAP else 0.dp)) {
        if (!headline.isNullOrEmpty()) Text(
            headline, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Bold,
            fontSize = SETUP_TITLE_SIZE.pinned() * scale, lineHeight = SETUP_TITLE_SIZE.pinned() * scale * 1.15f, maxLines = 2,
        )
        if (description.isNotEmpty()) {
            val body = nxOptionsLabelSize(nxListLabel())
            Text(
                description.joinToString("\n"), color = colors.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal,
                fontSize = body, lineHeight = body * 1.45f, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** From a tool's head ([SettingsWordHead]) down to its words. */
private val SETTINGS_HEAD_GAP = 16.dp

/** The block's small text (its title, a root page's status lines): menuInfo under Appearance → Text size. */
@Composable
private fun settingsSmallSize(): TextUnit = NxTextSizes.menuInfo.pinned() * nxTextScale()

/**
 * A root page's status lines ([SettingsRootScreen]): small lines in hint at the block title's size, 6 dp apart,
 * wrapping at the width they're given.
 */
@Composable
fun SettingsStatusLines(lines: List<String>, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val small = settingsSmallSize()
    Column(modifier) {
        lines.forEach { Text(it, color = colors.hint, fontFamily = font, fontSize = small, modifier = Modifier.padding(bottom = SETTINGS_LABEL_GAP)) }
    }
}

/**
 * A block word's style: [base] (a section's [SETTINGS_SECTION_SIZE]) under Appearance →
 * Text size, letter spacing −0.01 em, on a 1.2 line box with the word centred in it, so each word is one pitch.
 */
@Composable
private fun settingsWordStyle(base: TextUnit = SETTINGS_SECTION_SIZE): TextStyle {
    val size = base.pinned() * nxTextScale()
    val pitch = size * SETTINGS_SECTION_LINE
    return TextStyle(
        fontFamily = LocalNxFont.current, fontSize = size, letterSpacing = (-0.01).em, lineHeight = pitch,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

/** One word of the block on its own line box, tappable without a ripple. */
@Composable
private fun SettingsWord(text: String, color: Color, style: TextStyle, modifier: Modifier = Modifier, onTap: () -> Unit) {
    Text(
        text, color = color, style = style, maxLines = 1, softWrap = false,
        modifier = modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap),
    )
}

/** The small NX mark, [SETTINGS_MARK] square, in the [inkMark][com.nxredux.mobile.ui.nx.NxColors.inkMark] ink. */
@Composable
fun SettingsMark(modifier: Modifier = Modifier) {
    Image(
        painterResource(Res.drawable.nx_logo), contentDescription = null,
        colorFilter = ColorFilter.tint(LocalNxColors.current.inkMark), modifier = modifier.size(SETTINGS_MARK),
    )
}

/**
 * The Settings screens' background: plain, with no mark, so a page's rows can fill its height without one over them;
 * the large centred mark the other tool pages have is not drawn either.
 */
@Composable
internal fun SettingsBackground() {
    Box(Modifier.fillMaxSize().background(LocalNxColors.current.background))
}

/**
 * A page drawn as the Settings rows block ([SettingsRowsBlock]) rather than as a whole page: its title the block's first
 * line, its rows from the top. [crumb]: the words before the title ("Settings" on a narrow window, one level at
 * a time, as "Settings / Layouts", the block then the gutter in from both sides); null on the wide stage, where the
 * section block beside it already says Settings. [pictureWidth]: a Layouts group's picture under the rows at this width, right
 * edge at the gutter, wider than the pane ([settingsLayoutPictureWidth], a phone on its side); null: the rows' width.
 */
data class SettingsBlockMode(val crumb: String?, val pictureWidth: Dp? = null)

/** A setup page's title (its step's question), bold in ink, up to two lines, under Appearance → Text size. */
internal val SETUP_TITLE_SIZE = 30.sp
/** From a setup page's step counter down to its title: none, as the title's own line box leaves ~8 dp between the glyphs. */
private val SETUP_TITLE_GAP = 0.dp

/** A setup page's head: the step [counter] small in inkDim, then the step's question, [title], as the page's title. */
@Composable
internal fun SetupHeader(counter: String, title: String) {
    val colors = LocalNxColors.current
    val scale = nxTextScale()
    Text(
        counter, color = colors.inkDim, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.menuInfo.pinned() * scale,
        maxLines = 1, softWrap = false, modifier = Modifier.fillMaxWidth().padding(horizontal = nxListInset()),
    )
    if (title.isNotEmpty()) Text(
        title, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Bold,
        fontSize = SETUP_TITLE_SIZE.pinned() * scale, lineHeight = SETUP_TITLE_SIZE.pinned() * scale * 1.15f, maxLines = 2,
        modifier = Modifier.fillMaxWidth().padding(start = nxListInset(), end = nxListInset(), top = SETUP_TITLE_GAP),
    )
}

/**
 * Whether [screen] draws as the rows block on a narrow window (one level at a time): a block page ([settingsBlockPage])
 * other than the root, which is the section block alone.
 */
fun settingsNarrowBlock(screen: Screen): Boolean = screen !is Screen.SettingsMenu && settingsBlockPage(screen)

/** The rows block's first line: "[crumb] / [title]", or the title alone without a crumb. */
fun settingsBlockLine(crumb: String?, title: String?): String =
    listOfNotNull(crumb, title?.takeIf { it.isNotEmpty() }).joinToString(SETTINGS_CRUMB_SEPARATOR)

/** Between the crumb and the title in the rows block's first line. */
private const val SETTINGS_CRUMB_SEPARATOR = " / "

/**
 * The rows block's bottom inset handed to its list ([SettingsRowsBlock]'s listBottom): the list's content ends with it, so
 * the list itself reaches the hints and, scrolling, its next row peeks right above them, as the root page's does. 0 elsewhere.
 */
val LocalSettingsRowsBottom = compositionLocalOf { 0.dp }

/** Set while a Settings page is drawn as the rows block ([SettingsBlockMode]); null everywhere else (a page draws whole). */
val LocalSettingsBlock = compositionLocalOf<SettingsBlockMode?> { null }

/** The least room the rows block leaves above it when it fills the height (it then scrolls). */
val SETTINGS_ROWS_TOP = 24.dp

/**
 * Whether [screen] draws as the rows block one level at a time (a narrow window, [settingsNarrowBlock]): the root,
 * every Settings page and sub-page, and Emulation's Default settings pages. A Layouts group keeps its page with the
 * picture, and the Android games picker its grid. The wide stage adds the Layouts groups ([settingsWideBlockPage]).
 */
fun settingsBlockPage(screen: Screen): Boolean = when (screen) {
    is Screen.SettingsMenu, is Screen.EmulatorList, is Screen.EmulatorConsoles -> true
    is Screen.Settings -> !screen.section.layoutGroup
    is Screen.EmulatorOptions -> !gameSettingsModal(screen)
    else -> false
}

/**
 * Whether [screen] draws in the wide stage's fixed frame: a block page ([settingsBlockPage]) or a Layouts group (its
 * rows, then its picture under them, in the block). The Android games picker draws whole.
 */
fun settingsWideBlockPage(screen: Screen): Boolean =
    settingsBlockPage(screen) || (screen is Screen.Settings && screen.section.layoutGroup)

/**
 * [content] given a word block's width ([SettingsWordBlock] for [title] and [words], a tool's [headline] and
 * [description] too): its widest word, title or head line as drawn, open marks included; measured in the same pass
 * (no frame late).
 */
@Composable
internal fun WithSettingsWordBlockWidth(
    title: String, words: List<String>, headline: String? = null, description: List<String> = emptyList(),
    content: @Composable (Dp) -> Unit,
) {
    // The content slot is kept while neither the width nor [content] changes, so a remeasure does not recompose the stage.
    val slot = remember { SectionWidthSlot() }
    SubcomposeLayout { constraints ->
        val probe = subcompose("probe") {
            SettingsWordBlock(title, words, current = 0, rowsFocused = false, onTap = {}, markAll = true, headline = headline, description = description)
        }
        val width = probe.maxOfOrNull { it.maxIntrinsicWidth(constraints.maxHeight) } ?: 0
        val placeables = subcompose("content", slot.of(width.toDp(), content)).map { it.measure(constraints) }
        layout(constraints.maxWidth, constraints.maxHeight) { placeables.forEach { it.place(0, 0) } }
    }
}

/** [WithSettingsWordBlockWidth]'s content slot: the same lambda for the same width and content. */
private class SectionWidthSlot {
    private var width: Dp? = null
    private var content: (@Composable (Dp) -> Unit)? = null
    private var slot: @Composable () -> Unit = {}

    fun of(width: Dp, content: @Composable (Dp) -> Unit): @Composable () -> Unit {
        if (width != this.width || content !== this.content) {
            this.width = width
            this.content = content
            slot = { content(width) }
        }
        return slot
    }
}

/**
 * The rows block: its first line at [SETTINGS_ROWS_TOP] under the top whatever the page's length, its rows running down
 * to [pageContentBottom] above the bottom; past that they scroll. Narrow: the
 * gutter in from both sides; wide: the fixed frame's width ([settingsFrameWidth]), its right edge the gutter in. Its
 * first line is [title] in hint at 13 sp (after [mode]'s crumb in inkDim), level with the row labels and 6 dp above the
 * first row; then [header] (a banner, a page's lines), then [rows], which take what is left and scroll there (each list
 * fades the edge it has more beyond, [nxScrollFade]). No pane header, nothing at the top. [listBottom]: [rows] is one
 * list that ends its content with the bottom inset ([LocalSettingsRowsBottom]) instead of the block padding it.
 */
@Composable
fun SettingsRowsBlock(
    mode: SettingsBlockMode, title: String?, modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null, listBottom: Boolean = false, rows: @Composable () -> Unit,
) {
    val colors = LocalNxColors.current
    val scale = nxTextScale()
    Column(
        modifier.fillMaxSize().padding(
            start = if (mode.crumb != null) settingsPlateStart() else 0.dp,   // narrow: the plates' edge on both sides; wide: from the frame's left edge
            top = SETTINGS_ROWS_TOP, end = settingsPlateEnd(), bottom = if (listBottom) 0.dp else pageContentBottom(),
        ),
        verticalArrangement = Arrangement.Top,
    ) {
        val text = settingsBlockLine(mode.crumb, title)
        val crumbEnd = if (mode.crumb != null && text.length > mode.crumb.length) mode.crumb.length + SETTINGS_CRUMB_SEPARATOR.length else mode.crumb?.length ?: 0
        val line = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.inkDim)) { append(text.take(crumbEnd)) }   // "Settings /" in inkDim
            append(text.drop(crumbEnd))   // the title in the hint grey
        }
        if (line.isNotEmpty()) Text(
            line, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.menuInfo.pinned() * scale,
            maxLines = 1, softWrap = false,
            modifier = Modifier.fillMaxWidth().padding(start = nxListInset(), end = nxListInset(), bottom = SETTINGS_LABEL_GAP),
        )
        header?.invoke()
        Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            CompositionLocalProvider(LocalSettingsRowsBottom provides if (listBottom) pageContentBottom() else 0.dp, content = rows)
        }
    }
}

/** An unselected word-list row's tag against the row's own inkDim (ink-38 × 0.6); the selected row's tag is inkDim. */
const val SETTINGS_TAG_OF_ROW = 0.6f

/**
 * A pill-list page's rows in the Settings rows block, drawn as the section block's words ([settingsWordStyle]): one per
 * pitch, the [selection] row in the accent and the rest inkDim, no pill. A row's tag after its name (an emulator's
 * consoles: 3DS, WII · GC) is at a Settings row's description size, medium weight, in its row's inkDim at
 * [SETTINGS_TAG_OF_ROW] (the selected row's in inkDim itself, never the accent), so a tag never reads brighter than its
 * name. A tap selects, a tap on the selected row opens ([nxTap]); the selection is
 * kept in view and the edges fade like the other rows ([nxScrollFade]).
 */
@Composable
internal fun SettingsWordList(
    rows: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier, listState: LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
) {
    val colors = LocalNxColors.current
    val style = settingsWordStyle()
    val tapOpens = LocalNxTapOpens.current
    val tagSize = nxDescSize()   // a Settings row's description size
    val tagFont = LocalNxFontWeights.current
    NxKeepSelectedInView(listState, selection, rows.size, 1)   // the next row in view past the selection, under the fade
    // Its own height, held to the room: past it the list scrolls, the next row peeking under the fade.
    Box(modifier) {
        LazyColumn(
            Modifier.fillMaxWidth().nxScrollFade(listState, strong = true),
            state = listState, flingBehavior = rememberNxRowSnapFling(listState),
            contentPadding = PaddingValues(bottom = LocalSettingsRowsBottom.current),
        ) {
            itemsIndexed(rows) { i, row ->
                val selected = i == selection()
                val text = buildAnnotatedString {
                    append(row.label)
                    row.secondary?.let {
                        append("  ")
                        // The selected row's tag in inkDim (not the accent); the others their row's inkDim at [SETTINGS_TAG_OF_ROW].
                        val tag = if (selected) colors.inkDim else colors.inkDim.let { it.copy(alpha = it.alpha * SETTINGS_TAG_OF_ROW) }   // role: a word list's tag
                        withStyle(SpanStyle(color = tag, fontSize = tagSize, fontFamily = tagFont, fontWeight = FontWeight.Medium)) { append(it) }
                    }
                }
                Text(
                    text, color = if (selected) colors.accent else colors.inkDim, style = style, maxLines = 1, softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(start = nxListInset())
                        .alpha(if (row.enabled) 1f else NX_DISABLED_ALPHA)   // role: a disabled row
                        .clickable(remember { MutableInteractionSource() }, indication = null) { nxTap(i, selected, tapOpens(i), onSelect, onOpen) },
                )
            }
        }
    }
}
