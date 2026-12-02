package com.nxredux.mobile.ui.nx

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Home's discovery shelves, in page order, with their labels. */
enum class HomeShelf(val label: String) { NEW("New"), NOT_STARTED("Not started"), PICK_UP("Pick up again"), MOST_PLAYED("Most played") }

/** Above the top section and below the Pinned row: the mockup's 52 dp page padding less the 44 dp bar it sits under. */
internal const val HOME_PAGE_MARGIN = 8f
private const val RING_ROOM = NX_TILE_RING   // clear above and below the tiles, for the selected game's ring
/** Home's tiles' start, dp from the body's left: the page inset on that side ([HomeFrame.insetStart]). */
internal fun homeInsetStart(f: HomeFrame): Float = f.insetStart ?: pageInset(f.portrait)

/** Home's tiles' end, dp from the body's right ([HomeFrame.insetEnd]). */
internal fun homeInsetEnd(f: HomeFrame): Float = f.insetEnd ?: pageInset(f.portrait)

/**
 * Home's body as last laid out: [w] × [h] dp between the bars, the [portrait] type, and the menu area's [menuRatio].
 * A hidden hint bar keeps its room, so it is never in [h].
 * [textScale]: the system font scale the text is drawn at; the strip's line boxes grow with it ([homeStripLineH]).
 * [stripScale]: Appearance → Text size's scale of the strip's text ([nxTextScale]): its ink (and so its centring)
 * follows it; its line boxes, and so the top section, do not.
 * [titleHidden]: no tab row at the body's top (the main menu's tabs are at the bottom), so its [MENU_TAB_ROW_HEIGHT] is
 * in [h], at the top: the stats header takes it.
 * [statsHidden]: the stats strip is drawn elsewhere (in a header over this body, [homeStatsHeader]).
 * [insetStart] / [insetEnd]: the page's side insets, dp ([nxPageInset], the camera cutout counted); null: [pageInset].
 * [inSkin]: the menu is drawn on a pad skin's glass ([LocalInSkin]): never the TV face ([homeUnits]).
 */
data class HomeFrame(
    val w: Float, val h: Float, val portrait: Boolean, val menuRatio: Float? = null, val textScale: Float = 1f,
    val titleHidden: Boolean = false, val statsHidden: Boolean = false, val stripScale: Float = 1f,
    val insetStart: Float? = null, val insetEnd: Float? = null, val inSkin: Boolean = false,
)

/** The top tab row's room Home's body takes with none there ([HomeFrame.titleHidden]). */
private val HOME_TITLE_ROOM = MENU_TAB_ROW_HEIGHT.value

/**
 * Home with no tab row at its top (Grid, Carousel and List): the stats strip goes in a header in that row's place,
 * [height] dp tall (at least the tab row's, more when the strip's [lines] need it), its lines [stripTop] dp from its top,
 * centred. Grid's header stays put over its scrolling page. The page below is laid out in [body], as under a tab row
 * with the strip hidden.
 */
internal data class HomeStatsHeader(val height: Float, val lines: Int, val stripTop: Float, val body: HomeFrame)

/**
 * [HomeStatsHeader] for Home's frame [f] and the strip's [stripLines] (0: none), at least [minHeight] tall; null with a
 * tab row at the top.
 */
internal fun homeStatsHeader(f: HomeFrame, stripLines: Int, minHeight: Float = MENU_TAB_ROW_HEIGHT.value): HomeStatsHeader? {
    if (!f.titleHidden) return null
    val lines = homeStripLinesShown(f, stripLines)
    val block = if (lines == 0) 0f else (lines - 1) * homeStripPitch(f) + homeStripLineH(f)
    val height = max(minHeight, block + 2 * HOME_GRID_HEADER_PAD)
    return HomeStatsHeader(height, lines, (height - block) / 2, f.copy(h = f.h - height, titleHidden = false, statsHidden = true))
}

/** The least room above and below the header's strip. */
internal const val HOME_GRID_HEADER_PAD = 4f

/** The strip lines laid out on [f]: none while the strip is drawn elsewhere ([HomeFrame.statsHidden]). */
internal fun homeStripLinesShown(f: HomeFrame, stripLines: Int): Int = if (f.statsHidden) 0 else stripLines

private const val HOME_STRIP_TOP = 2f        // the strip's room over its lines in topY
private const val HOME_STRIP_LINE_GAP = 2f

/** The stats strip's type: [sp] text on [lineH] dp line boxes. The composable and [homeStatsHeader] both read it. */
internal class HomeStripType(val sp: Float, val lineH: Float)

/** The strip's type at a text scale of 1: 14 sp on 18 dp lines, on both types. */
internal val HOME_STRIP_TYPE = HomeStripType(sp = 14f, lineH = 18f)

/**
 * The strip's line box on [f]: [HOME_STRIP_TYPE]'s times its text scale, never under 18 dp. A smaller system font
 * shrinks the text inside the box; a larger one grows the box with it, so nothing clips.
 */
internal fun homeStripLineH(f: HomeFrame): Float = HOME_STRIP_TYPE.lineH * max(1f, f.textScale)

/** The top section's top on [f] with the strip's [stripLines]: under the strip's lines and the margin, else the margin alone. */
private fun homeTopY(f: HomeFrame, stripLines: Int): Float =
    if (stripLines > 0) HOME_STRIP_TOP + stripLines * homeStripLineH(f) + (stripLines - 1) * HOME_STRIP_LINE_GAP + HOME_PAGE_MARGIN else HOME_PAGE_MARGIN

/**
 * The bundled MiSans Latin SemiBold's visible text, per em: the cap-top (digits 769/1000, capitals 755) above the
 * baseline and the descent (g 239, y and p 225) below it.
 */
internal const val HOME_FONT_CAP = 0.77f
internal const val HOME_FONT_DESC = 0.24f

/**
 * The room round the two strip lines' ink, as a multiple of the room between them (the first line's descent to the
 * second's cap-top), so the two lines read as one block. Set for no tab row at the top, the tighter case; with one there the
 * room above and below grows and the lines stay put. A ratio rather than an em size, so it holds at any text scale.
 */
private const val HOME_STRIP_ROUND_TO_BETWEEN = 2f

/** The strip's visible text height on [f], cap-top to descent ([HOME_FONT_CAP] + [HOME_FONT_DESC]), dp. */
private fun homeStripInkH(f: HomeFrame): Float = (HOME_FONT_CAP + HOME_FONT_DESC) * HOME_STRIP_TYPE.sp * f.textScale * f.stripScale

/**
 * From one strip line box's top to the next's, dp: the ink plus the room between the lines. The free room round two
 * lines with no tab row at the top (from the body's top to Continue's ring) is shared 2 : 1 : 2 above, between and below
 * ([HOME_STRIP_ROUND_TO_BETWEEN]). The boxes may overlap; they draw no background. [homeTopY] still reserves
 * [HOME_STRIP_LINE_GAP] between the boxes; what the tighter lines save goes round the block.
 */
internal fun homeStripPitch(f: HomeFrame): Float {
    val ink = homeStripInkH(f)
    val free = homeTopY(f, 2) - NX_TILE_RING - 2 * ink
    return ink + free / (2 * HOME_STRIP_ROUND_TO_BETWEEN + 1)
}

/** Home's caption fade (Continue, a lit pinned game) covers the card's bottom 80%. */
internal const val HOME_CAPTION_SHARE = 0.8f
private const val HOME_CAPTION_EDGE = 0.92f   // its alpha at the bottom edge
private const val HOME_CAPTION_POWER = 3f     // eased: dark further up than the Grid's linear one

/**
 * Home's caption fade of [ground] over the element's bounds (size it to [HOME_CAPTION_SHARE] of the card): the Continue
 * card's and a lit pinned game's, one fade for both ([nxEasedFade]: edge 0.92, power 3, 20 stops).
 */
internal fun Modifier.homeCaptionFade(ground: Color): Modifier = nxEasedFade(ground, HOME_CAPTION_EDGE, power = HOME_CAPTION_POWER)

/** Continue's picture zoom: 1.15× over its Crop fill, so a game's black screen border falls outside the card. */
internal const val HOME_CONTINUE_ZOOM = 1.15f
/** The zoom's pivot, (0.5, 0.4) of the card: the same point the Crop frames the picture at (40% from the top). */
internal const val HOME_CONTINUE_PIVOT_X = 0.5f
internal const val HOME_CONTINUE_PIVOT_Y = 0.4f

/**
 * Pick a game's NX mark box: the square the 108-unit mark is drawn in (contain), so the drawn mark (44.13 units with
 * its strokes) is 60% of the card's [cardH].
 */
internal fun homeMarkBox(cardH: Float): Float = 0.6f * cardH * 108f / 44.13f

/** The mark's alpha: the ink at 10%. */
internal const val HOME_MARK_ALPHA = 0.10f

/** A Home title tile's name: its line height, times its size (the tiles' text line height). */
private const val HOME_TITLE_LINE = 1.15f

/**
 * The room a lit Home title tile keeps free at its bottom for its caption: the info line's 14 dp line (times [scale],
 * the text scale) and 8 more, so the centred name never runs into it.
 */
internal fun homeTitleCaptionRoom(scale: Float): Float = 14f * scale + 8f

/**
 * How many lines a Home title tile's name at [titleSp] (times [scale]) takes in a tile [tileH] tall, less [captionRoom]
 * at the bottom ([homeTitleCaptionRoom] when lit with its info line): as many as fit, at most [maxLines], at least one.
 */
internal fun homeTitleLines(tileH: Float, titleSp: Float, captionRoom: Float, maxLines: Int, scale: Float = 1f): Int =
    min(maxLines, floor((tileH - captionRoom) / (titleSp * HOME_TITLE_LINE * scale) + 1e-4f).toInt()).coerceAtLeast(1)

/**
 * How far up a Home caption (Continue, a pinned game) may reach, of the card's height: its top at 52% keeps the
 * text inside the [homeCaptionFade] (the bottom 80%, so 65% of the way up it) where it is still at least 0.35 dark at
 * the very top of a wrapped name, darker down its lines; the wrapped name also carries [titleShadow]. The Fold cover's
 * 114 dp pins just hold 2 lines over the 13 sp info line (58 of 59.3 dp).
 */
internal const val HOME_CAPTION_WRAP_SHARE = 0.52f

/**
 * How many lines a Home caption's title takes in a card [cardH] dp tall: the title's line is [titleLine] dp and
 * everything under it (the gaps, the info and subtitle lines, the bottom padding) [below] dp, all at the drawn text
 * scale. As many as keep the bottom-anchored block within [HOME_CAPTION_WRAP_SHARE] of the card, at most [maxLines] (2),
 * at least one: a short card keeps the one ellipsized line.
 */
internal fun homeCaptionTitleLines(cardH: Float, titleLine: Float, below: Float, maxLines: Int = 2): Int {
    if (titleLine <= 0f) return 1
    return min(maxLines, floor((HOME_CAPTION_WRAP_SHARE * cardH - below) / titleLine + 1e-4f).toInt()).coerceAtLeast(1)
}

/** A game's info on Home: signed out of RetroAchievements, no achievement data (the count, the next goal) anywhere. */
internal fun homeInfo(lines: List<InfoLine>, signedIn: Boolean): List<InfoLine> =
    if (signedIn) lines else lines.filter { it.kind != InfoKind.ACHIEVEMENTS && it.kind != InfoKind.NEXT }

/** Only the TIME segment ("Yesterday, 1h 12m total"): Home's captions (Continue, the pinned games) carry no achievements or next goal. */
internal fun timeOnly(info: List<InfoLine>): List<InfoLine> = info.filter { it.kind == InfoKind.TIME }
