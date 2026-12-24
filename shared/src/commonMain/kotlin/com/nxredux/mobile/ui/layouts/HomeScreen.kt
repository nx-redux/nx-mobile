package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.NO_STATS
import com.nxredux.mobile.ui.abstractAccentArtUrl
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.games.HomePictures
import com.nxredux.mobile.ui.games.NX_CARD_CORNER
import com.nxredux.mobile.ui.games.NX_DRAIN_EDGE
import com.nxredux.mobile.ui.games.gamePictures
import com.nxredux.mobile.ui.games.nxDrain
import com.nxredux.mobile.ui.games.nxLitness
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells
import com.nxredux.mobile.ui.menuBarHeight
import com.nxredux.mobile.ui.menuEdge
import com.nxredux.mobile.ui.pad.LocalInSkin
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.splitWindow
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.games.homePickMark
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import org.jetbrains.compose.resources.painterResource

private const val NOTHING_PLAYED = "Nothing played yet"
internal const val PICK_A_GAME = "Pick a game"
/**
 * Whether the Grid Home lays out as the portrait type: a portrait screen, or a pad skin's near-square glass (the folded
 * Fold upright), too narrow for the pinned games beside Continue: Continue across the page, the pins under it.
 */
@Composable
internal fun homeGridPortrait(): Boolean {
    if (LocalPortrait.current) return true
    if (!LocalInSkin.current) return false
    val glass = splitWindow()
    return glass.width.value < glass.height.value * GRID_SKIN_SIDEWAYS_ASPECT
}

@Composable
internal fun BoxWithConstraintsScope.homeFrameHere(squareIsPortrait: Boolean = false): HomeFrame? {
    val w = maxWidth.value
    val h = maxHeight.value
    if (w <= 0f || h <= 0f) return null
    val portrait = if (squareIsPortrait) homeGridPortrait() else LocalPortrait.current
    val inset = nxPageInset()
    return HomeFrame(
        w, h, portrait, insetStart = inset.start.value, insetEnd = inset.end.value, inSkin = LocalInSkin.current,
        edge = menuEdge().value, hints = LocalBottomHints.current, smallFacts = smallScreen(), nameLine = !LocalDualMenu.current,
        topRow = LocalTopRow.current, row = menuBarHeight().value, fontScale = LocalDensity.current.fontScale,
    )
}

internal class HomePageContext(
    val frame: HomeFrame,
    val u: HomeUnits,
    val tv: Boolean,
    val end: Int,
    val items: List<MainRow>,
    val strip: List<Int>,
    val stats: HomeStats,
    val monthCells: List<HomeMonthCell>,
    val mostPictures: HomePictures,
    val parkedSelection: () -> Int,
) {
    val hasTools: Boolean get() = strip.isNotEmpty()
}

/**
 * Shared frame for all Home layouts: measures [HomeFrame], computes units and the items/strip split,
 * parks focus on the last non-strip item while the strip is focused, and draws [HomeDock] or [HomeToolsStrip].
 */
@Composable
internal fun HomePageShell(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, layoutKey: Any? = null,
    adjustFrame: @Composable (HomeFrame) -> HomeFrame = { it },
    overlay: @Composable BoxScope.(HomePageContext) -> Unit = {},
    content: @Composable BoxScope.(HomePageContext) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val base = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        val frame = adjustFrame(base)
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val tv = u.face == HomeFace.TV
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val items = remember(rows, end) { rows.take(end) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        val parked = remember { intArrayOf(0) }
        val parkedSelection = remember(items) {
            {
                val s = selection()
                if (s in items.indices) s.also { parked[0] = it }
                else parked[0].coerceIn(0, (items.size - 1).coerceAtLeast(0))
            }
        }
        val stats = view.stats ?: NO_STATS
        val monthCells = remember(stats) { homeMonthCells(stats.days, stats.monthDays) }
        val mostPictures = remember(view.top, frame.portrait) {
            view.top?.let { gamePictures(it, null, frame.portrait) } ?: HomePictures(emptyList(), null)
        }
        val ctx = HomePageContext(frame, u, tv, end, items, strip, stats, monthCells, mostPictures, parkedSelection)
        content(ctx)
        if (tv) HomeDock(rows, end, view, stats, monthCells, mostPictures.urls.firstOrNull(), selection, u, onSelect, onOpen, onLongPress)
        else HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
        overlay(ctx)
    }
}

/** List Home's Pick a game card: a Carousel card's look ([NxMenuTile]), not a tile's, as the list's row is the selection. */
private fun Modifier.homeCardFrame(colors: NxColors): Modifier {
    val shape = RoundedCornerShape(NX_CARD_CORNER.dp)
    return clip(shape).background(colors.background).border(NX_DRAIN_EDGE, colors.inkEdge, shape)
}

@Composable
internal fun PickCard(lit: Boolean, cardH: Float, modifier: Modifier) {
    val colors = LocalNxColors.current
    val url = remember(colors.accent) { abstractAccentArtUrl(colors.accent.toArgb() and 0xFFFFFF) }
    val litness = nxLitness(lit)
    Box(modifier) {
        Box(Modifier.fillMaxSize().homeCardFrame(colors), contentAlignment = Alignment.Center) {
            InView { AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().nxDrain(litness)) }
            Image(
                painterResource(homePickMark), contentDescription = null, contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.listText.copy(alpha = HOME_MARK_ALPHA)),   // role: Pick card watermark mark
                // Mark occupies 41% of the box, so exceeding a narrow card width is clipped cleanly.
                modifier = Modifier.requiredSize(homeMarkBox(cardH).dp),
            )
            PickText()
        }
    }
}

@Composable
private fun PickText() {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val shadow = Shadow(Color.Black.copy(alpha = PICK_TEXT_SHADOW_ALPHA), Offset(0f, 1f), 8f)   // role: Pick card text shadow
    @Composable fun line(text: String, color: Color, size: TextUnit) = Text(
        text, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = NxTextSizes.line(size), textAlign = TextAlign.Center, shadow = shadow),
    )
    Column(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        line(PICK_A_GAME, colors.listText, NxTextSizes.cardTitleLarge)
        line(NOTHING_PLAYED, colors.hint, NxTextSizes.cardSmall)
    }
}

private const val PICK_TEXT_SHADOW_ALPHA = 0.6f
