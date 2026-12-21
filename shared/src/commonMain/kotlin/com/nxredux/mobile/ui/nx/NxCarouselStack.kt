package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.InfoLine

/**
 * A game list's Carousel, orientation Vertical: the horizontal Carousel's tiles ([NxMenuTile], the selected one lit, the
 * neighbours scaled and darkened as [NxCarousel]'s) stood on end ([NxStack]) on the plain background, the top and bottom
 * edges fading. The same arguments as [NxCarousel], so a call site switches on one word. The stack sits left of centre
 * ([carouselStackGeometry]) with the caption to its right ([StackCaption]: name at 18 sp, time row and trophy row, no
 * text shadow); [alignment] RIGHT mirrors the two (Layouts → Vertical alignment).
 */
@Composable
fun NxCarouselStack(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>,
    captionBadge: () -> String? = { null },   // a pill after the caption's name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    onPageRows: ((Int) -> Unit)? = null,   // the items one screen shows (a game list's LEFT / RIGHT page)
    drained: Boolean = false,   // as Grid Home: no ring, the selected tile in colour, the rest grey ([NxMenuTile]'s drained)
    cardAspect: Float = 1f,   // the card's shape ([carouselCardAspect]), inside the wide card's room
    // Home's: an item drawn in its own way (a stat card) in its card's place; null, the tile.
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the stack holds the selection (Home's: not while its bottom row does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    val window = LocalWindowSize.current
    // Derived: Home's lambda reads the selection, and only the flip of the answer should recompose an item.
    val focusedNow = remember(rowFocused) { derivedStateOf(rowFocused) }
    // The geometry is laid out for the left and mirrored for the right: the deeper side's inset, so it clears the camera either way.
    val inset = nxPageInset().let { maxOf(it.start, it.end).value }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (tiles.isEmpty()) return@BoxWithConstraints
        val bodyW = maxWidth.value
        val bodyH = maxHeight.value
        // The family is the screen's (the whole window), not the body's; a window not yet measured falls back to the body.
        val screenW = if (window.width.value > 0f) window.width.value else bodyW
        val screenH = if (window.height.value > 0f) window.height.value else bodyH
        val g = carouselStackGeometry(bodyW, bodyH, screenW, screenH, portrait, gutter = inset, alignment = alignment, cardAspect = cardAspect)
            .centredIn(bodyH)
        if (g.slotW <= 1f || g.slotH <= 1f) return@BoxWithConstraints
        if (onPageRows != null) {
            val shown = stackPageItems(RowStyle.CAROUSEL, g, bodyH)
            val report by rememberUpdatedState(onPageRows)
            LaunchedEffect(shown) { report(shown) }
        }
        val itemRow = g.asItemRow()
        val logoInset = remember(itemRow) { rowLogoInset(itemRow) }
        val toolSize = carouselToolSize(itemRow)
        val nameSp = CARD_NAME_SIZE   // the horizontal Carousel's, both orientations
        val infoSp = nxStackInfoSize().value
        NxStack(
            tiles.size, selectedIndex, g, RowStyle.CAROUSEL,
            onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            layoutKey = layoutKey, dataKey = tiles,
            item = { i, selected, distance ->
                val override = itemOverride?.invoke(i)
                if (override != null) override()
                else {
                    val focused = focusedNow.value
                    CompositionLocalProvider(LocalDrainGrey provides unselectedGreys(LocalUnselectedArt.current, focused)) {
                        NxMenuTile(
                            tiles[i], lit = selected && focused, caption = false,
                            info = NoTileInfo, logoInset = logoInset, portrait = portrait,
                            modifier = Modifier.fillMaxSize(), toolSize = toolSize, drained = drained,
                        )
                    }
                }
                // The neighbour's black layer, on the tile's own rounded shape (the ring outside stays bright). Drained, the
                // greyscale dims the neighbours already.
                if (!drained) Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(NX_TILE_CORNER.dp))
                        .graphicsLayer { alpha = stackItem(RowStyle.CAROUSEL, distance(), g).dim }
                        .background(colors.background),
                )
            },
            overlay = {
                StackCaption(
                    captionTitle(), captionInfo(), g, bodyW, bodyH, shadow = false, nameSp = nameSp, infoSp = infoSp,
                    alignment = alignment,
                    badge = captionBadge(),
                    upright = stackPortraitFamily(screenW, screenH, portrait),
                )
            },
        )
    }
}
