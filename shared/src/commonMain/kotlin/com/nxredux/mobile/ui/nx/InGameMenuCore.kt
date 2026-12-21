package com.nxredux.mobile.ui.nx

/**
 * [InGameMenuModel] as its parts use it ([InGameMenuBindings], [InGameMenuPanel]): the page stack they rebuild their open pages on, and what
 * they read of the rest of the menu.
 */
internal interface MenuCore {
    /** [InGameMenuModel.state]; a part sets it as the model does. */
    var state: MenuState
    /** The console's tag ([InGameMenuModel.setFrontend]). */
    val frontendTag: String
    /** Quitting writes a resume point. */
    val quitSaves: Boolean
    /** A netplay session or a DS game's local wireless is on: what would break it is hidden. */
    val sessionLocked: Boolean
    val downloadPlayClient: Boolean
    /** [InGameMenuModel.panelBeside]. */
    val panelBeside: Boolean

    fun push(page: MenuPage)
    fun popTo(kind: PageKind)
    /** [new] with [old]'s title, keeping the selected row when it survives. */
    fun rebuilt(old: MenuPage, new: MenuPage): MenuPage
    fun message(title: String, text: String): MenuPage
    /** The root page, Options and Controls built again, and the panel fixed. */
    fun refreshRoot()
    /** The Reset dialog pushed over the page shown. */
    fun askReset()
}
