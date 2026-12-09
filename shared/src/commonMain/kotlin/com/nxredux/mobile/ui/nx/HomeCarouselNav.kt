package com.nxredux.mobile.ui.nx

import kotlin.math.min

/** What a d-pad press does on the Carousel Home ([homeCarouselStep]). */
sealed interface HomeCarouselMove {
    data class To(val index: Int) : HomeCarouselMove
    data class SwitchTab(val step: Int) : HomeCarouselMove
    data object Stay : HomeCarouselMove
}

/**
 * The Carousel Home's d-pad on its [count] cards and its tools [strip] (row indices after the cards). On the row LEFT /
 * RIGHT step along it, no wrap, and past either end switch tab; UP or DOWN go to the strip's middle square (it is
 * centred under the card; of two middles the left). In the strip LEFT / RIGHT walk it and past its ends switch tab; UP
 * or DOWN go back to the card it was left from ([back]). No strip: UP and DOWN stay. A [vertical] stack: UP / DOWN step
 * along it, no wrap, DOWN past its end to the strip's first square; LEFT / RIGHT switch tab; in the strip UP goes back.
 */
internal fun homeCarouselStep(
    index: Int, count: Int, button: NxButton, strip: IntRange = IntRange.EMPTY, back: Int = 0, vertical: Boolean = false,
): HomeCarouselMove {
    if (vertical) return homeStackStep(index, count, button, strip, back)
    if (index in strip) return when (button) {
        NxButton.LEFT -> if (index > strip.first) HomeCarouselMove.To(index - 1) else HomeCarouselMove.SwitchTab(-1)
        NxButton.RIGHT -> if (index < strip.last) HomeCarouselMove.To(index + 1) else HomeCarouselMove.SwitchTab(1)
        NxButton.UP, NxButton.DOWN -> HomeCarouselMove.To(back.coerceIn(0, (count - 1).coerceAtLeast(0)))
        else -> HomeCarouselMove.Stay
    }
    return when (button) {
        NxButton.LEFT -> if (index > 0) HomeCarouselMove.To(index - 1) else HomeCarouselMove.SwitchTab(-1)
        NxButton.RIGHT -> if (index < count - 1) HomeCarouselMove.To(index + 1) else HomeCarouselMove.SwitchTab(1)
        NxButton.UP, NxButton.DOWN -> if (strip.isEmpty()) HomeCarouselMove.Stay else HomeCarouselMove.To(strip.first + (strip.last - strip.first) / 2)
        else -> HomeCarouselMove.Stay
    }
}

/** [homeCarouselStep] on a vertical stack. */
private fun homeStackStep(index: Int, count: Int, button: NxButton, strip: IntRange, back: Int): HomeCarouselMove {
    if (index in strip) return when (button) {
        NxButton.LEFT -> if (index > strip.first) HomeCarouselMove.To(index - 1) else HomeCarouselMove.SwitchTab(-1)
        NxButton.RIGHT -> if (index < strip.last) HomeCarouselMove.To(index + 1) else HomeCarouselMove.SwitchTab(1)
        NxButton.UP -> HomeCarouselMove.To(back.coerceIn(0, (count - 1).coerceAtLeast(0)))
        else -> HomeCarouselMove.Stay
    }
    return when (button) {
        NxButton.UP -> if (index > 0) HomeCarouselMove.To(index - 1) else HomeCarouselMove.Stay
        NxButton.DOWN -> if (index < count - 1) HomeCarouselMove.To(index + 1) else if (strip.isEmpty()) HomeCarouselMove.Stay else HomeCarouselMove.To(strip.first)
        NxButton.LEFT -> HomeCarouselMove.SwitchTab(-1)
        NxButton.RIGHT -> HomeCarouselMove.SwitchTab(1)
        else -> HomeCarouselMove.Stay
    }
}

/** The selected card's size, dp: 212 (300 on a tablet), less on a short screen so it keeps 8 dp above and below. */
internal fun homeCarouselCard(roomH: Float, tv: Boolean): Float = min(if (tv) 300f else 212f, roomH - 16f)

/** The cards beside the selected one, as a share of its size. */
internal const val HOME_CAROUSEL_SIDE = 0.76f
