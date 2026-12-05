package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.CarouselArt
import kotlin.test.Test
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
                val widths = cutOutWidths(g, 7, art, (0 until 7).associateWith { a })
                assertEquals(first, cutOutGap(g, widths, 3, 3), 1e-3f, "$art $a on $w x $h, selection")
                assertEquals(first, cutOutGap(g, widths, 3, 2), 1e-3f, "$art $a on $w x $h, left")
                assertEquals(further, cutOutGap(g, widths, 3, 4), 1f, "$art $a on $w x $h, neighbours")
            }
            val mixed = cutOutWidths(g, 5, CarouselArt.BOX2D, mapOf(0 to PLACEHOLDER_ASPECT, 1 to 2f / 3f, 2 to PLACEHOLDER_ASPECT, 3 to 554f / 705f))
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
            val widths = cutOutWidths(g, 5, CarouselArt.BOX3D, mapOf(1 to 1f, 2 to 0.6f))
            for (k in 0 until 5) assertEquals(0f, rowItemDxVar(g, k, k.toFloat(), widths), 1e-4f)
        }
    }

    // Before a picture loads, a 2D or 3D box row takes the case's shape, Wheel and Mix the slot's width.
    @Test fun an_unloaded_cut_out_takes_its_types_shape() {
        val g = RowGeometry(itemW = 192f, itemH = 195f, scale = 0.62f, gap = 14f, top = 0f)
        val case = placeholderBoxSize(g.itemW, g.itemH).first
        assertEquals(case, cutOutWidths(g, 1, CarouselArt.BOX2D, emptyMap())[0], 1e-4f)
        assertEquals(case, cutOutWidths(g, 1, CarouselArt.BOX3D, emptyMap())[0], 1e-4f)
        assertEquals(g.itemW, cutOutWidths(g, 1, CarouselArt.WHEEL, emptyMap())[0], 1e-4f)
        assertEquals(g.itemW, cutOutWidths(g, 1, CarouselArt.MIX, emptyMap())[0], 1e-4f)
    }
}
