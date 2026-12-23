package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The top-centre notifications keep between the overlay clusters' system rows (MENU / STICK, SELECT /
 * START): the screen width less each row's reach from its edge (cutout inset, cluster padding, nudge, two pills, gap).
 */
class TopCentreWidthTest {
    @Test fun aPhoneInLandscapeLeavesTheMiddle() {
        // unit (360 − 32) / 6 ≈ 54.67; each row reaches 16 + 3.0 · 54.67 + 12 ≈ 192 dp.
        assertEquals(416f, nxTopCentreMaxWidth(800f, 360f, inset = 0f), 0.1f)
    }

    @Test fun theFlipCoverLeavesLittle() {
        // The cover's clusters fit half its width: unit (237 − 32) / 4.5 ≈ 45.56; each row ≈ 164.7 dp.
        assertEquals(144.7f, nxTopCentreMaxWidth(474f, 400f, inset = 0f), 0.1f)
    }

    @Test fun aCutoutPushesBothRowsIn() {
        assertEquals(356f, nxTopCentreMaxWidth(800f, 360f, inset = 30f), 0.1f)
    }
}
