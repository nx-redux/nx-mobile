package com.nxredux.mobile.runner

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.withSave
import androidx.core.graphics.withScale
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.skin.PlacedControl
import com.nxredux.mobile.skin.STRIP_SWAP
import com.nxredux.mobile.skin.arrangeStrip
import com.nxredux.mobile.skin.swapInStrip
import com.nxredux.mobile.skin.stripPill
import com.nxredux.mobile.skin.stackedMenuRoom
import com.nxredux.mobile.skin.underMenu
import com.nxredux.mobile.skin.SkinCell
import com.nxredux.mobile.skin.SkinSeam
import com.nxredux.mobile.skin.SkinSeamDraw
import com.nxredux.mobile.skin.SkinPackManifest
import com.nxredux.mobile.skin.SkinPlacement
import com.nxredux.mobile.skin.skinTiles
import com.nxredux.mobile.ui.nx.KeypadKey
import com.nxredux.mobile.ui.nx.KeypadPress
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.PadEvent
import com.nxredux.mobile.ui.nx.keypadKeyAt
import com.nxredux.mobile.ui.nx.keypadKeys
import com.nxredux.mobile.ui.nx.markInk
import com.nxredux.mobile.ui.nx.SkinPackSource
import com.nxredux.mobile.ui.nx.skinPictureFits
import com.nxredux.mobile.ui.nx.PrefetchedPictures
import com.nxredux.mobile.ui.nx.DecodeUrgency
import com.nxredux.mobile.ui.nx.SkinGlassPass
import com.nxredux.mobile.ui.nx.SkinPadTouch
import com.nxredux.mobile.ui.nx.SkinPressShape
import com.nxredux.mobile.ui.nx.TouchShortcut
import com.nxredux.mobile.ui.nx.touchShortcutLabel
import com.nxredux.mobile.ui.nx.SKIN_PRESS_SHADE
import com.nxredux.mobile.ui.nx.SKIN_LABEL_CAP
import com.nxredux.mobile.ui.nx.SKIN_LABEL_GREY
import com.nxredux.mobile.ui.nx.SKIN_STRETCH_MAX
import androidx.compose.ui.graphics.asImageBitmap
import com.swordfish.libretrodroid.NxLog
import java.io.InputStream
import java.util.concurrent.Executor
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pictures by name, decoded once each while kept ([keepOnly] drops the others: a skin board is 13 to 22 MB decoded, and
 * every window shape has its own). One that cannot be decoded is asked for again the next time.
 */
internal class KeptPictures<T : Any>(private val decode: (String) -> T?) {
    private val kept = HashMap<String, T>()

    operator fun get(name: String): T? = kept[name] ?: decode(name)?.also { kept[name] = it }

    fun keepOnly(names: Collection<String>) { kept.keys.retainAll(names.toSet()) }
}

/**
 * A pad skin pack: its [manifest] and its pictures, read through [open] by file name and decoded once each while a
 * view draws them ([keepOnly]). One too large ([skinPictureFits]) reads as missing. The built-in packs live in the
 * app's assets under `skins/<id>/`.
 */
internal class PadSkinPack(val manifest: SkinPackManifest, private val open: (String) -> InputStream) {
    private val pictures = KeptPictures(::decode)

    /** The picture [name], or null (logged) when it cannot be read. */
    fun picture(name: String): Bitmap? = pictures[name]

    /** Only the pictures [names] stay decoded: the boards of the window shapes left behind (a rotation, a fold) go. */
    fun keepOnly(names: Collection<String>) = pictures.keepOnly(names)

    /**
     * This pack for the menu's Compose skin ([SkinPackSource]), the boards decoded ahead on [background] ([urgency] while a
     * frame waits on one). Its pictures are decoded apart from [picture]'s, so they go with the pack.
     */
    fun toSource(background: Executor, urgency: DecodeUrgency): SkinPackSource =
        SkinPackSource(manifest, PrefetchedPictures({ decode(it)?.asImageBitmap() }, background, urgency))

    private fun decode(name: String): Bitmap? = runCatching {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(name).use { BitmapFactory.decodeStream(it, null, size) }
        check(skinPictureFits(size.outWidth, size.outHeight)) { "${size.outWidth}x${size.outHeight} px is past the cap" }
        open(name).use { BitmapFactory.decodeStream(it) }
    }.onFailure { NxLog.w(TAG, "skin ${manifest.id}: can't read $name: ${it.message}") }.getOrNull()

    companion object {
        private const val TAG = "PadSkin"

        /** The built-in pack [id] from the assets, or null (logged) when it is missing or not readable. */
        fun builtIn(context: Context, id: String): PadSkinPack? {
            val assets = context.assets
            val text = runCatching { assets.open("skins/$id/skin.json").bufferedReader().use { it.readText() } }.getOrNull()
            val manifest = text?.let(SkinPackManifest::parse)
            if (manifest == null) { NxLog.w(TAG, "skin $id: no readable skin.json"); return null }
            return PadSkinPack(manifest) { assets.open("skins/$id/$it") }
        }
    }
}

/** A strip slot's written label: its cap height in picture px (MENU's is 17). */
private const val STRIP_CAP = 17f

// The overlay's touch shortcut pills, as the corner shortcut buttons (CornerButtons): see-through, lit while on.
private val STRIP_PILL_OFF_FILL = android.graphics.Color.argb(115, 0, 0, 0)      // role: see-through over the game
private val STRIP_PILL_ON_FILL = android.graphics.Color.argb(230, 255, 255, 255) // role: lit while its toggle runs
private val STRIP_PILL_RING = android.graphics.Color.argb(128, 255, 255, 255)    // role: the pill's edge over any picture
private val STRIP_PILL_OFF_INK = android.graphics.Color.argb(217, 255, 255, 255) // role: the word on the dark fill
private val STRIP_PILL_ON_INK = android.graphics.Color.BLACK                      // role: the word on the lit fill
private val KEYPAD_SCRIM = android.graphics.Color.argb(184, 0, 0, 0)                // role: the panel over the picture, the keys readable on any frame
private val KEYPAD_KEY = android.graphics.Color.argb(36, 255, 255, 255)            // role: a key's face on the panel
private val KEYPAD_KEY_HELD = android.graphics.Color.argb(92, 255, 255, 255)       // role: the key under the thumb
private val KEYPAD_INK = android.graphics.Color.argb(230, 255, 255, 255)           // role: a key's digit

/** What a skin's buttons do beyond the pad's own buttons. */
internal enum class SkinAction(val slot: TouchSlot? = null) {
    MIC, SWAP, SAVE, LOAD, REWIND, FAST,
    /** The frame strip's touch shortcut slots: the player's actions for them ([PadSkinView.shortcuts]). */
    TOUCH_1(TouchSlot.ONE), TOUCH_2(TouchSlot.TWO), TOUCH_3(TouchSlot.THREE), TOUCH_4(TouchSlot.FOUR),
    /** The arcade's turbo caps: A / B held as turbo presses ([GameInputRouter.onTurboPad]). */
    TURBO_A, TURBO_B,
    /** A Dreamcast skin's swap between the stick and the d-pad on a tight layout. */
    STICK_SWAP,
    /** The Wii Remote pads' MOTION: a tap turns the phone's motion on or off, a hold recentres it. */
    MOTION,
    /** The ColecoVision's KEYPAD: its keypad over the picture, opened and closed ([PadSkinView.keypadOpen]). */
    KEYPAD,
}

/**
 * Draws a [SkinPlacement] (the skin assembled for this window) over the game and takes its buttons' touches: the pad
 * buttons go to [onPad], the rest to [onAction] (press and release). A touch on no button falls through to the game
 * view under it (the DS touch screen). The picture is drawn as rendered: slices copied or tiled, then a layout's pieces
 * (if it is built from them) and the labels; the only thing painted is a held cap's shade. The skin is its own layer
 * ([layer], recorded once per placement), the shades drawn over it here: a press records a few shapes, not the skin again.
 * [bare]: the overlay over a full-screen game, only the buttons drawn ([com.nxredux.mobile.skin.bare]), see-through at
 * [bareAlpha]; the board's picture is not read.
 */
@SuppressLint("ViewConstructor")
internal class PadSkinView(
    context: Context,
    private val pack: PadSkinPack,
    private val onPad: (PadEvent) -> Unit,
    private val onAction: (SkinAction, Boolean) -> Unit,
    private val haptics: Boolean,
    /** The view's size changed (insets, a fold, a resize): the layout is worked out again for it. */
    private val onResized: () -> Unit,
    /** The skin's analog stick: x right, y down, -1..1 ([SkinPadTouch]). */
    private val onStick: (Float, Float) -> Unit = { _, _ -> },
    /** The 3DS skin's C-stick nub (control `CSTICK`), as [onStick]. */
    private val onCStick: (Float, Float) -> Unit = { _, _ -> },
    /** A finger on no cap after one on a cap: on to the game's touch screen (view px, [SkinGlassPass]). */
    onGlass: (Float, Float, Boolean) -> Unit = { _, _, _ -> },
    private val bare: Boolean = false,
) : FrameLayout(context) {
    private val glass = SkinGlassPass(onGlass)

    /** The skin itself: its own view, so its drawing is kept and replayed while only the shades over it change. */
    private val layer = object : View(context) {
        override fun onDraw(canvas: Canvas) = drawSkin(canvas)
    }.also { addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }

    /** The layout drawn and hit-tested; set by the pad layout for this view's size. */
    var placement: SkinPlacement? = null
        set(value) {
            if (field == value) return
            field = value
            val board = if (bare) null else value?.spec?.image
            picture = board?.let { pack.picture(it) }
            parts = value?.spec?.parts?.let { pack.picture(it) }
            if (value != null) pack.keepOnly(listOfNotNull(board, value.spec.parts))
            refresh()
        }
    /** The touch shortcut slots' actions: the strip's TOUCH_n buttons write theirs; an empty slot is plain strip, not pressed. */
    var shortcuts: Map<TouchSlot, TouchShortcut> = emptyMap()
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }
    /** The in-game menu is open: the frame strip's shortcuts (SAVE, LOAD, ...) neither drawn nor pressed, its black left. */
    var stripHidden: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }
    /**
     * The in-game menu sits in this skin: two screens one above the other draw as one glass the menu's room in the
     * layout's frame ([underMenu]), the pieces it covers gone; any other layout as it is.
     */
    var underMenu: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }
    /** Controls drawn shaded while their toggle is off (the Wii's MOTION), with a held cap's shade. */
    var dimmed: Set<String> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }
    /** On a layout that swaps them, the stick (true) or the d-pad is shown and pressed ([SkinPlacement.forStick]). */
    var useStick: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            refresh()
        }
    /** The [bare] overlay's opacity (Pad Opacity, or solid clear of the picture); a whole skin is always solid. */
    var bareAlpha: Float = 1f
        set(value) {
            field = value
            if (bare) alpha = value
        }
    /** What a key on the console's keypad sends ([com.nxredux.mobile.ui.nx.colecoKeypad]); null: the skin has no keypad. */
    var keypad: ((KeypadKey) -> KeypadPress)? = null
    /**
     * The keypad shows over the picture and takes its touches: a key is held as long as the thumb, and its release
     * closes the keypad; a touch off the keys and the caps closes it too.
     */
    var keypadOpen: Boolean = false
        set(value) {
            val open = value && keypad != null
            if (field == open) return
            if (!open) keypadRelease()
            field = open
            invalidate()
        }
    /** The finger on a keypad key, and the key. */
    private var keypadHeld: Pair<Long, KeypadKey>? = null
    /** The keypad's keys now: over the biggest glass (the picture), view px. */
    private fun keypadGrid(): List<Pair<KeypadKey, PxRect>>? =
        shown?.glasses?.maxByOrNull { it.rect.width * it.rect.height }?.let { keypadKeys(it.rect, resources.displayMetrics.density) }
    private fun keypadSend(key: KeypadKey, down: Boolean) {
        when (val p = keypad?.invoke(key) ?: return) {
            is KeypadPress.Button -> onPad(if (down) PadEvent.Down(p.button) else PadEvent.Up(p.button))
            is KeypadPress.Stick -> if (down) onStick(p.x, p.y) else onStick(0f, 0f)
        }
    }
    /** A finger down off the caps with the keypad open: a key pressed, or the keypad closed. */
    private fun keypadDown(id: Long, x: Float, y: Float) {
        val key = keypadGrid()?.let { keypadKeyAt(it, x, y) }
        if (key == null || keypadHeld != null) { if (keypadHeld == null) keypadOpen = false; return }
        keypadHeld = id to key
        keypadSend(key, true); tick(); invalidate()
    }
    /** [id] lifted: its key let go and the keypad closed (one number per opening). */
    private fun keypadUp(id: Long) {
        if (keypadHeld?.first != id) return
        keypadOpen = false
    }
    private fun keypadRelease() {
        keypadHeld?.let { (_, key) -> keypadSend(key, false) }
        keypadHeld = null
    }

    /** [placement] as drawn and hit-tested now: without the strip's shortcuts while [stripHidden]. */
    private var shown: SkinPlacement? = null
    private fun refresh() {
        val p = placement?.forStick(useStick)
        val ids = p?.spec?.let { sp -> (listOfNotNull(sp.frame?.strip) + sp.pieces.mapNotNull { it.strip }).flatMap { st -> st.labels.map { it.id } } }?.toSet().orEmpty()
        val gone = if (stripHidden) ids else ids.filter { id -> slotOf(id)?.let { it !in shortcuts } ?: false }.toSet()
        val drawn = if (p == null || (gone.isEmpty() && stripCentre(p) == null)) p
            else p.copy(pieces = if (stripHidden) p.pieces.filterNot { it.strip } else p.pieces, controls = spread(p.controls.filterNot { it.spec.id in gone }, p, ids))
        // the menu's room from the whole placement (its strip controls mark the room's foot)
        shown = if (underMenu && drawn != null) p?.stackedMenuRoom()?.let { drawn.underMenu(it) } ?: drawn else drawn
        touch.placement = shown
        if (p == null) keypadOpen = false
        layer.invalidate()
        invalidate()
    }
    private var picture: Bitmap? = null
    private var parts: Bitmap? = null

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val holes = Path()
    private val src = Rect()
    private val dst = Rect()

    /** [r] moved by ([dx], [dy]), its edges on whole pixels. */
    private fun Rect.set(r: PxRect, dx: Float = 0f, dy: Float = 0f) =
        set((r.x + dx).roundToInt(), (r.y + dy).roundToInt(), (r.x + dx + r.width).roundToInt(), (r.y + dy + r.height).roundToInt())

    private fun Canvas.drawRoundRect(r: PxRect, corner: Float, paint: Paint) =
        drawRoundRect(r.x, r.y, r.x + r.width, r.y + r.height, corner, corner, paint)
    private val touch = SkinPadTouch(onPad, { id, down -> onAction(SkinAction.valueOf(id), down) }, ::tick, ::invalidate, onStick, onCStick)

    /** The console's second d-pad (DPAD2) as its core's buttons ([SkinPadTouch.secondDpad]); empty: none. */
    var secondDpad: Map<NxButton, NxButton>
        get() = touch.secondDpad
        set(value) { touch.secondDpad = value }
    /** The labels under the buttons, written here (the picture has none there). */
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SKIN_LABEL_GREY
        textAlign = Paint.Align.CENTER
        typeface = runCatching { Typeface.createFromAsset(context.assets, "composeResources/com.nxredux.mobile.shared.res/font/misans_semibold.ttf") }
            .getOrDefault(Typeface.DEFAULT_BOLD)
    }
    private val slotLabel = Paint(label)
    private val mark = Paint(label)
    /** The black inside a frame where no screen is ([com.nxredux.mobile.skin.SkinPiece.fill]). */
    private val frameInk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.BLACK }
    /** The overlay's touch shortcut pills ([stripPill]): their fill and their edge. */
    private val pillFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * resources.displayMetrics.density
        color = STRIP_PILL_RING
    }
    /**
     * The strip's filled slots spread over the strip's whole width, an even share each (two: centred in its halves),
     * in slot order, around a two-screen console's SWAP in the middle ([arrangeStrip]); the strip's other buttons as placed.
     */
    private fun spread(controls: List<PlacedControl>, p: SkinPlacement, ids: Set<String>): List<PlacedControl> {
        val all = p.controls.filter { it.spec.id in ids && slotOf(it.spec.id) != null }
        val kept = controls.filter { it in all }
        val centre = stripCentre(p)
        if (all.isEmpty() || (centre == null && (kept.isEmpty() || kept.size == all.size))) return controls
        return controls.filterNot { it in all } + arrangeStrip(all, kept, centre)
    }
    /** The strip's fixed middle button: a two-screen console's SWAP while the strip shows; none on other consoles. */
    private fun stripCentre(p: SkinPlacement): String? = STRIP_SWAP.takeIf { p.spec.variant.swapInStrip && !stripHidden }
    private fun slotOf(id: String): TouchSlot? = SkinAction.entries.firstOrNull { it.name == id }?.slot
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb((SKIN_PRESS_SHADE * 255).roundToInt(), 0, 0, 0) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && (w != oldw || h != oldh)) onResized()
    }

    /** The skin: slices, pieces, labels (the [layer]'s drawing). */
    private fun drawSkin(canvas: Canvas) {
        val p = shown ?: return
        if (!bare) {   // bare: no board, the game shows everywhere
            val pic = picture ?: return
            // the screens are holes in the background (it runs under them otherwise), cut to the glasses' rounded corners;
            // the frame and the other pieces are drawn whole over the game: their own holes are cut round, so they round its corners
            canvas.withSave {
                holes.reset()
                for (g in p.glasses) holes.addRoundRect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height, g.corner, g.corner, Path.Direction.CW)
                clipOutPath(holes)
                for (c in p.cells) drawCell(this, pic, c, p.k)
                // not half-folded: the fold board as one slab
                if (p.slab) for (d in SkinSeam.draws(p, SKIN_STRETCH_MAX)) drawSeam(this, pic, d, p.k)
            }
        }
        parts?.let { pp ->
            for (piece in p.pieces) {
                if (piece.knob) continue   // the stick's knob moves: drawn over the layer ([dispatchDraw])
                if (piece.fill >= 0f) {   // black inside a frame where no screen is: the screens cut out of it
                    holes.reset()
                    for (g in p.glasses) holes.addRoundRect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height, g.corner, g.corner, Path.Direction.CW)
                    canvas.withSave { clipOutPath(holes); drawRoundRect(piece.dst, piece.fill, frameInk) }
                    continue
                }
                src.set(piece.src)
                dst.set(piece.dst)
                canvas.drawBitmap(pp, src, dst, paint)
            }
        }
        for (c in p.controls) {   // the marks on the caps (their art is blank): a word cap height markH, or art markH tall
            if (c.spec.markH <= 0f) continue
            if (c.spec.markSw > 0 && c.spec.markSh > 0) {
                val pp = parts ?: continue
                val h = c.spec.markH; val w = h * c.spec.markSw / c.spec.markSh; val cy = c.y + c.spec.markDy
                src.set(c.spec.markSx, c.spec.markSy, c.spec.markSx + c.spec.markSw, c.spec.markSy + c.spec.markSh)
                dst.set((c.x - w / 2f).roundToInt(), (cy - h / 2f).roundToInt(), (c.x + w / 2f).roundToInt(), (cy + h / 2f).roundToInt())
                canvas.drawBitmap(pp, src, dst, paint)
                continue
            }
            val word = c.spec.mark ?: continue
            mark.textSize = c.spec.markH / SKIN_LABEL_CAP
            mark.color = markInk(c.spec)
            canvas.drawText(word, c.x, c.y + c.spec.markDy + c.spec.markH / 2f, mark)
        }
        for (c in p.controls) {
            val text = c.spec.label ?: continue
            if (c.spec.labelH <= 0f) continue
            label.textSize = c.spec.labelH / SKIN_LABEL_CAP
            val dx = c.spec.labelDx
            label.textAlign = if (dx < 0f) Paint.Align.RIGHT else if (dx > 0f) Paint.Align.LEFT else Paint.Align.CENTER
            canvas.drawText(text, c.x + dx, c.y + c.spec.labelDy + c.spec.labelH / 2f, label)   // the baseline: cap height centred
        }
        // the strip's touch slots: the action's short name, in the label grey (a running toggle in white); on the overlay
        // (no frame under them) each on a see-through pill, as the corner shortcut buttons, lit while on. A two-screen
        // console's SWAP in its middle reads SWAP, never lit
        val centre = stripCentre(p)
        for (c in p.controls) {
            val sc = slotOf(c.spec.id)?.let(shortcuts::get)
            val text = sc?.let { touchShortcutLabel(it.action).uppercase() } ?: STRIP_SWAP.takeIf { c.spec.id == centre } ?: continue
            val on = sc?.on == true
            val cap = STRIP_CAP * p.k
            slotLabel.textSize = cap / SKIN_LABEL_CAP
            val wy = c.y + c.spec.labelDy   // the words' middle (a thin band's slot reaches below them, StripSpec.wordUp)
            if (bare) {
                val r = stripPill(c.x, wy, c.spec.hw, c.spec.hh, slotLabel.measureText(text), p.k)
                val round = r.height / 2f
                pillFill.color = if (on) STRIP_PILL_ON_FILL else STRIP_PILL_OFF_FILL
                canvas.drawRoundRect(r, round, pillFill)
                canvas.drawRoundRect(r, round, pillRing)
                slotLabel.color = if (on) STRIP_PILL_ON_INK else STRIP_PILL_OFF_INK
            } else slotLabel.color = if (on) android.graphics.Color.WHITE else SKIN_LABEL_GREY
            canvas.drawText(text, c.x, wy + cap / 2f, slotLabel)
        }
    }

    /** The held caps' shades over the skin layer (a press redraws only these). */
    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        // each stick's knob, where its thumb has it
        val p = shown
        val pp = parts
        if (p != null && pp != null) {
            for (piece in p.pieces) {
                if (!piece.knob) continue
                val (kx, ky) = touch.knobOffset(piece.knobOf)
                src.set(piece.src)
                dst.set(piece.dst, kx, ky)
                canvas.drawBitmap(pp, src, dst, paint)
            }
        }
        if (p != null) for (c in p.controls) if (c.spec.id in dimmed)   // a toggle that is off: shaded as a held cap
            canvas.drawCircle(c.x, c.y, if (c.spec.capR > 0f) c.spec.capR else c.spec.r * 0.75f, shade)
        for (shape in touch.pressedShapes()) when (shape) {   // a held cap's shade, the one thing painted
            is SkinPressShape.Circle -> canvas.drawCircle(shape.x, shape.y, shape.r, shade)
            is SkinPressShape.Box -> canvas.drawRoundRect(shape.left, shape.top, shape.right, shape.bottom, shape.corner, shape.corner, shade)
        }
        if (keypadOpen) drawKeypad(canvas)
    }

    private val keypadPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keypadInk by lazy { Paint(label).apply { color = KEYPAD_INK } }

    /** The keypad: a dark panel round the grid, a key's face each, its digit centred. */
    private fun drawKeypad(canvas: Canvas) {
        val keys = keypadGrid() ?: return
        val size = keys.first().second.width
        val pad = size * 0.3f
        keypadPaint.color = KEYPAD_SCRIM
        canvas.drawRoundRect(keys.minOf { it.second.x } - pad, keys.minOf { it.second.y } - pad,
            keys.maxOf { it.second.x + it.second.width } + pad, keys.maxOf { it.second.y + it.second.height } + pad, pad, pad, keypadPaint)
        keypadInk.textSize = size * 0.4f / SKIN_LABEL_CAP   // the digit 40% of the key tall
        for ((key, r) in keys) {
            keypadPaint.color = if (keypadHeld?.second == key) KEYPAD_KEY_HELD else KEYPAD_KEY
            canvas.drawRoundRect(r, size * 0.22f, keypadPaint)
            val cy = r.y + r.height / 2f - (keypadInk.descent() + keypadInk.ascent()) / 2f
            canvas.drawText(key.label, r.x + r.width / 2f, cy, keypadInk)
        }
    }

    /** One slice: copied where its part is fixed, laid in mirrored tiles where it repeats ([skinTiles]); [flipY] all upside down. */
    private fun drawCell(canvas: Canvas, pic: Bitmap, c: SkinCell, k: Float, flipY: Boolean = false) {
        for (t in skinTiles(c, k, SKIN_STRETCH_MAX)) {
            src.set(t.src)
            dst.set(t.dst)
            if (src.width() <= 0 || src.height() <= 0 || dst.width() <= 0 || dst.height() <= 0) continue
            val fy = t.flipY != flipY
            if (!t.flipX && !fy) { canvas.drawBitmap(pic, src, dst, paint); continue }
            canvas.withScale(if (t.flipX) -1f else 1f, if (fy) -1f else 1f, dst.exactCenterX(), dst.exactCenterY()) {
                drawBitmap(pic, src, dst, paint)
            }
        }
    }

    /** A [SkinSeam] draw: mirrored, or faded out downwards through its own layer. */
    private fun drawSeam(canvas: Canvas, pic: Bitmap, d: SkinSeamDraw, k: Float) {
        if (!d.fade) { drawCell(canvas, pic, d.cell, k, flipY = d.mirror); return }
        val r = d.cell.dst
        val save = canvas.saveLayer(r.x, r.y, r.x + r.width, r.y + r.height, null)
        drawCell(canvas, pic, d.cell, k, flipY = d.mirror)
        fade.shader = LinearGradient(0f, r.y, 0f, r.y + r.height, android.graphics.Color.BLACK, android.graphics.Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(r.x, r.y, r.x + r.width, r.y + r.height, fade)
        canvas.restoreToCount(save)
    }

    /** [drawSeam]'s fade: keeps what is under it by its own alpha. */
    private val fade = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }

    private fun tick() {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    override fun onDetachedFromWindow() {
        keypadOpen = false
        touch.releaseAll()
        glass.cancel()
        super.onDetachedFromWindow()
    }

    /** The DS / 3DS touch screen under this (bare) pad, view px: its controls take a touch there only on themselves ([SkinPadTouch.tightArea]). */
    var touchScreenArea: com.nxredux.mobile.options.PxRect?
        get() = touch.tightArea
        set(value) { touch.tightArea = value }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val id = e.getPointerId(0).toLong()
                val onCap = touch.press(id, e.getX(0), e.getY(0))
                if (onCap || !keypadOpen) return onCap   // false: the game view gets it
                keypadDown(id, e.getX(0), e.getY(0))   // the keypad over the picture takes it instead
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val id = e.getPointerId(i).toLong()
                val onCap = touch.press(id, e.getX(i), e.getY(i))
                if (!onCap && keypadOpen) keypadDown(id, e.getX(i), e.getY(i)) else glass.down(id, e.getX(i), e.getY(i), onCap = onCap)
            }
            MotionEvent.ACTION_MOVE -> for (p in 0 until e.pointerCount) {
                val id = e.getPointerId(p).toLong()
                touch.move(id, e.getX(p), e.getY(p)); glass.move(id, e.getX(p), e.getY(p))
            }
            MotionEvent.ACTION_POINTER_UP -> e.getPointerId(i).toLong().let { touch.release(it); glass.up(it); keypadUp(it) }
            MotionEvent.ACTION_UP -> { keypadUp(e.getPointerId(0).toLong()); touch.releaseAll(); glass.cancel() }
            MotionEvent.ACTION_CANCEL -> { keypadOpen = false; touch.releaseAll(); glass.cancel() }
        }
        return true
    }

}
