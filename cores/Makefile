# Libretro cores for nx-mobile, built from pinned source with the Android NDK.
# Pattern borrowed from nx-redux workspace/all/cores/Makefile. Run with GNU make >= 3.82 (gmake on macOS).
ifneq (3.82,$(firstword $(sort $(MAKE_VERSION) 3.82)))
$(error GNU make >= 3.82 required; on macOS run gmake (brew install make))
endif

# ---- tools -----------------------------------------------------------------
include ndk.mk
SDK ?= $(or $(ANDROID_HOME),$(HOME)/Library/Android/sdk)
CMAKE ?= $(SDK)/cmake/3.22.1/bin/cmake
NINJA ?= $(SDK)/cmake/3.22.1/bin/ninja
CMAKE_330 = $(SDK)/cmake/3.30.3/bin
NDK_BUILD := $(NDK)/ndk-build
ABI := arm64-v8a
PLATFORM := android-26
PAGE_LDFLAGS := -Wl,-z,max-page-size=16384

SRC_ROOT ?= src
OUTPUT_ROOT ?= output
BUILD_ROOT ?= build
# A core's patches in the order they apply, and the stamp of a checkout that carries them. The stamp is named after the
# files' checksum, not dated against them: an edited, added or removed patch gives a new name and so re-applies, while
# a fresh clone or a branch switch (new file dates, same text) does not.
patches = $(wildcard patches/$(1).patch) $(sort $(wildcard patches/$(1)/*.patch))
patched = $(SRC_ROOT)/$(1)/.patched-$(shell cat $(call patches,$(1)) /dev/null | cksum | cut -d' ' -f1)
JNILIBS_DIR ?= ../androidApp/src/main/jniLibs/$(ABI)
ASSETS_DIR ?= ../androidApp/src/main/assets/system
PATCH = git apply

# ---- option tables (gmake options): each core's declared options, probed on a device ----
# nxprobe (probe/) runs on arm64 Android, so options-<core> pushes it with the core to ADB_SERIAL. It probes the shipped
# copy in $(JNILIBS_DIR) (gmake install) and never builds a core, so a table describes the binary in the APK and its
# soSha256 is that file's. Recommended target:
# the nx16k AVD (arm64, 16 KB pages). A core that declares its options in retro_load_game (FBNeo, FCEUmm, melonDS DS)
# needs a game: PROBE_ROM_<core>=<path> passes one to options-<core> (from your own card copy; never committed).
# options-fbneo requires it (an arcade set zip).
# Keep PROBE_ROM_fbneo a Neo Geo set: the table's neogeo section (Neo-Geo mode, memory card) comes from it.
ADB ?= $(SDK)/platform-tools/adb
ADB_SERIAL ?=
PROBE_ROM_fbneo ?=
# PPSSPP declares its table in retro_set_environment, and its retro_init probes Vulkan, which crashes a shell process
# (the vendor linker namespace is an app's): its probe skips retro_init. nxprobe ignores the skip when a game is given
# (PROBE_ROM_<core>): a game needs an initialised core.
PROBE_SKIP_INIT_ppsspp = 1
OPTIONS_DIR = ../androidApp/src/main/assets/core-options
ifneq (,$(filter options options-%,$(MAKECMDGOALS)))
ifeq (,$(strip $(ADB_SERIAL)))
$(error set ADB_SERIAL (e.g. the nx16k AVD: emulator-5556))
endif
endif
ifneq (,$(filter options-fbneo,$(MAKECMDGOALS)))
ifeq (,$(strip $(PROBE_ROM_fbneo)))
$(error set PROBE_ROM_fbneo to an arcade set zip)
endif
endif

# A bare `gmake` builds the cores (not check-tools, which is the first rule below).
.DEFAULT_GOAL := cores

.PHONY: all cores cores-json verify verify-options check-licenses install clean nuke check-tools nxprobe options test-sio-lockstep test-gwl test-pair

# The link cable state machine's host tests (cores/sio_lockstep/tests).
test-sio-lockstep:
	sh sio_lockstep/tests/run_tests.sh

# gba_wifi_link's host tests (cores/gba_wifi_link/tests); they check its gpSP copies against the pinned gpsp_HASH.
test-gwl:
	sh gba_wifi_link/tests/run_tests.sh

check-tools:
	@test -x $(NDK_BUILD) || (echo "NDK not found at $(NDK). Set ANDROID_NDK_HOME." && exit 1)
	@test -x $(CMAKE) || (echo "cmake not found at $(CMAKE). Set CMAKE=." && exit 1)
	@test -x $(NINJA) || (echo "ninja not found at $(NINJA). Set NINJA=." && exit 1)
	@test -x $(READELF) || (echo "llvm-readelf not found at $(READELF)." && exit 1)
	@git --version >/dev/null
	@command -v pkg-config >/dev/null || (echo "pkg-config not found (cemu's vcpkg ports need it)." && exit 1)
	@command -v autoconf >/dev/null && command -v automake >/dev/null || (echo "autoconf/automake not found (cemu's vcpkg ports need them)." && exit 1)
	@command -v libtoolize >/dev/null || command -v glibtoolize >/dev/null || (echo "libtool not found (cemu's vcpkg ports need it)." && exit 1)
	@echo "tools ok: NDK=$(NDK)"

# ---- core list and per-core variables ------------------------------------
# <core>_LICENSE lists the licence files in the core's pinned checkout; the build concatenates them into
# output/licenses/<core>.txt and the app ships that as the asset licenses/<core>.txt. A core without one (fbneo, melondsds,
# flycast, yabasanshiro, azahar) has a curated ../LICENSES/<core>.txt instead. check-licenses fails when a core has neither.
CORES = gambatte fceumm snes9x genesis_plus_gx mgba melondsds mupen64plus_next ppsspp \
  race mednafen_pce_fast mednafen_vb handy stella2014 prosystem a5200 mednafen_wswan mednafen_supafaust pokemini fake08 prboom gpsp pcsx_rearmed \
  swanstation picodrive gearcoleco fbneo flycast yabasanshiro azahar dolphin armsx2 cemu px68k

gambatte_REPO = https://github.com/libretro/gambatte-libretro
gambatte_HASH = 77f2567d718b8973d02caa2daa8dce4953faf811
gambatte_LICENSE = COPYING
gambatte_BUILD_PATH = libgambatte/libretro
# patches/gambatte/002: nx-redux's async slave reply for the network link cable (a service thread answers a master's
# transfer at once from the cached SB byte; without it link-heavy games stutter on both sides).
# patches/gambatte/003: the link comes back after a drop, takes a byte only when the game listens, and lets the host lead
# when both games send at once. A message's second byte carries the time since the last transfer: both devices need it.

fceumm_REPO = https://github.com/libretro/libretro-fceumm
fceumm_HASH = fb919fb6fa881aaa6279b765d480220579e5c606
fceumm_LICENSE = Copying src/ntsc/license.txt
# patches/fceumm.patch: the FDS disk in one L press (eject, then the next side in a second later; L with the drive empty
# puts the next side in), its pending flip kept in save states.

# patches/snes9x/0001 (nx-redux's): retro_cheat_set copies the code to the heap; database codes overflowed its 256-byte
# stack buffer.
# patches/snes9x/0002: a load by path (the runner's VFS serving an MSU-1 ROM with its .msu/.pcm files) records the ROM's
# folder too, so MSU-1 finds its files beside it.
snes9x_REPO = https://github.com/libretro/snes9x
snes9x_HASH = af870e0e46e02c64818d02db221040cc06d4aafc
snes9x_LICENSE = LICENSE
snes9x_BUILD_PATH = libretro

# patches/genesis_plus_gx/0001: retro_cheat_set heap-copies the code and stops at MAX_CHEATS parts; the 151st part
# wrote past cheatlist[] and codes over 255 chars were cut. 0002: RAM Cart Size "disabled" no longer crashes a Sega CD game.
genesis_plus_gx_REPO = https://github.com/libretro/Genesis-Plus-GX
genesis_plus_gx_HASH = 51348f65738b0c75f4b8b4488fbc67645e3769af
genesis_plus_gx_LICENSE = LICENSE.txt core/ntsc/license.txt
genesis_plus_gx_BUILD_PATH = libretro

mgba_REPO = https://github.com/libretro/mgba
mgba_HASH = 0756cfb071bf1031b60777cfa02efa360a015c32
mgba_LICENSE = LICENSE
# mgba ships no libretro Android.mk (no jni/ anywhere in the tree). Its libretro
# core is a CMake target defined in the top-level CMakeLists.txt, gated on
# -DBUILD_LIBRETRO=ON, target ${BINARY_NAME}_libretro (BINARY_NAME=mgba), built
# as a SHARED lib with empty PREFIX -> mgba_libretro.so in the build root.
# USE_SQLITE3=OFF: the host pkg-config finds the build machine's sqlite3 and mgba adds its
# -L/usr/lib/x86_64-linux-gnu, so -lm picks up glibc's x86 linker script and lld fails. The core doesn't use it.
# USE_LIBZIP=OFF USE_MINIZIP=OFF: the same host pkg-config finds Homebrew's libzip, whose header and -lzip can't
# build for Android, so zip support takes mgba's bundled minizip instead.
mgba_KIND = cmake
# Link: patches/mgba/001-sio-lockstep.patch is nx-redux's, the real link cable with a
# CMakeLists.txt hunk that compiles cores/sio_lockstep in (NX_SIOLS_DIR). The core is then GPL-2.0-or-later (NOTICE.txt).
# patches/mgba/003-wifi-link.patch adds gpSP's Wireless Adapter and cable protocols (cores/gba_wifi_link, NX_GWL_DIR).
# patches/mgba/004-pair-cable.patch (phone only) adds pair mode: two GBAs on mGBA's own link cable in one core, for Cable
# Link over Wi-Fi (host checks: gmake test-pair).
mgba_FLAGS = -DBUILD_LIBRETRO=ON -DUSE_SQLITE3=OFF -DUSE_LIBZIP=OFF -DUSE_MINIZIP=OFF -DNX_SIOLS_DIR=$(CURDIR)/sio_lockstep -DNX_GWL_DIR=$(CURDIR)/gba_wifi_link
mgba_LICENSE_EXTRA = sio_lockstep/NOTICE.txt gba_wifi_link/NOTICE.txt
mgba_ARTIFACT = mgba_libretro.so

# patches/mupen64plus_next/0012 (nx-redux's): retro_cheat_set sizes its code arrays to the code; database codes with
# more than 256 parts overflowed them.
# patches/mupen64plus_next/0013: a GLideN64 hi-res pack (<ident>_HIRESTEXTURES.hts) is read through the frontend's VFS,
# so the app can hand it over as an open descriptor (no All files access).
# patches/mupen64plus_next/0014: the app's 3D Resolution applies mid-game (GLideN64 resizes its window, ParaLLEl-RDP
# remakes its command processor at a new upscaling).
mupen64plus_next_REPO = https://github.com/libretro/mupen64plus-libretro-nx
mupen64plus_next_HASH = 15bada85906593376e8fd697f1b0b3af3a20f512
mupen64plus_next_LICENSE = LICENSE GLideN64/LICENSE mupen64plus-core/LICENSES mupen64plus-rsp-hle/LICENSES mupen64plus-rsp-cxd4/COPYING \
  mupen64plus-rsp-paraLLEl/LICENSE mupen64plus-video-paraLLEl/parallel-rdp/LICENSE
# Output must carry the gles3 flavour; the generic default would be
# mupen64plus_next_libretro_android.so, so set _CORE explicitly.
mupen64plus_next_CORE = mupen64plus_next_gles3_libretro_android.so
# The tree has one gitlink, mupen64plus-rsp-paraLLEl/lightning/gnulib, whose
# .gitmodules carries no URL, so the template's default recursive submodule init
# aborts ("No url found ..."). paraLLEl and lightning themselves are vendored
# directories, not submodules, and gnulib (GNU lightning's autotools portability
# shim) is unused by the libretro build, so we init submodules non-recursively
# while excluding it. With no other submodules present this is a clean no-op.
mupen64plus_next_SUBMODULES = ':(exclude)mupen64plus-rsp-paraLLEl/lightning/gnulib'
# recipe jni path is "libretro/jni", so the directory containing jni/ is libretro/.
mupen64plus_next_BUILD_PATH = libretro
# GLES3=1 is the exact flag the libretro-super cores-android recipe passes for the
# mupen64plus_next_gles3 target; Android.mk reads it: ifeq ($(GLES3),1) -> -lGLESv3.
# STRINGS: its jni/Android.mk generates asm_defines_gas.h with the NDK's llvm-strings but hard-codes the linux-x86_64
# prebuilt; on a macOS host that path is missing and the header comes out empty (linkage_arm64.S then fails).
mupen64plus_next_FLAGS = GLES3=1 STRINGS=$(LLVM_BIN)/llvm-strings
# Its option table is named after the descriptor id, not the _gles3 artifact.
mupen64plus_next_OPTIONS_ID := mupen64plus_next

ppsspp_REPO = https://github.com/hrydgard/ppsspp
ppsspp_HASH = 267700baf996270cbc17dc8df31d6f817f6a25b2
ppsspp_LICENSE = LICENSE.TXT ext/ffmpeg/LICENSE.md
# ppsspp is not in the libretro-super cores-android recipe; it builds its libretro
# core straight from its own top-level CMakeLists.txt (add_library(ppsspp_libretro
# SHARED ...) gated on -DLIBRETRO=ON), so KIND=cmake with BUILD_PATH=. and target
# ppsspp_libretro. For the android/libretro build CMake sets OUTPUT_NAME to
# ppsspp_libretro_android and drops the shared lib in the build root (like mgba),
# so ARTIFACT has no lib/ prefix and already carries the _android suffix.
# patches/ppsspp/0011 (nx-redux's numbering) keeps every cheat retro_cheat_set is given: it took the cheat file's
# header for a slot, so each cheat replaced the one before.
# patches/ppsspp/0012: PSP ad hoc between devices on one Wi-Fi; the runner (nx_psp_link.h) chooses which device runs
# the ad hoc server and routes every ad hoc socket onto its network.
# patches/ppsspp/0013: a Rendering Resolution change on Vulkan rebuilds the render buffers too (GLES gets a context
# reset); without it a game kept drawing at the scale it started at.
# patches/ppsspp/0014: the same ad hoc over the phone-to-phone USB cable; sockets are routed again after each login, so
# they follow the link when it moves between Wi-Fi and cable.
# patches/ppsspp/0015: upstream's fix for 2.0.1 refusing save states that real games write (Ace Combat X); goes with the next pin.
ppsspp_KIND = cmake
ppsspp_ARTIFACT = ppsspp_libretro_android.so
# Flags per the PPSSPP libretro Android build: LIBRETRO=ON selects the core target,
# ANDROID/USING_GLES2 pick the mobile GL path, and the USE_SYSTEM_*/USE_DISCORD=OFF
# switches force the vendored ffmpeg/libzip submodules and drop the Discord SDK
# (not available for android/arm64). The many submodules (ffmpeg, glslang,
# SPIRV-Cross, rcheevos, ...) are pulled by the template's default recursive
# --depth 1 init; they are all required, so no _SUBMODULES override is set.
ppsspp_FLAGS = -DLIBRETRO=ON -DANDROID=ON -DUSING_GLES2=ON -DUSE_SYSTEM_FFMPEG=OFF -DUSE_DISCORD=OFF -DUSE_SYSTEM_LIBZIP=OFF

# melonDS DS (JesseTG). CMake kind like ppsspp. The libretro target is a
# MODULE library, so the 16 KB page flag goes in CMAKE_MODULE_LINKER_FLAGS (the template only sets the SHARED one).
# OpenGL is on via GLES3: upstream refuses GLES, so patches/melondsds.patch lifts that and ports its compositor, and
# patches/melonds.patch (below, on the melonDS dependency) carries melonDS-android-lib's GLES port of the renderer,
# and logs melonDS's "restore CPSR under bad mode" warning once (Mario Kart DS hits it thousands of times a second).
# 3D renders on the GPU when melonds_render_mode = opengl; the software renderer (with the JIT) stays the default.
# Its configure step FetchContent-clones eleven dependencies by short hash or tag. They are pinned below by full SHA,
# cloned once into src/melondsds-deps/<name>-src (FetchContent's layout under FETCHCONTENT_BASE_DIR), and configure
# runs with FETCHCONTENT_FULLY_DISCONNECTED=ON, so a build never fetches by itself.
melondsds_REPO = https://github.com/JesseTG/melonds-ds
melondsds_HASH = f394adbacb5722ee97c1b37c8064da9a25818310
melondsds_KIND = cmake
melondsds_ARTIFACT = src/libretro/melondsds_libretro_android.so
MELONDSDS_DEPS_DIR = $(abspath $(SRC_ROOT))/melondsds-deps
melondsds_FLAGS = -DENABLE_JIT=ON -DENABLE_OPENGL=ON -DENABLE_OGLRENDERER=ON -DOPENGL_PROFILE=OpenGLES3 -DBUILD_TESTING=OFF \
  "-DCMAKE_MODULE_LINKER_FLAGS=$(PAGE_LDFLAGS)" \
  -DFETCHCONTENT_BASE_DIR=$(MELONDSDS_DEPS_DIR) -DFETCHCONTENT_FULLY_DISCONNECTED=ON
# <FetchContent name, lowercased>@<repo>@<full SHA>, from cmake/FetchDependencies.cmake at the pin
# (fmt 12.2.0, date v3.0.5 and zlib v1.3.2 are tags there; melonDS is JesseTG's jtg/fix-uninitialized-opengl branch).
MELONDSDS_DEPS = \
  melonds@https://github.com/JesseTG/melonDS@16f127dbb587a73371827ce79689c5d237c4b59b \
  libretro-common@https://github.com/libretro/libretro-common@fa8a1b572a444fcb552007019f8caf68281108aa \
  embed-binaries@https://github.com/andoalon/embed-binaries@078b62beba97e8192c99bfb16d5e17220cfc7598 \
  glm@https://github.com/g-truc/glm@6f14f4792a0cde5d0cf2c910506724d61cb95834 \
  zlib@https://github.com/madler/zlib@da607da739fa6047df13e66a2af6b8bec7c2a498 \
  libslirp@https://github.com/JesseTG/libslirp-mirror@e61dbd459c8c06607b3a84694489427e8ec60f17 \
  pntr@https://github.com/robloach/pntr@a47fe167703b0ac3bfad00785b20b0dce6712509 \
  fmt@https://github.com/fmtlib/fmt@1be298e1bd68957e4cd352e1f676f00e07dcfb57 \
  yamc@https://github.com/yohhoy/yamc@4e015a7e8eb0d61c34e6928676c8c78881a72d73 \
  span-lite@https://github.com/martinmoene/span-lite@f63fe2974943b5f555b928b10d910e457fbb93d4 \
  date@https://github.com/HowardHinnant/date@179a6b921ccd6179b5b04dce812a89f71a51b4df
MELONDSDS_DEPS_STAMP := $(shell printf %s '$(MELONDSDS_DEPS)' | shasum | cut -c1-12)

# ---- nx-redux pins (workspace/tg5040/cores/Makefile), so states cross with the Brick.
# Most build unpatched from jni/Android.mk at the repo root (LOCAL_MODULE := retro -> libs/arm64-v8a/libretro.so); the
# exceptions (a patch, build flags or a different module/artifact name) are commented on their own entries.
# patches/race.patch: c7810dd7 appends the real-time clock to its save state and retro_unserialize rejects anything
# shorter, so every state from the pin before failed to load; one that ends at ldcRegs is restored with the clock started
# afresh (state_restore_mem_compat).
race_REPO = https://github.com/libretro/race
race_HASH = c7810dd7f172827bfa2004813bc000b13786636b
race_LICENSE = license.txt

# patches/mednafen_pce_fast/0001: retro_cheat_set heap-copies the code; upstream truncates it at 255 chars, dropping later parts.
# 0002: Arcade Card states keep the names older ones have, and both names are read.
mednafen_pce_fast_REPO = https://github.com/libretro/beetle-pce-fast-libretro
mednafen_pce_fast_HASH = 2de1ce1c3f237b161c126c54ba407990bb86d1e9
mednafen_pce_fast_LICENSE = COPYING mednafen/tremor/COPYING

mednafen_vb_REPO = https://github.com/libretro/beetle-vb-libretro
mednafen_vb_HASH = 3d8052cfee21bf3987545edc684c37f150155d4f
mednafen_vb_LICENSE = COPYING

handy_REPO = https://github.com/libretro/libretro-handy
handy_HASH = bc55d462f0b2d6b073ea93dc552ebd73cec60fd1
handy_LICENSE = lynx/license.txt

# nx-redux names this make target a2600 (its clone dir); ours is the core id so the output is stella2014_libretro_android.so.
stella2014_REPO = https://github.com/libretro/stella2014-libretro
stella2014_HASH = 7d1361e407e63f29e52892655069e5fb4096e691
stella2014_LICENSE = stella/license.txt

# nx-redux: a7800.
prosystem_REPO = https://github.com/libretro/prosystem-libretro
prosystem_HASH = 8a88014287c7a01cd568067e5a557d0a2b2a051f
prosystem_LICENSE = License.txt bupboop/License.txt

a5200_REPO = https://github.com/libretro/a5200
a5200_HASH = 40c6f2f1ad4a3145b328d5baaf010fae6c7e752b
a5200_LICENSE = License.txt

# No Brick pak.
mednafen_wswan_REPO = https://github.com/libretro/beetle-wswan-libretro
mednafen_wswan_HASH = 4b01295838ea89e3f1355bbe4cb5cf98aa6108cd
mednafen_wswan_LICENSE = COPYING
# Its jni/Android.mk includes ../Makefile.common (cwd-relative), so ndk-build must run inside jni/.
mednafen_wswan_FLAGS = -C jni

# patches/mednafen_supafaust/0001: retro_run tries every cheat format on each '+' part and skips one none accepts;
# the Game Genie decoder threw on anything else, which aborted the app.
# patches/mednafen_supafaust/0002: upstream b531176a sends Android to pthread_cond_timedwait_monotonic_np, which only
# 32-bit bionic had; arm64 keeps the generic POSIX timed wait it used before, or the core doesn't compile.
mednafen_supafaust_REPO = https://github.com/libretro/supafaust
mednafen_supafaust_HASH = 642d1d1b6684aa7e306a02a89885f3f5456a5157
mednafen_supafaust_LICENSE = COPYING
# OwlResampler_neon.inc uses the C++17-removed `register` specifier; the NDK's clang makes that an error by default.
mednafen_supafaust_FLAGS = APP_CPPFLAGS=-Wno-register

# patches/pokemini.patch: nx-redux's resume-audio fix, its libretro.c part (the first state load waits 40 frames so audio
# resumes).
pokemini_REPO = https://github.com/libretro/PokeMini
pokemini_HASH = 132111b76343559860532a1ccc094f93f1ed5650
pokemini_LICENSE = LICENSE

# fake08's libretro build lives in platform/libretro/jni with LOCAL_MODULE := fake08, so the artifact is
# libfake08.so; the default recursive submodule init pulls libs/z8lua.
fake08_REPO = https://github.com/jtothebell/fake-08
fake08_HASH = 814991a2571ad3970e386cef48f3b148aa1c27b9
fake08_LICENSE = LICENSE.MD libs/miniz/LICENSE libs/lodepng/LICENSE
fake08_BUILD_PATH = platform/libretro
fake08_ARTIFACT = libs/$(ABI)/libfake08.so

prboom_REPO = https://github.com/libretro/libretro-prboom
prboom_HASH = 4849268e7342494193f2bbf2d0128a751cf58da7
prboom_LICENSE = COPYING

# Dynarec cores: both map RWX memory at runtime, so verify.sh's static check is not enough; smoke-test them on a
# 16 KB-page arm64 image (load, 60 s, save state, relaunch, load it, 10 s).
# patches/gpsp.patch: the recompiler cache (10.5 MB, within +/-128 MB of the core's code) is a block in the core's own
# .bss on Android arm64, made RWX at runtime (a busy address space can leave no gap near the code to mmap), set up once
# and kept across sessions, since the runner keeps gpsp loaded between games (CoreDescriptor.keepLoaded); without it the
# core falls back to the interpreter (upstream), and retro_init resets the state a reload used to.
# Keep the pin on nx-redux's gpsp_HASH (workspace/tg5040/cores/Makefile): patches/gpsp/ is theirs, regenerated per pin.
gpsp_REPO = https://github.com/libretro/gpsp
gpsp_HASH = 5819380c2ffb0900219d700a382ee68c464ebb99
gpsp_LICENSE = COPYING
# Link: patches/gpsp/ holds nx-redux's 001 (RFU disconnect), 002 (RFU queue), 004 (real link
# cable, gpsp_serial "lockstep"/"auto_cable"), 007 (rfu_net_receive bounds-checks a peer's broadcast and client
# packets) and 009 (bounds-checks what the game itself sends over the adapter and the Advance Wars cable), and our 010 (a client
# reads what the host sent before it closed the link; nx-redux needs it too); its 003 (JIT
# cache) is left out, patches/gpsp.patch covers it. 004 compiles in cores/sio_lockstep through NX_SIOLS_DIR (its
# Makefile.common default is nx-redux's layout).
gpsp_FLAGS = NX_SIOLS_DIR=$(CURDIR)/sio_lockstep
gpsp_LICENSE_EXTRA = sio_lockstep/NOTICE.txt

pcsx_rearmed_REPO = https://github.com/libretro/pcsx_rearmed
pcsx_rearmed_HASH = e18c57469424764a191275868fa292da5899cb42
pcsx_rearmed_LICENSE = COPYING
# Only libpicofe is needed (nx-redux does the same); the recursive default would pull unused nested submodules.
pcsx_rearmed_SUBMODULES = frontend/libpicofe
# jni/Android.mk defaults USE_LIBRETRO_VFS to 0, which makes the core fopen() paths itself and bypass the runner's
# VFS (content arrives as /rom/<name> virtual files, never a real path).
pcsx_rearmed_FLAGS = USE_LIBRETRO_VFS=1

# SwanStation (PSX folder), libretro's DuckStation fork, past the Brick's PSX.pak pin dd480561: save states are version
# 57 (older ones still load), so netplay and states with a Brick need nx-redux bumped too. The Vulkan device comes
# from the core's create_device2 (negotiation v2). CMake kind like mgba: src/libretro/CMakeLists.txt adds the SHARED
# target swanstation_libretro (empty prefix, build root, OUTPUT_NAME swanstation_libretro_android on Android). No
# submodules. GLES hardware renderer through the libretro HW context. patches/swanstation.patch: a PBP whose TOC is all
# zero (Tekken 3 SLPS-01300) opens as one data track (PCSX-ReARMed's fallback), sized from its block table; save states
# are unchanged by it. patches/swanstation/0001: a state whose disc has another file name here uses the inserted disc.
swanstation_REPO = https://github.com/libretro/swanstation
swanstation_HASH = c79458aa0b1ec2b19705e4d1f2a9971db9b2590e
swanstation_LICENSE = LICENSE
swanstation_KIND = cmake
swanstation_ARTIFACT = swanstation_libretro_android.so

# 32X only (GPGX runs MD/SMS/GG/SG/SEGACD). jni/Android.mk at the repo root, LOCAL_MODULE := retro. The default
# recursive submodule init pulls libpicofe, cyclone, emu2413, libchdr and dr_libs, all compiled.
# patches/picodrive.patch turns the SH2 dynarec on for arm64 (upstream enables it for 32-bit arm only).
# patches/picodrive/0001 (nx-redux's), after it: retro_cheat_set copies the code to the heap and each part into its
# 12-byte field with a bound; long database codes and parts overflowed both.
# patches/picodrive/0002: the MSU-MD fake BIOS writes its "SEGA" ID in the 68k's byte order, so an MSU-MD game runs
# without a Sega CD BIOS (raw bytes read back as "ESAG" on little-endian hosts).
# patches/picodrive/0003: the NDK build sets USE_LIBRETRO_VFS (Makefile.libretro does), so the core opens games through
# the runner's VFS (/rom/<name> descriptors) like the other cores, and needs no real path or cache copy.
picodrive_REPO = https://github.com/irixxxx/picodrive
picodrive_HASH = f19ca59df9b8a10540619f28bfb46d26c8aae8e7
picodrive_LICENSE = COPYING
# Non-recursive: dr_libs (from 2026) has its test suite's miniaudio as a nested submodule at an old dr-soft URL, which
# hangs the clone; the build uses none of the nested ones.
picodrive_SUBMODULES = cpu/cyclone pico/cd/libchdr pico/sound/emu2413 platform/common/dr_libs platform/libpicofe

gearcoleco_REPO = https://github.com/drhelius/Gearcoleco
gearcoleco_HASH = cc4bea36410d185f97a706f78caf0a96b2d59095
gearcoleco_LICENSE = LICENSE
gearcoleco_BUILD_PATH = platforms/libretro

# FB Neo licence: non-commercial, and no donation asks for any project using its source (README Constraints).
# 7z support on, Neo Geo CD off (upstream Android.mk defaults). No rotation patch: the runner honours SET_ROTATION.
# patches/fbneo/0001: retro_unserialize rejects a state of another size; one from another version was read in misaligned and crashed.
fbneo_REPO = https://github.com/libretro/FBNeo
fbneo_HASH = 7d4e059d77e13316ae69445082176d246c066e8f
fbneo_BUILD_PATH = src/burner/libretro

# flycast (Dreamcast), master past v2.7 (no release since). CMake kind like
# mgba/ppsspp: the top-level CMakeLists.txt builds the SHARED target flycast_libretro (empty prefix, build root) when
# LIBRETRO=ON. Flags follow flycast's own libretro Android CI recipe (.gitlab-ci.yml .core-defs-android: LIBRETRO=ON,
# USE_OPENMP=OFF, Vulkan left at its default ON). USE_GLES=ON is a no-op next to ANDROID (the LIBRETRO+ANDROID branch
# already defines GLES GLES3 HAVE_OPENGLES3 HAVE_OIT and compiles glsym_es3); it states the intent.
# CMAKE_OSX_ARCHITECTURES=arm64: on a macOS host its CMakeLists caches "x86_64;arm64" before project(), and
# DetectArchitecture then adds the x86 recompiler (xbyak). No FetchContent: the dependencies are git submodules pinned
# by the pinned commit's gitlinks. Only the six the Android libretro build uses are initialised, recursively for tinygettext's
# external/tinycmmc; SDL, breakpad, oboe, freetype, libjuice, gamesdk and the rest are standalone-app only. Licence
# notices: LICENSES/flycast.txt (ships in the APK as licenses/flycast.txt). patches/flycast.patch has five hunks:
# - core/hw/maple/maple_devs.cpp flushes the VMU file after every write (block write and full save). flycast writes it
#   through stdio and only flushed on close, so a process killed without unloading (crash, watchdog, force-stop) lost
#   the last writes: a save listed in the directory whose FAT chain never landed, which games report as bad game data.
# - shell/libretro/oslib.cpp getVmuPath names per-game VMUs after the content file (<content>.A1.bin) instead of the
#   disc's game ID, so the app's saves mirror can tie a VMU to its game; an existing game-ID file is read once, then
#   rewritten as <content>.A1.bin and deleted by flycast (maple_devs.cpp OnSetup). The shared VMUs (every port with
#   per_content_vmus Disabled, the ports but A1 with "VMU A1") move from the system folder (<system>/dc/) to the save
#   directory too, still vmu_save_<port>.bin, so Device Sync carries every memory card as a save; dc_nvmem/flash and
#   arcade flash stay in <system>/dc/. No migration: a card left in <system>/dc/ is not read (the app's
#   defaults plug no shared card in).
# - core/rend/gles/gles.h GlVertexArray::term never deletes vertex array name 0 (the post-processor's, never created
#   on the blit path, on every render-size change). The spec ignores it, but the Android emulator's GLES stack then drops
#   the default vertex array's client state and the frontend's presentation quad draws nothing (black screen).
# - core/hw/naomi/naomi_roms.cpp (from nx-redux 959dbfb7): awbios also accepts the modern MAME dump bios.ic23_l (64 KB,
#   CRC e5693ce3) beside bios0.ic23 (128 KB, of which flycast reads the first 64 KB); loadBios takes the first blob it
#   finds by CRC or name.
# - core/rend/vulkan/vk_context_lr.cpp VkCreateDevice also enables the frontend's required device extensions (its
#   AHardwareBuffer bridge needs them; see CoreRegistry's flycast entry).
# patches/flycast/0001-ggpo-in-libretro.patch (nx-redux 0006, the same pin on the Brick) compiles flycast's GGPO rollback
# netplay into the libretro core behind -DNX_LIBRETRO_GGPO=ON; the session comes in NX_GGPO_* environment variables
# read at load. Phones and handhelds play each other, so both sides need the same pin and patch.
flycast_REPO = https://github.com/flyinghead/flycast
flycast_HASH = 3ca60892cc2d852cec41a49f9398ec0cf22ed15b
flycast_KIND = cmake
flycast_ARTIFACT = flycast_libretro.so
flycast_SUBMODULES = --recursive core/deps/libchdr core/deps/tinygettext core/deps/asio \
  core/deps/glslang core/deps/Vulkan-Headers core/deps/VulkanMemoryAllocator
flycast_FLAGS = -DLIBRETRO=ON -DUSE_GLES=ON -DUSE_OPENMP=OFF -DCMAKE_OSX_ARCHITECTURES=arm64 -DNX_LIBRETRO_GGPO=ON

# YabaSanshiro (Saturn): libretro/yabause's yabasanshiro branch. ndk-build in
# yabause/src/libretro (jni/Android.mk, LOCAL_MODULE retro): GLES 3, the arm64 SH-2 dynarec. Its one submodule (eigen,
# for the standalone retro_arena UI) is not built, so it is not fetched. Licence notices: LICENSES/yabasanshiro.txt.
# patches/yabasanshiro/0001: Low and High Work RAM as one fixed block, exposed as SYSTEM_RAM and as a memory map at
# their SH-2 addresses, in the layout RetroAchievements' Saturn sets use (the core exposed no RAM).
# patches/yabasanshiro/0002: disk control (ext when the frontend has it) and .m3u, so multi-disc games change disc
# through the CD block's tray (closing on no disc, or one that fails to open, keeps it open).
# patches/yabasanshiro/0003: backup RAM per game, <save dir>/<content name>.bkr, instead of one shared
# yabasanshiro/backup.bin, so it syncs and is deleted with its game like other battery saves. It is the core's 64 KB
# layout, not its 8 MB extended file (every game's would travel with Device Sync), and as the core only loads that one,
# the port writes it whenever a frame changed it and at unload, through a temporary file and a rename (no save lost or
# torn by a kill); a failed write is retried at the next change and at unload, not every frame.
# patches/yabasanshiro/0004: with yabasanshiro_force_hle_bios on, a missing BIOS file no longer aborts the load (the app
# forces the option for a launch without one).
# patches/yabasanshiro/0005: yabasanshiro_resolution_mode applies mid-game, between frames, through the core's own
# resolution-change path; the frontend's framebuffer is re-read every frame, since it is remade for a larger frame.
# patches/yabasanshiro/0006: retro_cheat_set splits a code into its address/value pairs on '+' and whitespace; the
# database's '+'-joined codes reached CheatAddARCode whole, which read a wrong value and only the first pair.
# patches/yabasanshiro/0007: the HLE BIOS reports the console's 32 KB backup RAM in the 64 KB layout, not 2 KB (games that
# need more than 30 blocks refused to save).
# patches/yabasanshiro/0008: save states no longer go through tmpfile(), which returns NULL in an Android app (the state
# aborted the app): a temporary file in the system folder instead; a state that cannot be made fails cleanly.
# patches/yabasanshiro/0009: the 68000 sound CPU's registers go into save states (the Musashi interface saved none, so a
# state loaded before the BIOS started the sound CPU, a resume at launch, was silent); SCSP chunk version 4.
yabasanshiro_REPO = https://github.com/libretro/yabause
yabasanshiro_HASH = 848ad362e946dee15ff6f9fa66a61366913eda8e
yabasanshiro_BUILD_PATH = yabause/src/libretro
yabasanshiro_SUBMODULES = ':(exclude)yabause/src/retro_arena/nanogui-sdl/ext/eigen'

# Azahar (Nintendo 3DS), 2127.1.1 (a lightweight tag on 5f885223e336d9059835cc37255a3999f7dcb042). The libretro core is
# src/citra_libretro, the SHARED target citra_libretro (OUTPUT_NAME azahar_libretro, empty prefix) gated on
# ENABLE_LIBRETRO=ON, which forces the Qt/SDL2/web/room/cubeb/OpenAL/libusb frontends off by itself. Its
# CMAKE_LIBRARY_OUTPUT_DIRECTORY is bin/<config>, so the artifact is bin/Release/. Flags follow upstream's Android
# libretro CI (.github/workflows/libretro.yml), Vulkan compiled in. On Android its "Auto" renderer returns Vulkan
# without asking GET_PREFERRED_HW_RENDER, so the app always sets citra_graphics_api (OpenGL, or Vulkan per Graphics API);
# the GL path requests a GLES 3.2 context. Android builds define HAVE_LIBRETRO_VFS and USING_GLES. patches/azahar.patch:
# RenderToWindow waits for the render worker to submit a frame before presenting it, so the frontend's Vulkan bridge
# never copies an unfinished frame; the Large screen layout puts its small screen top-right (upstream: bottom-right).
# It also starts Azahar's multiplayer room for local wireless between devices (on the Wi-Fi, the phone-to-phone cable
# and the phone's own hotspot) and names the console after the player
# (README, Azahar). A Download Play child installed without console unique data is kept under a key made on the device
# (sysdata/nx_dlp_child.key), and a reboot into a title takes a memory layout that fits the console.
# Accurate Multiplication defaults off, as in Azahar's Android app (costly on mobile GPUs). Disable Right Eye Render is
# offered and on by default, unlike that app: weak GPUs gain the most from it, and here it applies only while no stereo
# mode shows the right eye.
# Local wireless also answers SetProbeResponseParam (the probe tag goes into the beacon) and accepts an EAPoL-Start from
# any node that is not a spectator.
# patches/azahar/0001: the Vulkan upload buffer is sized from the device's RAM (64 MiB on 2 GB) instead of a fixed 512 MiB the
# driver keeps resident. patches/azahar/0002: save states stream through ZSTD both ways, never whole and uncompressed in memory.
# patches/azahar/0003: OpenGL stream buffers map only the range a draw writes (Mali flushes the whole mapped range on unmap).
# patches/azahar/0004: a save state frees the texture cache's surfaces, which otherwise stay in GPU memory until the game closes.
# patches/azahar/0005: a reboot into a title that does not load no longer hangs: a Download Play client goes on, else a reset.
# The top-level CMakeLists needs CMake >= 3.25, above the SDK's 3.22.1 every other core uses: sdkmanager "cmake;3.30.3"
# (upstream CI's version) and azahar_CMAKE / azahar_NINJA below. No FetchContent: ~35 git submodules, all initialised
# recursively by the template's default. Built-in AES keyblob and open-source shared font: no BIOS. Decrypted games only.
azahar_REPO = https://github.com/azahar-emu/azahar
azahar_HASH = 5f885223e336d9059835cc37255a3999f7dcb042
azahar_KIND = cmake
azahar_CMAKE_TARGET = citra_libretro
azahar_ARTIFACT = bin/Release/azahar_libretro.so
azahar_CMAKE = $(CMAKE_330)/cmake
azahar_NINJA = $(CMAKE_330)/ninja
# android-21 as upstream CI: at API >= 23 bionic declares the GNU strerror_r under _GNU_SOURCE, and common/error.cpp
# takes the XSI (int) form whenever HAVE_LIBRETRO is set, so android-26 fails to compile. The app's minSdk (26) is above.
azahar_PLATFORM = android-21
azahar_FLAGS = -DENABLE_LIBRETRO=ON -DENABLE_VULKAN=ON -DENABLE_OPENGL=ON -DENABLE_TESTS=OFF -DANDROID_STL=c++_static

# Dolphin (Wii, GameCube): libretro/dolphin. CMake like azahar, needing >= 3.25 (3.30.3 below). The
# libretro target is Source/Core/DolphinLibretro's SHARED dolphin_libretro, suffix "_android.so", built in the build root.
# Flags follow upstream's Android CI (.gitlab-ci.yml .core-defs: -DLIBRETRO=ON -DENABLE_LTO=ON, API 24). The core asks
# GET_PREFERRED_HW_RENDER: the runner answers GLES3, or Vulkan when Console Settings → Graphics API picks it. 34 submodules, recursive (template default). Licences
# are REUSE-style under LICENSES/. patches/dolphin.patch: SET_SYSTEM_AV_INFO on every refresh-rate change (the runner
# paces by it; Dolphin's boot-time 119.88 Hz was never taken back), shared GL contexts through the runner's private call
# (nxsharedgl.h; upstream's own EGL ones after it), raw-disc reader exports for RetroAchievements hashing (NxDisc.cpp;
# nx_disc_open_fd reads the frontend's SAF descriptor through DirectIOFile::FromFd, past the VFS, and a CreateBlobReader
# overload taking an open file); retro_cheat_set adds codes not in the game INIs.
# patches/dolphin/0002-arm64-texture-decoder.patch: upstream PR #14928 backported, AArch64 SIMD texture
# decoders for every format but XFB (AArch64 used the generic ones); drop it once the pin includes it.
# patches/dolphin/0003: an Internal Resolution change mid-game sticks (the config layer gets it too) and, on Vulkan,
# resizes the libretro swapchain (it kept the launch size). patches/dolphin/0004: Dolphin's NetPlay started from the
# launch's nx_dolphin_netplay* options (the app pairs the two devices); the boot waits for NetPlay's session, the
# match runs at the lower of the two internal resolutions, and port devices stay as NetPlay set them.
# patches/dolphin/0005: the game's [OnFrame] patches are written to <name>.nx-patches.txt beside its .cht after every
# load, retro_cheat_set "patch:<name>" switches one live (kept across reloads), and retro_cheat_reset leaves them.
# dolphin_LICENSE ships the notice of every statically linked external (and the GC font licences) in licenses/dolphin.txt.
# libiconv/libcharset (LGPL-2.1+) vendor no licence text; libusb's COPYING is the same FSF LGPL-2.1 text, from the pinned
# checkout. KissFFT's BSD notice lives only in its source header, so notices/dolphin-kissfft.txt carries it.
dolphin_REPO = https://github.com/libretro/dolphin
dolphin_HASH = 255dd775a7b32dd3f92fb6f82a82d2bcf93f8bc0
dolphin_LICENSE = COPYING LICENSES/GPL-2.0-or-later.txt LICENSES/MIT.txt LICENSES/BSD-3-Clause.txt LICENSES/CC0-1.0.txt Data/Sys/GC/font-licenses.txt \
  Externals/FatFs/LICENSE.txt Externals/LZO/COPYING Externals/SFML/SFML/license.md Externals/bzip2/bzip2/LICENSE \
  Externals/cpp-optparse/cpp-optparse/LICENSE Externals/curl/curl/COPYING Externals/ed25519/license.txt \
  Externals/enet/enet/LICENSE Externals/expr/LICENSE Externals/fmt/fmt/LICENSE Externals/glslang/glslang/LICENSE.txt \
  Externals/imgui/imgui/LICENSE.txt Externals/implot/implot/LICENSE Externals/libadrenotools/LICENSE \
  Externals/libadrenotools/lib/linkernsbypass/LICENSE Externals/liblzma/COPYING Externals/libspng/libspng/LICENSE \
  Externals/lz4/lz4/lib/LICENSE Externals/mGBA/mgba/LICENSE Externals/mbedtls/LICENSE \
  Externals/minizip-ng/minizip-ng/LICENSE Externals/picojson/LICENSE Externals/pugixml/pugixml/LICENSE.md \
  Externals/tinygltf/tinygltf/LICENSE Externals/watcher/watcher/license Externals/xxhash/xxHash/LICENSE \
  Externals/zlib-ng/zlib-ng/LICENSE.md Externals/zstd/zstd/LICENSE Externals/VulkanMemoryAllocator/LICENSE.txt \
  Externals/libusb/libusb/COPYING Externals/licenses.md
dolphin_LICENSE_EXTRA = notices/dolphin-kissfft.txt
dolphin_KIND = cmake
dolphin_ARTIFACT = dolphin_libretro_android.so
dolphin_CMAKE = $(CMAKE_330)/cmake
dolphin_NINJA = $(CMAKE_330)/ninja
dolphin_PLATFORM = android-24
dolphin_FLAGS = -DLIBRETRO=ON -DENABLE_LTO=ON -DANDROID_STL=c++_static

# ARMSX2 (PS2): ARMSX2/ARMSX2 at its 3.0.3 release tag, a PCSX2 fork with arm64 recompilers. Its libretro port is
# pcsx2-libretro/ (SHARED pcsx2-libretro, OUTPUT_NAME armsx2_libretro, empty prefix), added only with ENABLE_LIBRETRO=ON;
# the build tree's bin/ holds it. Flags follow upstream's Android libretro CI (.gitlab-ci.yml .core-defs-android, API 28:
# bionic's posix_spawn). Its static dependencies (png, jpeg-turbo, zstd, lz4, webp, SDL3, freetype, plutovg,
# plutosvg, curl without TLS, libpcap, shaderc) come from upstream's own script, run once into $(ARMSX2_DEPS) with the
# same NDK; the stamp names the pin, so a bump rebuilds them. CMake >= 3.25 policy range: 3.30.3, as azahar/dolphin.
# Renders on GLES 3.2 or Vulkan (armsx2_renderer, set by the app per Graphics API). bin/resources (shaders, GameIndex,
# fonts) is staged to system/pcsx2/resources, where the core looks; the BIOS goes in system/pcsx2/bios (Bios/PS2/).
# Upstream reads the host page size when the core loads (Pcsx2Defs.h), so one core runs on 4 KB and 16 KB kernels.
# patches/armsx2/0002: one memory card per game, <save dir>/<content stem>/Mcd001.ps2, set before the VM boots.
# patches/armsx2/0003: a state load waits for a boot still under way (the VM boots on its own thread while retro_run
# already returns frames), and a GL context loss is carried out on the CPU thread between Execute() calls, so the GS
# stops receiving work before it lets go of its context.
# patches/armsx2/0007: the settings interfaces that 0004 keeps for the process are saved in retro_deinit, and the save
# lock is never destroyed; a dirty one saved itself at library unload, after the lock was gone (abort on Android).
# patches/armsx2/0008: a state load unmaps every replaced TLB entry before mapping the new ones; entry by entry, a load
# during the BIOS boot could unmap pages a new entry had just mapped (the game then ran off into the disc boot).
# patches/armsx2/0009: while the frontend fast-forwards, the VM's own speed limiter is lifted; the VM runs on its own
# thread against its own clock, so more retro_run calls alone left the game at normal speed.
# patches/armsx2/0010: the CPU thread's exit shuts down a VM left in Stopping (retro_unload_game's state, which
# HasValidVM does not count); skipped, the IOP thread ran on in the memory CPUThreadShutdown releases (SIGSEGV on a quit).
# patches/armsx2/0011: the EE's 32 MB main RAM as RETRO_MEMORY_SYSTEM_RAM, which RetroAchievements reads (upstream returned
# none, so no PS2 achievement could ever trigger).
# patches/armsx2/0012: the game's named patch groups are written to nx-patches.txt beside its memory card, and
# retro_cheat_set takes "patch:<name>" to turn one on or off, live; the app's in-game Patches tab is built on both.
# patches/armsx2/0013: on OpenGL the output canvas follows the game's aspect and the frontend gets SET_GEOMETRY, as on
# Vulkan; left at the fixed 640x448 window, a widescreen picture was letterboxed inside a 4:3 frame, too tall.
# ARMSX2_EMBED_PATCHES=OFF: upstream fetches a patches.zip at configure time and compiles it in; that collection has no
# licence, so it stays out of the .so. The app's Cheats & Patches tool downloads PCSX2's patches.zip at runtime and
# extracts it into Cheats/PS2/Patches/, which patches/armsx2/0005 points the core at (cheats from Cheats/PS2/).
armsx2_REPO = https://github.com/ARMSX2/ARMSX2
armsx2_HASH = 3df0d59f0d7d6efe66521c7c2b9ff9b10fc96a15
armsx2_LICENSE = COPYING.GPLv3 3rdparty/cpuinfo/LICENSE 3rdparty/cubeb/LICENSE 3rdparty/discord-rpc/LICENSE \
  3rdparty/fast_float/LICENSE-MIT 3rdparty/fmt/LICENSE 3rdparty/imgui/LICENSE.txt 3rdparty/libchdr/LICENSE.txt \
  3rdparty/libzip/LICENSE 3rdparty/lzma/LICENSE.txt 3rdparty/plutosvg/LICENSE 3rdparty/plutovg/LICENSE \
  3rdparty/promptfont/LICENSE.txt 3rdparty/rainterface/LICENSE 3rdparty/rapidjson/license.txt 3rdparty/rcheevos/LICENSE \
  3rdparty/simpleini/LICENCE.txt 3rdparty/soundtouch/COPYING.TXT 3rdparty/vixl/LICENCE 3rdparty/vulkan/LICENSE.md \
  3rdparty/demangler/DemanglerLicenseGPL.txt 3rdparty/demangler/DemanglerLicenseLGPL.txt 3rdparty/freesurround/GPL.txt
# The static dependencies' own licences, from their checkouts under $(ARMSX2_DEPS) (built before the .so, so present).
# ccc, demangler, freesurround, glad, rapidyaml and the libretro headers keep their notices in source headers (or ship
# none), so notices/armsx2-*.txt carries them like dolphin's KissFFT; the demangler and FreeSurround licence texts are
# in the tree.
ARMSX2_DEPS_SRC = $(BUILD_ROOT)/armsx2-deps/deps-build
armsx2_LICENSE_EXTRA = $(addprefix $(ARMSX2_DEPS_SRC)/,libpng/LICENSE libjpeg-turbo/LICENSE.md libjpeg-turbo/README.ijg \
  zstd/LICENSE lz4/LICENSE libwebp/COPYING sdl3/LICENSE.txt freetype/LICENSE.TXT plutovg/LICENSE plutosvg/LICENSE \
  curl/COPYING libpcap/LICENSE shaderc/LICENSE shaderc/third_party/glslang/LICENSE.txt \
  shaderc/third_party/spirv-tools/LICENSE shaderc/third_party/spirv-headers/LICENSE) \
  $(addprefix notices/armsx2-,ccc.txt demangler.txt freesurround.txt glad.txt rapidyaml.txt libretro.txt)
armsx2_KIND = cmake
armsx2_CMAKE_TARGET = pcsx2-libretro
armsx2_ARTIFACT = bin/armsx2_libretro.so
armsx2_CMAKE = $(CMAKE_330)/cmake
armsx2_NINJA = $(CMAKE_330)/ninja
armsx2_PLATFORM = android-28
ARMSX2_DEPS = $(abspath $(BUILD_ROOT))/armsx2-deps
# Built as upstream's Android app is: thin LTO over the core (LTO_PCSX2_CORE, which needs the multi-ISA GS build that
# DISABLE_ADVANCE_SIMD=OFF keeps) and upstream's own profile from the pinned tree. The profile is matched by function,
# so a function that changed since it was recorded is built without it; the two warnings that reports are silenced.
# The LTO code generation at the core's link needs -emulated-tls passed to lld itself: below API 29 common is compiled
# with emulated TLS, and without the option lld generates native TLS references to common's thread_locals, which it
# then cannot find. Upstream passes it only for its app's link (platforms/android/app/src/main/cpp/CMakeLists.txt).
ARMSX2_PGO = -fprofile-use=$(CURDIR)/$(SRC_ROOT)/armsx2/platforms/android/pgo/armsx2.profdata \
  -Wno-profile-instr-out-of-date -Wno-profile-instr-unprofiled -Wno-backend-plugin
armsx2_FLAGS = -DCMAKE_PREFIX_PATH=$(ARMSX2_DEPS)/prefix -DCMAKE_FIND_ROOT_PATH=$(ARMSX2_DEPS)/prefix -DANDROID_STL=c++_static \
  -DENABLE_LIBRETRO=ON -DENABLE_QT_UI=OFF -DENABLE_SDL_FRONTEND=OFF -DENABLE_GSRUNNER=OFF -DENABLE_TESTS=OFF \
  -DENABLE_RECOMPILER_TEST_HOOKS=OFF -DENABLE_SETCAP=OFF -DUSE_BACKTRACE=OFF -DX11_API=OFF -DWAYLAND_API=OFF \
  -DDISABLE_ADVANCE_SIMD=OFF -DCMAKE_DISABLE_PRECOMPILE_HEADERS=ON -DARMSX2_EMBED_PATCHES=OFF \
  -DLTO_PCSX2_CORE=ON "-DCMAKE_C_FLAGS=$(ARMSX2_PGO)" "-DCMAKE_CXX_FLAGS=$(ARMSX2_PGO)" \
  "-DCMAKE_SHARED_LINKER_FLAGS=$(PAGE_LDFLAGS) -Wl,-plugin-opt=-emulated-tls"

# Cemu (Wii U): WizzardSK/cemu-libretro's libretro branch, tracking upstream Cemu 2.6-411-gb487cb70. MPL-2.0. Its
# dependencies (~95 packages: boost, openssl, curl, SDL2, libzip, zstd, glslang, ...) come from vcpkg, the submodule
# dependencies/vcpkg, cross-built for arm64-android while CMake configures; the core's CMakeLists chainloads the NDK
# toolchain into vcpkg's. Some ports run autotools, so the host needs pkg-config, autoconf, automake and libtool
# (check-tools). vcpkg finds the NDK by ANDROID_NDK_HOME, and a CC/CXX from the environment would build its host tools
# with the wrong compiler, so cemu_ENV sets the one and drops the other. Finished packages go to a binary cache beside
# the build tree, which clean-cemu and distclean-cemu keep, so a rebuild does not recompile the dependency set.
# Vulkan only on Android (the OpenGL backend is desktop GL). The library lands in the source tree's bin/ (the target's
# LIBRARY_OUTPUT_DIRECTORY), so cemu_ARTIFACT_PATH names it there rather than under the build tree.
# patches/cemu/0001: a Stacked screen layout, the TV picture over the GamePad picture at the same width (output W x 2H,
# aspect 8:9), which the app cuts into its two screens. patches/cemu/0002: no mouse cursor over the GamePad picture; on
# a touchscreen the finger is the pointer. patches/cemu/0003: the output image keeps each screen's last picture, so a
# frame that brings only one screen leaves the other as it was instead of blank; cleared only when new or a screen moves.
# patches/cemu/0004: the software keyboard's opening and closing told to the app (NX_ENVIRONMENT_SET_TEXT_INPUT), which
# shows its own text box and types the answer through the keyboard callback.
# patches/cemu/0005: the account a title runs as named after the frontend's player name (RETRO_ENVIRONMENT_GET_USERNAME),
# its Mii too when that is a valid one. patches/cemu/0006: the Wii U system files the player put
# in Bios/WIIU/ (the shared fonts) copied into the MLC at a title start.
# patches/cemu/0007: local online, with <system>/Cemu/nx_local_online.txt: the NEX token and the friends server from a
# server on the local network, no account files; nncs2 at a second address; the Wi-Fi interface's address; nn::fp's
# IsJoinable writing its IPC output to guest memory. Without online (or with no local server for the game), connecting
# fails after 15 s as on a console that finds no network, and the game's error dialogs reach the frontend as messages,
# answered OK.
# notices/cemu-deps.txt holds the copyright files of the vcpkg packages linked in
# (build/cemu/vcpkg_installed/arm64-android/share/*/copyright, the boost libraries' shared one once) and the licences of
# the submodules compiled in (xbyak_aarch64, imgui, ZArchive, ih264d, Vulkan-Headers, the embedded graphic packs);
# regenerate it on a pin bump, after the build: python3 cores/notices/gen_cemu_notices.py
cemu_REPO = https://github.com/WizzardSK/cemu-libretro
cemu_HASH = dbf18093970bd3091e201a0a893eacd0256f9c26
cemu_KIND = cmake
cemu_ARTIFACT_PATH = $(SRC_ROOT)/cemu/bin/cemu_libretro.so
cemu_CMAKE = $(CMAKE_330)/cmake
cemu_NINJA = $(CMAKE_330)/ninja
cemu_PLATFORM = android-28
cemu_LICENSE = LICENSE.txt
cemu_LICENSE_EXTRA = notices/cemu-deps.txt
CEMU_VCPKG_CACHE = $(abspath $(BUILD_ROOT))/cemu-vcpkg-cache
CEMU_HOST_TRIPLET = $(if $(filter Darwin,$(UNAME_S)),arm64-osx,x64-linux)
cemu_ENV = env -u CC -u CXX ANDROID_NDK_HOME=$(NDK) ANDROID_NDK_ROOT=$(NDK) \
  VCPKG_BINARY_SOURCES="clear;files,$(CEMU_VCPKG_CACHE),readwrite" PATH="$(CMAKE_330):$$PATH"
cemu_FLAGS = -DANDROID_STL=c++_static -DENABLE_LIBRETRO=ON -DENABLE_BLUEZ=OFF -DENABLE_FERAL_GAMEMODE=OFF \
  -DENABLE_WAYLAND=OFF -DENABLE_DISCORD_RPC=OFF -DVCPKG_TARGET_TRIPLET=arm64-android \
  -DVCPKG_HOST_TRIPLET=$(CEMU_HOST_TRIPLET)

# No Brick pak.
px68k_REPO = https://github.com/libretro/px68k-libretro
px68k_HASH = d61c37ba7d744137642d0f871fd2296ac3337527
px68k_LICENSE = COPYING midi/mt32emu/munt/mt32emu/COPYING.LESSER.txt m68000/musashi/softfloat/README.txt
px68k_LICENSE_EXTRA = notices/px68k-musashi.txt notices/px68k-fmgen.txt
px68k_BUILD_PATH = libretro
# jni/Android.mk builds the VFS sources but never defines USE_LIBRETRO_VFS.
px68k_FLAGS = APP_CFLAGS=-DUSE_LIBRETRO_VFS

# Deviation from the generic pattern: ppsspp reads its data files (flash0, fonts,
# shaders, ...) from <system>/PPSSPP/ at runtime, so stage the repo's assets/ dir
# next to the core. This extra prerequisite on the ppsspp target runs after the
# .so is built (the .staged marker depends on it).
$(OUTPUT_ROOT)/system/PPSSPP/.staged: $(OUTPUT_ROOT)/ppsspp_libretro_android.so
	rm -rf $(OUTPUT_ROOT)/system/PPSSPP
	mkdir -p $(OUTPUT_ROOT)/system/PPSSPP
	cp -R $(SRC_ROOT)/ppsspp/assets/. $(OUTPUT_ROOT)/system/PPSSPP/
	touch $(OUTPUT_ROOT)/system/PPSSPP/.staged
ppsspp: $(OUTPUT_ROOT)/system/PPSSPP/.staged

# Deviation, like ppsspp's: prboom needs prboom.wad (its own game data, 143 KB, shipped in the repo) in the system
# dir, so stage it next to the core; install copies output/system/ to the app's assets/system/.
# patches/prboom/0001: states and saves of another layout are refused instead of hanging the core.
$(OUTPUT_ROOT)/system/prboom.wad: $(OUTPUT_ROOT)/prboom_libretro_android.so
	mkdir -p $(OUTPUT_ROOT)/system
	cp $(SRC_ROOT)/prboom/prboom.wad $@
prboom: $(OUTPUT_ROOT)/system/prboom.wad

# Deviation, like prboom's: fbneo reads hiscore.dat from <system>/fbneo/, and the app reads the set table
# (title, parent, BIOS) generated from the pinned arcade DAT.
FBNEO_DAT = $(SRC_ROOT)/fbneo/dats/FinalBurn Neo (ClrMame Pro XML, Arcade only).dat
$(OUTPUT_ROOT)/system/fbneo/hiscore.dat: $(OUTPUT_ROOT)/fbneo_libretro_android.so
	mkdir -p $(dir $@)
	cp $(SRC_ROOT)/fbneo/metadata/hiscore.dat $@
$(OUTPUT_ROOT)/system/fbneo/sets.tsv: $(OUTPUT_ROOT)/fbneo_libretro_android.so scripts/fbneo-sets.py
	mkdir -p $(dir $@)
	python3 scripts/fbneo-sets.py "$(FBNEO_DAT)" $@
fbneo: $(OUTPUT_ROOT)/system/fbneo/hiscore.dat $(OUTPUT_ROOT)/system/fbneo/sets.tsv

# Deviation, like fbneo's: the app reads flycast's NAOMI/Atomiswave set table (title, parent, BIOS archive) generated from
# the pinned ROM list, core/hw/naomi/naomi_roms.cpp. The .so prerequisite orders it after the checkout.
$(OUTPUT_ROOT)/system/flycast/sets.tsv: $(OUTPUT_ROOT)/flycast_libretro_android.so scripts/flycast-sets.py
	mkdir -p $(dir $@)
	python3 scripts/flycast-sets.py $(SRC_ROOT)/flycast/core/hw/naomi/naomi_roms.cpp $@
flycast: $(OUTPUT_ROOT)/system/flycast/sets.tsv

# Deviation, like ppsspp's: Dolphin reads its data files (game INIs, shaders, fonts) from <system>/dolphin-emu/Sys/;
# Themes/ holds Qt GUI icons only, so it is left out.
$(OUTPUT_ROOT)/system/dolphin-emu/Sys/.staged: $(OUTPUT_ROOT)/dolphin_libretro_android.so
	rm -rf $(OUTPUT_ROOT)/system/dolphin-emu/Sys
	mkdir -p $(OUTPUT_ROOT)/system/dolphin-emu/Sys
	cp -R $(SRC_ROOT)/dolphin/Data/Sys/. $(OUTPUT_ROOT)/system/dolphin-emu/Sys/
	rm -rf $(OUTPUT_ROOT)/system/dolphin-emu/Sys/Themes
	touch $(OUTPUT_ROOT)/system/dolphin-emu/Sys/.staged
dolphin: $(OUTPUT_ROOT)/system/dolphin-emu/Sys/.staged

# Deviation: ARMSX2's dependencies, built by upstream's .github/workflows/scripts/android/build-dependencies.sh from the
# pinned checkout (it clones each library at a fixed tag into deps-build/ under its working directory) with the core's
# NDK and the 3.30.3 cmake/ninja on PATH. Done once per pin; clean-armsx2 keeps them, distclean-armsx2 drops them.
$(ARMSX2_DEPS)/.built-$(armsx2_HASH): $(call patched,armsx2)
	rm -rf $(ARMSX2_DEPS)/prefix $(ARMSX2_DEPS)/.built-*
	mkdir -p $(ARMSX2_DEPS)/prefix
	cd $(ARMSX2_DEPS) && PATH="$(dir $(armsx2_CMAKE)):$$PATH" ANDROID_NDK=$(NDK) ANDROID_ABI=$(ABI) ANDROID_API=$(armsx2_PLATFORM:android-%=%) \
	  bash $(CURDIR)/$(SRC_ROOT)/armsx2/.github/workflows/scripts/android/build-dependencies.sh $(ARMSX2_DEPS)/prefix
	touch $@
$(OUTPUT_ROOT)/armsx2_libretro_android.so: $(ARMSX2_DEPS)/.built-$(armsx2_HASH)
distclean-armsx2: distclean-armsx2-deps
distclean-armsx2-deps:
	rm -rf $(ARMSX2_DEPS)
.PHONY: distclean-armsx2-deps

$(OUTPUT_ROOT)/system/pcsx2/resources/.staged: $(OUTPUT_ROOT)/armsx2_libretro_android.so
	rm -rf $(OUTPUT_ROOT)/system/pcsx2/resources
	mkdir -p $(OUTPUT_ROOT)/system/pcsx2/resources
	cp -R $(SRC_ROOT)/armsx2/bin/resources/. $(OUTPUT_ROOT)/system/pcsx2/resources/
	touch $(OUTPUT_ROOT)/system/pcsx2/resources/.staged
armsx2: $(OUTPUT_ROOT)/system/pcsx2/resources/.staged

# Deviation: the vcpkg binary cache (see cemu's entry) has to exist before vcpkg writes to it.
$(CEMU_VCPKG_CACHE):
	mkdir -p $@
$(OUTPUT_ROOT)/cemu_libretro_android.so: | $(CEMU_VCPKG_CACHE)

# Deviation: melonDS DS's dependencies (see its entry) are cloned at their pinned SHAs before its configure step. The
# stamp names the whole list, so editing a pin re-runs the checkout.
$(MELONDSDS_DEPS_DIR)/.checkout-$(MELONDSDS_DEPS_STAMP):
	mkdir -p $(MELONDSDS_DEPS_DIR)
	set -e; for dep in $(MELONDSDS_DEPS); do \
	  name=$${dep%%@*}; rest=$${dep#*@}; url=$${rest%@*}; sha=$${rest##*@}; dir=$(MELONDSDS_DEPS_DIR)/$$name-src; \
	  test -d $$dir/.git || git init -q $$dir; \
	  git -C $$dir fetch -q --depth 1 $$url $$sha; \
	  git -C $$dir checkout -q -f $$sha; \
	done
	rm -f $(MELONDSDS_DEPS_DIR)/.checkout-*
	touch $@
$(OUTPUT_ROOT)/melondsds_libretro_android.so: $(MELONDSDS_DEPS_DIR)/.checkout-$(MELONDSDS_DEPS_STAMP)
# patches/melonds.patch (melonDS-android-lib's GLES port) goes on the melonDS dependency, not on melonDS DS. The stamp
# depends on the patch file, and the tree is reset before applying, so an edited patch re-applies cleanly.
MELONDS_DEP_PATCHED = $(MELONDSDS_DEPS_DIR)/melonds-src/.nx-patched
$(MELONDS_DEP_PATCHED): $(MELONDSDS_DEPS_DIR)/.checkout-$(MELONDSDS_DEPS_STAMP) patches/melonds.patch
	cd $(MELONDSDS_DEPS_DIR)/melonds-src && git checkout -q -- . && $(PATCH) -p1 < $(CURDIR)/patches/melonds.patch
	touch $@
$(OUTPUT_ROOT)/melondsds_libretro_android.so: $(MELONDS_DEP_PATCHED)
# The dependencies' build trees live beside their sources (FETCHCONTENT_BASE_DIR); clean drops them, distclean all.
clean-melondsds: clean-melondsds-deps
clean-melondsds-deps:
	rm -rf $(MELONDSDS_DEPS_DIR)/*-build $(MELONDSDS_DEPS_DIR)/*-subbuild
distclean-melondsds: distclean-melondsds-deps
distclean-melondsds-deps:
	rm -rf $(MELONDSDS_DEPS_DIR)
.PHONY: clean-melondsds-deps distclean-melondsds-deps

# ---- generic rules -----------------------------------------------------------
define TEMPLATE=
$1_REPO ?= https://github.com/libretro/$(1)
$1_CORE ?= $(1)_libretro_android.so
$1_KIND ?= ndkbuild
$1_BUILD_PATH ?= .
$1_ARTIFACT ?= libs/$(ABI)/libretro.so
$1_ARTIFACT_PATH ?= $(BUILD_ROOT)/$(1)/$$($1_ARTIFACT)
$1_CMAKE_TARGET ?= $(1)_libretro
$1_OPTIONS_ID ?= $(1)
$1_CMAKE ?= $(CMAKE)
$1_NINJA ?= $(NINJA)
$1_PLATFORM ?= $(PLATFORM)

ifneq (40,$$(strip $$(shell printf %s '$$($1_HASH)' | grep -cE '^[0-9a-f]{40}$$$$' >/dev/null && echo 40)))
$(1):
	$$(error $(1)_HASH must be a 40-character lowercase commit SHA)
else

# Checkout state is a hash stamp: bumping $(1)_HASH changes the stamp name, so its
# recipe re-runs, re-fetches/checks out the new SHA and drops the old stamps, so the
# patches re-apply on the new tree. Clone if the dir is missing, else fetch.
$(SRC_ROOT)/$(1)/.checkout-$$($1_HASH):
	@test -d $(SRC_ROOT)/$(1) || (mkdir -p $(SRC_ROOT) && cd $(SRC_ROOT) && git clone --depth 1 $$($1_REPO) $(1))
# -f discards what the applied patches changed; the files they added go when the patches re-apply below
	cd $(SRC_ROOT)/$(1) && git fetch --depth=1 origin $$($1_HASH) && git checkout --quiet -f $$($1_HASH)
	$(if $($1_SUBMODULES),cd $(SRC_ROOT)/$(1) && git submodule update --init --depth 1 $($1_SUBMODULES),cd $(SRC_ROOT)/$(1) && git submodule update --init --recursive --depth 1)
	rm -f $(SRC_ROOT)/$(1)/.checkout-* $(SRC_ROOT)/$(1)/.patched*
	touch $(SRC_ROOT)/$(1)/.checkout-$$($1_HASH)

# patches/<core>.patch first, then patches/<core>/*.patch in name order (nx-redux's numbered core patches, kept as they
# are so both projects carry the same files). They go on the pinned tree as git has it: the reset drops what an earlier
# set changed, added or left half applied, and with it the build outputs inside the checkout. The .git test keeps that
# reset out of this repository when a checkout is missing its own.
$1_PATCHED := $$(call patched,$(1))
$$($1_PATCHED): $(SRC_ROOT)/$(1)/.checkout-$$($1_HASH)
	cd $(SRC_ROOT)/$(1) && test -e .git && git checkout -q -f . && git clean -q -fdx -e '.checkout-*'
	@for p in $$(call patches,$(1)); do (cd $(SRC_ROOT)/$(1) && $(PATCH) -p1 < $(CURDIR)/$$$$p) || exit 1; done
	@touch $$@
patch-$(1): $$($1_PATCHED)

ifeq (ndkbuild,$$($1_KIND))
# Absolute NDK_PROJECT_PATH="$$PWD"/APP_BUILD_SCRIPT: libretro jni/Android.mk files derive LOCAL_PATH relative to jni/ and fail when given a relative project path.
$(OUTPUT_ROOT)/$$($1_CORE): $$($1_PATCHED)
	mkdir -p $(OUTPUT_ROOT)
	cd $(SRC_ROOT)/$(1)/$$($1_BUILD_PATH) && $(NDK_BUILD) $(PROCS) NDK_PROJECT_PATH="$$$$PWD" APP_BUILD_SCRIPT="$$$$PWD/jni/Android.mk" \
	  APP_ABI=$(ABI) APP_PLATFORM=$(PLATFORM) NDK_TOOLCHAIN_VERSION=clang APP_STL=c++_static \
	  APP_LDFLAGS="$(PAGE_LDFLAGS)" APP_ALLOW_MISSING_DEPS=true $$($1_FLAGS)
	$(STRIP) --strip-unneeded -o $(OUTPUT_ROOT)/$$($1_CORE) $(SRC_ROOT)/$(1)/$$($1_BUILD_PATH)/$$($1_ARTIFACT)
else
$(OUTPUT_ROOT)/$$($1_CORE): $$($1_PATCHED)
	mkdir -p $(OUTPUT_ROOT) $(BUILD_ROOT)/$(1)
	$$($1_ENV) $$($1_CMAKE) -S $(SRC_ROOT)/$(1)/$$($1_BUILD_PATH) -B $(BUILD_ROOT)/$(1) -G Ninja -DCMAKE_MAKE_PROGRAM=$$($1_NINJA) \
	  -DCMAKE_TOOLCHAIN_FILE=$(NDK)/build/cmake/android.toolchain.cmake -DANDROID_ABI=$(ABI) -DANDROID_PLATFORM=$$($1_PLATFORM) \
	  -DCMAKE_BUILD_TYPE=Release "-DCMAKE_SHARED_LINKER_FLAGS=$(PAGE_LDFLAGS)" $$($1_FLAGS)
	$$($1_ENV) $$($1_CMAKE) --build $(BUILD_ROOT)/$(1) --target $$($1_CMAKE_TARGET) $(PROCS)
	$(STRIP) --strip-unneeded -o $(OUTPUT_ROOT)/$$($1_CORE) $$($1_ARTIFACT_PATH)
endif

clone-$(1): $(SRC_ROOT)/$(1)/.checkout-$$($1_HASH)
status-$(1): $(SRC_ROOT)/$(1)/.checkout-$$($1_HASH)
	cd $(SRC_ROOT)/$(1) && git show --oneline -s
# clean-$(1): build outputs only (leaves the src/$(1) checkout intact).
# distclean-$(1): clean plus removal of the src/$(1) checkout.
clean-$(1):
	rm -rf $(BUILD_ROOT)/$(1) $(SRC_ROOT)/$(1)/$$($1_BUILD_PATH)/obj $(SRC_ROOT)/$(1)/$$($1_BUILD_PATH)/libs
	rm -f $(OUTPUT_ROOT)/$$($1_CORE) $(OUTPUT_ROOT)/licenses/$(1).txt
distclean-$(1): clean-$(1)
	rm -rf $(SRC_ROOT)/$(1)
$(1): $(OUTPUT_ROOT)/$$($1_CORE)
# The licence texts, verbatim, under a line naming the repo and commit. The .so prerequisite orders it after the checkout.
ifneq (,$$(strip $$($1_LICENSE)))
$(OUTPUT_ROOT)/licenses/$(1).txt: $(OUTPUT_ROOT)/$$($1_CORE)
	mkdir -p $(OUTPUT_ROOT)/licenses
	{ echo "$(1) ($$($1_REPO), commit $$($1_HASH))"; for f in $$($1_LICENSE); do printf '\n# %s\n\n' "$$$$f"; \
	  cat $(SRC_ROOT)/$(1)/$$$$f; done; for f in $$($1_LICENSE_EXTRA); do printf '\n# %s\n\n' "$$$$f"; cat $$$$f; done; } > $$@.tmp
	mv $$@.tmp $$@
$(1): $(OUTPUT_ROOT)/licenses/$(1).txt
endif
# options-$(1): probe the shipped $(JNILIBS_DIR) copy on ADB_SERIAL into $(OPTIONS_DIR)/<OPTIONS_ID>.json, with
# PROBE_ROM_$(1) as its game when set. Deliberately no core prerequisite: a probe never rebuilds or re-patches a core.
options-$(1): nxprobe
	SYSTEM_DIR=$$(ASSETS_DIR) NXPROBE=$$(OUTPUT_ROOT)/nxprobe PROBE_SKIP_INIT=$$(PROBE_SKIP_INIT_$(1)) sh probe/pull-options.sh "$$(ADB)" "$$(ADB_SERIAL)" $$(JNILIBS_DIR)/lib$$($1_CORE) $$($1_OPTIONS_ID) $$(OPTIONS_DIR)$$(if $$(strip $$(PROBE_ROM_$(1))), "$$(PROBE_ROM_$(1))")
.PHONY: $(1) clone-$(1) patch-$(1) status-$(1) clean-$(1) distclean-$(1) options-$(1)
endif
endef

$(foreach CORE,$(CORES),$(eval $(call TEMPLATE,$(CORE))))

# "<kind> <name> <url> <sha>" per pinned source, read by scripts/mirror-sources.py.
.PHONY: print-sources
print-sources:
	@$(foreach CORE,$(CORES),echo 'core $(CORE) $($(CORE)_REPO) $($(CORE)_HASH)';)
	@for dep in $(MELONDSDS_DEPS); do \
	  name=$${dep%%@*}; rest=$${dep#*@}; echo "dep $$name $${rest%@*} $${rest##*@}"; \
	done

# mGBA pair mode's host checks (cores/pair_harness): two host builds of the core (with and without
# patches/mgba/004-pair-cable.patch) run on your own GBA ROMs, never committed: PAIR_ROM_A and PAIR_ROM_B (the same
# file twice is fine), PAIR_BIOS (a gba_bios.bin) for the BIOS check, PAIR_TRANSFERS=1 to count link transfers.
PAIR_ROM_A ?=
PAIR_ROM_B ?=
PAIR_BIOS ?=
PAIR_TRANSFERS ?=
ifeq (,$(and $(strip $(PAIR_ROM_A)),$(strip $(PAIR_ROM_B))))
test-pair:
	@echo "test-pair: skipped (set PAIR_ROM_A and PAIR_ROM_B to GBA ROMs)"
else
test-pair: $(SRC_ROOT)/mgba/.checkout-$(mgba_HASH)
	MGBA_SRC=$(SRC_ROOT)/mgba MGBA_HASH=$(mgba_HASH) CMAKE=$(CMAKE) NINJA=$(NINJA) BUILD_DIR=$(BUILD_ROOT)/pair_harness \
	  PAIR_ROM_A="$(PAIR_ROM_A)" PAIR_ROM_B="$(PAIR_ROM_B)" PAIR_BIOS="$(PAIR_BIOS)" PAIR_TRANSFERS=$(PAIR_TRANSFERS) \
	  sh pair_harness/run_tests.sh
endif

# <artifact name>=<coreId> per core, for verify.sh's option-table check (the one place mupen's _gles3 maps to its id).
OPTIONS_IDS = $(foreach CORE,$(CORES),$($(CORE)_CORE)=$($(CORE)_OPTIONS_ID))

# verify runs before install, so its option-table check sees the previous jniLibs; the check after install warns
# when a core bump left a table stale.
all: cores verify install
	@$(MAKE) --no-print-directory verify-options
cores: $(foreach CORE,$(CORES),$(CORE))
verify: cores
	@OPTIONS_DIR=$(OPTIONS_DIR) JNILIBS_DIR=$(JNILIBS_DIR) OPTIONS_IDS="$(OPTIONS_IDS)" \
	  sh verify.sh $(READELF) $(wildcard $(OUTPUT_ROOT)/*.so)
# Only the option-table check of verify (a missing table, or one probed from another build than the shipped core);
# no cores prerequisite, so it never builds. It warns and never fails.
verify-options:
	@OPTIONS_DIR=$(OPTIONS_DIR) JNILIBS_DIR=$(JNILIBS_DIR) OPTIONS_IDS="$(OPTIONS_IDS)" sh verify.sh --options-only
# Every core ships its licence: output/licenses/<core>.txt or a curated ../LICENSES/<core>.txt. No prerequisites, so it
# never builds; the release workflow runs it on the downloaded cores.
check-licenses:
	@missing=; for c in $(CORES); do \
	  test -s $(OUTPUT_ROOT)/licenses/$$c.txt || test -s ../LICENSES/$$c.txt || missing="$$missing $$c"; \
	done; \
	if [ -n "$$missing" ]; then echo "check-licenses: no licence for$$missing" >&2; exit 1; fi
# Each core goes into jniLibs as lib<artifact>: Android 14 and older extract only lib*.so at install, so an unprefixed
# core is missing from nativeLibraryDir and fails to dlopen there.
install: verify check-licenses
	mkdir -p $(JNILIBS_DIR) $(ASSETS_DIR)
	for f in $(OUTPUT_ROOT)/*.so; do cp "$$f" $(JNILIBS_DIR)/lib$$(basename "$$f"); done
	test ! -d $(OUTPUT_ROOT)/system || cp -R $(OUTPUT_ROOT)/system/. $(ASSETS_DIR)/

# nxprobe for the device (arm64 PIE, 16 KB pages); the host build and tests are make -C probe test.
$(OUTPUT_ROOT)/nxprobe: probe/nxprobe.c probe/opts_json.c probe/opts_json.h probe/libretro.h
	mkdir -p $(OUTPUT_ROOT)
	$(LLVM_BIN)/aarch64-linux-android26-clang -std=c11 -O2 -fPIE -pie $(PAGE_LDFLAGS) -o $@ probe/nxprobe.c probe/opts_json.c -ldl -llog
nxprobe: $(OUTPUT_ROOT)/nxprobe

# Not part of all: needs a device. Probes every core in turn, one make per core so a failure (or fbneo without
# PROBE_ROM_fbneo) moves on to the next; exits non-zero at the end naming the cores that failed.
options:
	@failed=; for core in $(CORES); do \
	  $(MAKE) -k --no-print-directory options-$$core || failed="$$failed $$core"; \
	done; \
	if [ -n "$$failed" ]; then echo "options: failed for$$failed"; exit 1; fi

# CORES as a one-line JSON array, for the release workflow's build matrix (make -s -C cores cores-json).
COMMA := ,
cores-json:
	@echo '[$(subst " ","$(COMMA)",$(patsubst %,"%",$(strip $(CORES))))]'

clean: $(foreach CORE,$(CORES),clean-$(CORE))
nuke:
	rm -rf ./$(OUTPUT_ROOT) ./$(SRC_ROOT) ./$(BUILD_ROOT)
