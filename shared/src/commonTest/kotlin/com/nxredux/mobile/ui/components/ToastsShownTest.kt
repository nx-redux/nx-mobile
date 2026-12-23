package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class ToastsShownTest {
    @Test fun newToastsFollowInTheQueuesOrder() {
        assertEquals(listOf(1L, 2L), toastsShownAfter(emptyList(), listOf(1L, 2L)))
        assertEquals(listOf(1L, 2L, 3L), toastsShownAfter(listOf(1L, 2L), listOf(1L, 2L, 3L)))
    }

    @Test fun aToastThatLeftTheQueueKeepsItsPlace() {
        assertEquals(listOf(1L, 2L, 3L), toastsShownAfter(listOf(1L, 2L, 3L), listOf(1L, 3L)))
    }

    @Test fun allLeftAndANewOneCame() {
        assertEquals(listOf(1L, 2L, 3L), toastsShownAfter(listOf(1L, 2L), listOf(3L)))
    }
}
