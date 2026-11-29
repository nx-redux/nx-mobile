package com.nxredux.mobile.runner

import kotlin.math.sqrt

/**
 * The phone's sensor axes to the Wii U GamePad's as Cemu's libretro core reads them: Android's own convention (+X right,
 * +Y up, +Z out toward you; the accelerometer's reaction to gravity in g, the gyroscope in rad/s counter-clockwise), but
 * of the screen as it is held rather than of the phone's natural orientation, so a phone held in landscape tilts and
 * turns the GamePad the way it is held ([rotation] is Surface.ROTATION_*). Not [WiimoteFrame.display], which comes out
 * turned 180° about the screen's normal in landscape (see [N3dsFrame]). Games read the GamePad held upright as level, so
 * [Pitch] turns the hold the player starts in (tilted back, as a handheld rests in the hands) into upright.
 */
object GamePadFrame {
    private fun screen(p: Vec3, rotation: Int) = when (rotation and 3) {
        1 -> Vec3(-p.y, p.x, p.z)
        2 -> Vec3(-p.x, -p.y, p.z)
        3 -> Vec3(p.y, -p.x, p.z)
        else -> p
    }

    fun accel(phoneG: Vec3, rotation: Int): Vec3 = screen(phoneG, rotation)

    fun gyro(phone: Vec3, rotation: Int): Vec3 = screen(phone, rotation)

    /**
     * A turn about the screen's left-right axis only: the hold's forward or back tilt is taken out, its sideways lean
     * kept, so steering by turning the screen still reads as it is.
     */
    class Pitch private constructor(private val cos: Float, private val sin: Float) {
        fun apply(v: Vec3) = Vec3(v.x, v.y * cos + v.z * sin, v.z * cos - v.y * sin)

        companion object {
            val NONE = Pitch(1f, 0f)

            /**
             * The pitch that reads [gravity] (the accelerometer in the GamePad's frame, g) as the screen upright; none
             * when the phone stands on its side and the tilt can't be told.
             */
            fun capture(gravity: Vec3): Pitch {
                val r = sqrt(gravity.y * gravity.y + gravity.z * gravity.z)
                if (r < MIN_TILT_G) return NONE
                return Pitch(gravity.y / r, gravity.z / r)
            }

            private const val MIN_TILT_G = 0.3f
        }
    }
}
