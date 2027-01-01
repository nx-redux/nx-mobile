package com.nxredux.mobile.ui.layouts

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NX_PILL_PAD
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
import com.nxredux.mobile.ui.components.NxKeepInView
import com.nxredux.mobile.ui.components.NxKeepInViewEffect
import com.nxredux.mobile.ui.components.NxNameTailRow
import com.nxredux.mobile.ui.components.NxPillLazyList
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxTagPill
import com.nxredux.mobile.ui.components.nxLaidOut
import com.nxredux.mobile.ui.components.nxListInset
import com.nxredux.mobile.ui.components.nxListLabel
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxPillListIdentity
import com.nxredux.mobile.ui.components.nxPillSize
import com.nxredux.mobile.ui.components.nxRowLabel
import com.nxredux.mobile.ui.components.nxRowTap
import com.nxredux.mobile.ui.components.nxScrollFade
import com.nxredux.mobile.ui.components.nxTagRowHeight
import com.nxredux.mobile.ui.components.nxTagSize
import com.nxredux.mobile.ui.components.tail
import com.nxredux.mobile.ui.firstGenre
import com.nxredux.mobile.ui.games.CLOCK
import com.nxredux.mobile.ui.games.TROPHY
import com.nxredux.mobile.ui.games.genreId
import com.nxredux.mobile.ui.games.infoText
import com.nxredux.mobile.ui.genreParts
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxMotion
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

private val HOME_LIST_PITCH = 36.dp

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
    val basePitch = HOME_LIST_PITCH
    val pill = basePitch * (1 - 2 * NX_PILL_PAD)
    val pitchPx = with(density) { basePitch.roundToPx() }
    val inset = nxPageInset()
    val state = rememberLazyListState()
    val nameStyle = remember(font, nameSize) { TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, lineHeight = nameSize) }
    val tagRow = nxTagRowHeight(nameStyle, density)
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
        val pillStart = with(density) { inset.pillStart.toPx() }
        val startPx = with(density) { top.roundToPx() }
        val listTop = if (contentArea) startPx else homeListTopPx(startPx, band, total, pitchPx)
        NxPillLazyList(
            names, identity, selection, state,
            Modifier.align(Alignment.TopStart).padding(top = with(density) { listTop.toDp() })
                .fillMaxWidth().height(with(density) { (if (fits) total else viewport).toDp() }).nxScrollFade(state, start = onMore == null, end = onMore == null),
            pitchPx, maxOf(1, viewport / maxOf(1, pitchPx)), pill = colors.accent, pillStart = pillStart, shown = lit(),
            verticalArrangement = Arrangement.Bottom,
        ) { r, name, selectedState, litState, glide ->
            val selected by selectedState
            val lit by litState
            Box(
                Modifier.fillMaxWidth().height(pitch)
                    .nxRowTap(r, { selected }, tapOpens, onSelect, onOpen, onLongPress)
                    .padding(start = inset.pillStart, end = maxOf(inset.pillEnd, endRoom), top = (pitch - pill) / 2, bottom = (pitch - pill) / 2),
            ) {
                Box(
                    Modifier.fillMaxHeight().nxPillSize(glide, r).padding(horizontal = nxListInset()),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    NameAndTag(
                        name = {
                            Text(
                                nxRowLabel(name, if (lit) colors.onAccentMuted else colors.hint, nameSize),
                                color = if (lit) colors.onAccent else colors.inkName, style = nameStyle,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = it,
                                modifier = if (selected) Modifier.basicMarquee() else Modifier,
                            )
                        },
                        tag = name.tail?.let { t ->
                            { NxNameTailRow(t, nameSize, if (lit) colors.onAccent else colors.inkName) { NxTagPill(it, onAccentPill = lit, rowHeight = tagRow) } }
                        },
                        gap = nxTagSize(tagRow).gap,
                    )
                }
            }
        }
    }
}

/** Isolated scope so observing [selection] for scroll updates does not recompose the surrounding list. */
@Composable
private fun MainListFollow(state: LazyListState, selection: () -> Int, count: Int, pitchPx: Int, viewport: Int, clearPx: Int) {
    val sel = selection()
    NxKeepInViewEffect(
        state, sel, count, pitchPx, viewport, clearPx,
        layout = { if (sel !in 0 until count) null else state.nxLaidOut(count, viewport = false) },
    ) { homeListKeepScroll(count, pitchPx, sel, viewport, state.firstVisibleItemIndex * pitchPx + state.firstVisibleItemScrollOffset, clearPx) }
}

/** [homeListScrollUniform] with a row and [clear] px kept past [selected], as the jump from [current] to it; none when already there. */
internal fun homeListKeepScroll(count: Int, pitch: Int, selected: Int, viewport: Int, current: Int, clear: Int): NxKeepInView {
    val target = homeListScrollUniform(count, pitch, selected, viewport, current, margin = 1, clear = clear)
    val (index, offset) = homeListAnchorUniform(count, pitch, target)
    return if (target != current) NxKeepInView.ToItem(index, offset) else NxKeepInView.None
}

/** Measures [tag] first so [name] ellipsizes in the remaining width and [tag] sits right after the rendered text end. */
@Composable
private fun NameAndTag(name: @Composable ((TextLayoutResult) -> Unit) -> Unit, tag: (@Composable () -> Unit)?, gap: Dp) {
    val end = remember { FloatArray(1) }
    Layout(content = { name { end[0] = it.getLineRight(0) }; tag?.invoke() }) { ms, c ->
        val gapPx = gap.roundToPx()
        val t = ms.getOrNull(1)?.measure(c.copy(minWidth = 0))
        val room = (c.maxWidth - (t?.let { it.width + gapPx } ?: 0)).coerceAtLeast(0)
        val n = ms[0].measure(c.copy(minWidth = 0, maxWidth = room))
        val nameEnd = kotlin.math.ceil(end[0]).toInt().coerceIn(0, n.width)
        val w = if (t != null) nameEnd + gapPx + t.width else n.width
        val h = maxOf(n.height, t?.height ?: 0)
        layout(w, h) {
            n.place(0, (h - n.height) / 2)
            t?.place(nameEnd + gapPx, (h - t.height) / 2)
        }
    }
}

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
    Crossfade(remember(lines) { firstGenre(lines) }, modifier, animationSpec = NxMotion.fade(), label = "facts") { shown ->
        val info = infoText(shown, label, size, icon)   // scoped to `shown` so outgoing crossfade frames keep their genre pills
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
