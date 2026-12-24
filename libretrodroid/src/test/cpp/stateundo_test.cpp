// Host check for loading a state into a running game. From the repo root:
//   out=$(mktemp -d)/stateundo_test && clang++ -std=c++17 -fsanitize=address,undefined \
//     -Ilibretrodroid/src/main/cpp libretrodroid/src/test/cpp/stateundo_test.cpp -o "$out" && "$out"
// The "core" is a byte array whose states end in a marker: one without it is refused after half of it was taken.
#include "stateundo.h"

#include <cstring>
#include <vector>

#include "check.h"

using namespace libretrodroid;

static constexpr size_t STATE = 64;
static constexpr uint8_t MARKER = 0xEE;

struct FakeCore {
    std::vector<uint8_t> mem = std::vector<uint8_t>(STATE, 1);
    bool saves = true;
    bool hasStates = true;

    size_t retro_serialize_size() { return hasStates ? STATE + 1 : 0; }
    bool retro_serialize(void* data, size_t size) {
        if (!saves || size != STATE + 1) return false;
        std::memcpy(data, mem.data(), STATE);
        static_cast<uint8_t*>(data)[STATE] = MARKER;
        return true;
    }
    bool retro_unserialize(const void* data, size_t size) {
        if (size != STATE + 1) return false;
        const auto* bytes = static_cast<const uint8_t*>(data);
        const bool good = bytes[STATE] == MARKER;
        std::memcpy(mem.data(), bytes, good ? STATE : STATE / 2);
        return good;
    }
    bool all(uint8_t v) const { return mem == std::vector<uint8_t>(STATE, v); }
};

static std::vector<uint8_t> state(uint8_t v, uint8_t marker) {
    std::vector<uint8_t> s(STATE + 1, v);
    s[STATE] = marker;
    return s;
}

int main() {
    const auto good = state(5, MARKER);
    const auto bad = state(5, 0);

    FakeCore taken;
    check(loadStateOrUndo(taken, good.data(), good.size()), "a good state loads");
    check(taken.all(5), "the game is the loaded state");

    FakeCore refused;
    check(!loadStateOrUndo(refused, bad.data(), bad.size()), "a bad state is refused");
    check(refused.all(1), "a refused state leaves the game as it was");

    FakeCore unsaved;
    unsaved.saves = false;
    check(loadStateOrUndo(unsaved, good.data(), good.size()), "a game that cannot be saved is loaded into");
    check(unsaved.all(5), "it is the loaded state");
    check(!loadStateOrUndo(unsaved, bad.data(), bad.size()), "a refusal without a saved game is reported");

    FakeCore stateless;
    stateless.hasStates = false;
    check(!loadStateOrUndo(stateless, bad.data(), bad.size()), "a core that reports no state size is asked all the same");

    if (failures == 0) std::printf("stateundo_test: all passed\n");
    return failures == 0 ? 0 : 1;
}
