package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.pad.NxButton

/** The index after [button] in a menu of [count] items: UP/DOWN loop past either end, anything else stays. */
internal fun menuStep(index: Int, count: Int, button: NxButton): Int = when {
    count <= 0 -> index
    button == NxButton.UP -> (index - 1).mod(count)
    button == NxButton.DOWN -> (index + 1).mod(count)
    else -> index
}
