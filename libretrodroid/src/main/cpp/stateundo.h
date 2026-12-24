#ifndef LIBRETRODROID_STATEUNDO_H
#define LIBRETRODROID_STATEUNDO_H

#include <cstddef>
#include <cstdint>
#include <cstdlib>
#include <memory>

namespace libretrodroid {

// Loads [data] into a running game. A core may refuse a state after taking part of it, so the game is saved first and
// put back on a refusal. [core]: a libretro core's retro_serialize_size, retro_serialize and retro_unserialize. A game
// that cannot be saved (no state support, no memory) is loaded into all the same. True when [data] was loaded.
template <class Core>
bool loadStateOrUndo(Core& core, const void* data, size_t size) {
    // Outside the Java heap: a PSP state is 80 MB. Zeroed: a core may write less than the size it reported.
    std::unique_ptr<void, decltype(&std::free)> before(nullptr, &std::free);
    const size_t beforeSize = core.retro_serialize_size();
    if (beforeSize > 0) before.reset(std::calloc(1, beforeSize));
    if (before && !core.retro_serialize(before.get(), beforeSize)) before.reset();

    if (core.retro_unserialize(data, size)) return true;
    if (before) core.retro_unserialize(before.get(), beforeSize);
    return false;
}

}

#endif
