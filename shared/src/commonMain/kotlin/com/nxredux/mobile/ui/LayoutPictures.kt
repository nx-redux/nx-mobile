package com.nxredux.mobile.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.allDrawableResources
import com.nxredux.mobile.shared.res.onboarding_switcher_full
import com.nxredux.mobile.shared.res.onboarding_switcher_list
import com.nxredux.mobile.shared.res.onboarding_tab_collections_carousel
import com.nxredux.mobile.shared.res.onboarding_tab_collections_grid
import com.nxredux.mobile.shared.res.onboarding_tab_collections_list
import com.nxredux.mobile.shared.res.onboarding_games_backdrop
import com.nxredux.mobile.shared.res.onboarding_games_backdrop_vertical_left
import com.nxredux.mobile.shared.res.onboarding_games_backdrop_vertical_right
import com.nxredux.mobile.shared.res.onboarding_games_carousel
import com.nxredux.mobile.shared.res.onboarding_games_carousel_vertical_left
import com.nxredux.mobile.shared.res.onboarding_games_carousel_vertical_right
import com.nxredux.mobile.shared.res.onboarding_games_grid
import com.nxredux.mobile.shared.res.onboarding_games_list
import com.nxredux.mobile.shared.res.onboarding_games_minimal
import com.nxredux.mobile.shared.res.onboarding_tab_collections_minimal
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_minimal
import com.nxredux.mobile.shared.res.onboarding_tab_home_minimal
import com.nxredux.mobile.shared.res.onboarding_tab_home_minimal_nostats
import com.nxredux.mobile.shared.res.onboarding_tab_tools_minimal
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_background
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_none
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_vertical
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_vertical_background
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_vertical_none
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_grid
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_list
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_list_background
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_list_none
import com.nxredux.mobile.shared.res.onboarding_tab_home_carousel
import com.nxredux.mobile.shared.res.onboarding_tab_home_carousel_nostats
import com.nxredux.mobile.shared.res.onboarding_tab_home_grid_nostats
import com.nxredux.mobile.shared.res.onboarding_tab_home_list_nostats
import com.nxredux.mobile.shared.res.onboarding_tab_home_grid
import com.nxredux.mobile.shared.res.onboarding_tab_home_list
import com.nxredux.mobile.shared.res.onboarding_tab_tools_carousel
import com.nxredux.mobile.shared.res.onboarding_tab_tools_grid
import com.nxredux.mobile.shared.res.onboarding_tab_tools_list
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.NxListFooter
import com.nxredux.mobile.ui.nx.NxOptionsSidePad
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxOptionsList
import com.nxredux.mobile.ui.nx.nxOptionsFitHeight
import com.nxredux.mobile.ui.nx.LocalNxOptionText
import com.nxredux.mobile.ui.nx.nxOptionsRowHeight
import com.nxredux.mobile.ui.nx.NxListPitch
import com.nxredux.mobile.ui.nx.NxPageTitle
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListInset
import org.jetbrains.compose.resources.DrawableResource
import com.nxredux.mobile.ui.nx.pageInView
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.useExistingImageAsPlaceholder
import coil3.request.ImageRequest
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background

/** A layout picture's width over height: a capture of the menu on a handheld's 4:3 screen, trimmed to 624 × 472. */
internal const val LAYOUT_PICTURE_AR = 624f / 472f
/** A preview picture's widest: a landscape page keeps it at a phone page's width. */
private val PREVIEW_MAX_WIDTH = 420.dp
/** Between a Layouts group's last row and its picture in the Settings rows block. */
private val LAYOUT_PICTURE_ROWS_GAP = 16.dp

/** A framed picture's height at [width]: the capture ([aspect] wide over high) inside a [mat] on each side. */
internal fun framedPictureHeight(width: Dp, aspect: Float, mat: Dp): Dp =
    if (width <= mat * 2) 0.dp else (width - mat * 2) / aspect + mat * 2   // no room for a capture: none

/** A preview picture's narrowest: under it the page shows none. */
private val PREVIEW_MIN_WIDTH = 140.dp

/** A picture's grey border, so a dark capture keeps its edge on the black page. */
private val PICTURE_BORDER = 1.5.dp

/** The black mat between a picture's border and the capture, so the capture's edge does not crowd it. */
private val PICTURE_MAT = 8.dp

/** The capture's own corners inside the mat. */
private val PICTURE_INNER_CORNER = 6.dp

/**
 * How tab [category] looks in [style] (List, Grid, Carousel or Minimal; the tabs have no Backdrop); Home with its stats strip or not
 * ([stats]); a Carousel stood on end ([vertical]; only Consoles' turns). A List or Carousel Consoles tab
 * as Layouts → Consoles background ([art]) draws it: its controllers, a console's bg.png, or neither.
 */
internal fun tabPicture(
    category: MenuCategory, style: MenuStyle, stats: Boolean = true, vertical: Boolean = false, art: ConsoleArt = ConsoleArt.CONTROLLER,
): DrawableResource =
    if (style == MenuStyle.MINIMAL) minimalTabPicture(category, stats)
    else if (!vertical || style != MenuStyle.CAROUSEL) horizontalTabPicture(category, style, stats, art) else when (category) {
        MenuCategory.CONSOLES, MenuCategory.GAMES -> byArt(
            art, Res.drawable.onboarding_tab_consoles_carousel_vertical, Res.drawable.onboarding_tab_consoles_carousel_vertical_background,
            Res.drawable.onboarding_tab_consoles_carousel_vertical_none,
        )
        // Only Consoles' Carousel stands on end ([com.nxredux.mobile.settings.MenuStyles.tabTurns]).
        MenuCategory.HOME, MenuCategory.COLLECTIONS, MenuCategory.TOOLS, MenuCategory.APPS -> horizontalTabPicture(category, style, stats, art)
    }

/** A Minimal tab: its names alone (no art, so no orientation or Consoles background); Home with its stats strip or not. */
private fun minimalTabPicture(category: MenuCategory, stats: Boolean): DrawableResource = when (category) {
    MenuCategory.HOME -> if (stats) Res.drawable.onboarding_tab_home_minimal else Res.drawable.onboarding_tab_home_minimal_nostats
    MenuCategory.CONSOLES, MenuCategory.GAMES -> Res.drawable.onboarding_tab_consoles_minimal
    MenuCategory.COLLECTIONS -> Res.drawable.onboarding_tab_collections_minimal
    MenuCategory.TOOLS, MenuCategory.APPS -> Res.drawable.onboarding_tab_tools_minimal
}

private fun horizontalTabPicture(category: MenuCategory, style: MenuStyle, stats: Boolean, art: ConsoleArt): DrawableResource = when (category) {
    MenuCategory.HOME -> if (stats) pick(style, Res.drawable.onboarding_tab_home_list, Res.drawable.onboarding_tab_home_grid, Res.drawable.onboarding_tab_home_carousel)
        else pick(style, Res.drawable.onboarding_tab_home_list_nostats, Res.drawable.onboarding_tab_home_grid_nostats, Res.drawable.onboarding_tab_home_carousel_nostats)
    MenuCategory.CONSOLES, MenuCategory.GAMES -> pick(
        style,
        byArt(art, Res.drawable.onboarding_tab_consoles_list, Res.drawable.onboarding_tab_consoles_list_background, Res.drawable.onboarding_tab_consoles_list_none),
        Res.drawable.onboarding_tab_consoles_grid,   // the Grid has no controllers or background
        byArt(art, Res.drawable.onboarding_tab_consoles_carousel, Res.drawable.onboarding_tab_consoles_carousel_background, Res.drawable.onboarding_tab_consoles_carousel_none),
    )
    MenuCategory.COLLECTIONS -> pick(style, Res.drawable.onboarding_tab_collections_list, Res.drawable.onboarding_tab_collections_grid, Res.drawable.onboarding_tab_collections_carousel)
    MenuCategory.TOOLS, MenuCategory.APPS -> pick(style, Res.drawable.onboarding_tab_tools_list, Res.drawable.onboarding_tab_tools_grid, Res.drawable.onboarding_tab_tools_carousel)
}

/** The Consoles picture for Layouts → Consoles background [art]: with the controllers, a console's bg.png, or neither. */
private fun byArt(art: ConsoleArt, controller: DrawableResource, background: DrawableResource, none: DrawableResource) = when (art) {
    ConsoleArt.CONTROLLER -> controller
    ConsoleArt.BACKGROUND -> background
    ConsoleArt.NONE -> none
}

private fun pick(style: MenuStyle, list: DrawableResource, grid: DrawableResource, carousel: DrawableResource) = when (style) {
    MenuStyle.LIST -> list
    MenuStyle.GRID -> grid
    else -> carousel
}

/** How a game list looks in [style]; a Carousel or Backdrop stood on end ([vertical]), on the left or the [right]. */
internal fun gamesPicture(style: MenuStyle, vertical: Boolean = false, right: Boolean = false): DrawableResource = when (style) {
    MenuStyle.LIST -> Res.drawable.onboarding_games_list
    MenuStyle.MINIMAL -> Res.drawable.onboarding_games_minimal
    MenuStyle.GRID -> Res.drawable.onboarding_games_grid
    MenuStyle.CAROUSEL -> when {
        !vertical -> Res.drawable.onboarding_games_carousel
        right -> Res.drawable.onboarding_games_carousel_vertical_right
        else -> Res.drawable.onboarding_games_carousel_vertical_left
    }
    MenuStyle.BACKDROP -> when {
        !vertical -> Res.drawable.onboarding_games_backdrop
        right -> Res.drawable.onboarding_games_backdrop_vertical_right
        else -> Res.drawable.onboarding_games_backdrop_vertical_left
    }
}

/** A reference screen's width over height: the Nova's whole 4:3 screen. */
internal const val REFERENCE_PICTURE_AR = 4f / 3f

/**
 * [shot]'s reference screen (reference-screens/nx_nova, bundled as layout_ref_<name>): each tab in each layout (Home's
 * Carousel stood on end on either side, Consoles' on end; Collections' and Tools' never turn), a game list by layout,
 * orientation and art type; null where there is none (the Game Switcher).
 */
internal fun referencePictureName(shot: LayoutShot): String? = when (shot) {
    is LayoutShot.Tab -> {
        val tab = when (shot.category) {
            MenuCategory.HOME -> "home"
            MenuCategory.CONSOLES, MenuCategory.GAMES -> "consoles"
            MenuCategory.COLLECTIONS -> "collections"
            MenuCategory.TOOLS, MenuCategory.APPS -> "tools"
        }
        tab + "_" + when (shot.style) {
            MenuStyle.LIST -> "list"
            MenuStyle.GRID -> "grid"
            MenuStyle.MINIMAL -> "minimal"
            MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> when {
                tab != "home" && tab != "consoles" -> "carousel"
                !shot.vertical -> "carousel_horizontal"
                tab == "home" -> if (shot.right) "carousel_vertical_right" else "carousel_vertical_left"
                else -> "carousel_vertical"
            }
        }
    }
    is LayoutShot.Games -> when (shot.style) {
        MenuStyle.MINIMAL -> "game_list_minimal"
        MenuStyle.GRID -> "game_list_grid_" + if (shot.gridArt == GridArt.LANDSCAPE) "landscape" else "square"
        MenuStyle.LIST -> "game_list_list_" + referenceArt(shot.listArt)
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP ->
            "game_list_carousel_" + (if (!shot.vertical) "" else if (shot.right) "vertical_right_" else "vertical_left_") + referenceArt(shot.carouselArt)
    }
    else -> null
}

private fun referenceArt(art: CarouselArt): String = when (art) {
    CarouselArt.BOX3D -> "3d_box"
    CarouselArt.BOX2D -> "2d_box"
    CarouselArt.WHEEL -> "wheel"
    CarouselArt.MIX -> "mix"
    CarouselArt.SQUARE -> "square"
    CarouselArt.LANDSCAPE -> "landscape"
    CarouselArt.PORTRAIT -> "portrait"
}

private fun referenceArt(art: GameListArt): String = when (art) {
    GameListArt.SCREENSHOT -> "screenshot"
    GameListArt.MIX -> "mix"
    GameListArt.BOX3D -> "3d_box"
    GameListArt.BOX2D -> "2d_box"
    GameListArt.WHEEL -> "wheel"
    GameListArt.NONE -> "none"
}

/** Onboarding's picture of [shot] and its width over height: the reference screen where there is one, else its capture. */
internal fun onboardingPicture(shot: LayoutShot): Pair<DrawableResource, Float> =
    referencePictureName(shot)?.let { Res.allDrawableResources["layout_ref_$it"] }?.let { it to REFERENCE_PICTURE_AR }
        ?: (layoutShotPicture(shot) to LAYOUT_PICTURE_AR)


/**
 * [picture] ([aspect] its width over height) [width] wide in its black mat and grey ring, through the image loader at
 * the size drawn ([BundledPictureFetcher]). A new value's picture replaces the one shown only once it has decoded, so
 * stepping a row never shows an empty frame; the frame keeps its size while the first one decodes.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
private fun FramedPicture(picture: DrawableResource, aspect: Float, width: Dp) {
    val shape = RoundedCornerShape(12.dp)
    val context = LocalPlatformContext.current
    val inView = pageInView()
    val model = remember(picture, inView, context) {
        if (inView) ImageRequest.Builder(context).data(picture).useExistingImageAsPlaceholder(true).build() else null
    }
    Box(Modifier.width(width).background(Color.Black, shape).border(PICTURE_BORDER, LocalNxColors.current.hint.copy(alpha = 0.6f), shape).padding(PICTURE_MAT)) {   // role: the picture's frame ring, the pictures' grey softened
        AsyncImage(
            model = model, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().aspectRatio(aspect).clip(RoundedCornerShape(PICTURE_INNER_CORNER)),
        )
    }
}

/** [picture] framed as large as fits [maxWidth] × [maxHeight], its aspect kept; none narrower than [PREVIEW_MIN_WIDTH]. */
@Composable
internal fun FramedPictureFit(picture: DrawableResource, aspect: Float, maxWidth: Dp, maxHeight: Dp) {
    val width = minOf(maxWidth, (maxHeight - PICTURE_MAT * 2) * aspect + PICTURE_MAT * 2)
    if (width >= PREVIEW_MIN_WIDTH) FramedPicture(picture, aspect, width)
}

/** [picture] framed under a list's last row, scrolling with the rows, as a Layouts group's; none narrower than [PREVIEW_MIN_WIDTH]. */
internal fun layoutPictureFooter(picture: DrawableResource, aspect: Float): NxListFooter = NxListFooter(
    height = { w -> if (w >= PREVIEW_MIN_WIDTH) LAYOUT_PICTURE_ROWS_GAP + framedPictureHeight(w, aspect, PICTURE_MAT) else 0.dp },
) { w -> if (w >= PREVIEW_MIN_WIDTH) Box(Modifier.padding(top = LAYOUT_PICTURE_ROWS_GAP)) { FramedPicture(picture, aspect, w) } }

/**
 * A page of value rows with one picture of their current values (a Settings → Layouts group): the page [title], the
 * value [rows] right under it (B leaves), the [picture] ([aspect] its width over height; null: none) at the page's
 * width (up to [PREVIEW_MAX_WIDTH]). A wide landscape screen ([PREVIEW_WIDE_RATIO]: a 16:9 phone, not the Fold's
 * near-square one) puts the picture in a column of its own at the right, as large as that column takes it.
 * [touchRows]: the value rows' own list in place of the options rows (a Settings group's touch rows), given the room it may take
 * and, in the wide Settings rows block, the picture to draw under its last row (scrolling with the rows).
 */
@Composable
internal fun LayoutPreviewPage(
    title: String, rows: List<NxRow>, picture: DrawableResource?, aspect: Float, selected: Int, hints: List<Hint>,
    onSelect: (Int) -> Unit, onRow: (Int) -> Unit, onHint: (NxButton) -> Unit, modifier: Modifier = Modifier,
    touchRows: (@Composable (Modifier, NxListFooter?) -> Unit)? = null,
) {
    val portrait = LocalPortrait.current
    // [rowsMax]: the most the touch rows may take, so the picture under them keeps its room (they scroll past it).
    val text: @Composable (Modifier, Dp, NxListFooter?) -> Unit = { cap, rowsMax, footer -> Column(cap) {
        // The value rows, as the formats step draws them ("< value >" while selected); on a short page they scroll.
        val optionPitch = nxOptionsRowHeight(NxListPitch, LocalNxOptionText.current)   // Appearance → Text size
        if (touchRows != null) touchRows(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = rowsMax), footer)
        else NxOptionsList(
            rows, selected.takeIf { it < rows.size } ?: -1, onSelect, onRow, rowHeight = optionPitch, listText = NxTextSizes.listLabel(optionPitch),
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).height(nxOptionsFitHeight(rows, optionPitch)),
        )
    } }
    // Too little room left (a short page of many rows): no picture rather than a thumbnail.
    val framed: @Composable (Dp) -> Unit = { w -> if (picture != null && w >= PREVIEW_MIN_WIDTH) FramedPicture(picture, aspect, w) }
    // The picture under the touch rows, scrolling with them, [bleed] past the list's edges each side (start, end);
    // none when the picture is narrower than [PREVIEW_MIN_WIDTH].
    val footerOf: (Pair<Dp, Dp>) -> NxListFooter? = { bleed ->
        picture?.let {
            NxListFooter(
                bleedStart = bleed.first, bleedEnd = bleed.second,
                height = { w -> if (w >= PREVIEW_MIN_WIDTH) LAYOUT_PICTURE_ROWS_GAP + framedPictureHeight(w, aspect, PICTURE_MAT) else 0.dp },
            ) { w -> Box(Modifier.padding(top = LAYOUT_PICTURE_ROWS_GAP)) { framed(w) } }
        }
    }
    // The wide Settings stage's rows block ([LocalSettingsBlock]): the title its first line, the rows, then the picture
    // under them, part of the block: it scrolls with the rows. At the rows' width, or on a phone on its side the whole
    // room right of the sections ([SettingsBlockMode.pictureWidth], its right edge at the gutter); its aspect kept.
    LocalSettingsBlock.current?.let { block ->
        Column(modifier.fillMaxSize()) {
            SettingsRowsBlock(block, title, Modifier.weight(1f)) {
                if (touchRows != null) BoxWithConstraints {
                    // maxWidth: the pane; the list sits [NxOptionsSidePad] inside it on both sides.
                    val wide = block.pictureWidth
                    touchRows(
                        Modifier.fillMaxWidth(),
                        footerOf(if (wide == null) 0.dp to 0.dp else (wide - maxWidth + NxOptionsSidePad) to NxOptionsSidePad),
                    )
                }
                else Column {
                    // No touch rows: the options rows, the picture under them.
                    val optionPitch = nxOptionsRowHeight(NxListPitch, LocalNxOptionText.current)   // Appearance → Text size
                    NxOptionsList(
                        rows, selected.takeIf { it < rows.size } ?: -1, onSelect, onRow, rowHeight = optionPitch, listText = NxTextSizes.listLabel(optionPitch),
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).height(nxOptionsFitHeight(rows, optionPitch)),
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        if (maxWidth >= PREVIEW_MIN_WIDTH) footerOf(0.dp to 0.dp)?.content?.invoke(maxWidth)
                    }
                }
            }
            NxHintBar(hints, onHint = onHint)
        }
        return
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = !portrait && maxWidth / maxHeight >= PREVIEW_WIDE_RATIO
        val pageH = maxHeight
        val pageW = maxWidth
        val phoneUpright = settingsSizeClass() == SettingsSizeClass.PHONE_UPRIGHT
        // The plates' edge on both sides, as every Settings page: the rows' labels a row inset in, on the page inset.
        // Upright (the picture's maths below), no cutout on either side: one edge.
        val gutter = settingsPlateStart()
        val gutterEnd = settingsPlateEnd()
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(start = gutter, end = gutterEnd)) {
                NxPageTitle(title, bottom = 8.dp)
                if (wide) {
                    // Text and rows at the left, the picture at the right, each half the width.
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = pageContentBottom())) { text(Modifier, Dp.Infinity, null) }   // the rows' end on the hints' row
                        BoxWithConstraints(
                            Modifier.weight(1f).fillMaxHeight().padding(end = nxListInset(), bottom = pageContentBottom()),   // where it reaches the foot, right on the hints' row
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            framed(min(maxWidth, (maxHeight - PICTURE_MAT * 2) * aspect + PICTURE_MAT * 2))
                        }
                    }
                } else if (phoneUpright && touchRows != null) {
                    // A phone held upright (a Settings group): the picture across the screen inside the gutters, under the
                    // rows and scrolling with them, its aspect kept.
                    val picW = settingsLayoutPictureWidth(SettingsSizeClass.PHONE_UPRIGHT, pageW, 0.dp, gutter) ?: pageW
                    val bleed = (picW - (pageW - gutter * 2 - NxOptionsSidePad * 2)) / 2
                    text(Modifier.weight(1f).padding(bottom = pageContentBottom()), Dp.Infinity, footerOf(bleed to bleed))
                } else {
                    // Landscape (the Fold's near-square pane): the rows at most [PREVIEW_ROWS_SHARE] of the height, the picture the rest.
                    text(if (portrait) Modifier else Modifier.fillMaxWidth(), if (portrait) Dp.Infinity else pageH * PREVIEW_ROWS_SHARE, null)
                    // The picture at the page's width (inset), smaller when the rows leave less height; the room left stays below.
                    BoxWithConstraints(
                        Modifier.fillMaxWidth().weight(1f).padding(start = nxListInset(), end = nxListInset(), top = 16.dp, bottom = pageContentBottom()),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        framed(min(min(maxWidth, PREVIEW_MAX_WIDTH), ((maxHeight - PICTURE_MAT * 2) * aspect + PICTURE_MAT * 2).coerceAtLeast(0.dp)))
                    }
                }
            }
            NxHintBar(hints, onHint = onHint)
        }
    }
}

/** In landscape with the picture under the rows, the touch rows' most share of the page's height (they scroll past it). */
private const val PREVIEW_ROWS_SHARE = 0.5f

/** A landscape page at least this much wider than tall lays the picture out beside the rows (a 16:9 phone, not the Fold). */
private const val PREVIEW_WIDE_RATIO = 1.5f

/** What a Layouts group's picture shows ([Screen.Settings.shot]): a tab in a layout, a game list in one, the title and hints, the Game Switcher. */
sealed interface LayoutShot {
    /**
     * [stats]: Home's stats strip shown (Layouts → Home stats); the other tabs have none. [vertical]: a Carousel stood on end.
     * [art]: Consoles' Layouts → Consoles background; the other tabs keep the default.
     */
    data class Tab(
        val category: MenuCategory, val style: MenuStyle, val stats: Boolean = true, val vertical: Boolean = false,
        val art: ConsoleArt = ConsoleArt.CONTROLLER,
        val right: Boolean = false,   // Home's Carousel stood on end on the right ([com.nxredux.mobile.settings.AppSettings.homeCarouselAlignment])
    ) : LayoutShot
    /**
     * [vertical]: a Carousel or Backdrop stood on end; [right]: then on the right (Layouts → Games → Orientation). The
     * art types pick onboarding's reference screen ([referencePictureName]); Settings' capture has one per layout.
     */
    data class Games(
        val style: MenuStyle, val vertical: Boolean = false, val right: Boolean = false,
        val carouselArt: CarouselArt = CarouselArt.DEFAULT, val gridArt: GridArt = GridArt.DEFAULT, val listArt: GameListArt = GameListArt.DEFAULT,
    ) : LayoutShot
    data class Switcher(val layout: SwitcherLayout) : LayoutShot
}

/**
 * [shot]'s picture: the tab, game list or Game Switcher capture of its layout.
 */
internal fun layoutShotPicture(shot: LayoutShot): DrawableResource = when (shot) {
    is LayoutShot.Tab -> tabPicture(shot.category, shot.style, shot.stats, shot.vertical, shot.art)
    is LayoutShot.Games -> gamesPicture(shot.style, shot.vertical, shot.right)
    is LayoutShot.Switcher -> when (shot.layout) {
        SwitcherLayout.FULL -> Res.drawable.onboarding_switcher_full
        SwitcherLayout.LIST -> Res.drawable.onboarding_switcher_list
    }
}
