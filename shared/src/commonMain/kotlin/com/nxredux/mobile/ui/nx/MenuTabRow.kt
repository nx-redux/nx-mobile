package com.nxredux.mobile.ui.nx

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit

/** The tab row's height (the main menu's top band fades from its top edge past it): touch-sized. */
internal val MENU_TAB_ROW_HEIGHT = 44.dp

/** The main menu's and game lists' top and bottom rows with a controller or the pad skin, where they are seldom tapped ([com.nxredux.mobile.ui.menuBarHeight]). */
internal val MENU_FRAMED_ROW_HEIGHT = 35.dp

/** How far above the tab row's middle the in-game menu's root list centres its first pill ([menuTabWordCentre]). */
private val TAB_WORD_LIFT = 3.5.dp

/** The line beside the tab words a list next to them centres its first row on, in dp from the tab row's top. */
internal fun menuTabWordCentre(): Dp = MENU_TAB_ROW_HEIGHT / 2 - TAB_WORD_LIFT

/** The easing every main menu glide uses (CSS cubic-bezier(.2,.8,.2,1)). */
internal val NxMenuEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
internal const val NX_MENU_GLIDE_MS = 240
/** How long the content takes to follow the selection, in every layout. */
internal const val NX_FOLLOW_MS = 300


/**
 * The main menu's category tabs: plain words, the current one in the accent and the rest in [NxColors.inkDim]
 * (L1/R1 and LEFT/RIGHT switch tabs; no shoulder glyphs are drawn). Left-aligned on the gutter in either
 * orientation. Words that do not fit the row scroll, keeping the current tab in view. [focused] (the d-pad is on the
 * tab row): the current word sits on the accent pill ([TAB_PLATE_X] × [TAB_PLATE_Y] round it). [onLongPress]: a long
 * press anywhere on the row opens the hidden-tab menu. [notes]: a word's count after it ("0 of 72"), in the hint grey
 * while its tab is current, else dim with its word.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MenuTabRow(
    labels: List<String>, selected: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier, focused: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    labelSize: TextUnit = NxTextSizes.pageTitle.pinned(),   // the words' size: the page title's, or (the bottom tabs) a hint's
    hints: (@Composable (room: Dp) -> Unit)? = null,   // at the row's right end, given the room the words leave ([TAB_HINTS_GAP] clear of them)
    gutter: Dp? = null,   // the first word's inset and the row's end, in place of the page's (a panel's own gutter)
    notes: List<String?> = emptyList(),
    height: Dp = MENU_TAB_ROW_HEIGHT,
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    val density = LocalDensity.current
    val bounds = remember(labels) { mutableStateMapOf<Int, Pair<Int, Int>>() }   // tab -> (x, width) in px, in the words' row
    val target = bounds[selected]
    val scroll = rememberScrollState()
    LaunchedEffect(target, scroll.viewportSize, focused) {
        val (tx, tw) = target ?: return@LaunchedEffect
        val view = scroll.viewportSize
        if (view <= 0) return@LaunchedEffect
        val inset = with(density) { TAB_PLATE_X.roundToPx() }   // the words sit this far into the scrolled box
        // Focused, the capsule reaches [TAB_PLATE_X] past the word: the fade's margin grows by that, so it stays clear too.
        val margin = with(density) { NX_SCROLL_FADE.roundToPx() } + if (focused) inset else 0
        val to = tabScrollTarget(tx + inset, tw, scroll.value, view, scroll.maxValue, margin) ?: return@LaunchedEffect
        scroll.animateScrollTo(to, tween(NX_MENU_GLIDE_MS, easing = NxMenuEasing))
    }
    val gap = if (portrait) 14.dp else 20.dp
    val inset = nxPageInset().let { if (gutter == null) it else it.copy(start = gutter, end = gutter) }   // the first word on it, the row's end too
    var rowPx by remember { mutableIntStateOf(0) }   // the row's width inside its padding, for [hints]' room
    Row(
        // The gutter less the pill's side room, which the words' box takes back inside (so the pill is never clipped).
        // The long press before the padding, so the side gutters take it too.
        modifier.fillMaxWidth().height(height)
            .then(if (onLongPress == null) Modifier else Modifier.pointerInput(onLongPress) { detectTapGestures(onLongPress = { onLongPress() }) })
            .padding(start = inset.start - TAB_PLATE_X, end = inset.end - TAB_PLATE_X).onSizeChanged { rowPx = it.width },
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The first word starts on the gutter (as a Grid game list's MenuTitleRow name does). The words scroll when they
        // do not fit (five tabs on a narrow portrait phone); the pill scrolls with them, and the selected tab is scrolled
        // into view. A word cut at the room's edge fades out there.
        Box(Modifier.weight(1f)) { Box(Modifier.nxScrollEdgeFade(scroll).horizontalScroll(scroll).padding(horizontal = TAB_PLATE_X, vertical = TAB_PLATE_Y)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                labels.forEachIndexed { i, label ->
                    val lit = focused && i == selected
                    val tabColor = animateColorAsState(
                        when {
                            lit -> colors.onAccent
                            i == selected -> colors.accent
                            else -> colors.inkDim
                        },
                        tween(NX_MENU_GLIDE_MS, easing = NxMenuEasing),
                        label = "tabColor",
                    )
                    // Read while drawing, so the ease redraws the word without recomposing the row.
                    val tabInk = remember(tabColor) { ColorProducer { tabColor.value } }
                    val note = notes.getOrNull(i)
                    BasicText(
                        if (note == null) AnnotatedString(label) else buildAnnotatedString {
                            append(label)
                            append("\u2002")
                            if (i == selected && !lit) withStyle(SpanStyle(color = colors.hint)) { append(note) } else append(note)
                        },
                        color = tabInk,
                        maxLines = 1,
                        style = LocalTextStyle.current.merge(TextStyle(fontFamily = LocalNxFont.current, fontSize = labelSize)),
                        modifier = Modifier
                            .onGloballyPositioned { val v = it.positionInParent().x.toInt() to it.size.width; if (bounds[i] != v) bounds[i] = v }
                            .combinedClickable(onClick = { onTab(i) }, onLongClick = onLongPress)
                            .then(if (lit) Modifier.tabPlate(colors.accent) else Modifier),
                    )
                }
            }
        } }
        // The words' own width as laid out (their box's plate room each side): what is left beside them is the hints'.
        hints?.let { h ->
            val plate = with(density) { TAB_PLATE_X.roundToPx() }
            val wordsPx = (bounds.values.maxOfOrNull { it.first + it.second } ?: 0) + plate * 2
            val room = with(density) { (rowPx - wordsPx - TAB_HINTS_GAP.roundToPx() - plate).coerceAtLeast(0).toDp() }
            Box(Modifier.padding(end = TAB_PLATE_X)) { h(room) }
        }
    }
}

/**
 * A game list's stand-in for the tab row: its console's (or collection's) name in grey and semibold, at the tab words'
 * size ([NxTextSizes.pageTitle]), [MENU_TAB_ROW_HEIGHT] high, so the list's rows sit where the main menu's do. Its first
 * letter sits [textStart] in, where the text of the page below starts: the list labels' inset ([nxListInset]) by
 * default, a Grid, Carousel or Backdrop body's gutter on those game lists. It is at most [NX_TITLE_MAX_SHARE] of the
 * row's width (from its first letter): a longer title cuts its middle with "…", keeping the tool or list's name before
 * the first " | " ([splitTitleLead]) and the [suffix] (a count, "(3/20)") whole. [trailing]: drawn at the row's right
 * end, on the right gutter (the touch-only Recent and Search icons, [launcherTopActions]).
 */
@Composable
fun MenuTitleRow(
    title: String, modifier: Modifier = Modifier, textStart: Dp = nxListInset(), suffix: String? = null,
    textModifier: Modifier = Modifier,   // on the title's text alone, not [place] (a Minimal morph finds it, and hides it while it lands)
    place: (@Composable () -> Unit)? = null,   // after the title's text, never cut
    trailing: (@Composable () -> Unit)? = null,
    height: Dp = MENU_TAB_ROW_HEIGHT,
) {
    val style = menuTitleStyle()
    val (lead, body) = splitTitleLead(title)
    BoxWithConstraints(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.CenterStart) {
        Row(Modifier.padding(start = textStart).widthIn(max = maxWidth * NX_TITLE_MAX_SHARE)) {
            Row(Modifier.weight(1f, fill = false).then(textModifier)) {
                if (lead.isNotEmpty()) Text(lead, style = style, maxLines = 1, softWrap = false)
                if (body.isNotEmpty()) Text(body, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
            if (!suffix.isNullOrEmpty()) Text(" $suffix", style = style, maxLines = 1, softWrap = false)
            place?.invoke()
        }
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd).padding(end = nxPageInset().end - TOP_ICON_INSET)) { trailing() }
        }
    }
}

/** A page title's text style ([MenuTitleRow]). */
@Composable
internal fun menuTitleStyle(): TextStyle =
    LocalTextStyle.current.copy(
        color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
        fontSize = NxTextSizes.pageTitle.pinned(),
    )

/** The most of the title row's width a page title takes, measured from its first letter. */
internal const val NX_TITLE_MAX_SHARE = 0.8f

/**
 * [title] split into the part a cut keeps whole, up to and including the first " | " (the tool's or list's name,
 * "RetroAchievements | "), and the rest, which a cut ellipsizes. No separator: the whole title is the rest.
 */
internal fun splitTitleLead(title: String): Pair<String, String> {
    val at = title.indexOf(TITLE_SEPARATOR)
    return if (at < 0) "" to title else title.substring(0, at + TITLE_SEPARATOR.length) to title.substring(at + TITLE_SEPARATOR.length)
}

private const val TITLE_SEPARATOR = " | "

/** While [scroll] has more on a side, that edge of the viewport fades the content out over [NX_SCROLL_FADE]. */
private fun Modifier.nxScrollEdgeFade(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val fade = NX_SCROLL_FADE.toPx().coerceAtMost(size.width / 2)
        val left = nxFadeBrushX(edge = 0f, inner = fade)
        val right = nxFadeBrushX(edge = size.width, inner = size.width - fade)
        onDrawWithContent {
            drawContent()
            if (scroll.value > 0) drawRect(left, blendMode = BlendMode.DstIn)
            if (scroll.value < scroll.maxValue) drawRect(right, blendMode = BlendMode.DstIn)
        }
    }

/** The focused tab's pill reaches this far past its word on each side, and above and below it. */
private val TAB_PLATE_X = 10.dp
private val TAB_PLATE_Y = 4.dp

/** The focused tab's capsule in [color], drawn behind its word with [TAB_PLATE_X] × [TAB_PLATE_Y] room round it. */
private fun Modifier.tabPlate(color: Color): Modifier = drawBehind {
    val x = TAB_PLATE_X.toPx()
    val y = TAB_PLATE_Y.toPx()
    val h = size.height + 2 * y
    drawRoundRect(color, Offset(-x, -y), Size(size.width + 2 * x, h), CornerRadius(h / 2))
}

/**
 * Where to scroll the tabs so the tab at [tx] ([tw] wide, px in the words' row) is in the [view] with [margin] (the edge
 * fade) clear on the side it came in from, so neither the fade nor the edge dims it; clamped to 0..[max]. Null when it
 * is already clear (or the clamp leaves the scroll where it is).
 */
internal fun tabScrollTarget(tx: Int, tw: Int, scroll: Int, view: Int, max: Int, margin: Int): Int? {
    val to = when {
        tx - margin < scroll -> tx - margin
        tx + tw + margin > scroll + view -> tx + tw - view + margin
        else -> return null
    }.coerceIn(0, maxOf(0, max))
    return to.takeIf { it != scroll }
}

/** The least room between the last tab word and the hints beside the tabs ([MenuTabRow]'s hints). */
private val TAB_HINTS_GAP = 24.dp
