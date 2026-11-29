package com.nxredux.mobile.runner

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class GamePadFrameTest {
    private fun near(a: Vec3, b: Vec3) = abs(a.x - b.x) < 1e-4f && abs(a.y - b.y) < 1e-4f && abs(a.z - b.z) < 1e-4f
    private fun assertNear(expected: Vec3, actual: Vec3) = assertTrue(near(expected, actual), "expected $expected, got $actual")

    @Test fun the_natural_orientation_passes_the_axes_through() {
        // A handheld whose natural orientation is landscape (the Nova) reads as a GamePad held in front of you.
        val v = Vec3(1f, 2f, 3f)
        assertNear(v, GamePadFrame.accel(v, 0))
        assertNear(v, GamePadFrame.gyro(v, 0))
    }

    @Test fun a_phone_held_in_landscape_reads_gravity_up_the_screen() {
        // ROTATION_90: the phone turned a quarter counter-clockwise, its right edge up; ROTATION_270 the other way.
        assertNear(Vec3(0f, 1f, 0f), GamePadFrame.accel(Vec3(1f, 0f, 0f), 1))
        assertNear(Vec3(0f, 1f, 0f), GamePadFrame.accel(Vec3(-1f, 0f, 0f), 3))
        assertNear(Vec3(0f, 1f, 0f), GamePadFrame.accel(Vec3(0f, -1f, 0f), 2))
    }

    @Test fun turning_like_a_steering_wheel_reads_the_same_in_every_rotation() {
        for (r in 0..3) assertNear(Vec3(0f, 0f, 1.5f), GamePadFrame.gyro(Vec3(0f, 0f, 1.5f), r))
    }

    @Test fun the_screen_axes_match_the_3ds_transform_from_azahars_android_frontend() {
        // N3dsFrame is (-right, out, up) of the screen held; the GamePad's is (right, up, out).
        val v = Vec3(1f, 2f, 3f)
        for (r in 0..3) {
            val n = N3dsFrame.gyro(v, r)
            assertNear(Vec3(-n.x, n.z, n.y), GamePadFrame.gyro(v, r))
        }
    }

    @Test fun the_hold_the_level_is_captured_in_reads_as_upright() {
        // Tilted back 45° (the screen's top away from you), as a handheld rests in the hands.
        val tilted = Vec3(0f, 0.7071f, 0.7071f)
        assertNear(Vec3(0f, 1f, 0f), GamePadFrame.Pitch.capture(tilted).apply(tilted))
        // Lying flat, screen up.
        assertNear(Vec3(0f, 1f, 0f), GamePadFrame.Pitch.capture(Vec3(0f, 0f, 1f)).apply(Vec3(0f, 0f, 1f)))
    }

    @Test fun tilting_from_the_captured_hold_reads_as_tilting_from_upright() {
        val level = GamePadFrame.Pitch.capture(Vec3(0f, 0.7071f, 0.7071f))
        // Brought upright from there (its top 45° toward you): the levelled GamePad tips 45° forward.
        assertNear(Vec3(0f, 0.7071f, -0.7071f), level.apply(Vec3(0f, 1f, 0f)))
        // A turn about the left-right axis is the same turn in the levelled frame; one about the screen's normal
        // (steering) leans into the up axis by the hold's tilt.
        assertNear(Vec3(2f, 0f, 0f), level.apply(Vec3(2f, 0f, 0f)))
        assertNear(Vec3(0f, 0.7071f, 0.7071f), level.apply(Vec3(0f, 0f, 1f)))
    }

    @Test fun the_sideways_lean_is_kept() {
        val leaning = Vec3(0.5f, 0.6124f, 0.6124f)   // 30° to the side, tilted back
        val levelled = GamePadFrame.Pitch.capture(leaning).apply(leaning)
        assertNear(Vec3(0.5f, 0.8660f, 0f), levelled)
    }

    @Test fun a_phone_on_its_side_is_not_levelled() {
        val side = Vec3(1f, 0.1f, 0.1f)
        assertNear(side, GamePadFrame.Pitch.capture(side).apply(side))
    }
}
