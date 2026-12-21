package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.options.BottomScreenOptions
import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.FrontendOption
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.options.ShaderBrowse
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.WiiuOptions
import com.nxredux.mobile.options.shownFor
import com.nxredux.mobile.runner.ButtonMapCapture
import com.nxredux.mobile.runner.Nds3dMode
import com.nxredux.mobile.runner.Res3dConsole
import com.nxredux.mobile.shaders.ShaderParam
import com.nxredux.mobile.shortcuts.ShortcutCapture
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.ADJUST_BUTTONS_LABEL
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.AT_LAUNCH_INFO
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.AT_LAUNCH_LINE
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.LAYOUT_SKIN_INFO
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.LAYOUT_SKIN_LINE
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.OVERLAY_SKIN_INFO
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.OVERLAY_SKIN_LINE
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.SCALING_SKIN_INFO
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.SCALING_SKIN_LINE
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.SHORTCUTS_LABEL

/**
 * The in-game menu's app settings ([InGameMenuModel] owns it): the Options page and its groups' pages, the shader
 * pages and picker, the live adjust strip's row, and the frontend and shader values they show and change.
 */
internal class InGameMenuSettings(private val menu: MenuCore) {

    private var state: MenuState
        get() = menu.state
        set(value) { menu.state = value }

    private var frontend: Map<String, String> = FrontendOptions.defaults()
    private var overlays: List<String> = emptyList()
    private var frontendLocked: Set<String> = emptySet()
    var frontendTag = ""                 // the console's tag: selects the console's own rows
        private set
    private var overlayAvailable = true          // false while the app places the DS / 3DS screens: no overlay, no offsets

    /**
     * The game window's [ScreenClass] (null: unknown): the DS and 3DS layout rows offer that screen's values and show its
     * defaults ([ConsoleSettings.tableFor]). Set before the menu's pages are built.
     */
    var screen: ScreenClass? = null

    /** The game window is a wide one ([com.nxredux.mobile.layout.isWideWindow]): the Wii U landscape row's default. Set with [screen]. */
    var wideWindow: Boolean = true

    /**
     * The biggest DS or 3DS 3D scale this display reaches (null: unknown): the 3D Resolution rows offer scales up to it. Set before
     * the menu's pages are built; a change while open (a rotation, a fold) rebuilds open group/Adjust pages.
     */
    var displayMax3d: Int? = null
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    /**
     * How the running DS or 3DS game is shown (null: unknown, neither): Display then lists only the layout row in
     * use ([NdsOptions.inGameRows], [N3dsOptions.inGameRows]) and, on the DS, the inset rows only in Picture in picture. A change while open (a rotation, a
     * controller) rebuilds the open pages.
     */
    var ndsView: NdsView? = null
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    /** The 3DS layout rows the pad skin ignores here (N3dsOptions.lockedLayoutRows, host-set): shown unavailable. */
    var layoutLocked: Set<String> = emptySet()
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    /** A pad skin is drawn around the game (host-set): Screen Scaling and Overlay stay visible as unavailable with a note. */
    var padSkinShown: Boolean = false
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    private var nds3dNow: Int? = null            // the DS 3D scale in use (null: unknown / not DS)
    private var nds3dSoftware = false            // the core renders in software: the 3D Resolution rows take no effect
    private var localWirelessNow: String? = null

    /** From [setSecondScreen]: a second display is connected. */
    var secondConnected = false

    private var shaders: Map<String, String> = ShaderOptions.fromConfig(emptyMap())
    private var presets: List<String> = emptyList()
    private var params: List<ShaderParam> = emptyList()

    /** The Options page [optionsPreview] last built, and the inputs it was built from. */
    private var previewPage: Pair<OptionsPreviewInputs, MenuPage>? = null

    /** What [optionsPage] reads: the group rows' inputs ([consoleRows]). */
    private data class OptionsPreviewInputs(val tag: String, val locked: Set<String>, val second: Boolean, val screen: ScreenClass?)

    /** [optionsPage], rebuilt only when one of its inputs has changed since the last call. */
    fun optionsPreview(): MenuPage {
        val inputs = OptionsPreviewInputs(frontendTag, frontendLocked, secondConnected, screen)
        previewPage?.let { (key, page) -> if (key == inputs) return page }
        return optionsPage().also { previewPage = inputs to it }
    }

    /** Where local wireless stands ("linked with 1 device"), shown beside Local Wireless while it is On; null: nothing. */
    fun setLocalWirelessNow(now: String?) {
        if (now == localWirelessNow) return
        localWirelessNow = now
        refreshFrontendPages()
    }

    /**
     * The DS or 3DS 3D scale in use ([now], null: unknown) and whether the core renders in [software] (DS only: the 3D Resolution rows are
     * then static, with a note). Refreshes open group/Adjust pages.
     */
    fun setNds3d(now: Int?, software: Boolean) {
        if (now == nds3dNow && software == nds3dSoftware) return
        nds3dNow = now
        nds3dSoftware = software
        refreshFrontendPages()
    }

    private fun softwareLocked(key: String) = nds3dSoftware && key in NdsOptions.RESOLUTION_KEYS

    /** A frontend value the game changed, not the menu (Disconnect turns Local Wireless off). */
    fun showFrontendValue(key: String, value: String) {
        if (frontend[key] == value) return
        frontend = frontend + (key to value)
        refreshFrontendPages()
    }

    /**
     * The frontend values in use (missing keys take their defaults for [overlays] and [tag]), the overlay file names
     * offered for the Overlay setting, the config's locked keys (locked frontend settings are hidden), the console's
     * [tag] (it selects the console's own rows, shown in the Options groups), and whether overlays can show
     * ([overlayAvailable] is false while the DS screens are split). Refreshes open group/Adjust pages.
     */
    fun setFrontend(values: Map<String, String>, overlays: List<String>, locked: Set<String>, tag: String, overlayAvailable: Boolean) {
        val tagChanged = tag != frontendTag
        val hadGroups = shownGroups()
        frontendTag = tag
        this.overlayAvailable = overlayAvailable
        frontend = FrontendOptions.fromConfig(values, tag)
        this.overlays = overlays
        frontendLocked = locked
        // A new lock set (Restore defaults, the Wii's sensors once known) or console may lock or free every row of a
        // group: an open Options page offers a group only while it leads somewhere, never to an empty page.
        if (shownGroups() != hadGroups) rebuildOptions()
        refreshFrontendPages()
        if (tagChanged) menu.fixPanel()   // the panel's header falls back to the console's logo
    }

    /**
     * The shader values in use (preset + stored parameters), the presets offered, and the active preset's
     * parameters. Refreshes open Shaders/ShaderParams/Adjust pages.
     */
    fun setShaders(values: Map<String, String>, presets: List<String>, params: List<ShaderParam>) {
        shaders = ShaderOptions.fromConfig(values)
        this.presets = presets
        this.params = params
        refreshFrontendPages()
    }

    /** Open Options pages built again (the groups offered or not), keeping the selected row. */
    private fun rebuildOptions() {
        state = state.copy(stack = state.stack.map { p ->
            if (p.kind == PageKind.Options) menu.rebuilt(p, optionsPage()) else p
        })
    }

    fun changeFrontend(key: String, delta: Int): MenuEffect? {
        if (key == ShaderOptions.PRESET) {
            // Only in a preset's preview over the picker, and only through the presets of the level it was picked from.
            val level = (state.stack.getOrNull(state.stack.size - 2)?.kind as? PageKind.ShaderBrowse) ?: return null
            if (state.page.kind !is PageKind.Adjust) return null
            val scope = ShaderBrowse.entries(presets, level.path).filterIsInstance<ShaderBrowse.Preset>().filter { it.value != ShaderOptions.NONE }
            if (scope.isEmpty()) return null
            val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
            val at = scope.indexOfFirst { ShaderBrowse.isCurrent(it, current) }
            return setFrontendValue(key, scope[(at + delta).mod(scope.size)].value)
        }
        if (ShaderOptions.isShaderKey(key)) {
            val current = shaderValue(key) ?: return null
            return ShaderOptions.cycle(key, current, delta, presets, params)?.let { setFrontendValue(key, it) }
        }
        if (key in layoutLocked || (padSkinShown && key in SKIN_UNAVAILABLE_DISPLAY)) return null
        if (softwareLocked(key)) return null
        if (optionFor(key)?.atLaunch == true) return null
        // An unset DS layout row (no stored value) cycles from its shown default, like frontendRow shows it.
        val option = optionFor(key)
        val current = ConsoleSettings.fitted(option ?: return null, frontend[key] ?: option.default).second
        val values = settingValues(key) ?: return null
        return CoreOptionFilter.cycle(values, current, delta)?.let { setFrontendValue(key, it) }
    }

    /** A shader key's value: stored, else (an unstored Shader Input or parameter) its default, which it cycles from too. */
    private fun shaderValue(key: String): String? = shaders[key]
        ?: ShaderOptions.INPUT_AUTO.takeIf { key == ShaderOptions.INPUT }
        ?: params.firstOrNull { ShaderOptions.paramKey(it.id) == key }?.let { ShaderOptions.format2(it.default) }

    /** Sets a frontend or shader setting to [value] now; null when it already is. */
    fun setFrontendValue(key: String, value: String): MenuEffect? {
        if (ShaderOptions.isShaderKey(key)) {
            if (value == shaderValue(key)) return null
            shaders = shaders + (key to value)
            refreshFrontendPages()
            return MenuEffect.SetShader(key, value)
        }
        if (value == frontend[key]) return null
        frontend = frontend + (key to value)
        refreshFrontendPages()
        return MenuEffect.SetFrontend(key, value)
    }

    /** The raw values a frontend or shader row offers, in [MenuRow.Option.choices]' order; null for an unknown key. */
    fun settingValues(key: String): List<String>? = when {
        ShaderOptions.isShaderKey(key) -> ShaderOptions.choices(key, presets, params)
        key in layoutLocked || (padSkinShown && key in SKIN_UNAVAILABLE_DISPLAY) -> emptyList()
        key == FrontendOptions.OVERLAY -> FrontendOptions.choices(key, overlays)
        else -> optionFor(key)?.values
    }

    /** The row for [key]: this console's on this [screen] (the DS / 3DS layout rows differ per screen), else the table's. */
    private fun optionFor(key: String): FrontendOption? = consoleRows().firstOrNull { it.key == key } ?: FrontendOptions.option(key)

    /**
     * Rebuilds open group (Display, Controls…)/Shaders/ShaderParams/Adjust pages from the current values. A group page
     * left with no rows (a new lock set took its last one) closes, with any page above it: back to Options, which no
     * longer offers it.
     */
    fun refreshFrontendPages() {
        val stack = mutableListOf<MenuPage>()
        for (p in state.stack) {
            val page = when (val k = p.kind) {
                is PageKind.Settings -> menu.rebuilt(p, groupPage(k.group))
                PageKind.Shaders -> menu.rebuilt(p, shadersPage())
                PageKind.ShaderParams -> menu.rebuilt(p, shaderParamsPage())
                // The highlight follows the preset in use (stepped to in its preview strip) when this level lists it.
                is PageKind.ShaderBrowse -> browsePage(k.path).let { fresh ->
                    menu.rebuilt(p, fresh).let { if (inUseOn(k.path) >= 0) it.copy(selected = fresh.selected) else it }
                }
                // A row its page no longer lists (a parameter the new preset lacks; a DS layout or inset row after a
                // rotation or a controller): close its strip rather than adjust a row that is not shown.
                // A preset's strip stands over the picker level it was picked from, which has no row of that key.
                is PageKind.Adjust -> when {
                    k.key == ShaderOptions.PRESET -> adjustPage(k.key).takeIf { stack.lastOrNull()?.kind is PageKind.ShaderBrowse }
                    isVanishedParam(k.key) || stack.lastOrNull()?.rows?.none { (it as? MenuRow.Option)?.key == k.key } == true -> null
                    else -> adjustPage(k.key)
                }
                else -> p
            }
            if (page != null) stack += page
        }
        val empty = stack.indexOfFirst { it.kind is PageKind.Settings && it.rows.isEmpty() }
        state = state.copy(stack = if (empty > 0) stack.take(empty) else stack)
    }

    private fun isVanishedParam(key: String) =
        ShaderOptions.paramId(key) != null && params.none { ShaderOptions.paramKey(it.id) == key }

    fun optionsPage() = MenuPage(
        PageKind.Options, "Options",
        buildList {
            // The app's settings by what they are for ([OptionGroup]): Display and Controls always, the others only
            // with rows to show.
            shownGroups().forEach { add(MenuRow.Submenu(it.label, PageKind.Settings(it))) }
            add(MenuRow.Submenu(CoreOptionFilter.EMULATOR_LABEL, PageKind.CoreOptions))   // the core's own options
            add(MenuRow.Submenu("Save Changes", PageKind.SaveChanges))
        },
    )

    /**
     * Group [group]'s page ([OptionGroup]): its rows of this console's ([consoleRows]: the DS screens, the 3DS and Wii
     * controls, the graphics API, the pad, speed, audio) then of the frontend's ([frontendRows]), locked ones hidden.
     * Display holds Shaders (with Shader Screens), above Debug HUD, which stays last.
     */
    fun groupPage(group: OptionGroup) = MenuPage(
        PageKind.Settings(group), group.label,
        settingRows().filter { OptionGroup.of(it.key) == group && it.key != NdsOptions.SHADER_SCREENS }.map(::frontendRow)
            .let { rows -> if (group == OptionGroup.DISPLAY) withShaders(rows) else rows } +
            (if (group == OptionGroup.CONTROLS) listOf(MenuRow.Submenu(SHORTCUTS_LABEL, PageKind.Shortcuts), MenuRow.Submenu(TurboOptions.LABEL, PageKind.Turbo), MenuRow.Submenu(ButtonMapCapture.LABEL, PageKind.ButtonMapping)) else emptyList()) +
            // Controls ends with Adjust buttons, only while the pad skin's buttons are drawn (a controller draws none)
            (if (group == OptionGroup.CONTROLS && menu.adjustable()) listOf(MenuRow.Action(ADJUST_BUTTONS_LABEL, MenuAction.ADJUST_BUTTONS)) else emptyList()),
    )

    private fun withShaders(rows: List<MenuRow>): List<MenuRow> {
        val hud = rows.indexOfFirst { (it as? MenuRow.Option)?.key == FrontendOptions.DEBUG_HUD }.let { if (it < 0) rows.size else it }
        return rows.take(hud) + MenuRow.Submenu("Shaders", PageKind.Shaders) + rows.drop(hud)
    }

    /** Every app setting the running game shows: this console's rows, then the frontend's. */
    private fun settingRows(): List<FrontendOption> = consoleRows() + frontendRows()

    /** The groups with rows to show, in order; Display (Shaders) and Controls (Button Mapping) always. */
    private fun shownGroups(): List<OptionGroup> =
        (OptionGroup.grouped(settingRows()) { it.key }.map { it.first } + OptionGroup.DISPLAY + OptionGroup.CONTROLS).distinct().sortedBy { it.ordinal }

    /**
     * This console's own rows, locked ones left out, and Bottom screen while no second display is [secondConnected]. The
     * ones read only at launch ([FrontendOption.atLaunch]) are shown dimmed ([frontendRow]): set in Game Settings.
     */
    private fun consoleRows() = ConsoleSettings.tableFor(frontendTag, screen, displayMax3d, wiiuWide = wideWindow).filter {
        it.key !in frontendLocked && (secondConnected || it.key != BottomScreenOptions.KEY)
    }.shownFor(frontend).let { rows ->
        val view = ndsView
        when {
            view == null -> rows
            NdsOptions.appliesTo(frontendTag) -> NdsOptions.inGameRows(rows, frontend, view, screen)
            N3dsOptions.appliesTo(frontendTag) -> N3dsOptions.inGameRows(rows, view)
            WiiuOptions.appliesTo(frontendTag) -> WiiuOptions.inGameRows(rows, view)
            else -> rows
        }
    }.map { ConsoleSettings.fitted(it, frontend[it.key] ?: it.default).first }

    /**
     * The frontend's rows ([FrontendOptions.table]: scaling, sharpness, overlay, offsets, pad opacity, Debug HUD), locked
     * ones left out, and Overlay and the offsets while the app places the DS / 3DS screens ([overlayAvailable] false).
     */
    private fun frontendRows() = FrontendOptions.table.filter { it.key !in frontendLocked && (overlayAvailable || it.key !in PLACED_SCREENS_HIDE) }

    fun shadersPage() = MenuPage(
        PageKind.Shaders, "Shaders",
        buildList {
            add(presetRow())
            // Where a shader draws can be set before one is picked; only the parameters belong to the shader in use.
            // Shader Input only where the picture can be bigger than the console's own: elsewhere both choices feed the same picture.
            if (Res3dConsole.forTag(frontendTag) != null) {
                val input = shaders[ShaderOptions.INPUT] ?: ShaderOptions.INPUT_AUTO
                add(MenuRow.Option(
                    ShaderOptions.INPUT_LABEL, ShaderOptions.INPUT, input,
                    choices = ShaderOptions.INPUT_VALUES, index = ShaderOptions.INPUT_VALUES.indexOf(input), detail = ShaderOptions.INPUT_INFO,
                ))
            }
            settingRows().firstOrNull { it.key == NdsOptions.SHADER_SCREENS }?.let { add(frontendRow(it)) }
            // With the preset None there is nothing to tune or reset.
            if ((shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE) != ShaderOptions.NONE) {
                add(MenuRow.Submenu(ShaderOptions.PARAMS_LABEL, PageKind.ShaderParams))
                add(MenuRow.Action(ShaderOptions.RESET_LABEL, MenuAction.RESET_SHADER_PARAMS))
            }
        },
    )

    fun shaderParamsPage(): MenuPage {
        val rows = params.map(::paramRow)
        return MenuPage(PageKind.ShaderParams, ShaderOptions.PARAMS_LABEL, rows, footer = if (rows.isEmpty()) ShaderOptions.NO_PARAMS else "")
    }

    /** The Shaders page's Shader row: the preset in use by its name ([ShaderBrowse.label]); A opens the picker. */
    private fun presetRow(): MenuRow.Option {
        val value = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return MenuRow.Option(ShaderOptions.PRESET_LABEL, ShaderOptions.PRESET, ShaderBrowse.label(value, presets), detail = ShaderOptions.PRESET_INFO, opensList = true)
    }

    /** The row of a preset's live preview strip: its name between the arrows. */
    private fun presetStripRow(): MenuRow.Option {
        val value = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return MenuRow.Option(ShaderOptions.PRESET_LABEL, ShaderOptions.PRESET, ShaderBrowse.label(value, presets), visual = true)
    }

    /**
     * The picker's level at [path]: a row per folder (a group with what its shaders do) and per preset, the one in use
     * marked and, when it is on this level, highlighted; a group's description stands over its presets.
     */
    fun browsePage(path: String): MenuPage {
        val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        val entries = ShaderBrowse.entries(presets, path)
        val rows = entries.map { entry ->
            when (entry) {
                is ShaderBrowse.Folder -> MenuRow.Submenu(entry.label, PageKind.ShaderBrowse(entry.path), entry.info)
                is ShaderBrowse.Preset ->
                    MenuRow.Submenu(if (ShaderBrowse.isCurrent(entry, current)) "${entry.label}  $IN_USE_MARK" else entry.label, PageKind.ShaderPick(entry.value))
            }
        }
        val selected = inUseOn(path).takeIf { it >= 0 } ?: ShaderBrowse.holding(presets, path, current).coerceAtLeast(0)
        return MenuPage(PageKind.ShaderBrowse(path), ShaderBrowse.title(path), rows, selected = selected, intro = ShaderBrowse.intro(path))
    }

    /** The row of the preset in use on the picker's level at [path], or -1 when it is not there. */
    private fun inUseOn(path: String): Int {
        val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return ShaderBrowse.entries(presets, path).indexOfFirst { it is ShaderBrowse.Preset && ShaderBrowse.isCurrent(it, current) }
    }

    /**
     * A on a picker preset: it is used now, and (but for None, which has nothing to look at) its preview strip comes up
     * so the picture shows undimmed ([previewsShader]); B there comes back to the list.
     */
    fun pickShader(value: String): MenuEffect? {
        val effect = setFrontendValue(ShaderOptions.PRESET, value)
        if (value != ShaderOptions.NONE && state.page.kind is PageKind.ShaderBrowse && previewsShader()) menu.push(adjustPage(ShaderOptions.PRESET))
        return effect
    }

    /** Reset Parameters: every parameter of the preset in use back to its default, said in a message. */
    fun resetShaderParams(): MenuEffect {
        val entries = ShaderOptions.resetEntries(params)
        shaders = shaders + entries
        refreshFrontendPages()
        menu.push(menu.message("Shaders", ShaderOptions.RESET_DONE))
        return MenuEffect.SetShaders(entries)
    }

    /**
     * A picked shader gets the preview strip: not in the dual-screen panel, where the picture is on the other display and
     * shows the pick as it is, unless a DS or 3DS game shades its touch screen too (Shader Screens Both), which is the
     * panel's own display.
     */
    private fun previewsShader(): Boolean = !menu.inPanel || shadesTouchScreen()

    /** A DS or 3DS game whose shader draws on its touch screen too (Shader Screens Both). */
    private fun shadesTouchScreen(): Boolean =
        consoleRows().any { it.key == NdsOptions.SHADER_SCREENS } && frontend[NdsOptions.SHADER_SCREENS] == NdsOptions.SHADER_BOTH

    /**
     * The shader's preview strip is up over a touch screen it shades: on a DS / 3DS split the host gives the touch screen
     * back to its display meanwhile, so the shader shows on both screens while one is picked.
     */
    val touchPreview: Boolean get() = state.page.kind == PageKind.Adjust(ShaderOptions.PRESET) && shadesTouchScreen()

    private fun paramRow(p: ShaderParam): MenuRow.Option {
        val value = shaders[ShaderOptions.paramKey(p.id)] ?: ShaderOptions.format2(p.default)
        val choices = ShaderOptions.paramChoices(p)
        return MenuRow.Option(p.label, ShaderOptions.paramKey(p.id), value, visual = true, choices = choices, index = choices.indexOf(value))
    }

    /** The one row an Adjust page shows for [key]: a frontend setting, the preset, or a parameter. */
    fun adjustPage(key: String): MenuPage {
        val row = when {
            key == ShaderOptions.PRESET -> presetStripRow()
            ShaderOptions.paramId(key) != null ->
                paramRow(checkNotNull(params.firstOrNull { ShaderOptions.paramKey(it.id) == key }) { "not an active parameter: $key" })
            else -> frontendRow(checkNotNull(optionFor(key)) { "not a frontend key: $key" })
        }
        return MenuPage(PageKind.Adjust(key), row.label, listOf(row))
    }

    private fun frontendRow(o: FrontendOption): MenuRow.Option =
        if (padSkinShown && o.key == FrontendOptions.SCALING) {
            MenuRow.Option(o.label, o.key, ShortcutCapture.UNAVAILABLE, SCALING_SKIN_LINE, detail = SCALING_SKIN_INFO, enabled = false)
        } else if (padSkinShown && o.key == FrontendOptions.OVERLAY) {
            MenuRow.Option(o.label, o.key, ShortcutCapture.UNAVAILABLE, OVERLAY_SKIN_LINE, detail = OVERLAY_SKIN_INFO, enabled = false)
        } else if (o.key in layoutLocked) {
            MenuRow.Option(o.label, o.key, ShortcutCapture.UNAVAILABLE, LAYOUT_SKIN_LINE, detail = LAYOUT_SKIN_INFO)
        } else if (softwareLocked(o.key)) {
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            MenuRow.Option(o.label, o.key, o.labelOf(value), NdsOptions.SOFTWARE_NOTE)
        } else if (o.atLaunch) {
            // A change would do nothing until the next start, and is lost then unless saved: changed in Game Settings. Its
            // description stays there too: some depend on the phone (Graphics API's Auto), which this menu doesn't know.
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            MenuRow.Option(o.label, o.key, o.labelOf(value), AT_LAUNCH_LINE, detail = AT_LAUNCH_INFO, enabled = false)
        } else {
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            val values = if (o.key == FrontendOptions.OVERLAY) FrontendOptions.choices(o.key, overlays) else o.values
            // The row's brief line (none: compact); the full text in its info popup.
            val now = nds3dNow
            val wireless = localWirelessNow
            val shown = when {
                o.key == Res3dConsole.forTag(frontendTag)?.modeKey && now != null && value != Nds3dMode.PERFORMANCE.value -> "${o.labelOf(value)} · ${now}x now"
                o.key in LOCAL_WIRELESS_KEYS && wireless != null && value == N3dsOptions.LOCAL_WIRELESS_ON -> "${o.labelOf(value)} · $wireless"
                else -> o.labelOf(value)
            }
            MenuRow.Option(
                o.label, o.key, shown, o.brief, visual = o.visual,
                choices = values.map(o::labelOf), index = values.indexOf(value), detail = o.info,
            )
        }

    private companion object {
        val LOCAL_WIRELESS_KEYS = setOf(NdsOptions.LOCAL_WIRELESS, N3dsOptions.LOCAL_WIRELESS)
        val SKIN_UNAVAILABLE_DISPLAY = setOf(FrontendOptions.SCALING, FrontendOptions.OVERLAY)
        val PLACED_SCREENS_HIDE = setOf(FrontendOptions.OVERLAY, FrontendOptions.OFFSET_X, FrontendOptions.OFFSET_Y)
    }
}
