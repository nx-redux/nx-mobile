package com.nxredux.mobile.settings

/**
 * Moves the game lists' stored style and Backdrop art onto Carousel's Art type and Backdrop switch, so a list looks as
 * before: a stored Backdrop is a Carousel with Backdrop on and its box kind, a stored Carousel is square cards without
 * Backdrop. Any other style keeps its own and carries the stored Backdrop art for a later switch to Carousel.
 */
object GameListCarouselMigration {
    /** [style] null means no style was stored, so it stays unset. */
    data class Result(val style: MenuStyle?, val art: CarouselArt, val backdrop: Boolean)

    fun migrate(storedStyle: String?, storedBackdropArt: String?): Result {
        val style = MenuStyle.entries.firstOrNull { it.name == storedStyle }
        val boxArt = CarouselArt.fromStored(BackdropArt.fromStored(storedBackdropArt).name)
        return when (style) {
            MenuStyle.CAROUSEL -> Result(MenuStyle.CAROUSEL, CarouselArt.SQUARE, false)
            MenuStyle.BACKDROP -> Result(MenuStyle.CAROUSEL, boxArt, true)
            else -> Result(style, boxArt, true)
        }
    }
}
