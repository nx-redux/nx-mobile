package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.pad.NxButton


/** What a d-pad press does on the Carousel Home ([homeCarouselStep]). */
sealed interface HomeCarouselMove {
    data class To(val index: Int) : HomeCarouselMove
    data class SwitchTab(val step: Int) : HomeCarouselMove
    data object Stay : HomeCarouselMove
}

/**
 * The d-pad on Carousel Home's rows ([cards]): inside the tools' group from square to square ([homeGroupStep]),
 * elsewhere and past the group's sides from card to card, along the row ([homeCarouselStep]) or a [vertical] stack.
 */
internal fun homeCardsStep(row: Int, cards: HomeCards, button: NxButton, fresh: Boolean, vertical: Boolean): HomeCarouselMove {
    if (row in cards.group) homeGroupStep(row - cards.group.first, cards.tools, button)?.let { return HomeCarouselMove.To(cards.group.first + it) }
    val card = cards.cardOf(row)
    val m = if (vertical) homeStackStep(card, cards.count, button) else homeCarouselStep(card, cards.count, button, fresh)
    if (m !is HomeCarouselMove.To) return m
    return if (m.index == card) HomeCarouselMove.Stay else HomeCarouselMove.To(cards.enter(m.index, button))
}

/**
 * The d-pad on a Carousel row of [count] cards and a tablet's dock, [strip] (row indices after the cards). On the row
 * LEFT / RIGHT step along it, a [fresh] press going round past either end ([rowStep]); UP or DOWN go to the dock's
 * middle square (of two middles the left). In the dock LEFT / RIGHT walk it and stop at its ends; UP or DOWN go back to
 * the card it was left from ([back]). No dock: UP and DOWN stay.
 */
internal fun homeCarouselStep(
    index: Int, count: Int, button: NxButton, fresh: Boolean, strip: IntRange = IntRange.EMPTY, back: Int = 0,
): HomeCarouselMove {
    if (index in strip) return when (button) {
        NxButton.LEFT -> if (index > strip.first) HomeCarouselMove.To(index - 1) else HomeCarouselMove.Stay
        NxButton.RIGHT -> if (index < strip.last) HomeCarouselMove.To(index + 1) else HomeCarouselMove.Stay
        NxButton.UP, NxButton.DOWN -> HomeCarouselMove.To(back.coerceIn(0, (count - 1).coerceAtLeast(0)))
        else -> HomeCarouselMove.Stay
    }
    return when (button) {
        NxButton.LEFT, NxButton.RIGHT -> HomeCarouselMove.To(rowStep(index, count, button, fresh))
        NxButton.UP, NxButton.DOWN -> if (strip.isEmpty()) HomeCarouselMove.Stay else HomeCarouselMove.To(strip.first + (strip.last - strip.first) / 2)
        else -> HomeCarouselMove.Stay
    }
}

/** The d-pad on a vertical stack of [count] cards: UP / DOWN step along it, no wrap; LEFT / RIGHT, which scroll nothing there, switch tab. */
private fun homeStackStep(index: Int, count: Int, button: NxButton): HomeCarouselMove = when (button) {
    NxButton.UP -> if (index > 0) HomeCarouselMove.To(index - 1) else HomeCarouselMove.Stay
    NxButton.DOWN -> if (index < count - 1) HomeCarouselMove.To(index + 1) else HomeCarouselMove.Stay
    NxButton.LEFT -> HomeCarouselMove.SwitchTab(-1)
    NxButton.RIGHT -> HomeCarouselMove.SwitchTab(1)
    else -> HomeCarouselMove.Stay
}
