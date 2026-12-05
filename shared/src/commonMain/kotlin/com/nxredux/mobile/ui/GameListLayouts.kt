package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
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

/** A section of the game list's Layout panel, top to bottom; [label] is its heading. */
enum class LayoutSection(val label: String) { LAYOUT("Layout"), ORIENTATION("Orientation"), ART("Art type") }

/** One item of the game list's Layout panel: the [index]th of [section]'s choices ([GameListLayouts.choices]). */
data class LayoutPanelItem(val section: LayoutSection, val index: Int)

/** What the game lists use, as Layouts stores it: the panel's highlights and summary read it. */
data class GameListLook(
    val style: MenuStyle, val orientation: MenuOrientation, val alignment: VerticalListAlignment, val art: CarouselArt, val gridArt: GridArt,
) {
    companion object {
        fun of(s: AppSettings) = GameListLook(s.gameListStyle, s.gameListOrientation, s.gameListVerticalAlignment, s.carouselArt, s.gameListGridArt)
    }
}

/**
 * One line of the panel as the pad sees it: [items] left to right and each one's [centres] across (any unit, one per
 * item). A section's wrapped art pills make a line each.
 */
data class LayoutPanelRow(val items: List<LayoutPanelItem>, val centres: List<Float>)

/**
 * The Layout dropdown at a game list's title (touchscreens only): one panel of sections, the four styles first; while
 * the game lists are a Carousel, its orientation (a vertical one once per alignment; not on two screens, whose list runs
 * across) and its art type below, while they are a Grid, the Grid's own art type. Every pick applies at once to
 * Layouts → Game list style, Game lists orientation, Vertical alignment or the style's Art type, so every game list follows.
 */
object GameListLayouts {
    val all: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.LIST, MenuOrientation.HORIZONTAL, "List"),
        GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, "Grid"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Carousel"),
        GameListLayout(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, "Minimal"),
    )

    /** The Orientation section's choices: a row, or the picture on end on either side. */
    val orientations: List<GameListLayout> = listOf(
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, "Horizontal"),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical left", VerticalListAlignment.LEFT),
        GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, "Vertical right", VerticalListAlignment.RIGHT),
    )

    val arts: List<CarouselArt> = CarouselArt.entries

    val gridArts: List<GridArt> = GridArt.entries

    /** The Art type section's choices as pills, named by the art type's label (their glyph is not drawn): a Carousel's, the Grid's. */
    private val artChoices: List<GameListLayout> = arts.map { GameListLayout(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, it.label) }
    private val gridArtChoices: List<GameListLayout> = gridArts.map { GameListLayout(MenuStyle.GRID, MenuOrientation.HORIZONTAL, it.label) }

    /** The choices [section] lists while the game lists' stored [style] is in use (Art type is the Grid's own under Grid). */
    fun choices(section: LayoutSection, style: MenuStyle): List<GameListLayout> = when (section) {
        LayoutSection.LAYOUT -> all
        LayoutSection.ORIENTATION -> orientations
        LayoutSection.ART -> if (style == MenuStyle.GRID) gridArtChoices else artChoices
    }

    /**
     * The panel's sections while the game lists' stored [style] is in use: a Carousel's orientation (not on two screens)
     * and art type, the Grid's art type, nothing more for the rest.
     */
    fun sections(style: MenuStyle, dual: Boolean): List<LayoutSection> = when {
        style == MenuStyle.CAROUSEL && !dual -> LayoutSection.entries
        style == MenuStyle.CAROUSEL || style == MenuStyle.GRID -> listOf(LayoutSection.LAYOUT, LayoutSection.ART)
        else -> listOf(LayoutSection.LAYOUT)
    }

    /** Every item the panel shows, top to bottom. */
    fun items(style: MenuStyle, dual: Boolean): List<LayoutPanelItem> =
        sections(style, dual).flatMap { section -> choices(section, style).indices.map { LayoutPanelItem(section, it) } }

    /** The art pills a line holds before the UI has measured how they wrap. */
    private const val ART_PER_LINE = 3

    /**
     * The panel's lines before it has been laid out: a glyph section's one line and the art pills [ART_PER_LINE] to a
     * line, each line's items spread evenly across the panel's width (centres as shares of it), as the panel draws them.
     */
    fun defaultRows(style: MenuStyle, dual: Boolean): List<LayoutPanelRow> = sections(style, dual).flatMap { section ->
        val count = choices(section, style).size
        (0 until count).chunked(if (section == LayoutSection.ART) ART_PER_LINE else count).map { line ->
            LayoutPanelRow(line.map { LayoutPanelItem(section, it) }, line.indices.map { (it + 1f) / (line.size + 1) })
        }
    }

    /**
     * The lines the pad moves through: the panel's [measured] ones while they hold exactly the items it shows now (a
     * section just shown or hidden has not been laid out yet), else [defaultRows].
     */
    fun rows(measured: List<LayoutPanelRow>?, style: MenuStyle, dual: Boolean): List<LayoutPanelRow> {
        val fallback = defaultRows(style, dual)
        val shown = fallback.flatMap { it.items }.toSet()
        return measured?.takeIf { m -> m.flatMap { it.items }.let { it.size == shown.size && it.toSet() == shown } } ?: fallback
    }

    /** The item each section has in use in [look]: the stored style, orientation with its alignment, the style's art type. */
    fun inUse(section: LayoutSection, look: GameListLook): LayoutPanelItem =
        LayoutPanelItem(
            section,
            when (section) {
                LayoutSection.LAYOUT -> styleIndex(look.style)
                LayoutSection.ORIENTATION -> orientationIndex(look.orientation, look.alignment)
                LayoutSection.ART -> if (look.style == MenuStyle.GRID) gridArts.indexOf(look.gridArt) else artIndex(look.art)
            },
        )

    /** The panel's last line: what the game lists use, with a Carousel's orientation (not on two screens) and the style's art type. */
    fun summary(look: GameListLook, dual: Boolean): String =
        sections(look.style, dual).joinToString(" · ") { choices(it, look.style)[inUse(it, look).index].label }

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
