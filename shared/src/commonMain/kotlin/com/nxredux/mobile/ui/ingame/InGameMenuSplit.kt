package com.nxredux.mobile.ui.ingame


/** What a pane of the two-pane in-game menu shows: a page's rows, the save-slot preview, or the game panel. */
sealed interface MenuPaneContent {
    data class Page(val page: MenuPage) : MenuPaneContent
    data object Slots : MenuPaneContent
    data object Panel : MenuPaneContent
}

/** The two panes: [left] (a page), [right], and which one has the focus (the other is dimmed; a [MenuPaneContent.Page] on the right beside a focused left is a preview). */
data class MenuPanes(val left: MenuPage, val right: MenuPaneContent, val focusLeft: Boolean)

/**
 * The panes [state] draws as, or null for a page drawn whole (an Adjust strip, a Message). On the root the root is
 * focused on the left and the right is the game panel ([InGameMenuModel.panelState]), but for Save / Load, which show the
 * slot card, and Options, which previews its page ([MenuState.preview]). On the Options page that page is focused on the
 * right and the root dimmed on the left, its highlighted row Options. When the menu does not [split] (portrait) this
 * holds while the Options words fit beside the root's ([optionsBeside]: else the Options page draws whole, and the root
 * keeps the panel beside it instead of the preview). Every page under Options draws whole ([underOptions]), split or
 * not: its rows get the full width.
 */
fun menuPanes(state: MenuState, split: Boolean = true, optionsBeside: Boolean = true): MenuPanes? {
    val top = state.page
    if (top.kind is PageKind.Adjust || top.kind == PageKind.Message) return null
    // A page the panel opened straight, and the levels under it: one column, nothing of the menu beside them.
    state.panelEntry?.let { if (state.stack.size - 1 >= it) return null }
    if (underOptions(state)) return null
    if (state.stack.size == 1) {
        val right = when (top.rows.getOrNull(top.selected)) {
            is MenuRow.Slot -> MenuPaneContent.Slots
            // The Options preview only where its words fit beside the root's ([optionsBeside]); else the panel stays.
            else -> state.preview?.takeIf { split || optionsBeside }?.let { MenuPaneContent.Page(it) } ?: MenuPaneContent.Panel
        }
        return MenuPanes(top, right, focusLeft = true)
    }
    val parent = state.stack[state.stack.size - 2]
    if (!split && !(state.stack.size == 2 && top.kind == PageKind.Options && optionsBeside)) return null
    return MenuPanes(parent, MenuPaneContent.Page(top), focusLeft = false)
}

/** The top page sits under the Options page (Display, Controls, Emulator, Save Changes and deeper): drawn whole. */
fun underOptions(state: MenuState): Boolean = state.stack.size > 2 && state.stack[1].kind == PageKind.Options

/**
 * Whether the in-game menu draws its tab row (Menu, Achievements, Cheats, Players) across the top, under the header: on
 * the root, and on the Options page drawn beside the dimmed root, so the root's words never move as it opens. Never with
 * the panel off (netplay, [InGameMenuModel.panelBeside]); a deeper page draws without it.
 */
fun menuTabsShown(state: MenuState, panelBeside: Boolean = true): Boolean {
    if (!panelBeside || state.stack.firstOrNull()?.kind != PageKind.Root) return false
    return state.stack.size == 1 || (state.stack.size == 2 && state.page.kind == PageKind.Options)
}

/**
 * Breadcrumb segments for a whole-width in-game menu page under the game header (the stack titles after Root,
 * e.g. ["Options", "Display"]). Empty on the root, when two panes are shown, and on Message / Adjust pages.
 */
fun menuBreadcrumb(state: MenuState, hasPanes: Boolean): List<String> {
    if (hasPanes || state.stack.size <= 1) return emptyList()
    val kind = state.page.kind
    if (kind is PageKind.Adjust || kind == PageKind.Message) return emptyList()
    return state.stack.drop(1).map { it.title }.filter { it.isNotEmpty() }
}
