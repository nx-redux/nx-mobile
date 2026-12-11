package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.BackdropGame
import kotlin.test.Test
import kotlin.math.min
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CutOutRowGapTest {
    // The default text size's caption measures: 18 sp name lines (≈ 21.1 dp), 14.4 sp info rows (≈ 16.9 dp), 3 dp apart.
    private val nameH = 21.1f
    private val rowH = 16.9f
    private fun captionH(w: Float, h: Float) =
        gameCaptionH(nameH, rowH, gameCaptionRowCount(h, w, carouselCardAspect(CarouselArt.PORTRAIT), nameH, rowH))

    // (body width, box height): the Nova's game list box (its 640 x 436 frame less the title and hint rows), the whole
    // frame, a phone upright and a phone held sideways.
    private val screens = listOf(640f to 312f, 640f to 436f, 411f to 791f, 915f to 287f)

    private fun portraitRow(w: Float, h: Float) =
        gameCarouselPlace(h, w, carouselCardAspect(CarouselArt.PORTRAIT), captionH(w, h), gameCaptionH(nameH, rowH, 1)).g

    private fun cutOutRow(w: Float, h: Float): RowGeometry {
        val band = backdropRowPlace(BackdropSlot.BOX, true, h, captionH(w, h), bodyW = w).g
        return cutOutRow(band, h, w, captionH(w, h), gameCaptionH(nameH, rowH, 1))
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

    // Before a picture loads: the placeholder is the case, a 2D box the case until its shape is known; a picture fitted whole takes its last
    // measured shape, else its kind's usual one (3D box 0.8, portrait 2:3, wheel 2.5, Mix 4:3).
    @Test fun an_unloaded_cut_out_takes_its_known_or_usual_shape() {
        val g = RowGeometry(itemW = 192f, itemH = 195f, scale = 0.62f, gap = 14f, top = 0f)
        val case = placeholderBoxSize(g.itemW, g.itemH).first
        fun w(game: BackdropGame, known: Map<String, Float> = emptyMap()) = cutOutWidths(g, listOf(game), emptyMap()) { known[it] }[0]
        val box3d = BackdropGame("b3?v=1", null, "G", box2dUrl = "b2?v=1", wheelUrl = "w?v=1", mixUrl = "m?v=1", portraitUrl = "p?v=1")
        assertEquals(case, w(box3d.copy(art = CarouselArt.BOX2D)), 1e-4f)
        assertEquals(min(g.itemW, g.itemH * 1.006f), w(box3d.copy(art = CarouselArt.BOX2D), mapOf("b2?v=1" to 1.006f)), 1e-4f)   // the cover's own shape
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
    // The cut-outs step down with distance at the Portrait cards' scales, and each sits as a Portrait card does:
    // centred a little under the selection's centre, never lower than the selection's bottom.
    @Test fun the_cut_outs_step_down_as_the_portrait_cards_do() {
        for ((w, h) in screens) {
            val p = portraitRow(w, h)
            val g = cutOutRow(w, h)
            val selTop = 40f
            var last = 1f
            for (d in 1..3) {
                val s = rowItem(RowStyle.BACKDROP, d.toFloat(), g).scale
                assertEquals(p.sideScale(d.toFloat()), s, 1e-4f, "step $d on $w x $h")
                assertTrue(s < last, "step $d on $w x $h smaller than the one before")
                last = s
                val centre = carouselSideTop(selTop, g.itemH, s) + g.itemH / 2
                val dropped = selTop + g.itemH * (0.5f + CAROUSEL_SIDE_DROP)
                assertEquals(minOf(dropped, selTop + g.itemH - g.itemH * s / 2), centre, 1e-3f, "step $d on $w x $h")
                assertTrue(centre + g.itemH * s / 2 <= selTop + g.itemH + 1e-3f)
            }
            assertEquals(selTop, carouselSideTop(selTop, g.itemH, 1f), 1e-4f)
            val place = gameCarouselPlace(h, w, carouselCardAspect(CarouselArt.PORTRAIT), captionH(w, h), gameCaptionH(nameH, rowH, 1))
            for (d in listOf(0f, 0.5f, 1f, 2f, 2.5f, 3f)) {
                assertEquals(place.cardTop(d), carouselSideTop(place.selTop, place.g.itemH, place.g.sideScale(d)), 1e-4f)
            }
        }
    }

    // A slide glides: each cut-out's place and size change continuously through every rest, whatever the widths.
    @Test fun a_sliding_cut_out_row_glides() {
        val (w, h) = screens[0]
        val g = cutOutRow(w, h)
        val widths = cutOutWidths(g, row(7), mapOf(0 to 0.7f, 1 to 1f, 2 to 0.6f, 3 to 0.8f, 4 to 0.75f, 5 to 0.9f, 6 to 0.66f))
        for (k in 1..5) for (i in 0 until 7) {
            val before = rowItemDxVar(g, i, k - 1e-4f, widths)
            val after = rowItemDxVar(g, i, k + 1e-4f, widths)
            assertEquals(before, after, 0.05f, "item $i through rest $k")
            val sBefore = rowItem(RowStyle.BACKDROP, i - (k - 1e-4f), g).scale
            val sAfter = rowItem(RowStyle.BACKDROP, i - (k + 1e-4f), g).scale
            assertEquals(sBefore, sAfter, 1e-3f, "item $i's size through rest $k")
        }
    }
    // The row runs past both screen edges for every cut-out shape: within its reach, at rest, an item drawn (not faded
    // out) lies wholly past each edge, so the outermost ones on screen are cut by the edge.
    @Test fun the_cut_out_row_runs_past_both_edges() {
        val shapes = listOf(PLACEHOLDER_ASPECT, 0.6f, 554f / 705f, 4f / 3f, 3f)
        for ((w, h) in screens) for (a in shapes) {
            val g = cutOutRow(w, h)
            val n = 61
            val k = 30
            val widths = cutOutWidths(g, row(n), (0 until n).associateWith { a })
            val reach = cutOutReach(g, widths, w / 2)
            fun edge(i: Int, sign: Int) = sign * rowItemDxVar(g, i, k.toFloat(), widths) - widths[i] * rowItem(RowStyle.BACKDROP, (i - k).toFloat(), g, reach).scale / 2
            for (sign in listOf(1, -1)) {
                val past = (1 until reach.toInt()).firstOrNull { m -> edge(k + sign * m, sign) >= w / 2 }
                assertTrue(past != null, "$a on $w x $h, side $sign, reach $reach")
                assertTrue(rowItem(RowStyle.BACKDROP, past.toFloat(), g, reach).let { it.visible && it.alpha > 0f })
            }
        }
        // The main menu's rows keep their four steps and fade.
        val g = RowGeometry(itemW = 150f, itemH = 160f, scale = 0.62f, gap = 14f, top = 0f)
        assertEquals(0.13f, rowItem(RowStyle.BACKDROP, 3.5f, g).alpha, 1e-4f)
        assertTrue(!rowItem(RowStyle.BACKDROP, 4f, g).visible)
    }
    // A 2D cover keeps its whole picture: its case takes the cover's own shape (a GBA cover is about square, 480 x 477),
    // fitted inside the slot, never the portrait case it would be cropped into; a wide or a tall slot alike.
    @Test fun a_2d_cover_is_never_cropped() {
        for ((slotW, slotH) in listOf(192f to 195f, 120f to 300f, 300f to 120f)) for (a in listOf(480f / 477f, 0.72f, 0.6f, 1.6f)) {
            val (w, h) = coverCaseSize(slotW, slotH, a)
            assertEquals(a, w / h, 1e-3f, "$a in $slotW x $slotH")
            assertTrue(w <= slotW + 1e-3f && h <= slotH + 1e-3f, "$a in $slotW x $slotH")
            assertTrue(w >= slotW - 1e-3f || h >= slotH - 1e-3f, "$a fills $slotW x $slotH one way")
        }
        assertEquals(placeholderBoxSize(192f, 195f), coverCaseSize(192f, 195f, null))
    }

    // A Wheel row's slot is a Landscape card's width and a logo's shape, a Mix row's a Square card's height and the
    // Mix's shape: neither picture is outweighed by its caption, and the caption sits under it, not under a box's height
    // of empty room; the block stays centred.
    @Test fun wheel_and_mix_rows_take_their_own_shape_at_a_cards_size() {
        for ((w, h) in screens) {
            // The card counted with the row's own, wider gap to its caption, so the block keeps the card's margins.
            val more = (backdropCaptionGap(h, captionH(w, h)) - CAPTION_GAP).coerceAtLeast(0f)
            fun card(a: CarouselArt) = gameCarouselPlace(h, w, carouselCardAspect(a), captionH(w, h) + more, gameCaptionH(nameH, rowH, 1) + more).g
            fun row(a: CarouselArt) = backdropRowPlace(
                BackdropSlot.BOX, true, h, captionH(w, h), bodyW = w,
                room = cutOutRoom(a, h, w, captionH(w, h), gameCaptionH(nameH, rowH, 1)),
            )
            val wheel = row(CarouselArt.WHEEL)
            assertEquals(card(CarouselArt.LANDSCAPE).itemW, wheel.g.itemW, 1e-3f)
            assertEquals(wheel.g.itemW / WHEEL_TYPICAL_ASPECT, wheel.g.itemH, 1e-3f)
            val mix = row(CarouselArt.MIX)
            assertEquals(card(CarouselArt.SQUARE).itemH, mix.g.itemH, 1e-3f)
            assertEquals(mix.g.itemH * MIX_TYPICAL_ASPECT, mix.g.itemW, 1e-3f)
            for (r in listOf(wheel, mix)) {
                assertEquals(r.g.itemH, r.rowH, 1e-3f)
                val spare = h - r.rowH - backdropCaptionGap(h, captionH(w, h)) - captionH(w, h)
                assertTrue(spare >= 2 * (CAROUSEL_BLOCK_MARGIN + CAROUSEL_BLOCK_DROP) - 0.5f || r.rowH >= card(CarouselArt.SQUARE).itemH - 1f, "$w x $h: $spare")
                assertEquals(r.place.rowTop, h - r.place.captionBottom, 1e-2f)
            }
            assertEquals(null, cutOutRoom(CarouselArt.BOX3D, h, w, captionH(w, h), gameCaptionH(nameH, rowH, 1)))
        }
    }

    // A game list's vertical stack places each cut-out by its drawn height, as the row does by its drawn width: the gap
    // seen between two pictures is the stack's gap whatever their shapes (a near-square Mix in a box-tall slot).
    @Test fun a_stacks_cut_outs_are_the_stacks_gap_apart() {
        val g = backdropStackGeometry(640f, 312f, 640f, 480f, false, 38f)
        val aspects = listOf(1f, 0.72f, 1.4f, 1f)
        val reach = { i: Int -> cutOutStackReach(g, aspects[i]) }
        for (k in 0..1) {
            fun top(j: Int) = stackCentreAt(j, k, g, reach) - (if (j == k) reach(j).upSelected() else reach(j).upAt(g.scale))
            fun bottom(j: Int) = stackCentreAt(j, k, g, reach) + (if (j == k) reach(j).downSelected() else reach(j).downAt(g.scale))
            for (j in 0 until aspects.size - 1) assertEquals(g.gap, top(j + 1) - bottom(j), 1e-3f)
        }
        assertEquals(min(g.slotH, g.slotW / 1.4f) / 2, cutOutStackReach(g, 1.4f).up, 1e-3f)
    }
}
