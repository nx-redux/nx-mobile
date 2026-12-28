package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.components.LocalCarouselWhole
import com.nxredux.mobile.ui.BackdropGame
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.games.CutOutAspects
import com.nxredux.mobile.ui.games.backdropFocusSaturation
import com.nxredux.mobile.ui.games.logoAspect
import com.nxredux.mobile.ui.games.nxLitness
import com.nxredux.mobile.ui.games.nxSaturation
import com.nxredux.mobile.ui.pad.CAROUSEL_PAD_DECODE_SHARE
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.LocalWindowSize
import com.nxredux.mobile.ui.pad.PAD_H_K
import com.nxredux.mobile.ui.pad.PAD_W_K
import com.nxredux.mobile.ui.pad.PadFrame
import com.nxredux.mobile.ui.pad.PrefetchPads
import com.nxredux.mobile.ui.pad.padAlpha
import com.nxredux.mobile.ui.pad.padAspect
import com.nxredux.mobile.ui.pad.stackPadBox
import com.nxredux.mobile.ui.pad.withPad
import com.nxredux.mobile.ui.smallScreen


/**
 * The Backdrop items stood on end ([NxStack]): Carousel, orientation Vertical. The same arguments as [NxBackdrop], so a
 * call site switches on one word. [games] null: the main menu's stack of [tiles] on black, the very items the horizontal
 * row draws ([SlotTile]) in the main menu's slots ([mainMenuStackGeometry]: Consoles' logos, Collections' names, Tools'
 * icons and names), centred, the top and bottom edges fading. Every console's "N games" hangs 8 dp under its logo as
 * drawn and every collection's under its name, in the ink, scaled and dimmed with its item ([SlotTile]); consoles are
 * placed by what they draw ([StackReach]: the logo as drawn and its count), so every console's count is the same gap
 * from the next one's logo, selected or not. A tool has no caption.
 * [games] set: a game list's box art ([BoxArt], the placeholder box without art) stacked left of centre
 * ([backdropStackGeometry]) over the selected game's screenshot (drawn by the caller, as [NxBackdrop]'s), with
 * [captionTitle] / [captionInfo] to its right ([StackCaption]: name, time row, trophy row, Backdrop's text shadow); the
 * stack's top and bottom fade, the picture behind does not. [alignment] RIGHT (game lists only; Layouts → Vertical
 * alignment) mirrors the stack and the caption.
 */
@Composable
fun NxBackdropStack(
    games: List<BackdropGame>?,
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>,
    captionBadge: () -> String? = { null },   // a pill after the caption's name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    onPageRows: ((Int) -> Unit)? = null,   // the items one screen shows (a game list's LEFT / RIGHT page)
    // Home's: an item drawn in its own way (a stat card) in a square of the slot in place of its box art; null, the box art.
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the stack holds the selection (Home's: not while a tablet's dock does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    val portrait = LocalPortrait.current
    // Derived: Home's lambda reads the selection, and only the flip of the answer should recompose this.
    val focused by remember(rowFocused) { derivedStateOf(rowFocused) }
    val grey = unselectedGreys(LocalUnselectedArt.current, focused)
    val focus = nxLitness(focused)
    val whole = LocalCarouselWhole.current
    val window = LocalWindowSize.current
    // The geometry is laid out for the left and mirrored for the right: the deeper side's inset, so it clears the camera either way.
    val gutter = nxPageInset().let { maxOf(it.start, it.end).value }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (games != null) {
            // A game list: the box art stack left of centre over the caller's picture, the caption to its right (every
            // family). The boxes fade out at the top and bottom edges; the fade masks the stack alone, so the picture
            // behind runs on to the body's edges.
            if (games.isEmpty()) return@BoxWithConstraints
            val bodyW = maxWidth.value
            val bodyH = maxHeight.value
            // The family is the screen's (the whole window), not the body's; a window not yet measured falls back to the body.
            val screenW = if (window.width.value > 0f) window.width.value else bodyW
            val screenH = if (window.height.value > 0f) window.height.value else bodyH
            val wheel = games.first().art == CarouselArt.WHEEL
            val g = (if (wheel) wheelStackGeometry(bodyW, bodyH, screenW, screenH, portrait, gutter, alignment)
                else backdropStackGeometry(bodyW, bodyH, screenW, screenH, portrait, gutter, alignment = alignment, wide = games.first().art == CarouselArt.MIX)).centredIn(bodyH)
            if (onPageRows != null) {
                val shown = stackPageItems(RowStyle.BACKDROP, g, bodyH)
                val report by rememberUpdatedState(onPageRows)
                LaunchedEffect(shown) { report(shown) }
            }
            // Each picture placed by its drawn height ([cutOutStackReach]): loaded, else its expected shape.
            val aspects = remember(games) {
                mutableStateMapOf<Int, Float>().apply { if (itemOverride != null) for (i in games.indices) if (itemOverride(i) != null) put(i, 1f) }
            }
            val known = CutOutAspects.cache
            val onAspect = remember(aspects) { { i: Int, a: Float -> if (aspects[i] != a) aspects[i] = a } }
            // A stat card in a Wheel stack: a Landscape card as wide as the slot, not a square of the short logo slot,
            // which leaves its words too small to read; the stack steps from the card as drawn.
            val statCardH = if (wheel) g.slotW / carouselCardAspect(CarouselArt.LANDSCAPE) else null
            NxStack(
                games.size, selectedIndex, g, RowStyle.BACKDROP,
                onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                layoutKey = layoutKey, dataKey = games,
                overSlot = { i -> statCardH != null && itemOverride?.invoke(i) != null },
                focus = focus,
                reach = { i ->
                    if (statCardH != null && itemOverride?.invoke(i) != null) StackReach(statCardH / 2, statCardH / 2)
                    else cutOutStackReach(g, aspects[i] ?: cutOutExpectedAspect(games[i]) { known[it] })
                },
                // The unselected boxes in greyscale, as the row's ([backdropSaturation]).
                item = { i, _, distance ->
                    val override = itemOverride?.invoke(i)
                    // A Wheel stack's stat card, past the short slot: outside the greyscale layer, which would cut it (a
                    // text card is never greyed).
                    if (override != null && statCardH != null) {
                        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                            Box(Modifier.requiredSize(g.slotW.dp, statCardH.dp)) { override() }
                        }
                        return@NxStack
                    }
                    Box(Modifier.matchParentSize().nxSaturation(BOX_SHADOW_REACH) { if (grey && !whole(i)) backdropFocusSaturation(distance(), focus()) else 1f }, contentAlignment = Alignment.Center) {
                        if (override != null) Box(Modifier.fillMaxHeight().aspectRatio(1f)) { override() } else BoxArt(games[i]) { onAspect(i, it) }
                    }
                },
                overlay = { StackCaption(
                    captionTitle(), captionInfo(), g, bodyW, bodyH, shadow = true,
                    alignment = alignment,
                    badge = captionBadge(),
                    upright = stackPortraitFamily(screenW, screenH, portrait),
                ) },
            )
            return@BoxWithConstraints
        }
        val count = tiles.size
        if (count == 0) return@BoxWithConstraints
        val slot = backdropSlot(false, tiles)
        // A console's count is part of its footprint: measured, so the gaps hold at any UI and font scale.
        val countLine = stackCountLine(tiles, countLineDp())
        val g = mainMenuStackGeometry(slot, maxWidth.value, maxHeight.value, portrait, gutter, countLine, smallScreen())
            .centredIn(maxHeight.value)
        if (g.slotW <= 1f || g.slotH <= 1f) return@BoxWithConstraints
        // Consoles: each logo's height as drawn in its slot, so the step to the next one is from the logo and count drawn;
        // with its controller (Layouts → Consoles background), the selection's step is from the pad as drawn ([withPad]).
        val reaches = if (slot != BackdropSlot.LOGO) null else tiles.map { t ->
            val logo = t as? GridTile.Logo
            val res = logo?.res
            val base = if (res == null) StackReach(g.slotH / 2, g.slotH / 2)
                else key(res) { logoReach(logoDrawnHeight(g.slotW, g.slotH, logoAspect(res)), countLine) }
            val pad = logo?.pad
            if (pad == null) base else base.withPad(stackPadBox(g.slotH, base), padAspect(pad))
        }
        // Consoles with their controllers: the pads beside the selection decoded ahead, at the stack's pad box.
        if (slot == BackdropSlot.LOGO) {
            val pads = remember(tiles) { tiles.map { (it as? GridTile.Logo)?.pad } }
            PrefetchPads(pads, selectedIndex, (g.slotH * PAD_W_K).dp, (g.slotH * PAD_H_K).dp, CAROUSEL_PAD_DECODE_SHARE)
        }
        val itemRow = g.asItemRow()
        val k = backdropContentScale(itemRow, slot, portrait && slot != BackdropSlot.LOGO)   // a console: the row's slot, so its scale
        val toolNameSp = backdropToolNameSp(itemRow, k, slot)
        NxStack(
            count, selectedIndex, g, RowStyle.BACKDROP,
            onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            layoutKey = layoutKey, dataKey = tiles, marks = true,
            reach = reaches?.let { r -> { i: Int -> r[i] } },
            sideAlpha = if (fadesFurther(slot)) ::mainMenuSideAlpha else null,
            item = { i, _, distance ->
                SlotTile(
                    tiles[i], k, g.slotW, scale = { stackItem(RowStyle.BACKDROP, distance(), g).scale }, toolLines = backdropToolNameLines(slot), toolNameSp = toolNameSp,
                    toolNamePad = backdropToolNamePad(slot), toolSplit = slot == BackdropSlot.TOOL, toolGap = backdropToolGap(slot),
                    pad = reaches?.get(i)?.let { r -> PadFrame(stackPadBox(g.slotH, r)) { padAlpha(distance()) } },
                    lit = { slotLitness(distance()) },   // the selected item in the accent
                )
            },
        )
    }
}
