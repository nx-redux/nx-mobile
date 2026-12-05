package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.LayoutGlyphSide
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec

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

/** The steps of a game list's Layout dropdown: the style, then for Carousel its orientation (not on two screens), then its art type. */
enum class LayoutMenuStep { STYLE, ORIENTATION, ART }

/**
 * The Layout dropdown at a game list's title (touchscreens only): the style first; Carousel then asks its orientation (a
 * vertical one once per alignment; two screens skip it, their list runs across) and its art type. The last pick sets
 * Layouts → Game list style, Game lists orientation, Vertical alignment and Art type, so every game list follows.
 */
object GameListLayouts {
    val all: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    /** The orientation step's choices: a row, or the picture on end on either side; a row only on two screens, which skip the step. */
    fun orientations(dual: Boolean): List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical left", VerticalListAlignment.LEFT),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical right", VerticalListAlignment.RIGHT),
    ).let { if (dual) it.take(1) else it }

    val arts: List<CarouselArt> = CarouselArt.entries

    /** The art step's choices as dropdown rows, named by the art type's label (their glyph is not drawn). */
    private val artChoices: List<GameListLayout> = arts.map { GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, it.label) }

    /** The choices [step] lists. */
    fun choices(step: LayoutMenuStep, dual: Boolean): List<GameListLayout> = when (step) {
        LayoutMenuStep.STYLE -> all
        LayoutMenuStep.ORIENTATION -> orientations(dual)
        LayoutMenuStep.ART -> artChoices
    }

    /** The step after a style pick of [layout]: Carousel's orientation (its art type on two screens), else none (the pick applies). */
    fun stepAfterStyle(layout: GameListLayout, dual: Boolean): LayoutMenuStep? =
        if (layout.style != MenuStyle.CAROUSEL) null else if (dual) LayoutMenuStep.ART else LayoutMenuStep.ORIENTATION

    /** The dropdown's columns on [step]: the art types are one column of named rows. */
    fun columns(step: LayoutMenuStep, count: Int): Int = if (step == LayoutMenuStep.ART) 1 else layoutMenuColumns(count)

    /** The style choice of [style] as stored (a Carousel is one whatever its art). */
    fun styleIndex(style: MenuStyle): Int = all.indexOfFirst { it.style == style }.coerceAtLeast(0)

    /** The orientation choice of the stored [orientation] and [alignment] (a row has no side). */
    fun orientationIndex(orientation: MenuOrientation, alignment: VerticalListAlignment, dual: Boolean): Int =
        orientations(dual).indexOfFirst { it.orientation == orientation && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)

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

/**
 * The Layout dropdown at a main menu tab's top right (touchscreens only): every style the tab offers
 * ([MenuStyles.MAIN_MENU_STYLES]), with Carousel once per orientation on the tab that turns ([MenuStyles.tabTurns]:
 * Consoles; the others' Carousel is horizontal only). Picking one sets that tab's layout (and orientation for Carousel) in Settings → Layouts.
 */
object MenuTabLayouts {
    private val across: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    private val turning: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Carousel, vertical"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    /** The choices the dropdown lists for [category] (empty for Apps, which has a fixed grid, and Games, which uses [GameListLayouts]). */
    fun choices(category: MenuCategory): List<GameListLayout> = when (category) {
        MenuCategory.CONSOLES -> turning
        MenuCategory.HOME, MenuCategory.COLLECTIONS, MenuCategory.TOOLS -> across
        MenuCategory.GAMES, MenuCategory.APPS -> emptyList()
    }

    /** The choice of [choices] that [category] in [style] and [orientation] is drawn as. */
    fun indexOf(category: MenuCategory, style: MenuStyle, orientation: MenuOrientation): Int {
        val o = if (!MenuStyles.tabTurns(category)) MenuOrientation.HORIZONTAL else MenuStyles.effectiveOrientation(style, orientation)
        return choices(category).indexOfFirst { it.style == style && it.orientation == o }.coerceAtLeast(0)
    }
}
