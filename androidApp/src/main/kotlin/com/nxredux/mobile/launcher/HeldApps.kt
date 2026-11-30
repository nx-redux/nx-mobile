package com.nxredux.mobile.launcher

/**
 * The two apps dual mode keeps track of: the one on the top screen and the one last opened on the bottom (the menu's own
 * display). An app is in one place at a time, so moving the bottom app to the top leaves the bottom empty; when the top
 * screen is freed both are forgotten: the bottom app is only "the other one" while something holds the top.
 */
internal class HeldApps {
    var top: String? = null
        private set
    var bottom: String? = null
        private set

    fun topOpened(id: String) {
        top = id
        if (bottom == id) bottom = null
    }

    fun bottomOpened(id: String) { bottom = id }

    fun freed() {
        top = null
        bottom = null
    }
}
