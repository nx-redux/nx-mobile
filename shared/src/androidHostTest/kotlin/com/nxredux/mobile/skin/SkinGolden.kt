package com.nxredux.mobile.skin

import com.nxredux.mobile.options.PxRect
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

private val skinPacks = java.util.concurrent.ConcurrentHashMap<String, SkinPackManifest>()

/** The built-in pack [id], read from the app's assets once a run (a manifest never changes after it is parsed). */
fun skinPack(id: String = "nx-carbon"): SkinPackManifest = skinPacks.getOrPut(id) {
    assertNotNull(SkinPackManifest.parse(File("../androidApp/src/main/assets/skins/$id/skin.json").readText()), id)
}

/** Every built-in pack's id: the app's skins folders that hold a skin.json, so a new pack is tested without a list to update. */
val builtInPackIds: List<String> by lazy {
    File("../androidApp/src/main/assets/skins").listFiles().orEmpty().filter { File(it, "skin.json").exists() }.map { it.name }.sorted()
        .also { assertTrue(it.isNotEmpty(), "no built-in skin packs found") }
}

/**
 * No two of [p]'s controls take the same touch, with the stick shown and with the d-pad, and each sits in the [w] x [h]
 * window ([window] false: not checked). Two [round] ones are kept apart as circles of their [touchReach] (1 px slack),
 * any other pair by their [touchHalf] boxes. The [face] caps are not compared with each other (their touch areas share
 * edges), nor two touch shortcut slots (they tile the strip); [touchSlots] false leaves the slots out altogether.
 */
fun assertNoOverlaps(p: SkinPlacement, w: Int, h: Int, label: String, face: Set<String> = setOf("A", "B", "X", "Y"),
    round: (PlacedControl) -> Boolean = { it.spec.shape != ControlShape.RECT }, touchSlots: Boolean = true, window: Boolean = true) {
    fun box(pc: PlacedControl): FloatArray { val (hw, hh) = pc.touchHalf(); return floatArrayOf(pc.x - hw, pc.y - hh, pc.x + hw, pc.y + hh) }
    for (useStick in listOf(true, false)) {
        val cs = p.forStick(useStick).controls.filter { touchSlots || !it.spec.id.startsWith("TOUCH_") }
        for (i in cs.indices) for (j in i + 1 until cs.size) {
            val a = cs[i]; val b = cs[j]
            if (a.spec.id in face && b.spec.id in face) continue
            if (a.spec.id.startsWith("TOUCH_") && b.spec.id.startsWith("TOUCH_")) continue
            val ok = if (round(a) && round(b)) kotlin.math.hypot(a.x - b.x, a.y - b.y) >= a.touchReach() + b.touchReach() - 1f
                else box(a).let { x -> box(b).let { y -> x[2] <= y[0] || y[2] <= x[0] || x[3] <= y[1] || y[3] <= x[1] } }
            assertTrue(ok, "$label ${a.spec.id} on ${b.spec.id}")
        }
        if (window) for (x in cs) assertTrue(x.x >= 0f && x.x <= w && x.y >= 0f && x.y <= h, "$label ${x.spec.id} off the window")
    }
}

/**
 * [p]'s placed pieces (a glass's left out) whose layout box holds one of the [ids] controls anchored with it, only
 * [anchor]'s when given. Measured in layout px, where a piece and its controls share an anchor's origin.
 */
fun piecesHolding(p: SkinPlacement, ids: Set<String>, anchor: PieceAnchor? = null): List<SkinPiece> = p.pieces.filter { pc ->
    pc.piece >= 0 && p.spec.pieces[pc.piece].let { s -> s.glass == null && (anchor == null || s.anchor == anchor) &&
        p.spec.controls.any { c -> c.id in ids && c.anchor == s.anchor && c.x >= s.x && c.x <= s.x + s.w * s.scale && c.y >= s.y && c.y <= s.y + s.h * s.scale } }
}

/** The widest of [rects] centred within [tol] px of ([x], [y]): a control's ring among the pieces drawn round it. */
fun ringAt(rects: List<PxRect>, x: Float, y: Float, tol: Float): PxRect =
    rects.filter { kotlin.math.abs(it.x + it.width / 2f - x) < tol && kotlin.math.abs(it.y + it.height / 2f - y) < tol }.maxBy { it.width }

/** The widest of [p]'s pieces whose placed box holds [c]'s middle. */
fun widestPieceOver(p: SkinPlacement, c: PlacedControl): PxRect =
    p.pieces.filter { q -> c.x >= q.dst.x && c.x <= q.dst.x + q.dst.width && c.y >= q.dst.y && c.y <= q.dst.y + q.dst.height }.maxBy { it.dst.width }.dst

/** The bounding box of [rs]; null for none. */
fun unionOrNull(rs: List<PxRect>): PxRect? = if (rs.isEmpty()) null else {
    val x0 = rs.minOf { it.x }; val y0 = rs.minOf { it.y }
    PxRect(x0, y0, rs.maxOf { it.x + it.width } - x0, rs.maxOf { it.y + it.height } - y0)
}

/** The bounding box of [rs], which must not be empty. */
fun union(rs: List<PxRect>): PxRect = assertNotNull(unionOrNull(rs), "the union of no rects")

/** A window a layout is tuned for: [w] x [h] px at [dpi]; [hingeY] while half-folded. */
data class DeviceClass(val name: String, val w: Int, val h: Int, val dpi: Int, val tablet: Boolean, val foldable: Boolean, val hingeY: Float? = null)

/** The device classes the layouts are recorded on (the Fold's and the Ultra's inner screens tablet-class, as the app sees them). */
val GOLDEN_DEVICES = listOf(
    DeviceClass("phone", 1080, 2520, 480, tablet = false, foldable = false),
    DeviceClass("phone_land", 2520, 1080, 480, tablet = false, foldable = false),
    DeviceClass("cover", 1248, 1972, 420, tablet = false, foldable = true),
    DeviceClass("cover_land", 1972, 1248, 420, tablet = false, foldable = true),
    DeviceClass("inner", 1848, 2448, 420, tablet = true, foldable = true),
    DeviceClass("inner_half", 1848, 2448, 420, tablet = true, foldable = true, hingeY = 1236f),
    DeviceClass("inner_land", 2448, 1848, 420, tablet = true, foldable = true),
    DeviceClass("inner_land_half", 2448, 1848, 420, tablet = true, foldable = true, hingeY = 924f),
    DeviceClass("ultra", 2256, 2504, 480, tablet = true, foldable = true),
    DeviceClass("ultra_land", 2504, 2256, 480, tablet = true, foldable = true),
    DeviceClass("ultra_half", 2256, 2504, 480, tablet = true, foldable = true, hingeY = 1252f),
    DeviceClass("ultra_land_half", 2504, 2256, 480, tablet = true, foldable = true, hingeY = 1128f),
    DeviceClass("tablet", 1440, 2304, 280, tablet = true, foldable = false),
    DeviceClass("tablet_land", 2304, 1440, 280, tablet = true, foldable = false),
    DeviceClass("flip_half", 1080, 2520, 420, tablet = false, foldable = true, hingeY = 1260f),
)

/** The golden devices that are a foldable's flat upright inner screen. */
internal val FLAT_INNER = setOf("inner")

/** The golden devices whose two-pad blocks are the GameCube's: the Fold's inner screen upright, flat and half-folded. */
internal val GC_INNER = setOf("inner", "inner_half")

/** The golden devices that take the tablet sideways's boxes: the tablet, the Fold's flat inner screen sideways. */
internal val TALL_LAND = setOf("tablet_land", "inner_land")

/** The consoles drawn as boxes: their golden fixture's name. */
val BOXED = linkedMapOf<SkinVariant?, String>(null to "menu", SkinVariant.N64 to "n64", SkinVariant.GB to "gb", SkinVariant.GBA to "gba",
    SkinVariant.ARCADE to "arcade", SkinVariant.DC to "dc", SkinVariant.FDS to "fds", SkinVariant.DS to "ds", SkinVariant.N3DS to "n3ds",
    SkinVariant.N3DS_REGULAR to "n3ds_regular", SkinVariant.SINGLE to "single", SkinVariant.MD to "md", SkinVariant.MD3 to "md3", SkinVariant.SATURN to "saturn", SkinVariant.PS1 to "ps1", SkinVariant.PSP to "psp", SkinVariant.GC to "gc", SkinVariant.WII_CLASSIC to "wii_classic", SkinVariant.WII_NUNCHUK to "wii_nunchuk", SkinVariant.WII_SIDEWAYS to "wii_sideways", SkinVariant.WII_UPRIGHT to "wii_upright", SkinVariant.P8 to "p8", SkinVariant.A5200 to "a5200", SkinVariant.DOOM to "doom",
    SkinVariant.SMS to "sms", SkinVariant.GG to "gg", SkinVariant.A7800 to "a7800", SkinVariant.NGP to "ngp",
    SkinVariant.PCE to "pce", SkinVariant.A2600 to "a2600", SkinVariant.LYNX to "lynx", SkinVariant.PKM to "pkm",
    SkinVariant.COLECO to "coleco", SkinVariant.VB to "vb", SkinVariant.WS to "ws")

/** The consoles whose placements the pack snapshot records: the boxed ones and the Wii U GamePad's (built from pieces). */
val PACK_SNAPSHOTS = BOXED + (SkinVariant.WIIU to "wiiu")

/** A one-screen console's picture size, game px (null: the DS / 3DS / Wii U, two screens). */
private fun pictureOf(v: SkinVariant): Pair<Float, Float>? = when (v) {
    SkinVariant.GB -> 160f to 144f
    SkinVariant.GBA -> 240f to 160f
    SkinVariant.ARCADE -> 320f to 224f
    SkinVariant.DC -> 640f to 480f
    SkinVariant.FDS -> 256f to 240f
    SkinVariant.SMS -> 256f to 192f
    SkinVariant.GG -> 160f to 144f
    SkinVariant.NGP -> 160f to 152f
    SkinVariant.PCE -> 256f to 240f
    SkinVariant.A2600 -> 160f to 210f
    SkinVariant.LYNX -> 160f to 102f
    SkinVariant.PKM -> 96f to 64f
    SkinVariant.COLECO -> 256f to 192f
    SkinVariant.VB -> 384f to 224f
    SkinVariant.WS -> 224f to 144f
    SkinVariant.DS, SkinVariant.N3DS, SkinVariant.N3DS_REGULAR, SkinVariant.WIIU -> null
    else -> 320f to 240f
}

/** [v]'s placement on [d] (the main menu's for null), with its usual picture. */
fun placeFor(pack: SkinPackManifest, v: SkinVariant?, d: DeviceClass): SkinPlacement? =
    if (v == null) SkinChoice.placeMenu(pack, d.w, d.h, d.dpi, foldable = d.foldable, tablet = d.tablet, hingeY = d.hingeY)
    else SkinChoice.place(if (v.swapInStrip) drawnTwoScreen(pack) else pack, d.w, d.h, d.dpi, d.tablet, ds = pictureOf(v) == null,
        picture = pictureOf(v), hingeY = d.hingeY, foldable = d.foldable, variant = v)

private val drawnTwoScreens = java.util.IdentityHashMap<SkinPackManifest, SkinPackManifest>()

/** [pack] as a two-screen console's game draws it: SWAP in the strip, off the pad ([withStripSwap]). */
fun drawnTwoScreen(pack: SkinPackManifest): SkinPackManifest = synchronized(drawnTwoScreens) {
    drawnTwoScreens.getOrPut(pack) { pack.withStripSwap(micHidden = false) }
}

private fun rect(r: PxRect) = buildJsonArray { add(JsonPrimitive(r.x)); add(JsonPrimitive(r.y)); add(JsonPrimitive(r.width)); add(JsonPrimitive(r.height)) }

/** What a placement must keep: its controls, pieces, glasses (window px) and its groups' ids (saved tweaks key on them). */
fun goldenOf(p: SkinPlacement?): JsonElement = if (p == null) JsonNull else buildJsonObject {
    put("controls", buildJsonArray {
        p.controls.forEach { c -> add(buildJsonObject {
            put("id", c.spec.id); put("alt", c.spec.alt ?: ""); put("x", c.x); put("y", c.y)
            put("r", c.spec.r); put("hw", c.spec.hw); put("hh", c.spec.hh)
        }) }
    })
    put("pieces", buildJsonArray {
        p.pieces.filter { it.fill < 0f }.forEach { q ->   // (a frame's black opening: drawn from the frame, not placed)
            add(buildJsonObject { put("dst", rect(q.dst)); put("alt", q.alt ?: ""); put("knob", q.knob); put("strip", q.strip) }) }
    })
    put("glasses", buildJsonArray { p.glasses.forEach { g -> add(buildJsonObject { put("id", g.id); put("rect", rect(g.rect)) }) } })
    put("groups", buildJsonArray { SkinGroups.of(p.spec).map { it.id }.sorted().forEach { add(JsonPrimitive(it)) } })
}

private val GOLDEN_DIR = File("src/androidHostTest/resources/skin-golden")

/** The pack's own placements, recorded from its boxes: what a change to the boxes or the box solver must keep. */
private val PACK_DIR = File("src/androidHostTest/resources/skin-pack")

fun packSnapshotExists(file: String): Boolean = File(PACK_DIR, "$file.json").exists()

fun recordPackSnapshot(file: String, pack: SkinPackManifest, v: SkinVariant?) {
    PACK_DIR.mkdirs()
    val all = buildJsonObject { GOLDEN_DEVICES.forEach { d -> put(d.name, goldenOf(placeFor(pack, v, d))) } }
    File(PACK_DIR, "$file.json").writeText(json.encodeToString(JsonElement.serializer(), all))
}

fun readPackSnapshot(file: String): JsonObject = Json.parseToJsonElement(File(PACK_DIR, "$file.json").readText()).jsonObject
private val json = Json { prettyPrint = true }

/** The rules' placements frozen while the Dreamcast and the N64 still had them: what their drawing rules changed. */
fun readGolden(file: String): JsonObject =
    Json.parseToJsonElement(File(GOLDEN_DIR, "$file.json").readText()).jsonObject

/**
 * [actual] places as [expected] within [tol] window px: the same controls (by id and alternate), every piece and glass
 * matched by place (order free: a box layout lists them its own way). Groups are not compared: boxes group by kind
 * ([SkinPackDrawingTest]'s rules test), not as the old layouts' overlaps did.
 */
fun assertMatchesGolden(expected: JsonElement, actual: SkinPlacement?, tol: Float = 1f, label: String) {
    if (expected is JsonNull || actual == null) { assertEquals(expected is JsonNull, actual == null, "$label: placed / not placed"); return }
    val e = expected.jsonObject
    val got = goldenOf(actual).jsonObject
    fun f(o: JsonObject, k: String) = o.getValue(k).jsonPrimitive.float
    fun s(o: JsonObject, k: String) = o.getValue(k).jsonPrimitive.content
    fun near(a: Float, b: Float) = kotlin.math.abs(a - b) <= tol
    // controls by id and alternate (one id twice, as the sideways Wii Remote's Y cap and Y shoulder: paired by size, the
    // boxes listing them in another order)
    fun byKey(o: JsonObject) = o.getValue("controls").jsonArray.map { it.jsonObject }.groupBy { s(it, "id") + "/" + s(it, "alt") }
        .mapValues { (_, l) -> l.sortedWith(compareBy({ f(it, "r") }, { f(it, "hw") }, { f(it, "hh") })) }
    val mine = byKey(got)
    val theirs = byKey(e)
    assertEquals(theirs.keys, mine.keys, "$label: the controls")
    for ((key, list) in theirs) for ((i, c) in list.withIndex()) {
        val m = mine.getValue(key).getOrNull(i) ?: fail("$label $key: missing")
        // the touch shortcut slots: the old frame-copying rules stretched them across the frame's outer edges (a few px
        // off the even share across the glass every frame gives them now)
        val slack = if (key.startsWith("TOUCH_")) 6f else tol
        for (k in listOf("x", "y", "r", "hw", "hh")) assertTrue(kotlin.math.abs(f(c, k) - f(m, k)) <= slack, "$label $key $k: ${f(c, k)} != ${f(m, k)}")
    }
    // pieces and glasses: each expected one matched by place by one left over
    fun rectOf(o: JsonObject, k: String) = o.getValue(k).jsonArray.map { it.jsonPrimitive.float }
    fun matchAll(what: String, k: String, ex: List<JsonObject>, ac: List<JsonObject>, same: (JsonObject, JsonObject) -> Boolean) {
        assertEquals(ex.size, ac.size, "$label: the number of $what")
        val left = ac.toMutableList()
        for (o in ex) {
            val r = rectOf(o, k)
            val hit = left.indexOfFirst { a -> same(o, a) && rectOf(a, k).zip(r).all { (x, y) -> near(x, y) } }
            assertTrue(hit >= 0, "$label: no $what at $r ($o)")
            left.removeAt(hit)
        }
    }
    matchAll("pieces", "dst", e.getValue("pieces").jsonArray.map { it.jsonObject }, got.getValue("pieces").jsonArray.map { it.jsonObject }) { a, b ->
        s(a, "alt") == s(b, "alt") && a.getValue("knob").jsonPrimitive.boolean == b.getValue("knob").jsonPrimitive.boolean &&
            a.getValue("strip").jsonPrimitive.boolean == b.getValue("strip").jsonPrimitive.boolean
    }
    matchAll("glasses", "rect", e.getValue("glasses").jsonArray.map { it.jsonObject }, got.getValue("glasses").jsonArray.map { it.jsonObject }) { a, b -> s(a, "id") == s(b, "id") }
}
