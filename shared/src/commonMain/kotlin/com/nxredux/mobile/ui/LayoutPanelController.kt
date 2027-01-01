package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the Layout panel and the layout step need of the state that hosts them ([AppState]). */
internal interface LayoutPanelHost {
    /** Something over the page has the pad: SELECT + Left / Right does nothing ([AppState.layoutStepBlocked]). */
    fun layoutStepBlocked(): Boolean
    /** Every Carousel only runs across ([AppState.carouselAcross]). */
    fun carouselAcross(): Boolean
    /** The art layout the screens draw follows the settings again. */
    fun syncArtLayout()
    fun rebuildHomeTab()
    fun showNotice(text: String)
    /** The page is drawn in another layout: a Grid reports its own columns on its first layout. */
    fun resetGridColumns()
}

/**
 * The Layout dropdown over a main menu tab or a game list, and SELECT + Left / Right's layout step: what the panel
 * shows for the page, its pad, and the picks written to the settings.
 */
internal class LayoutPanelController(
    private val _screen: MutableStateFlow<Screen>,
    private val deps: AppDeps,
    private val host: LayoutPanelHost,
) {
    private val _layoutPicks = MutableStateFlow(0)
    /**
     * Counts [pickLayout]'s picks: the layout lives in plain settings, so a page reads this beside its style to redraw
     * when a pick leaves the screen as it was (SELECT + Left / Right, with no dropdown open to close).
     */
    val layoutPicks: StateFlow<Int> = _layoutPicks.asStateFlow()

    /**
     * The Layout icon: opens the dropdown on the layout in use, or closes it when open; on every main menu tab (whose
     * layout is that tab's own, or the game lists' on Games) and every game list. While it is open the screen's own
     * keys are the dropdown's ([AppState.onButton]).
     */
    fun toggleLayoutMenu() {
        if (!deps.settings.gameListLayoutOptions) return
        when (val s = _screen.value) {
            is Screen.Games -> {
                if (s.menu != null || s.search != null) return
                _screen.value = s.copy(layoutMenu = if (s.layoutMenu != null) null else layoutPanelOpening(s))
            }
            is Screen.Systems -> {
                val category = s.category ?: return
                if (s.menu != null || s.search != null || MenuTabLayouts.choices(category).isEmpty()) return
                _screen.value = s.copy(layoutMenu = if (s.layoutMenu != null) null else layoutPanelOpening(s))
            }
            else -> Unit
        }
    }

    /**
     * SELECT + Left / Right ([com.nxredux.mobile.ui.pad.InputRouter]'s layout step): the layout [delta] steps from the one
     * in use, wrapping ([pickLayout]): a main menu tab's own, a game list's for every game list, a Carousel once per
     * orientation and side (none stood on end where only a row is drawn, [stepChoices]); its name in a notice. Works with the Layout icon hidden too; nothing while anything over the page takes
     * the pad ([LayoutPanelHost.layoutStepBlocked]).
     */
    fun stepLayout(delta: Int) {
        if (host.layoutStepBlocked()) return
        val st = deps.settings
        val (all, at, across) = when (val s = _screen.value) {
            is Screen.Games -> {
                if (s.menu != null || s.search != null || s.layoutMenu != null) return
                Triple(GameListLayouts.steps, GameListLayouts.stepIndex(st.gameListStyle, st.gameListOrientation, st.gameListVerticalAlignment), host.carouselAcross())
            }
            is Screen.Systems -> {
                val category = s.category ?: return
                if (s.menu != null || s.search != null || s.layoutMenu != null) return
                Triple(
                    MenuTabLayouts.choices(category),
                    MenuTabLayouts.indexOf(category, MenuStyles.styleOf(st.menuStyles, category), MenuStyles.orientationOf(st.menuOrientations, category), st.homeCarouselAlignment),
                    host.carouselAcross(),
                )
            }
            else -> return
        }
        val choices = stepChoices(all, across)
        if (choices.isEmpty()) return
        val now = all.getOrNull(at)
        val from = choices.indexOf(now).takeIf { it >= 0 } ?: choices.indexOfFirst { it.style == now?.style }.coerceAtLeast(0)
        val next = choices[(from + delta).mod(choices.size)]
        // Where only a row is drawn the stored orientation and side stay, for when the Carousel can turn again.
        if (_screen.value is Screen.Games) applyGameListLayout(style = next.style, orientation = next.takeIf { it.style == MenuStyle.CAROUSEL && !across })
        else pickLayout(all.indexOf(next), keepOrientation = across)
        host.showNotice("Layout: ${next.label}")
    }

    fun closeLayoutMenu() {
        setLayoutMenu(null)
    }

    private fun setLayoutMenu(item: LayoutPanelItem?) {
        when (val s = _screen.value) {
            is Screen.Games -> if (s.layoutMenu != item) _screen.value = s.copy(layoutMenu = item)
            is Screen.Systems -> if (s.layoutMenu != item) _screen.value = s.copy(layoutMenu = item)
            else -> Unit
        }
    }

    private data class LayoutTarget(val category: MenuCategory?, val spec: PageLayoutSpec, val look: GameListLook, val across: Boolean)

    private fun layoutTarget(screen: Screen = _screen.value): LayoutTarget? = when (screen) {
        is Screen.Games -> LayoutTarget(null, PageLayoutSpec.GAME_LIST, GameListLook.of(deps.settings), host.carouselAcross())
        is Screen.Systems -> screen.category?.takeIf { MenuTabLayouts.choices(it).isNotEmpty() }?.let { c ->
            LayoutTarget(c, PageLayoutSpec.of(c), GameListLook.of(deps.settings, c), host.carouselAcross())
        }
        else -> null
    }

    fun layoutPanelOpening(screen: Screen = _screen.value): LayoutPanelItem {
        val style = layoutTarget(screen)?.look?.style ?: deps.settings.gameListStyle
        return LayoutPanelItem(LayoutSection.LAYOUT, GameListLayouts.styleIndex(style))
    }

    fun onLayoutMenuButton(at: LayoutPanelItem, button: NxButton) {
        val target = layoutTarget() ?: return
        val onValueRow = at.section != LayoutSection.LAYOUT
        when (button) {
            NxButton.LEFT, NxButton.RIGHT, NxButton.UP, NxButton.DOWN ->
                if (onValueRow && (button == NxButton.LEFT || button == NxButton.RIGHT)) stepLayoutRow(at.section, if (button == NxButton.LEFT) -1 else 1)
                else setLayoutMenu(layoutPanelMove(target.spec.sections(target.look.style, target.across), at, button, GameListLayouts.styleIndex(target.look.style)))
            NxButton.A -> if (onValueRow) stepLayoutRow(at.section, 1) else pickLayoutItem(at)
            NxButton.B -> closeLayoutMenu()
            else -> Unit
        }
    }

    private fun hasOpenLayoutMenu(): Boolean = when (val s = _screen.value) {
        is Screen.Games -> s.layoutMenu != null
        is Screen.Systems -> s.layoutMenu != null
        else -> false
    }

    fun pickLayoutItem(item: LayoutPanelItem) {
        val target = layoutTarget() ?: return
        if (!hasOpenLayoutMenu() || item.section != LayoutSection.LAYOUT || !target.spec.shows(item, target.look.style, target.across)) return
        val style = GameListLayouts.all[item.index].style
        if (target.category == null) applyGameListLayout(item, style = style)
        else applyMenuTabLayout(target.category, item, style = style)
    }

    fun stepLayoutRow(section: LayoutSection, delta: Int) {
        val target = layoutTarget() ?: return
        val row = LayoutPanelItem(section)
        if (!hasOpenLayoutMenu() || section == LayoutSection.LAYOUT || !target.spec.shows(row, target.look.style, target.across)) return
        val next = target.spec.stepped(section, target.look, delta)
        val c = target.category
        if (c == null) {
            when (section) {
                LayoutSection.LAYOUT -> Unit
                LayoutSection.ORIENTATION -> applyGameListLayout(row, orientation = target.spec.orientations[next])
                LayoutSection.ART -> when (target.look.style) {
                    MenuStyle.GRID -> applyGameListLayout(row, gridArt = GameListLayouts.gridArts[next])
                    MenuStyle.LIST -> applyGameListLayout(row, listArt = target.look.listArts[next])
                    else -> applyGameListLayout(row, art = target.look.arts[next])
                }
                LayoutSection.BACKDROP -> applyGameListLayout(row, backdrop = next == 0)
                LayoutSection.BADGES -> Unit   // Home's alone
            }
            return
        }
        when (section) {
            LayoutSection.LAYOUT -> Unit
            LayoutSection.ORIENTATION -> {
                val chosen = target.spec.orientations[next]
                chosen.alignment?.let { deps.settings.homeCarouselAlignment = it; host.syncArtLayout() }
                applyMenuTabLayout(c, row, orientation = chosen.orientation)
            }
            LayoutSection.ART -> {
                when (target.look.style) {
                    MenuStyle.GRID -> deps.settings.homeGridArt = GameListLayouts.gridArts[next]
                    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> deps.settings.homeCarouselArt = target.look.arts[next]
                    else -> deps.settings.homeListArt = target.look.listArts[next]
                }
                host.syncArtLayout()
                applyMenuTabLayout(c, row)
            }
            LayoutSection.BACKDROP -> {
                deps.settings.homeCarouselBackdrop = next == 0
                host.syncArtLayout()
                applyMenuTabLayout(c, row)
            }
            LayoutSection.BADGES -> {
                deps.settings.homeBadges = next == 0
                host.syncArtLayout()
                applyMenuTabLayout(c, row)
            }
        }
    }

    private fun applyMenuTabLayout(category: MenuCategory, highlight: LayoutPanelItem, style: MenuStyle? = null, orientation: MenuOrientation? = null) {
        val s = _screen.value as? Screen.Systems ?: return
        style?.let { deps.settings.menuStyles = deps.settings.menuStyles + (category to it) }
        orientation?.let { deps.settings.menuOrientations = deps.settings.menuOrientations + (category to it) }
        host.resetGridColumns()
        _layoutPicks.value++
        _screen.value = s.copy(layoutMenu = highlight)
        if (category == MenuCategory.HOME) host.rebuildHomeTab()
    }

    private fun applyGameListLayout(
        highlight: LayoutPanelItem? = null, style: MenuStyle? = null, orientation: GameListLayout? = null, art: CarouselArt? = null, gridArt: GridArt? = null,
        backdrop: Boolean? = null, listArt: GameListArt? = null,
    ) {
        val s = _screen.value as? Screen.Games ?: return
        style?.let { deps.settings.gameListStyle = it }
        orientation?.let {
            deps.settings.gameListOrientation = it.orientation
            it.alignment?.let { side -> deps.settings.gameListVerticalAlignment = side }
        }
        art?.let { deps.settings.carouselArt = it }
        gridArt?.let { deps.settings.gameListGridArt = it }
        listArt?.let { deps.settings.gameListArt = it }
        backdrop?.let { deps.settings.gameListBackdrop = it }
        host.syncArtLayout()
        host.resetGridColumns()
        _layoutPicks.value++
        if (s.layoutMenu != null && highlight != null) _screen.value = s.copy(layoutMenu = highlight)
    }

    /**
     * [index]'s layout for the current main menu tab (Layouts → that tab's layout and orientation; [keepOrientation], its
     * style alone); the dropdown closes.
     */
    fun pickLayout(index: Int, keepOrientation: Boolean = false) {
        when (val s = _screen.value) {
            is Screen.Systems -> {
                val category = s.category ?: return
                val layout = MenuTabLayouts.choices(category).getOrNull(index) ?: return
                deps.settings.menuStyles = deps.settings.menuStyles + (category to layout.style)
                if (!keepOrientation && MenuStyles.tabTurns(category) && MenuStyles.hasOrientation(layout.style)) {
                    deps.settings.menuOrientations = deps.settings.menuOrientations + (category to layout.orientation)
                    layout.alignment?.let { if (category == MenuCategory.HOME) { deps.settings.homeCarouselAlignment = it; host.syncArtLayout() } }
                }
                host.resetGridColumns()   // a Grid reports its own columns on its first layout
                _layoutPicks.value++
                _screen.value = s.copy(layoutMenu = null)   // a new screen: the page redraws in the new style
                if (category == MenuCategory.HOME) host.rebuildHomeTab()
            }
            else -> Unit
        }
    }
}
