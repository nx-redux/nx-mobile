// Host check for chdreader.cpp's DVD CHDs, over a small uncompressed CHD. From the repo root (libchdr is built by its own CMake):
//   cpp=libretrodroid/src/main/cpp; out=$(mktemp -d) && cmake -S $cpp/libchdr -B "$out/chdr" -DBUILD_SHARED_LIBS=OFF -DCHDR_WANT_TESTS=OFF \
//     -DCMAKE_BUILD_TYPE=Release > "$out/log" 2>&1 && cmake --build "$out/chdr" -j 8 --target chdr-static >> "$out/log" 2>&1 || { cat "$out/log"; exit 1; }; \
//     clang++ -std=c++17 -I$cpp/achievements -I$cpp/rcheevos/include libretrodroid/src/test/cpp/chdreader_test.cpp $cpp/achievements/chdreader.cpp \
//     "$out/chdr/libchdr-static.a" $(find "$out/chdr" -name '*.a' ! -name libchdr-static.a) -lm -o "$out/chdreader_test" && "$out/chdreader_test"
#include "chdreader.h"

#include <cstdio>
#include <cstring>
#include <unistd.h>
#include <vector>

#include "achievementshash.h"
#include "check.h"

using namespace libretrodroid;

static int chdFd = -1;
int AchievementsHash::lookup(const char*) { return chdFd; }

static const uint32_t HUNK = 4096;
static const uint32_t FIRST_DATA = (uint32_t) -1;

static void be(std::vector<uint8_t>& b, size_t at, uint64_t v, int n) {
    for (int i = 0; i < n; i++) b[at + i] = (uint8_t) (v >> (8 * (n - 1 - i)));
}

/** A version 5 CHD with no compression: header, one metadata entry [tag], the map, then [sectors] sectors, each filled with its number. */
static void writeChd(const char* tag, uint32_t unit, int sectors) {
    int hunks = sectors * 2048 / HUNK;
    std::vector<uint8_t> b(HUNK * (1 + hunks));
    memcpy(b.data(), "MComprHD", 8);
    be(b, 8, 124, 4);
    be(b, 12, 5, 4);
    be(b, 32, (uint64_t) sectors * 2048, 8);
    be(b, 40, 256, 8);   // the map
    be(b, 48, 124, 8);   // the metadata
    be(b, 56, HUNK, 4);
    be(b, 60, unit, 4);
    memcpy(&b[124], tag, 4);
    be(b, 124 + 5, 1, 3);
    for (int h = 0; h < hunks; h++) be(b, 256 + h * 4, h + 1, 4);
    for (int s = 0; s < sectors; s++) memset(&b[HUNK + s * 2048], s + 1, 2048);
    FILE* f = tmpfile();
    fwrite(b.data(), 1, b.size(), f);
    fflush(f);
    if (chdFd >= 0) close(chdFd);
    chdFd = dup(fileno(f));
    fclose(f);
}

int main() {
    uint8_t buf[2048];

    writeChd("DVD ", 2048, 20);
    check(chdreader_open_track("x.chd", FIRST_DATA) == nullptr, "a DVD CHD has no track unless asked for");   // as the hashers ask
    void* dvd = chdreader_open_track("x.chd", FIRST_DATA, true);
    check(dvd != nullptr, "a DVD CHD opens when asked for");
    if (dvd) {
        check(chdreader_first_track_sector(dvd) == 0, "a DVD starts at sector 0");
        for (uint32_t s : {0u, 1u, 16u, 19u}) {
            check(chdreader_read_sector(dvd, s, buf, sizeof(buf)) == 2048, "a whole sector is read");
            check(buf[0] == s + 1 && buf[2047] == s + 1, "the sector asked for is read");
        }
        check(chdreader_read_sector(dvd, 20, buf, sizeof(buf)) == 0, "past the end reads nothing");   // past the end
        chdreader_close_track(dvd);
    }

    writeChd("GDDD", 2048, 4);   // a hard disk
    check(chdreader_open_track("x.chd", FIRST_DATA, true) == nullptr, "a hard disk is no DVD");
    writeChd("DVD ", 512, 4);    // not DVD sectors
    check(chdreader_open_track("x.chd", FIRST_DATA, true) == nullptr, "other sector sizes are no DVD");

    if (!failures) printf("ok\n");
    return failures ? 1 : 0;
}
