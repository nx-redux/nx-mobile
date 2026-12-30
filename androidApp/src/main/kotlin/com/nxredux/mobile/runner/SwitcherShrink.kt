package com.nxredux.mobile.runner

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import com.nxredux.mobile.R
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.ui.games.switcherCropRect

/**
 * The game's picture on its way to the Game Switcher's card: a copy of the frame over the held game, never the game view
 * itself (a surface does not scale with its view). The copy always fills the bounds it is moving through, cut evenly as
 * they turn from its own shape to the card's ([switcherCropRect]). From the first moment black covers the picture under
 * the copy, and over the shrink it covers the rest of the game's area too (the other DS / 3DS screen, a bezel). In
 * [container] (the game screen's root) just above the game's own container, so the pad, the menu and the notices stay
 * over it. Every rect is [container] px. Main thread only.
 */
internal class SwitcherShrink(private val context: Context, private val container: FrameLayout) {
    private var layer: Layer? = null
    private var motion: ValueAnimator? = null
    private var home = RectF()   // the picture's own place

    val shown: Boolean get() = layer != null

    /** Puts [frame] on [from], where the game draws that picture; [gameArea]: what goes black over the shrink. */
    fun show(frame: Bitmap, from: PxRect, gameArea: PxRect) {
        remove()
        home = from.toRectF()
        val view = Layer(context, frame, home, gameArea.toRectF()).also { layer = it }
        val above = container.indexOfChild(container.findViewById(R.id.gameContainer)) + 1
        container.addView(view, above, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /** Moves the copy to [card] from wherever it is now, its corners rounding to [radiusPx]; a newer call's [onEnd] replaces an older one's. */
    fun shrinkTo(card: PxRect, radiusPx: Float, onEnd: () -> Unit) {
        val layer = layer ?: return
        stop()
        val from = RectF(layer.at)
        val to = card.toRectF()
        val fromRadius = layer.radius
        val fromShade = layer.shade
        motion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SHRINK_MS
            interpolator = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
            addUpdateListener {
                val t = it.animatedValue as Float
                layer.at.set(mix(from.left, to.left, t), mix(from.top, to.top, t), mix(from.right, to.right, t), mix(from.bottom, to.bottom, t))
                layer.radius = mix(fromRadius, radiusPx, t)
                layer.shade = mix(fromShade, 1f, t)
                layer.invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = onEnd()
            })
            start()
        }
    }

    /** The copy back on the picture's own place at once: what the screen shows first when the game comes back. */
    fun restore() {
        val layer = layer ?: return
        stop()
        layer.at.set(home)
        layer.radius = 0f
        layer.shade = 0f
        layer.invalidate()
    }

    /** Fades the copy out over the game's own frame, the same picture ([ResumeCover.fadeOut]), then [remove]s it. */
    fun fadeOut() {
        layer?.run { animate().alpha(0f).setDuration(FADE_MS).withEndAction { remove() }.start() }
    }

    /** Takes the copy away; safe to call twice. A shrink still running ends without its onEnd. */
    fun remove() {
        stop()
        layer?.let {
            it.animate().cancel()
            container.removeView(it)
        }
        layer = null
    }

    private fun stop() {
        motion?.run { removeAllListeners(); cancel() }
        motion = null
    }

    @SuppressLint("ViewConstructor")   // never inflated
    private class Layer(context: Context, private var frame: Bitmap?, private val picture: RectF, private val area: RectF) : View(context) {
        val at = RectF(picture)
        var radius = 0f
        var shade = 0f
        private val source = RectF()
        private val fit = Matrix()
        private val black = Paint()
        private val copy = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            frame?.let {
                copy.shader = BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                source.set(0f, 0f, it.width.toFloat(), it.height.toFloat())
            }
        }

        /** Turned or folded: the game is laid out anew, and the copy would sit in the wrong place. */
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            if (oldw > 0 && oldh > 0) frame = null
        }

        override fun onDraw(canvas: Canvas) {
            if (frame == null) return
            black.alpha = 255
            canvas.drawRect(picture, black)
            black.alpha = (shade * 255).toInt()
            canvas.drawRect(area, black)
            fit.setRectToRect(source, switcherCropRect(at.toPxRect(), source.width(), source.height()).toRectF(), Matrix.ScaleToFit.FILL)
            copy.shader?.setLocalMatrix(fit)
            canvas.drawRoundRect(at, radius, radius, copy)
        }
    }

    private companion object {
        const val SHRINK_MS = 220L
        const val FADE_MS = 150L

        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

        fun PxRect.toRectF() = RectF(x, y, x + width, y + height)

        fun RectF.toPxRect() = PxRect(left, top, width(), height())
    }
}
