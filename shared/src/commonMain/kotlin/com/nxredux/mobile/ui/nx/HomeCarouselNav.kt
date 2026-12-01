package com.nxredux.mobile.ui.nx

/** What a d-pad press does on the Carousel Home ([homeCarouselStep]). */
sealed interface HomeCarouselMove {
    data class To(val index: Int) : HomeCarouselMove
    data class SwitchTab(val step: Int) : HomeCarouselMove
    data object Stay : HomeCarouselMove
}

/**
 * The Carousel Home's d-pad (NX Redux home_carousel_layout.c) on its [count] cards: LEFT / RIGHT step along the row, no
 * wrap; past either end, switch tab. Every other button stays.
 */
internal fun homeCarouselStep(index: Int, count: Int, button: NxButton): HomeCarouselMove = when (button) {
    NxButton.LEFT -> if (index > 0) HomeCarouselMove.To(index - 1) else HomeCarouselMove.SwitchTab(-1)
    NxButton.RIGHT -> if (index < count - 1) HomeCarouselMove.To(index + 1) else HomeCarouselMove.SwitchTab(1)
    else -> HomeCarouselMove.Stay
}
