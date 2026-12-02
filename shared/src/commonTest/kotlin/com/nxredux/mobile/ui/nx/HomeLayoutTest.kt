package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nx_mark
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeLayoutTest {
    // A Home badge's pill over a picture is solid: its translucent black laid on the ground it shows on the plain ground,
    // so it looks the same there and hides the art under it; its word in the ink reads at least 4.5:1 on it.
    @Test fun theBadgeFillIsTheTranslucentPillOnTheGround() {
        val colors = NxColors()
        val fill = homeBadgeFill(colors.background)
        assertEquals(1f, fill.alpha)
        assertEquals(Color.Black.copy(alpha = 0.62f).compositeOver(colors.background), fill)
        val grey = Color(0xFF808080)
        assertEquals(1f, homeBadgeFill(grey).alpha)
        assertEquals(Color.Black.copy(alpha = 0.62f).compositeOver(grey), homeBadgeFill(grey))
        val (hi, lo) = listOf(colors.listText.luminance(), fill.luminance()).sortedDescending()
        assertTrue((hi + 0.05f) / (lo + 0.05f) >= 4.5f, "contrast ${(hi + 0.05f) / (lo + 0.05f)}")
    }

    @Test fun signedOutDropsAchievementData() {
        val lines = listOf(InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35"), InfoLine(InfoKind.NEXT, "Next: That Was Easy"), InfoLine(InfoKind.TIME, "Today, 1m 31s total"))
        assertEquals(lines, homeInfo(lines, signedIn = true))
        assertEquals(listOf(InfoLine(InfoKind.TIME, "Today, 1m 31s total")), homeInfo(lines, signedIn = false))
    }

    // Home's captions (Continue, the pinned games) keep only the TIME segment, in place, whatever else there is.
    @Test fun captionsKeepOnlyTheTime() {
        val time = InfoLine(InfoKind.TIME, "Yesterday, 1h 12m total")
        val lines = listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 35"), InfoLine(InfoKind.NEXT, "Next: That Was Easy"), time)
        assertEquals(listOf(time), timeOnly(lines))
        assertEquals(emptyList(), timeOnly(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35"))))   // no time: no caption line
        assertEquals(emptyList(), timeOnly(emptyList()))
    }

    // Pick a game's NX mark: the drawn mark (not its 108 viewBox) is 60% of the card's height.
    @Test fun theMarkIsSixtyPercentOfTheCard() {
        for ((h, drawn) in listOf(328f to 196.8f, 275f to 165f, 600f to 360f, 813f to 487.8f, 395f to 237f, 232f to 139.2f)) {
            assertEquals(drawn, homeMarkBox(h) * 44.13f / 108f, 0.01f)
        }
    }

    // The mark is the app's own nx_mark, at 10%.
    @Test fun theMarkIsFaint() {
        assertEquals(com.nxredux.mobile.shared.res.Res.drawable.nx_mark, homePickMark)
        assertEquals(0.10f, HOME_MARK_ALPHA)
    }
}
