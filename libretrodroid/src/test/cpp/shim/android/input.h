// Host stand-in for <android/input.h>: the key actions input.cpp reads, at the NDK's values.
#ifndef LIBRETRODROID_TEST_ANDROID_INPUT_SHIM_H
#define LIBRETRODROID_TEST_ANDROID_INPUT_SHIM_H

enum {
    AKEY_EVENT_ACTION_DOWN = 0,
    AKEY_EVENT_ACTION_UP = 1,
};

#endif
