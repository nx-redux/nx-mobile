// Host check for input.cpp's keys: plain and turbo presses, turbo cadences and analog pressure. From the repo root:
//   c=libretrodroid/src/main/cpp; out=$(mktemp -d)/input_test && clang++ -std=c++17 -fsanitize=address,undefined \
//     -Ilibretrodroid/src/test/cpp/shim -I$c -I$c/libretro/libretro-common/include \
//     libretrodroid/src/test/cpp/input_test.cpp $c/input.cpp $c/pointerstate.cpp -o "$out" && "$out"
#include "input.h"

#include <string>

#include <android/input.h>
#include <android/keycodes.h>

#include "libretro.h"
#include "check.h"

using namespace libretrodroid;

static constexpr unsigned PERIOD = Input::DEFAULT_TURBO_PERIOD;

static bool pressed(Input& in, unsigned id, unsigned port = 0) {
    return in.getInputState(port, RETRO_DEVICE_JOYPAD, 0, id) != 0;
}

static int16_t pressure(Input& in, unsigned id) {
    return in.getInputState(0, RETRO_DEVICE_ANALOG, RETRO_DEVICE_INDEX_ANALOG_BUTTON, id);
}

// What the core reads for [id] on each of [frames] frames, one retro_run apart.
static std::string cadence(Input& in, unsigned id, unsigned frames) {
    std::string seen;
    for (unsigned f = 0; f < frames; f++) {
        seen += pressed(in, id) ? '1' : '0';
        in.advanceTurbo();
    }
    return seen;
}

// A turbo key's reads over [frames] frames: pressed the first [pressed] of every [period].
static std::string expected(unsigned frames, unsigned period = PERIOD, unsigned pressed = PERIOD / 2) {
    std::string want;
    for (unsigned f = 0; f < frames; f++) want += f % period < pressed ? '1' : '0';
    return want;
}

static std::string turboCadence(unsigned period, unsigned pressed, unsigned frames) {
    Input in;
    in.setTurboCadence(period, pressed);
    in.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_A, true);
    return cadence(in, RETRO_DEVICE_ID_JOYPAD_A, frames);
}

int main() {
    Input plain;
    plain.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_A);
    check(cadence(plain, RETRO_DEVICE_ID_JOYPAD_A, 3 * PERIOD) == std::string(3 * PERIOD, '1'), "a plain press holds");
    plain.onKeyEvent(0, AKEY_EVENT_ACTION_UP, AKEYCODE_BUTTON_A);
    check(!pressed(plain, RETRO_DEVICE_ID_JOYPAD_A), "a plain release lets go");

    Input turbo;
    turbo.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_A, true);
    check(cadence(turbo, RETRO_DEVICE_ID_JOYPAD_A, 3 * PERIOD) == expected(3 * PERIOD), "a turbo press pulses from its first frame");
    check(!pressed(turbo, RETRO_DEVICE_ID_JOYPAD_B), "only its own key pulses");
    check(!pressed(turbo, RETRO_DEVICE_ID_JOYPAD_A, 1), "only on its own port");
    turbo.onKeyEvent(0, AKEY_EVENT_ACTION_UP, AKEYCODE_BUTTON_A);
    check(cadence(turbo, RETRO_DEVICE_ID_JOYPAD_A, PERIOD) == std::string(PERIOD, '0'), "a release ends the pulses");

    Input repeat;
    repeat.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_B, true);
    repeat.advanceTurbo();
    repeat.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_B, true);
    repeat.advanceTurbo();
    check(!pressed(repeat, RETRO_DEVICE_ID_JOYPAD_B), "a key repeat keeps the phase");

    Input both;
    both.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_A, true);
    both.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_A);
    check(cadence(both, RETRO_DEVICE_ID_JOYPAD_A, PERIOD) == std::string(PERIOD, '1'), "a plain press of a turbo key holds it");
    both.onKeyEvent(0, AKEY_EVENT_ACTION_UP, AKEYCODE_BUTTON_A);
    check(cadence(both, RETRO_DEVICE_ID_JOYPAD_A, PERIOD) == std::string(PERIOD, '0'), "one release lets go of both");

    Input trigger;
    trigger.onTriggerEvent(0, 0.5f, 0.f);
    trigger.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_L2, true);
    const int16_t half = pressure(trigger, RETRO_DEVICE_ID_JOYPAD_L2);
    check(half > 0 && half < Input::MAX_RANGE_MOTION, "an on frame reads the analog pull");
    for (unsigned f = 0; f < PERIOD / 2; f++) trigger.advanceTurbo();
    check(pressure(trigger, RETRO_DEVICE_ID_JOYPAD_L2) == 0, "an off frame reads no pressure");
    trigger.onKeyEvent(0, AKEY_EVENT_ACTION_UP, AKEYCODE_BUTTON_L2);
    check(pressure(trigger, RETRO_DEVICE_ID_JOYPAD_L2) == half, "released, the analog pull answers again");

    Input digital;
    digital.onKeyEvent(0, AKEY_EVENT_ACTION_DOWN, AKEYCODE_BUTTON_R2, true);
    check(pressure(digital, RETRO_DEVICE_ID_JOYPAD_R2) == Input::MAX_RANGE_MOTION, "a digital turbo pull reads full when on");

    Input touch;
    check(touch.getInputState(0, RETRO_DEVICE_POINTER, 0, RETRO_DEVICE_ID_POINTER_X) == -0x8000 &&
          touch.getInputState(0, RETRO_DEVICE_POINTER, 0, RETRO_DEVICE_ID_POINTER_Y) == -0x8000,
          "a lifted pointer reads off screen");
    touch.onMotionEvent(0, Input::MOTION_SOURCE_POINTER, 1.f, 0.f);
    check(touch.getInputState(0, RETRO_DEVICE_POINTER, 0, RETRO_DEVICE_ID_POINTER_X) == Input::MAX_RANGE_MOTION &&
          touch.getInputState(0, RETRO_DEVICE_POINTER, 0, RETRO_DEVICE_ID_POINTER_Y) == -Input::MAX_RANGE_MOTION,
          "a touch reads the corners at full range");
    touch.onMotionEvent(0, Input::MOTION_SOURCE_POINTER, 3.f, 0.5f);
    check(touch.getInputState(0, RETRO_DEVICE_POINTER, 0, RETRO_DEVICE_ID_POINTER_X) == Input::MAX_RANGE_MOTION,
          "a touch past the edge stays in range");

    check(turboCadence(6, 3, 12) == expected(12, 6, 3), "a set cadence: half of a longer period");
    check(turboCadence(6, 1, 12) == expected(12, 6, 1), "a set cadence: one frame of six");
    check(turboCadence(3, 3, 6) == std::string(6, '1'), "pressed for the whole period: never released");
    check(turboCadence(0, 1, 3) == std::string(3, '1'), "a zero period reads as one frame");

    return failures;
}
