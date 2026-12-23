package com.nxredux.mobile.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.theme.NxTextSizes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PillRowLabelTest {
    @Test fun aRowWithoutSecondaryTextIsItsLabelAlone() {
        val label = nxRowLabel(NxRow("Metroid"), Color.Gray, 20.sp)
        assertEquals("Metroid", label.text)
        assertTrue(label.spanStyles.isEmpty())
    }

    // Two spaces, then the secondary text alone in the muted ink at the secondary size.
    @Test fun secondaryTextFollowsTheLabelMutedAndSmaller() {
        val label = nxRowLabel(NxRow("Saves", secondary = "12"), Color.Gray, 20.sp)
        assertEquals("Saves  12", label.text)
        val span = label.spanStyles.single()
        assertEquals(7 to 9, span.start to span.end)
        assertEquals(Color.Gray, span.item.color)
        assertEquals(NxTextSizes.secondary(20.sp), span.item.fontSize)
    }
}
