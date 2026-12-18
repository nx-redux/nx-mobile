package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.settings.offeredCarouselArts
import com.nxredux.mobile.settings.offeredListArts
import com.nxredux.mobile.ui.nx.LayoutGlyphSide
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.NxButton

data class GameListLayout(val style: MenuStyle, val orientation: MenuOrientation, val label: String, val alignment: VerticalListAlignment? = null)

val GameListLayout.glyph: LayoutGlyphSpec
    get() = LayoutGlyphSpec(
        style, orientation == MenuOrientation.VERTICAL,
        when (alignment) {
            VerticalListAlignment.LEFT -> LayoutGlyphSide.LEFT
            VerticalListAlignment.RIGHT -> LayoutGlyphSide.RIGHT
            null -> LayoutGlyphSide.NONE
        },
    )

enum class LayoutSection(val label: String) { LAYOUT("Layout"), ORIENTATION("Orientation"), ART("Art type"), BACKDROP("Backdrop") }

data class LayoutPanelItem(val section: LayoutSection, val index: Int = 0)

/** Stored layout settings read by the Layout panel for either game lists or a main menu tab. */
data class GameListLook(
    val style: MenuStyle, val orientation: MenuOrientation, val alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,
    val art: CarouselArt = CarouselArt.DEFAULT, val gridArt: GridArt = GridArt.DEFAULT,
    val backdrop: Boolean = true, val listArt: GameListArt = GameListArt.DEFAULT,
    val arts: List<CarouselArt> = CarouselArt.entries, val listArts: List<GameListArt> = GameListArt.entries,
) {
    companion object {
        fun of(s: AppSettings, category: MenuCategory? = null): GameListLook = when (category) {
            null, MenuCategory.GAMES -> GameListLook(
                s.gameListStyle, s.gameListOrientation, s.gameListVerticalAlignment, s.carouselArt, s.gameListGridArt, s.gameListBackdrop, s.gameListArt,
                s.offeredCarouselArts(s.carouselArt), s.offeredListArts(s.gameListArt),
            )
            MenuCategory.HOME -> GameListLook(
                MenuStyles.styleOf(s.menuStyles, category), MenuStyles.orientationOf(s.menuOrientations, category),
                s.homeCarouselAlignment, s.homeCarouselArt, s.homeGridArt, s.homeCarouselBackdrop, s.homeListArt,
                s.offeredCarouselArts(s.homeCarouselArt), s.offeredListArts(s.homeListArt),
            )
            else -> GameListLook(
                MenuStyles.styleOf(s.menuStyles, category), MenuStyles.orientationOf(s.menuOrientations, category),
            )
        }
    }
}

/**
 * Capability flags for a page's Layout panel: whether its Carousel can turn vertically, whether vertical
 * offers left/right alignment, and whether art type and backdrop rows apply.
 */
data class PageLayoutSpec(
    val canTurn: Boolean = false,
    val hasAlignment: Boolean = false,
    val hasArt: Boolean = false,
    val hasBackdrop: Boolean = false,
) {
    val orientations: List<GameListLayout>
        get() = if (hasAlignment) GameListLayouts.orientations else MenuTabLayouts.orientations

    fun sections(style: MenuStyle, dual: Boolean = false): List<LayoutSection> = buildList {
        add(LayoutSection.LAYOUT)
        if (MenuStyles.isCarousel(style)) {
            if (canTurn && !dual) add(LayoutSection.ORIENTATION)
            if (hasArt) add(LayoutSection.ART)
            if (hasBackdrop) add(LayoutSection.BACKDROP)
        } else if (hasArt && (style == MenuStyle.GRID || style == MenuStyle.LIST)) {
            add(LayoutSection.ART)
        }
    }

    fun shows(item: LayoutPanelItem, style: MenuStyle, dual: Boolean): Boolean =
        item.section in sections(style, dual) && (item.section != LayoutSection.LAYOUT || item.index in GameListLayouts.all.indices)

    fun orientationIndex(orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        orientations.indexOfFirst { it.orientation == orientation && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)

    fun cells(look: GameListLook, dual: Boolean): List<GameListLayout> = GameListLayouts.all.map { choice ->
        if (choice.style != MenuStyle.CAROUSEL || !canTurn || dual) choice
        else orientations[orientationIndex(look.orientation, look.alignment)].let { o ->
            choice.copy(orientation = o.orientation, alignment = o.alignment)
        }
    }

    fun values(section: LayoutSection, look: GameListLook): List<String> = when (section) {
        LayoutSection.LAYOUT -> GameListLayouts.all.map { it.label }
        LayoutSection.ORIENTATION -> orientations.map { it.label }
        LayoutSection.ART -> when (look.style) {
            MenuStyle.GRID -> GameListLayouts.gridArts.map { it.label }
            MenuStyle.LIST -> look.listArts.map { it.label }
            else -> look.arts.map { it.label }
        }
        LayoutSection.BACKDROP -> listOf("On", "Off")
    }

    fun inUse(section: LayoutSection, look: GameListLook): Int = when (section) {
        LayoutSection.LAYOUT -> GameListLayouts.styleIndex(look.style)
        LayoutSection.ORIENTATION -> orientationIndex(look.orientation, look.alignment)
        LayoutSection.ART -> when (look.style) {
            MenuStyle.GRID -> GameListLayouts.gridArts.indexOf(look.gridArt)
            MenuStyle.LIST -> look.listArts.indexOf(look.listArt).coerceAtLeast(0)
            else -> look.arts.indexOf(look.art).coerceAtLeast(0)
        }
        LayoutSection.BACKDROP -> if (look.backdrop) 0 else 1
    }

    fun stepped(section: LayoutSection, look: GameListLook, delta: Int): Int =
        (inUse(section, look) + delta).mod(values(section, look).size)

    companion object {
        val GAME_LIST = PageLayoutSpec(canTurn = true, hasAlignment = true, hasArt = true, hasBackdrop = true)
        val CONSOLES = PageLayoutSpec(canTurn = true)
        val PLAIN = PageLayoutSpec()

        fun of(category: MenuCategory): PageLayoutSpec = when (category) {
            MenuCategory.HOME, MenuCategory.GAMES -> GAME_LIST
            MenuCategory.CONSOLES -> CONSOLES
            else -> PLAIN
        }
    }
}

object GameListLayouts {
    val all: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    val orientations: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical left", VerticalListAlignment.LEFT),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical right", VerticalListAlignment.RIGHT),
    )

    val steps: List<GameListLayout> = carouselSteps(all)

    fun stepIndex(style: MenuStyle, orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        steps.indexOfFirst {
            it.style == style && (style != MenuStyle.CAROUSEL || it.orientation == orientation && (it.alignment == null || it.alignment == alignment))
        }.coerceAtLeast(0)

    val arts: List<CarouselArt> = CarouselArt.entries
    val gridArts: List<GridArt> = GridArt.entries
    val listArts: List<GameListArt> = GameListArt.entries

    fun cell(index: Int, look: GameListLook, dual: Boolean): GameListLayout =
        PageLayoutSpec.GAME_LIST.cells(look, dual)[index]

    fun values(section: LayoutSection, look: GameListLook): List<String> =
        PageLayoutSpec.GAME_LIST.values(section, look)

    fun sections(style: MenuStyle, dual: Boolean): List<LayoutSection> =
        PageLayoutSpec.GAME_LIST.sections(style, dual)

    fun shows(item: LayoutPanelItem, style: MenuStyle, dual: Boolean): Boolean =
        PageLayoutSpec.GAME_LIST.shows(item, style, dual)

    fun inUse(section: LayoutSection, look: GameListLook): Int =
        PageLayoutSpec.GAME_LIST.inUse(section, look)

    fun stepped(section: LayoutSection, look: GameListLook, delta: Int): Int =
        PageLayoutSpec.GAME_LIST.stepped(section, look, delta)

    fun styleIndex(style: MenuStyle): Int = all.indexOfFirst { it.style == style }.coerceAtLeast(0)

    fun orientationIndex(orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        PageLayoutSpec.GAME_LIST.orientationIndex(orientation, alignment)

    fun artIndex(art: CarouselArt): Int = arts.indexOf(art)

    fun inUse(style: MenuStyle, art: CarouselArt, orientation: MenuOrientation, alignment: VerticalListAlignment, dual: Boolean): GameListLayout {
        val (st, stored) = if (dual) MenuStyles.dualGameListLayout(style, orientation) else style to orientation
        val o = MenuStyles.effectiveOrientation(st, stored)
        val align = alignment.takeIf { o == MenuOrientation.VERTICAL && st == MenuStyle.CAROUSEL }
        return GameListLayout(MenuStyles.drawnGameListStyle(st, art), o, all[styleIndex(st)].label, align)
    }
}

private fun carouselSteps(across: List<GameListLayout>): List<GameListLayout> = across.flatMap { c ->
    if (c.style != MenuStyle.CAROUSEL) listOf(c)
    else listOf(
        c,
        c.copy(orientation = MenuOrientation.VERTICAL, label = "Carousel, vertical left", alignment = VerticalListAlignment.LEFT),
        c.copy(orientation = MenuOrientation.VERTICAL, label = "Carousel, vertical right", alignment = VerticalListAlignment.RIGHT),
    )
}

internal fun stepChoices(choices: List<GameListLayout>, across: Boolean): List<GameListLayout> =
    if (across) choices.filter { it.orientation == MenuOrientation.HORIZONTAL } else choices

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

object MenuTabLayouts {
    private val turning: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Carousel, vertical"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    fun choices(category: MenuCategory): List<GameListLayout> = when (category) {
        MenuCategory.HOME -> GameListLayouts.steps
        MenuCategory.CONSOLES -> turning
        MenuCategory.COLLECTIONS, MenuCategory.TOOLS -> GameListLayouts.all
        MenuCategory.GAMES, MenuCategory.APPS, MenuCategory.WIDGETS -> emptyList()
    }

    val orientations: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical"),
    )

    fun orientationsOf(category: MenuCategory): List<GameListLayout> =
        PageLayoutSpec.of(category).orientations

    fun orientationIndex(category: MenuCategory, orientation: MenuOrientation, alignment: VerticalListAlignment): Int =
        PageLayoutSpec.of(category).orientationIndex(orientation, alignment)

    fun cells(category: MenuCategory, orientation: MenuOrientation, alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT): List<GameListLayout> =
        PageLayoutSpec.of(category).cells(GameListLook(MenuStyle.CAROUSEL, orientation, alignment), dual = false)

    fun sections(category: MenuCategory, style: MenuStyle, dual: Boolean = false): List<LayoutSection> =
        PageLayoutSpec.of(category).sections(style, dual)

    fun styleIndex(style: MenuStyle): Int = GameListLayouts.styleIndex(style)

    fun indexOf(category: MenuCategory, style: MenuStyle, orientation: MenuOrientation, alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT): Int {
        val o = if (!MenuStyles.tabTurns(category)) MenuOrientation.HORIZONTAL else MenuStyles.effectiveOrientation(style, orientation)
        return choices(category).indexOfFirst { it.style == style && it.orientation == o && (it.alignment == null || it.alignment == alignment) }.coerceAtLeast(0)
    }
}
