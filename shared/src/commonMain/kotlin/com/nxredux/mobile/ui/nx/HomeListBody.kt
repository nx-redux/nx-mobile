package com.nxredux.mobile.ui.nx

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.InfoLine
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.firstGenre
import com.nxredux.mobile.ui.genreParts

private const val HOME_LIST_CAPTION_MS = 120
private val HOME_LIST_PITCH = 36.dp
private val HOME_LIST_TAG_GAP = 12.dp
private const val HOME_LIST_TEXT_ON_PILL = 0.70f

/**
 * Scroll offset keeping [margin] rows and at least [clear] px past [selected] visible, or centred if the viewport is shorter.
 */
internal fun homeListScrollUniform(count: Int, pitch: Int, selected: Int, viewport: Int, current: Int, margin: Int, clear: Int = 0): Int {
    if (count <= 0) return 0
    val max = (count * pitch - viewport).coerceAtLeast(0)
    val last = minOf(selected + maxOf(margin, 0), count - 1)
    val first = maxOf(selected - maxOf(margin, 0), 0)
    val lo = maxOf((last + 1) * pitch, (selected + 1) * pitch + clear) - viewport
    val hi = minOf(first * pitch, selected * pitch - clear)
    val s = if (lo <= hi) current.coerceIn(lo, hi) else selected * pitch - (viewport - pitch) / 2
    return s.coerceIn(0, max)
}

internal fun homeListAnchorUniform(count: Int, pitch: Int, s: Int): Pair<Int, Int> {
    if (count <= 0) return 0 to 0
    val i = (s / maxOf(1, pitch)).coerceIn(0, count - 1)
    return i to (s - i * pitch)
}

internal fun homeListTopPx(start: Int, band: Int, total: Int, pitch: Int): Int =
    if (total <= band) start + (band / maxOf(1, pitch)) * pitch - total else start

internal fun homeListViewport(band: Int, total: Int, pitch: Int): Int =
    if (total <= band) band else (band / maxOf(1, pitch)) * pitch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MainListBody(
    names: List<NxRow>, selection: () -> Int, top: Dp,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, modifier: Modifier = Modifier,
    endRoom: Dp = 0.dp,
    onPageRows: ((Int) -> Unit)? = null,
    lit: () -> Boolean = { true },
    contentArea: Boolean = false,
    onMore: ((above: Boolean, below: Boolean) -> Unit)? = null,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val density = LocalDensity.current
    val tapOpens = LocalNxTapOpens.current
    val nameSize = nxListLabel()
    val infoSize = nxDescSize()
    val basePitch = HOME_LIST_PITCH
    val pill = basePitch * (1 - 2 * NX_PILL_PAD)
    val pitchPx = with(density) { basePitch.roundToPx() }
    val inset = nxPageInset()
    val state = rememberLazyListState()
    val nameStyle = remember(font, nameSize) { TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, lineHeight = nameSize) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val band = (constraints.maxHeight - with(density) { top.roundToPx() }).coerceAtLeast(pitchPx)
        val pitch = with(density) { pitchPx.toDp() }
        val total = names.size * pitchPx
        val viewport = if (contentArea) band else homeListViewport(band, total, pitchPx)
        if (onPageRows != null) {
            val report by rememberUpdatedState(onPageRows)
            val whole = maxOf(1, band / maxOf(1, pitchPx))
            LaunchedEffect(whole) { report(whole) }
        }
        MainListFollow(state, selection, names.size, pitchPx, viewport, with(density) { NX_SCROLL_FADE.roundToPx() })
        if (onMore != null) {
            val report by rememberUpdatedState(onMore)
            LaunchedEffect(state) { snapshotFlow { state.canScrollBackward to state.canScrollForward }.collect { (a, b) -> report(a, b) } }
        }
        val fits = total <= band
        val identity = remember(names) { nxPillListIdentity(names) }
        val glide = rememberNxPillGlide(identity, selection, names.size, maxOf(1, viewport / maxOf(1, pitchPx)))
        val pillStart = with(density) { inset.pillStart.toPx() }
        val selectionState = rememberUpdatedState(selection)
        val shownState = rememberUpdatedState(lit())
        val shown = shownState.value
        val startPx = with(density) { top.roundToPx() }
        val listTop = if (contentArea) startPx else homeListTopPx(startPx, band, total, pitchPx)
        LazyColumn(
            Modifier.align(Alignment.TopStart).padding(top = with(density) { listTop.toDp() })
                .fillMaxWidth().height(with(density) { (if (fits) total else viewport).toDp() }).nxScrollFade(state, start = onMore == null, end = onMore == null)
                .then(if (shown) Modifier.nxPillGlide(glide, state, pitchPx, colors.accent, start = pillStart) else Modifier),
            state = state, verticalArrangement = Arrangement.Bottom, flingBehavior = rememberNxRowSnapFling(state),
        ) {
            itemsIndexed(names) { r, name ->
                // Unlit (Home's strip has the selection), the row in its place is not the selection: a tap selects it.
                val selected by remember(r) { derivedStateOf { r == selectionState.value() && shownState.value } }
                val lit by remember(glide, r) { derivedStateOf { r == glide.litIndex && shownState.value } }
                Box(
                    Modifier.fillMaxWidth().height(pitch)
                        .combinedClickable(
                            remember { MutableInteractionSource() }, indication = null,
                            onClick = { nxTap(r, selected, tapOpens(r), onSelect, onOpen) },
                            onLongClick = onLongPress?.let { lp -> { lp(r) } },
                        )
                        .padding(start = inset.pillStart, end = maxOf(inset.pillEnd, endRoom), top = (pitch - pill) / 2, bottom = (pitch - pill) / 2),
                ) {
                    Box(
                        Modifier.fillMaxHeight().onSizeChanged { glide.sizes[r] = it }.padding(horizontal = nxListInset()),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        NameAndTag(
                            name = {
                                val label = name.secondary?.let { sec ->
                                    buildAnnotatedString {
                                        append(name.label); append("  ")
                                        withStyle(SpanStyle(color = if (lit) colors.onAccentMuted else colors.hint, fontSize = NxTextSizes.secondary(nameSize))) { append(sec) }
                                    }
                                } ?: AnnotatedString(name.label)
                                Text(
                                    label, color = if (lit) colors.onAccent else colors.inkName, style = nameStyle,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = it,
                                    modifier = if (selected) Modifier.basicMarquee() else Modifier,
                                )
                            },
                            tag = name.tag?.let { t -> { HomeListTag(t, lit, infoSize, font) } },
                        )
                    }
                }
            }
        }
    }
}

/** Isolated scope so observing [selection] for scroll updates does not recompose the surrounding list. */
@Composable
private fun MainListFollow(state: LazyListState, selection: () -> Int, count: Int, pitchPx: Int, viewport: Int, clearPx: Int) {
    val sel = selection()
    val placed = remember(state) { BooleanArray(1) }
    LaunchedEffect(sel, count, pitchPx, viewport, clearPx) {
        if (sel !in 0 until count) return@LaunchedEffect
        snapshotFlow { state.layoutInfo }.first { it.totalItemsCount == count && it.visibleItemsInfo.isNotEmpty() }
        val current = state.firstVisibleItemIndex * pitchPx + state.firstVisibleItemScrollOffset
        val target = homeListScrollUniform(count, pitchPx, sel, viewport, current, margin = 1, clear = clearPx)
        val (index, offset) = homeListAnchorUniform(count, pitchPx, target)
        val animate = placed[0]
        placed[0] = true
        if (target != current) { if (animate) state.animateScrollToItem(index, offset) else state.scrollToItem(index, offset) }
    }
}

/** Measures [tag] first so [name] ellipsizes in the remaining width and [tag] sits right after the rendered text end. */
@Composable
private fun NameAndTag(name: @Composable ((TextLayoutResult) -> Unit) -> Unit, tag: (@Composable () -> Unit)?) {
    val end = remember { FloatArray(1) }
    Layout(content = { name { end[0] = it.getLineRight(0) }; tag?.invoke() }) { ms, c ->
        val gap = HOME_LIST_TAG_GAP.roundToPx()
        val t = ms.getOrNull(1)?.measure(c.copy(minWidth = 0))
        val room = (c.maxWidth - (t?.let { it.width + gap } ?: 0)).coerceAtLeast(0)
        val n = ms[0].measure(c.copy(minWidth = 0, maxWidth = room))
        val nameEnd = kotlin.math.ceil(end[0]).toInt().coerceIn(0, n.width)
        val w = if (t != null) nameEnd + gap + t.width else n.width
        val h = maxOf(n.height, t?.height ?: 0)
        layout(w, h) {
            n.place(0, (h - n.height) / 2)
            t?.place(nameEnd + gap, (h - t.height) / 2)
        }
    }
}

@Composable
private fun HomeListTag(tag: String, selected: Boolean, size: TextUnit, font: androidx.compose.ui.text.font.FontFamily) {
    val colors = LocalNxColors.current
    val ink = if (selected) colors.onAccent.copy(alpha = HOME_LIST_TEXT_ON_PILL) else colors.inkDim   // role: tag on accent pill
    Text(
        tag, color = ink, fontFamily = font, fontWeight = FontWeight.Medium, fontSize = size, lineHeight = size * 1.3f, maxLines = 1,
        modifier = Modifier.border(HOME_LIST_TAG_LINE, ink, RoundedCornerShape(percent = 50)).padding(horizontal = HOME_LIST_TAG_PAD_X, vertical = HOME_LIST_TAG_PAD_Y),
    )
}

private val HOME_LIST_TAG_LINE = 1.dp
private val HOME_LIST_TAG_PAD_X = 8.dp
private val HOME_LIST_TAG_PAD_Y = 1.dp

internal data class CaptionPart(val text: String, val value: Boolean, val trophy: Boolean = false, val genre: Boolean = false, val clock: Boolean = false)

internal fun homeCaptionParts(lines: List<InfoLine>): List<CaptionPart> = buildList {
    lines.forEachIndexed { i, line ->
        if (i > 0) add(CaptionPart(INFO_SEPARATOR, value = false))
        when (line.kind) {
            InfoKind.TIME -> {
                add(CaptionPart("", value = false, clock = true))
                line.text.split(INFO_SEPARATOR).forEachIndexed { j, t ->
                    if (j > 0) add(CaptionPart(INFO_SEPARATOR, value = false))
                    add(CaptionPart(t, value = true))
                }
            }
            InfoKind.ACHIEVEMENTS -> { add(CaptionPart("", value = false, trophy = true)); add(CaptionPart(line.text, value = true)) }
            InfoKind.COUNT, InfoKind.RELEASE -> add(CaptionPart(line.text, value = true))
            InfoKind.GENRE -> genreParts(line.text).forEachIndexed { j, g ->
                if (j > 0) add(CaptionPart(" ", value = false))
                add(CaptionPart(g, value = true, genre = true))
            }
            InfoKind.NEXT -> {
                val name = line.text.removePrefix(NEXT_PREFIX)
                if (name != line.text) add(CaptionPart(NEXT_PREFIX, value = false))
                add(CaptionPart(name, value = true))
            }
        }
    }
}

private const val NEXT_PREFIX = "Next: "

@Composable
internal fun HomeFactsLine(lines: List<InfoLine>, size: TextUnit, modifier: Modifier) {
    val colors = LocalNxColors.current
    val label = colors.hint
    val icon = with(LocalDensity.current) { size.toDp() }
    Crossfade(remember(lines) { firstGenre(lines) }, modifier, animationSpec = tween(HOME_LIST_CAPTION_MS), label = "facts") { shown ->
        val info = infoText(shown, label, icon)   // scoped to `shown` so outgoing crossfade frames keep their genre pills
        val text = remember(shown, colors) {
            buildAnnotatedString {
                homeCaptionParts(shown).forEach { p ->
                    if (p.trophy) appendInlineContent(TROPHY, "[trophy]")
                    else if (p.clock) appendInlineContent(CLOCK, "[clock]")
                    else if (p.genre) appendInlineContent(genreId(p.text), p.text)
                    else withStyle(SpanStyle(color = if (p.value) colors.listText else label)) { append(p.text) }
                }
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            Text(
                text, color = label, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size,
                maxLines = 1, overflow = TextOverflow.Ellipsis, inlineContent = info.inlineContent,
            )
        }
    }
}
