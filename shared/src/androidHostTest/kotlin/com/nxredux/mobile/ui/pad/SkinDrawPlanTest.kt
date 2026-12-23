package com.nxredux.mobile.ui.pad

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.skin.ControlShape
import com.nxredux.mobile.skin.GOLDEN_DEVICES
import com.nxredux.mobile.skin.PACK_SNAPSHOTS
import com.nxredux.mobile.skin.SkinPlacement
import com.nxredux.mobile.skin.SkinVariant
import com.nxredux.mobile.skin.bare
import com.nxredux.mobile.skin.builtInPackIds
import com.nxredux.mobile.skin.placeFor
import com.nxredux.mobile.skin.skinPack
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SkinDrawPlanTest {
    private val pack = skinPack()
    private fun device(name: String) = GOLDEN_DEVICES.first { it.name == name }
    private fun placed(v: SkinVariant?, name: String): SkinPlacement = assertNotNull(placeFor(pack, v, device(name)), "$v $name")

    private fun f(v: Float) = String.format(Locale.ROOT, "%.2f", v)
    private fun px(r: SkinPx) = "${r.left},${r.top},${r.right},${r.bottom}"
    private fun rect(r: PxRect) = "${f(r.x)},${f(r.y)},${f(r.width)},${f(r.height)}"
    private fun line(d: SkinDraw): String = when (d) {
        is SkinDraw.Image -> "image ${d.sheet} ${px(d.src)} > ${px(d.dst)}${if (d.flipX) " flipX" else ""}${if (d.flipY) " flipY" else ""}"
        is SkinDraw.FadeDown -> "fade ${rect(d.bounds)} { ${d.draws.joinToString("; ", transform = ::line)} }"
        is SkinDraw.Fill -> "fill ${rect(d.rect)} corner ${f(d.corner)}"
        is SkinDraw.Word -> "${if (d.mark) "mark" else "label"} \"${d.text}\" ${d.align} x ${f(d.x)} mid ${f(d.capMid)} cap ${f(d.capH)} ink ${Integer.toHexString(d.ink)}"
    }

    /** A plan as text, a draw a line, in the order drawn. */
    private fun text(plan: SkinDrawPlan): String = buildString {
        for (g in plan.holes) appendLine("hole ${g.id} ${rect(g.rect)} corner ${f(g.corner)}")
        for (d in plan.board) appendLine("board ${line(d)}")
        for (d in plan.over) appendLine(line(d))
        for (k in plan.knobs) appendLine("knob ${k.stick} ${px(k.src)} > ${rect(k.rest)}")
    }

    // The pack's drawing on every device class, as recorded (skin-draw): the main menu's, a one-screen console's, the DS's
    // two screens and the PlayStation's two sticks. A change to what is drawn, or its order, shows here. SKIN_DRAW_RECORD=1
    // re-records them after a deliberate change; without it a missing snapshot fails.
    @Test
    fun thePackDrawsAsRecorded() {
        val record = System.getenv("SKIN_DRAW_RECORD") == "1"
        val dir = File("src/androidHostTest/resources/skin-draw")
        for (v in listOf(null, SkinVariant.GBA, SkinVariant.DS, SkinVariant.PS1)) {
            val name = PACK_SNAPSHOTS.getValue(v)
            val now = buildString {
                for (d in GOLDEN_DEVICES) {
                    val p = placeFor(pack, v, d)
                    appendLine("## ${d.name} ${p?.spec?.id ?: "none"}")
                    if (p != null) append(text(skinDrawPlan(p)))
                }
            }
            val file = File(dir, "$name.txt")
            if (record) { dir.mkdirs(); file.writeText(now); continue }
            assertTrue(file.exists(), "$name: no snapshot, run with SKIN_DRAW_RECORD=1")
            val was = file.readText().lines()
            val lines = now.lines()
            val at = lines.indices.firstOrNull { was.getOrNull(it) != lines[it] } ?: was.size.takeIf { it != lines.size }
            assertTrue(at == null, "$name line ${at?.plus(1)}: ${at?.let(lines::getOrNull)} (recorded: ${at?.let(was::getOrNull)})")
        }
    }

    // Every pack, console and device class: the pieces in the pack's order, then the marks, then the labels; the knobs
    // out of that order, over all of it.
    @Test
    fun piecesThenMarksThenLabelsAndTheKnobsApart() {
        for (id in builtInPackIds) for ((v, name) in PACK_SNAPSHOTS) for (d in GOLDEN_DEVICES) {
            val p = placeFor(skinPack(id), v, d) ?: continue
            val what = "$id $name ${d.name}"
            val plan = skinDrawPlan(p)
            assertEquals(p.glasses, plan.holes, what)
            val still = p.pieces.filter { !it.knob }
            assertEquals(still.map { if (it.fill >= 0f) null else it.dst.toSkinPx() },
                plan.over.take(still.size).map { (it as? SkinDraw.Image)?.dst }, "$what: the pieces first, in order")
            assertEquals(still.map { it.fill.takeIf { r -> r >= 0f } }, plan.over.take(still.size).map { (it as? SkinDraw.Fill)?.corner }, "$what: a frame's black in its place")
            val rest = plan.over.drop(still.size)
            val firstLabel = rest.indexOfFirst { it is SkinDraw.Word && !it.mark }.let { if (it < 0) rest.size else it }
            assertTrue(rest.take(firstLabel).all { it is SkinDraw.Image || (it is SkinDraw.Word && it.mark) }, "$what: the marks")
            assertTrue(rest.drop(firstLabel).all { it is SkinDraw.Word && !it.mark }, "$what: the labels last")
            assertEquals(p.controls.count { it.spec.markH > 0f && ((it.spec.markSw > 0 && it.spec.markSh > 0) || it.spec.mark != null) }, firstLabel, "$what: a mark a cap")
            assertEquals(p.controls.count { it.spec.label != null && it.spec.labelH > 0f }, rest.size - firstLabel, "$what: a label a control")
            assertEquals(p.pieces.filter { it.knob }.map { it.knobOf to it.dst }, plan.knobs.map { it.stick to it.rest }, "$what: the knobs")
        }
    }

    @Test
    fun theOverlayHasNoBoardAndAMissingPartsPictureDrawsOnlyWords() {
        val p = placed(SkinVariant.PS1, "phone_land")
        assertTrue(skinDrawPlan(p).board.isNotEmpty())
        val overlay = skinDrawPlan(p.bare(), board = false)
        assertTrue(overlay.board.isEmpty())
        assertEquals(2, overlay.knobs.size)
        val wordsOnly = skinDrawPlan(p, parts = false)
        assertTrue(wordsOnly.knobs.isEmpty())
        assertTrue(wordsOnly.over.all { it is SkinDraw.Word })
        assertEquals(skinDrawPlan(p).over.filterIsInstance<SkinDraw.Word>(), wordsOnly.over)
    }

    // A phone holds a DS game's two screens in one glass; a fold's cover, its inner screen and a tablet upright cut one each.
    @Test
    fun aDsGameHasAHoleAGlassAndBlackWhereItsFramesHoldNoScreen() {
        assertEquals(listOf("scr"), skinDrawPlan(placed(SkinVariant.DS, "phone")).holes.map { it.id })
        for (name in listOf("cover", "inner", "inner_half", "tablet", "flip_half")) {
            val p = placed(SkinVariant.DS, name)
            val plan = skinDrawPlan(p)
            assertEquals(listOf("top", "touch"), plan.holes.map { it.id }, name)
            assertTrue(plan.holes.all { it.corner > 0f }, name)
            assertTrue(plan.over.any { it is SkinDraw.Fill }, name)
            assertEquals(p.pieces.count { it.fill >= 0f }, plan.over.count { it is SkinDraw.Fill }, name)
        }
    }

    @Test
    fun theFlatFoldBoardFadesItsLidIntoItsBodyAndTheHalfFoldedOneDoesNot() {
        val flat = skinDrawPlan(placed(SkinVariant.DS, "inner"))
        val fades = flat.board.filterIsInstance<SkinDraw.FadeDown>()
        assertTrue(fades.isNotEmpty())
        for (fade in fades) {
            assertTrue(fade.draws.isNotEmpty() && fade.draws.none { it.flipY }, "the lid as it is")
            // the body mirrored up under it: the draw before each fade
            val under = flat.board[flat.board.indexOf(fade) - 1] as SkinDraw.Image
            assertTrue(under.flipY, "the body's top upside down")
        }
        assertTrue(skinDrawPlan(placed(SkinVariant.DS, "inner_half")).board.none { it is SkinDraw.FadeDown })
    }

    @Test
    fun anArtMarkIsCentredOnItsCapWithEachEdgeOnAWholePixel() {
        val p = placed(null, "phone")
        val menu = p.controls.first { it.spec.id == "MENU" }
        val s = menu.spec
        assertTrue(s.markSw > 0 && s.markSh > 0, "MENU's mark is art")
        val h = s.markH; val w = h * s.markSw / s.markSh; val cy = menu.y + s.markDy
        val want = SkinDraw.Image(SkinSheet.PARTS, SkinPx(s.markSx, s.markSy, s.markSx + s.markSw, s.markSy + s.markSh),
            SkinPx((menu.x - w / 2f).roundToInt(), (cy - h / 2f).roundToInt(), (menu.x + w / 2f).roundToInt(), (cy + h / 2f).roundToInt()))
        assertTrue(want in skinDrawPlan(p).over)
    }

    @Test
    fun aHeldButtonIsShadedOverThePlanAndAMovedStickCarriesItsKnobAlone() {
        for (d in GOLDEN_DEVICES) {
            val p = placeFor(pack, SkinVariant.PS1, d) ?: continue
            val plan = skinDrawPlan(p)
            val touch = SkinPadTouch({}, { _, _ -> }, {})
            touch.placement = p
            val a = p.controls.first { it.spec.id == "A" }
            touch.press(1, a.x, a.y)
            assertEquals(listOf<SkinPressShape>(SkinPressShape.Circle(a.x, a.y, if (a.spec.capR > 0f) a.spec.capR else a.spec.r * 0.75f)), touch.pressedShapes(), d.name)
            touch.release(1)

            val stick = p.controls.first { it.spec.shape == ControlShape.STICK && it.spec.id == "STICK" }
            val knob = plan.knobs.single { it.stick == "STICK" }
            val other = plan.knobs.single { it.stick == "CSTICK" }
            assertEquals(knob.rest.toSkinPx(), knob.at(0f, 0f), d.name)
            touch.press(2, stick.x, stick.y)
            touch.move(2, stick.x + 10_000f, stick.y)   // pushed right as far as it goes
            val (dx, dy) = touch.knobOffset("STICK")
            val travel = if (stick.spec.knobTravel > 0f) stick.spec.knobTravel else if (stick.spec.travel > 0f) stick.spec.travel else stick.spec.r * 0.6f
            assertEquals(travel, dx, 0.01f, d.name); assertEquals(0f, dy, 0.01f, d.name)
            val moved = knob.at(dx, dy)
            assertEquals(SkinPx((knob.rest.x + dx).roundToInt(), knob.rest.y.roundToInt(), (knob.rest.x + dx + knob.rest.width).roundToInt(), (knob.rest.y + knob.rest.height).roundToInt()), moved, d.name)
            assertTrue(moved.left > knob.at(0f, 0f).left, d.name)
            val (ox, oy) = touch.knobOffset("CSTICK")
            assertEquals(other.rest.toSkinPx(), other.at(ox, oy), "${d.name}: the other stick's knob at rest")
            assertEquals(plan, skinDrawPlan(p), "${d.name}: a press changes nothing under the shades")
            touch.releaseAll()
        }
    }
}
