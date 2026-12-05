package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.BackdropGame
import kotlin.test.Test
import kotlin.math.min
import kotlin.test.assertEquals

class CutOutRowGapTest {
    // The default text size's caption measures: 18 sp name lines (≈ 21.1 dp), 14.4 sp info rows (≈ 16.9 dp), 3 dp apart.
    private val nameH = 21.1f
    private val rowH = 16.9f
    private val backdropCaption = 2 * STACK_CAPTION_GAP.value + nameH + 2 * rowH
    private val cardRoom = CAPTION_GAP + 2 * nameH
    private val cardNeed = carouselCaptionNeed(nameH, 2 * nameH, rowH, STACK_CAPTION_GAP.value)

    // (body width, box height): the Nova's game list box (its 640 x 436 frame less the title and hint rows), the whole
    // frame, a phone upright and a phone held sideways.
    private val screens = listOf(640f to 312f, 640f to 436f, 411f to 791f, 915f to 287f)

    private fun portraitRow(w: Float, h: Float) =
        carouselRowPlace(h, cardRoom, w, carouselItemHMax(h, cardNeed), cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g

    private fun cutOutRow(w: Float, h: Float): RowGeometry {
        val band = backdropRowPlace(BackdropSlot.BOX, true, h, 0f, backdropCaption, bodyW = w).g
        return band.copy(gap = cutOutRowGap(h, cardRoom, w, carouselItemHMax(h, cardNeed)))
    }

    /** The space between item [a]'s and item [a] + 1's drawn edges with the row at rest on [at]. */
    private fun cutOutGap(g: RowGeometry, widths: FloatArray, at: Int, a: Int): Float {
        fun half(i: Int) = widths[i] * rowItem(RowStyle.BACKDROP, (i - at).toFloat(), g).scale / 2
        return (rowItemDxVar(g, a + 1, at.toFloat(), widths) - half(a + 1)) - (rowItemDxVar(g, a, at.toFloat(), widths) + half(a))
    }

    /** [n] games of [art] with no pictures: the loaded [aspects] the tests pass decide their widths. */
    private fun row(n: Int, art: CarouselArt = CarouselArt.BOX3D) = List(n) { BackdropGame(null, null, "Game $it", art = art) }

    private fun portraitGap(g: RowGeometry, a: Int): Float {
        fun item(d: Int) = rowItem(RowStyle.CAROUSEL, d.toFloat(), g)
        return (item(a + 1).dx - g.itemW * item(a + 1).scale / 2) - (item(a).dx + g.itemW * item(a).scale / 2)
    }

    // Every cut-out Art type, and a mixed row (a 2D row with a game falling back to portrait or 3D art), shows the
    // Portrait card row's gap between neighbours: the selection to its first neighbour, and between neighbours.
    @Test fun every_cut_out_row_shows_the_portrait_rows_gap() {
        val shapes = mapOf(
            CarouselArt.BOX2D to listOf(PLACEHOLDER_ASPECT),
            CarouselArt.BOX3D to listOf(554f / 705f, 1f, 0.6f),
            CarouselArt.MIX to listOf(1.4f, 4f / 3f),
            CarouselArt.WHEEL to listOf(3f, 1.2f),
        )
        for ((w, h) in screens) {
            val p = portraitRow(w, h)
            val g = cutOutRow(w, h)
            val first = portraitGap(p, 0)
            val further = portraitGap(p, 1)
            assertEquals(p.gap, first, 1e-3f)
            assertEquals(p.gap, further, 1f)   // the tapered Portrait row's, within a dp
            for ((art, aspects) in shapes) for (a in aspects) {
                val widths = cutOutWidths(g, row(7, art), (0 until 7).associateWith { a })
                assertEquals(first, cutOutGap(g, widths, 3, 3), 1e-3f, "$art $a on $w x $h, selection")
                assertEquals(first, cutOutGap(g, widths, 3, 2), 1e-3f, "$art $a on $w x $h, left")
                assertEquals(further, cutOutGap(g, widths, 3, 4), 1f, "$art $a on $w x $h, neighbours")
            }
            val mixed = cutOutWidths(g, row(5, CarouselArt.BOX2D), mapOf(0 to PLACEHOLDER_ASPECT, 1 to 2f / 3f, 2 to PLACEHOLDER_ASPECT, 3 to 554f / 705f))
            for (a in 0 until 4) assertEquals(p.gap, cutOutGap(g, mixed, 2, a), 1e-3f, "mixed $a on $w x $h")
        }
    }

    // The boxes keep their size: the 2D case drawn in the row is the one the slot draws, and the selection stays centred.
    @Test fun the_boxes_keep_their_size_and_the_selection_its_place() {
        for ((w, h) in screens) {
            val g = cutOutRow(w, h)
            assertEquals(placeholderBoxSize(g.itemW, g.itemH).first, cutOutDrawnW(g.itemW, g.itemH, PLACEHOLDER_ASPECT), 1e-4f)
            assertEquals(g.itemW, cutOutDrawnW(g.itemW, g.itemH, 3f), 1e-4f)          // a wide picture fills the slot's width
            assertEquals(g.itemH * 0.6f, cutOutDrawnW(g.itemW, g.itemH, 0.6f), 1e-4f)  // a tall one its height
            val widths = cutOutWidths(g, row(5), mapOf(1 to 1f, 2 to 0.6f))
            for (k in 0 until 5) assertEquals(0f, rowItemDxVar(g, k, k.toFloat(), widths), 1e-4f)
        }
    }

    // Before a picture loads: a cased 2D box (or the placeholder) is the case; a picture fitted whole takes its last
    // measured shape, else its kind's usual one (3D box 0.8, portrait 2:3, wheel 2.5, Mix 4:3).
    @Test fun an_unloaded_cut_out_takes_its_known_or_usual_shape() {
        val g = RowGeometry(itemW = 192f, itemH = 195f, scale = 0.62f, gap = 14f, top = 0f)
        val case = placeholderBoxSize(g.itemW, g.itemH).first
        fun w(game: BackdropGame, known: Map<String, Float> = emptyMap()) = cutOutWidths(g, listOf(game), emptyMap()) { known[it] }[0]
        val box3d = BackdropGame("b3?v=1", null, "G", box2dUrl = "b2?v=1", wheelUrl = "w?v=1", mixUrl = "m?v=1", portraitUrl = "p?v=1")
        assertEquals(case, w(box3d.copy(art = CarouselArt.BOX2D)), 1e-4f)
        assertEquals(case, w(box3d.copy(art = CarouselArt.BOX2D), mapOf("b2?v=1" to 2f)), 1e-4f)   // the case, whatever the cover
        assertEquals(case, w(BackdropGame(null, null, "G")), 1e-4f)   // the placeholder
        assertEquals(g.itemH * BOX3D_TYPICAL_ASPECT, w(box3d), 1e-4f)
        assertEquals(g.itemH * PORTRAIT_ART_ASPECT, w(BackdropGame(null, null, "G", portraitUrl = "p?v=1")), 1e-4f)
        assertEquals(g.itemW, w(box3d.copy(art = CarouselArt.WHEEL)), 1e-4f)
        assertEquals(min(g.itemW, g.itemH * MIX_TYPICAL_ASPECT), w(box3d.copy(art = CarouselArt.MIX)), 1e-4f)
        // A cache hit: the shape measured last time, for the 3D box, the wheel and the Mix.
        val known = mapOf("b3?v=1" to 0.9f, "w?v=1" to 0.5f, "m?v=1" to 0.7f)
        assertEquals(g.itemH * 0.9f, w(box3d, known), 1e-4f)
        assertEquals(g.itemH * 0.5f, w(box3d.copy(art = CarouselArt.WHEEL), known), 1e-4f)
        assertEquals(g.itemH * 0.7f, w(box3d.copy(art = CarouselArt.MIX), known), 1e-4f)
        // A replaced picture has a new ref: the old shape is not used, the usual one is until it is measured.
        assertEquals(g.itemH * BOX3D_TYPICAL_ASPECT, w(box3d.copy(boxartUrl = "b3?v=2"), known), 1e-4f)
        // The loaded shape wins over a cached one.
        assertEquals(g.itemH * 0.6f, cutOutWidths(g, listOf(box3d), mapOf(0 to 0.6f)) { known[it] }[0], 1e-4f)
    }
}
