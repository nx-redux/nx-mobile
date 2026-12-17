package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.offeredListArts
import com.nxredux.mobile.settings.offeredCarouselArts
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.LayoutGlyphSide
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.NxButton

/**
 * One choice of a game list's Layout dropdown: a game list style and, for Carousel, its orientation; a
 * vertical one, its [alignment] too (null: the choice leaves the stored alignment as it is).
 */
data class GameListLayout(val style: MenuStyle, val orientation: MenuOrientation, val label: String, val alignment: VerticalListAlignment? = null)

/** The choice's drawing in the Layout dropdown and on the Layout icon: a vertical one without an [GameListLayout.alignment] is centred. */
val GameListLayout.glyph: LayoutGlyphSpec
    get() = LayoutGlyphSpec(
        style, orientation == MenuOrientation.VERTICAL,
        when (alignment) {
            VerticalListAlignment.LEFT -> LayoutGlyphSide.LEFT
            VerticalListAlignment.RIGHT -> LayoutGlyphSide.RIGHT
            null -> LayoutGlyphSide.NONE
        },
    )

/**
 * A section of the game list's Layout panel, top to bottom; [label] is its heading (Layout) or its value row's name (the
 * rest).
 */
enum class LayoutSection(val label: String) { LAYOUT("Layout"), ORIENTATION("Orientation"), ART("Art type"), BACKDROP("Backdrop") }

/**
 * Where the pad is in the game list's Layout panel: the [index]th style cell of [LayoutSection.LAYOUT], or a value row
 * (its [index] unused).
 */
data class LayoutPanelItem(val section: LayoutSection, val index: Int = 0)

/** What the game lists use, as Layouts stores it: the panel's highlights and values read it. */
data class GameListLook(
    val style: MenuStyle, val orientation: MenuOrientation, val alignment: VerticalListAlignment, val art: CarouselArt, val gridArt: GridArt,
    val backdrop: Boolean, val listArt: GameListArt = GameListArt.DEFAULT,
    // The Art types the panel offers: the fetched ones (Tools → Artwork → Art to fetch) and the one in use.
    val arts: List<CarouselArt> = CarouselArt.entries, val listArts: List<GameListArt> = GameListArt.entries,
) {
    companion object {
        fun of(s: AppSettings) = GameListLook(
            s.gameListStyle, s.gameListOrientation, s.gameListVerticalAlignment, s.carouselArt, s.gameListGridArt, s.gameListBackdrop, s.gameListArt,
            s.offeredCarouselArts(s.carouselArt), s.offeredListArts(s.gameListArt),
        )
    }
}

/**
 * The Layout dropdown at a game list's title (touchscreens only): the four styles as glyph cells, then a value row per
 * option of the stored style: a Carousel's Orientation (not on two screens, whose list runs across), Art type and
 * Backdrop, the Grid's and the List's own Art type. Every change applies at once to Layouts → Game list style, Game lists orientation,
 * Vertical alignment, the style's Art type or Backdrop, so every game list follows.
 */
object GameListLayouts {
    val all: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    /** The Orientation row's values: a row, or the picture on end on either side. */
    val orientations: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical left", VerticalListAlignment.LEFT),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical right", VerticalListAlignment.RIGHT),
    )

    /** Every layout one by one for SELECT + Left / Right: the Carousel once per orientation and side ([orientations]). */
    val steps: List<GameListLayout> = carouselSteps(all)

    /** The step of [steps] the stored [style], [orientation] and [alignment] are (a row has no side; only a Carousel turns). */
    fun stepIndex(style: MenuStyle, orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        steps.indexOfFirst {
            it.style == style && (style != MenuStyle.CAROUSEL || it.orientation == orientation && (it.alignment == null || it.alignment == alignment))
        }.coerceAtLeast(0)

    val arts: List<CarouselArt> = CarouselArt.entries

    val gridArts: List<GridArt> = GridArt.entries

    val listArts: List<GameListArt> = GameListArt.entries

    /**
     * The style cell [index] as the panel draws it: the Carousel's in the stored orientation and side ([look]), across on
     * two screens ([dual]), so its glyph shows what the Orientation row picks.
     */
    fun cell(index: Int, look: GameListLook, dual: Boolean): GameListLayout {
        val choice = all[index]
        if (choice.style != MenuStyle.CAROUSEL || dual) return choice
        val o = orientations[orientationIndex(look.orientation, look.alignment)]
        return choice.copy(orientation = o.orientation, alignment = o.alignment)
    }

    /** A value row's values while the game lists' stored [style] is in use (Art type is the Grid's or the List's own under those styles). */
    fun values(section: LayoutSection, look: GameListLook): List<String> = when (section) {
        LayoutSection.LAYOUT -> all.map { it.label }
        LayoutSection.ORIENTATION -> orientations.map { it.label }
        LayoutSection.ART -> when (look.style) {
            MenuStyle.GRID -> gridArts.map { it.label }
            MenuStyle.LIST -> look.listArts.map { it.label }
            else -> look.arts.map { it.label }
        }
        LayoutSection.BACKDROP -> listOf("On", "Off")
    }

    /**
     * The panel's sections while the game lists' stored [style] is in use: the styles, then a Carousel's Orientation (not
     * on two screens), Art type and Backdrop, the Grid's and the List's Art type, nothing more for the rest.
     */
    fun sections(style: MenuStyle, dual: Boolean): List<LayoutSection> = when {
        style == MenuStyle.CAROUSEL && !dual -> LayoutSection.entries
        style == MenuStyle.CAROUSEL -> listOf(LayoutSection.LAYOUT, LayoutSection.ART, LayoutSection.BACKDROP)
        style == MenuStyle.GRID || style == MenuStyle.LIST -> listOf(LayoutSection.LAYOUT, LayoutSection.ART)
        else -> listOf(LayoutSection.LAYOUT)
    }

    /** Whether the panel shows [item] while [style] is stored: a style cell, or a value row of [sections]. */
    fun shows(item: LayoutPanelItem, style: MenuStyle, dual: Boolean): Boolean =
        item.section in sections(style, dual) && (item.section != LayoutSection.LAYOUT || item.index in all.indices)

    /** The value [section] has in use in [look]: the stored style, orientation with its alignment, the style's art type, Backdrop. */
    fun inUse(section: LayoutSection, look: GameListLook): Int = when (section) {
        LayoutSection.LAYOUT -> styleIndex(look.style)
        LayoutSection.ORIENTATION -> orientationIndex(look.orientation, look.alignment)
        LayoutSection.ART -> when (look.style) {
            MenuStyle.GRID -> gridArts.indexOf(look.gridArt)
            MenuStyle.LIST -> look.listArts.indexOf(look.listArt).coerceAtLeast(0)
            else -> look.arts.indexOf(look.art).coerceAtLeast(0)
        }
        LayoutSection.BACKDROP -> if (look.backdrop) 0 else 1
    }

    /** [section]'s value [delta] steps from the one in use in [look], wrapping at the ends. */
    fun stepped(section: LayoutSection, look: GameListLook, delta: Int): Int =
        (inUse(section, look) + delta).mod(values(section, look).size)

    /** The style choice of [style] as stored (a Carousel is one whatever its art). */
    fun styleIndex(style: MenuStyle): Int = all.indexOfFirst { it.style == style }.coerceAtLeast(0)

    /** The orientation choice of the stored [orientation] and [alignment] (a row has no side). */
    fun orientationIndex(orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        orientations.indexOfFirst { it.orientation == orientation && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)

    fun artIndex(art: CarouselArt): Int = arts.indexOf(art)

    /**
     * The layout icon's drawing: the stored [style] as drawn with its [art] (List, Grid and Minimal ignore the orientation
     * and alignment, a row the alignment; two screens run a Carousel across).
     */
    fun inUse(style: MenuStyle, art: CarouselArt, orientation: MenuOrientation, alignment: VerticalListAlignment, dual: Boolean): GameListLayout {
        val (st, stored) = if (dual) MenuStyles.dualGameListLayout(style, orientation) else style to orientation
        val o = MenuStyles.effectiveOrientation(st, stored)
        val align = alignment.takeIf { o == MenuOrientation.VERTICAL && st == MenuStyle.CAROUSEL }
        return GameListLayout(MenuStyles.drawnGameListStyle(st, art), o, all[styleIndex(st)].label, align)
    }
}

/** [across] with its Carousel once per [GameListLayouts.orientations] value: across, then stood on end left and right. */
private fun carouselSteps(across: List<GameListLayout>): List<GameListLayout> = across.flatMap { c ->
    if (c.style != MenuStyle.CAROUSEL) listOf(c)
    else listOf(
        c,
        c.copy(orientation = MenuOrientation.VERTICAL, label = "Carousel, vertical left", alignment = VerticalListAlignment.LEFT),
        c.copy(orientation = MenuOrientation.VERTICAL, label = "Carousel, vertical right", alignment = VerticalListAlignment.RIGHT),
    )
}

/** [choices] without the stood-on-end ones where only a row is drawn ([across]: two screens, Home on a tablet). */
internal fun stepChoices(choices: List<GameListLayout>, across: Boolean): List<GameListLayout> =
    if (across) choices.filter { it.orientation == MenuOrientation.HORIZONTAL } else choices

/**
 * Where the pad goes in the game list's Layout panel of [sections] from [at]: LEFT and RIGHT along the
 * style cells, stopping at the ends (a value row's LEFT and RIGHT step its value instead); UP and DOWN between the cells' row and the value rows,
 * staying put at the top and bottom, back up onto the style in use ([styleCell]). An item no longer shown goes to it.
 */
internal fun layoutPanelMove(sections: List<LayoutSection>, at: LayoutPanelItem, button: NxButton, styleCell: Int): LayoutPanelItem {
    val cells = LayoutPanelItem(LayoutSection.LAYOUT, styleCell)
    val r = sections.indexOf(at.section)
    if (r < 0) return cells
    fun row(i: Int) = sections[i].let { if (it == LayoutSection.LAYOUT) cells else LayoutPanelItem(it) }
    return when (button) {
        NxButton.LEFT -> if (at.section == LayoutSection.LAYOUT) at.copy(index = (at.index - 1).coerceAtLeast(0)) else at
        NxButton.RIGHT -> if (at.section == LayoutSection.LAYOUT) at.copy(index = (at.index + 1).coerceAtMost(GameListLayouts.all.lastIndex)) else at
        NxButton.UP -> if (r > 0) row(r - 1) else at
        NxButton.DOWN -> if (r < sections.lastIndex) row(r + 1) else at
        else -> at
    }
}

/**
 * A main menu tab's layouts. The Layout panel at its top right (touchscreens only) shows the four styles
 * ([MenuStyles.MAIN_MENU_STYLES]) and, on the tab that turns ([MenuStyles.tabTurns]: Consoles), the Carousel's Orientation
 * row; each change sets that tab's layout in Settings → Layouts. [choices] lists every layout one by one, Carousel once
 * per orientation where the tab turns, for SELECT + Left / Right and the Layout icon's glyph.
 */
object MenuTabLayouts {
    private val across: List<GameListLayout> = GameListLayouts.all

    private val turning: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Carousel, vertical"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    /** Every layout of [category] one by one (empty for Apps, which has a fixed grid, the Widgets page, which has none, and Games, which uses [GameListLayouts]). */
    fun choices(category: MenuCategory): List<GameListLayout> = when (category) {
        MenuCategory.HOME -> GameListLayouts.steps   // its Carousel stood on end on either side, as the game lists'
        MenuCategory.CONSOLES -> turning
        MenuCategory.COLLECTIONS, MenuCategory.TOOLS -> across
        MenuCategory.GAMES, MenuCategory.APPS, MenuCategory.WIDGETS -> emptyList()
    }

    /** The Orientation row's values on the tab that turns ([MenuStyles.tabTurns]): a row, or the items stood on end. */
    val orientations: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical"),
    )

    /** [category]'s Orientation values: Home's as the game lists', stood on end on either side; the others' [orientations]. */
    fun orientationsOf(category: MenuCategory): List<GameListLayout> =
        if (category == MenuCategory.HOME) GameListLayouts.orientations else orientations

    /** [category]'s Orientation value for [orientation] and, Home's, its [alignment]. */
    fun orientationIndex(category: MenuCategory, orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        orientationsOf(category).indexOfFirst { it.orientation == orientation && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)

    /**
     * The Layout panel's style cells on [category]: the four styles, the Carousel's in the tab's stored [orientation]
     * (Home's on its [alignment]'s side) where the tab turns, so its glyph shows what the Orientation row picks.
     */
    fun cells(category: MenuCategory, orientation: MenuOrientation, alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT): List<GameListLayout> =
        across.map {
            if (it.style != MenuStyle.CAROUSEL || !MenuStyles.tabTurns(category)) it
            else it.copy(orientation = orientation, alignment = alignment.takeIf { category == MenuCategory.HOME && orientation == MenuOrientation.VERTICAL })
        }

    /**
     * The panel's sections on [category] while [style] is stored: the styles, then the Carousel's Orientation where the
     * tab turns, or Home's own Art type under List or Grid, and its Art type and Backdrop under Carousel. On two screens
     * ([dual]) no Orientation: a Carousel only runs across there ([com.nxredux.mobile.ui.AppState.orientationOf]).
     */
    fun sections(category: MenuCategory, style: MenuStyle, dual: Boolean = false): List<LayoutSection> =
        storedSections(category, style).filter { !dual || it != LayoutSection.ORIENTATION }

    private fun storedSections(category: MenuCategory, style: MenuStyle): List<LayoutSection> = when {
        (style == MenuStyle.CAROUSEL || style == MenuStyle.BACKDROP) && category == MenuCategory.HOME ->
            listOf(LayoutSection.LAYOUT, LayoutSection.ORIENTATION, LayoutSection.ART, LayoutSection.BACKDROP)
        style == MenuStyle.CAROUSEL && MenuStyles.tabTurns(category) -> listOf(LayoutSection.LAYOUT, LayoutSection.ORIENTATION)
        (style == MenuStyle.LIST || style == MenuStyle.GRID) && category == MenuCategory.HOME -> listOf(LayoutSection.LAYOUT, LayoutSection.ART)
        else -> listOf(LayoutSection.LAYOUT)
    }

    /** The style cell of [style] (a Carousel is one whatever its orientation). */
    fun styleIndex(style: MenuStyle): Int = across.indexOfFirst { it.style == style }.coerceAtLeast(0)

    /** The choice of [choices] that [category] in [style] and [orientation] (Home's on its [alignment]'s side) is drawn as. */
    fun indexOf(category: MenuCategory, style: MenuStyle, orientation: MenuOrientation, alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT): Int {
        val o = if (!MenuStyles.tabTurns(category)) MenuOrientation.HORIZONTAL else MenuStyles.effectiveOrientation(style, orientation)
        return choices(category).indexOfFirst { it.style == style && it.orientation == o && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)
    }
}
