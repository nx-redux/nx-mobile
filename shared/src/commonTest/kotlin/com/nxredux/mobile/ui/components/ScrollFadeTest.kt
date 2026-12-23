package com.nxredux.mobile.ui.components

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.layouts.HOME_FADE
import kotlin.test.Test
import kotlin.test.assertEquals

class ScrollFadeTest {
    // One "more this way" height everywhere: [nxScrollFade] takes no other, and Home's fade is the same.
    @Test fun the_scroll_fade_is_twenty_dp() {
        assertEquals(20.dp, NX_SCROLL_FADE)
        assertEquals(NX_SCROLL_FADE.value, HOME_FADE)
    }

    // One smoothstep curve: clear at the edge, opaque inside, half way at the middle, flat at both ends.
    @Test fun every_fade_follows_one_smoothstep_curve() {
        val ramp = nxFadeRamp(edge = 0f, inner = 1f)
        assertEquals(0f, ramp.first().second.alpha, 1e-3f)
        assertEquals(1f, ramp.last().second.alpha, 1e-3f)
        fun alphaAt(t: Float) = ramp.first { it.first >= t - 1e-4f }.second.alpha
        assertEquals(0.156f, alphaAt(0.25f), 0.01f)
        assertEquals(0.5f, alphaAt(0.5f), 0.01f)
        assertEquals(0.844f, alphaAt(0.75f), 0.01f)
        // Running the other way (a bottom or right edge) is the same curve mirrored, positions still in order.
        val back = nxFadeRamp(edge = 1f, inner = 0f)
        assertEquals(back.sortedBy { it.first }, back)
        assertEquals(0f, back.last().second.alpha, 1e-3f)
        assertEquals(1f, back.first().second.alpha, 1e-3f)
    }

    // The fade is the standard 20 on a long side; on a short one the two never pass its middle.
    @Test fun an_edge_fade_never_passes_the_middle() {
        assertEquals(0f to 60f, nxEdgeFadeSpan(length = 900f, inset = 0f, fade = 60f))
        assertEquals(0f to 40f, nxEdgeFadeSpan(length = 80f, inset = 0f, fade = 60f))
        assertEquals(0f to 0f, nxEdgeFadeSpan(length = 0f, inset = 0f, fade = 60f))
    }

    // A Carousel's fades start inside the screen's margin: the margin at most a quarter of the side, the fade in what is left of its half.
    @Test fun an_inset_fade_starts_inside_the_margin() {
        assertEquals(36f to 60f, nxEdgeFadeSpan(length = 900f, inset = 36f, fade = 60f))
        assertEquals(25f to 25f, nxEdgeFadeSpan(length = 100f, inset = 36f, fade = 60f))
    }
}
