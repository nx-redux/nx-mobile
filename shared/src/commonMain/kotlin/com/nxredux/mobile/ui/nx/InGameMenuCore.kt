package com.nxredux.mobile.ui.nx

/**
 * [InGameMenuModel] as its parts use it ([InGameMenuBindings]): the page stack they rebuild their open pages on, and what
 * they read of the rest of the menu.
 */
internal interface MenuCore {
    /** [InGameMenuModel.state]; a part sets it as the model does. */
    var state: MenuState
    /** The console's tag ([InGameMenuModel.setFrontend]). */
    val frontendTag: String
    /** Quitting writes a resume point. */
    val quitSaves: Boolean

    fun push(page: MenuPage)
    /** [new] with [old]'s title, keeping the selected row when it survives. */
    fun rebuilt(old: MenuPage, new: MenuPage): MenuPage
    fun message(title: String, text: String): MenuPage
    /** The root page, Options and Controls built again, and the panel fixed. */
    fun refreshRoot()
}
