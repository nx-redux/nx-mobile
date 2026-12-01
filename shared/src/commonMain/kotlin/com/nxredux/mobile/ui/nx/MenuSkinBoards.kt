package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.skin.SkinChoice
import com.nxredux.mobile.skin.SkinFamily
import com.nxredux.mobile.skin.SkinPackManifest
import com.nxredux.mobile.skin.SkinVariant

/** What a device is to the menu's pad skin: which of a pack's boards its screens can ever draw ([menuSkinBoards]). */
enum class MenuSkinDevice {
    /** No hinge (a phone, a tablet): the window it has now, turned either way. */
    ONE_SCREEN,
    /** A foldable whose one screen folds across (a flip): that screen either way, and half-folded upright. */
    FLIP,
    /** A foldable with a cover screen and a tablet-class inner one: both screens either way. */
    BOOK,
}

/**
 * The device from its hinge ([canHalfFold]: the hinge angle sensor, which an external display or a presentation never
 * adds), whether the window has a fold in it ([foldInWindow], the window manager's folding feature; null until it has
 * reported) and whether the window is tablet-class ([tabletWindow]). A fold in a phone-class window is a flip's main
 * screen; a fold in a tablet-class window, or a foldable's window with none (its cover), is a book's. Null: not known yet.
 */
fun menuSkinDevice(canHalfFold: Boolean, foldInWindow: Boolean?, tabletWindow: Boolean): MenuSkinDevice? = when {
    !canHalfFold -> MenuSkinDevice.ONE_SCREEN
    foldInWindow == null -> null
    foldInWindow && !tabletWindow -> MenuSkinDevice.FLIP
    else -> MenuSkinDevice.BOOK
}

/**
 * The pictures (boards and their parts) of [pack] the menu can draw on [device], whose window is now [windowW] x
 * [windowH] px at [densityDpi] ([tablet]: tablet-class; [twoScreens]: the menu may take the skin's two screens). One
 * screen: the boards placed for this window and for it turned. A flip: those and the half-folded upright one. A book:
 * every menu board but the half-folded phone's, since its other screen's size is not known from this one.
 */
fun menuSkinBoards(pack: SkinPackManifest, device: MenuSkinDevice, windowW: Int, windowH: Int, densityDpi: Int, tablet: Boolean, twoScreens: Boolean): Set<String> {
    if (device == MenuSkinDevice.BOOK) {
        return pack.layouts.filter { it.variant == SkinVariant.MENU && it.family != SkinFamily.FLEX }.flatMap { listOfNotNull(it.image, it.parts) }.toSet()
    }
    val foldable = device == MenuSkinDevice.FLIP
    fun placed(w: Int, h: Int, hingeY: Float?): List<String> {
        // the shell's rule: two screens upright, or sideways only half-folded
        val canTwo = tablet && twoScreens && (h > w || hingeY != null)
        val p = SkinChoice.placeMenu(pack, w, h, densityDpi, foldable = foldable, tablet = tablet, hingeY = hingeY, twoScreens = canTwo) ?: return emptyList()
        return listOfNotNull(p.spec.image, p.spec.parts)
    }
    val upright = if (windowH > windowW) windowW to windowH else windowH to windowW
    return buildSet {
        addAll(placed(windowW, windowH, null))
        addAll(placed(windowH, windowW, null))
        if (foldable) addAll(placed(upright.first, upright.second, upright.second / 2f))
    }
}
