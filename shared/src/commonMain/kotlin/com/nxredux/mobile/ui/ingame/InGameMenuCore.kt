package com.nxredux.mobile.ui.ingame

/**
 * [InGameMenuModel] as its parts use it ([InGameMenuSession], [InGameMenuSettings], [InGameMenuCoreOptions],
 * [InGameMenuBindings], [InGameMenuPanel]): the page stack they rebuild their open pages on, and what they read of the
 * rest of the menu.
 */
internal interface MenuCore {
    /** [InGameMenuModel.state]; a part sets it as the model does. */
    var state: MenuState
    /** The console's tag ([InGameMenuSettings.frontendTag]). */
    val frontendTag: String
    /** Quitting writes a resume point. */
    val quitSaves: Boolean
    /** A netplay session or a DS game's local wireless is on: what would break it is hidden. */
    val sessionLocked: Boolean
    val downloadPlayClient: Boolean
    /** [InGameMenuModel.panelBeside]. */
    val panelBeside: Boolean
    /** [InGameMenuModel.inPanel]. */
    val inPanel: Boolean

    fun push(page: MenuPage)
    fun popTo(kind: PageKind)
    /** [new] with [old]'s title, keeping the selected row when it survives. */
    fun rebuilt(old: MenuPage, new: MenuPage): MenuPage
    fun message(title: String, text: String): MenuPage
    /** Each open page [fresh] builds again takes that build's place ([rebuilt]); a page it gives null for stays as it is. */
    fun rebuildPages(fresh: (PageKind) -> MenuPage?)
    /** The root page, Options and Controls built again, and the panel fixed. */
    fun refreshRoot()
    /** The Reset dialog pushed over the page shown. */
    fun askReset()
    /** Adjust buttons is offered ([InGameMenuBindings.adjustable]). */
    fun adjustable(): Boolean
    /** [InGameMenuPanel.fixPanel]. */
    fun fixPanel()
}
