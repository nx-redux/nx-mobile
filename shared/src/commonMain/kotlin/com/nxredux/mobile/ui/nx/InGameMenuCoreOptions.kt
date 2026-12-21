package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.CORE_OPTIONS_INTRO
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.NO_LIVE_OPTIONS

/** The in-game menu's Emulator page and its categories ([InGameMenuModel] owns it): the core's own options, as the host reads them. */
internal class InGameMenuCoreOptions(private val menu: MenuCore) {

    private var state: MenuState
        get() = menu.state
        set(value) { menu.state = value }

    var options: List<CoreOption> = emptyList()
        private set
    private var locked: Set<String> = emptySet()

    /** An [MenuEffect.OpenCoreOptions] was emitted and its [showCoreOptions] has not arrived yet. */
    var coreOptionsPending = false

    /**
     * Called by the host after [MenuEffect.OpenCoreOptions] with every option the core declared. Ignored when
     * nothing is pending or the user has left the Options page meanwhile (the host loads asynchronously).
     */
    fun showCoreOptions(all: List<CoreOption>, locked: Set<String>) {
        val pending = coreOptionsPending
        coreOptionsPending = false
        if (!pending || state.page.kind != PageKind.Options) return
        options = all
        this.locked = locked
        val page = coreOptionsPage()
        menu.push(if (page.rows.isEmpty()) menu.message(CoreOptionFilter.EMULATOR_LABEL, NO_LIVE_OPTIONS) else page)
    }

    /** Refreshes option pages after values or visibility changed, keeping selections in range. */
    fun updateOptions(all: List<CoreOption>) {
        options = all
        state = state.copy(stack = state.stack.map { p ->
            when (val k = p.kind) {
                PageKind.CoreOptions -> menu.rebuilt(p, coreOptionsPage())
                is PageKind.Category -> menu.rebuilt(p, categoryPage(k.key))
                else -> p
            }
        })
    }

    fun setCoreOption(option: CoreOption, value: String): MenuEffect {
        updateOptions(options.map { if (it.key == option.key) it.copy(value = value) else it })
        return MenuEffect.SetOption(option.key, value)
    }

    private fun coreOptionsPage(): MenuPage {
        val live = CoreOptionFilter.live(options, locked)
        val rows = CoreOptionFilter.categories(live).map { MenuRow.Submenu(it.label, PageKind.Category(it.key), detail = it.info) } +
            CoreOptionFilter.uncategorized(live).map { optionRow(it, inCategory = false) }
        return MenuPage(PageKind.CoreOptions, CoreOptionFilter.EMULATOR_LABEL, rows, intro = CORE_OPTIONS_INTRO)
    }

    fun categoryPage(key: String): MenuPage {
        val live = CoreOptionFilter.live(options, locked)
        val title = CoreOptionFilter.categories(live).firstOrNull { it.key == key }?.label ?: key
        return MenuPage(PageKind.Category(key), title, CoreOptionFilter.inCategory(live, key).map { optionRow(it, inCategory = true) })
    }

    private fun optionRow(o: CoreOption, inCategory: Boolean): MenuRow.Option {
        val visible = CoreOptionFilter.visibleValues(o)
        return MenuRow.Option(
            CoreOptionFilter.rowLabel(o, inCategory), o.key, CoreOptionFilter.valueLabel(o), detail = o.info,   // the core's text: info icon only
            choices = visible.map { v -> CoreOptionFilter.valueLabel(o.copy(value = v)) }, index = visible.indexOf(o.value),
        )
    }
}
