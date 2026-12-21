/*
 *     Copyright (C) 2019  Filippo Scognamiglio
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#include <cstring>
#include <jni.h>

#include <EGL/egl.h>

#include <cmath>
#include <string>
#include <utility>
#include <vector>
#include <unordered_set>

#include "gldebug.h"
#include "libretrodroid.h"
#include "utils/libretrodroidexception.h"
#include "log.h"
#include "core.h"
#include "audio.h"
#include "video.h"
#include "renderers/renderer.h"
#include "fpssync.h"
#include "avtiming.h"
#include "threadlist.h"
#include "presenttime.h"
#include <unistd.h>
#include "input.h"
#include "rumble.h"
#include "shadermanager.h"
#include "utils/javautils.h"
#include "environment.h"
#include "corelog.h"
#include "renderers/es3/framebufferrenderer.h"
#include "renderers/es3/imagerendereres3.h"
#include "utils/utils.h"
#include "utils/rect.h"
#include "errorcodes.h"
#include "vfs/vfs.h"
#include "achievements/achievements.h"
#include "teardowncontext.h"
#include "sharedcontexts.h"
#include "netplay/netplayhooks.h"
#include "netplay/linkhooks.h"
#include "netplay/dslinkhooks.h"
#include "netplay/psplinkhooks.h"
#include "sensorstate.h"
#include "vulkanbridge.h"

namespace libretrodroid {

uintptr_t LibretroDroid::callback_get_current_framebuffer() {
    return LibretroDroid::getInstance().handleGetCurrentFrameBuffer();
}

void LibretroDroid::callback_hw_video_refresh(
    const void *data,
    unsigned width,
    unsigned height,
    size_t pitch
) {
    LOGD("hw video refresh callback called %i %i", width, height);
    LibretroDroid::getInstance().handleVideoRefresh(data, width, height, pitch);
}

void LibretroDroid::callback_audio_sample(int16_t left, int16_t right) {
    LOGE("callback audio sample (left, right) has been called");
}

size_t LibretroDroid::callback_set_audio_sample_batch(const int16_t *data, size_t frames) {
    return LibretroDroid::getInstance().handleAudioCallback(data, frames);
}

void LibretroDroid::callback_retro_set_input_poll() {
}

int16_t LibretroDroid::callback_set_input_state(
    unsigned int port,
    unsigned int device,
    unsigned int index,
    unsigned int id
) {
    return LibretroDroid::getInstance().handleSetInputState(port, device, index, id);
}

void LibretroDroid::updateFastForwardAudioSpeed() {
    // Audible FF plays at the game's achieved speed. Audio combines it with the pause speed, so a pause (0) still wins
    // over an FF speed computed before it.
    if (audio) audio->setFastForwardSpeed(fastForwardPlaybackSpeed.load());
}

void LibretroDroid::resetGlobalVariables() {
    core = nullptr;
    audio = nullptr;
    video = nullptr;
    fpsSync = nullptr;
    contentFps.store(0.0, std::memory_order_relaxed);
    // Not dropped here (UI thread): the GL thread may be reading it. Its next access starts from a fresh state.
    inputResetPending = true;
    rumble = nullptr;
}

int LibretroDroid::availableDisks() {
    auto* disk = Environment::getInstance().getRetroDiskControlCallback();
    return disk != nullptr ? disk->get_num_images() : 0;
}

int LibretroDroid::currentDisk() {
    auto* disk = Environment::getInstance().getRetroDiskControlCallback();
    return disk != nullptr ? disk->get_image_index() : 0;
}

void LibretroDroid::changeDisk(unsigned int index) {
    // The rewind history is cleared with the swap; the lock keeps that off a running step's capture.
    std::lock_guard<std::mutex> lock(coreLock);

    auto* disk = Environment::getInstance().getRetroDiskControlCallback();
    if (disk == nullptr) {
        LOGE("Cannot swap disk. This platform does not support it.");
        return;
    }

    if (index >= disk->get_num_images()) {
        LOGE("Requested image index is not valid.");
        return;
    }

    if (disk->get_image_index() != index) {
        disk->set_eject_state(true);
        disk->set_image_index((unsigned) index);
        disk->set_eject_state(false);
        // Rewinding past the swap would restore states that expect the other disc.
        rewind.clear();
    }
}

void LibretroDroid::updateVariable(const Variable& variable) {
    Environment::getInstance().updateVariable(variable.key, variable.value);
}

std::vector<Variable> LibretroDroid::getVariables() {
    return Environment::getInstance().getVariables();
}

void LibretroDroid::setControllerType(unsigned int port, unsigned int type) {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core == nullptr) return;   // called on the UI thread: may race a destroy
    core->retro_set_controller_port_device(port, type);
}

void LibretroDroid::setStickyPointer(unsigned int port, bool sticky) {
    std::lock_guard<std::mutex> guard(inputLock);
    if (port < 4) stickyPointers[port] = sticky;
    currentInput()->setStickyPointer(port, sticky);
}

void LibretroDroid::setPointerVelocity(unsigned int port, float vx, float vy) {
    std::lock_guard<std::mutex> guard(inputLock);
    currentInput()->setPointerVelocity(port, vx, vy);
}

bool LibretroDroid::unserializeState(int8_t *data, size_t size) {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core == nullptr || !gameLoaded) return false;
    // The others' games would see this one jump in time and drop it.
    if (dslink::inRoom()) {
        Environment::getInstance().pushCoreMessage("Leave local multiplayer to load a state", 0, false);
        return false;
    }
    // A core may run emulation (and GL) inside it (Azahar drains its async work with RunLoop): the paused view's context.
    TeardownContext context;
    if (!core->retro_unserialize(data, size)) return false;
    // The history led to the state just replaced: rewinding must not step back into it.
    rewind.clear();
    return true;
}

bool LibretroDroid::setNetplayPairMode(bool on) {
    std::lock_guard<std::mutex> lock(coreLock);
    return netplay::setPairMode(core.get(), on);
}

jboolean LibretroDroid::unserializeMemory(unsigned id, int8_t* data, size_t size) {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core == nullptr || !gameLoaded) return false;

    size_t memorySize = core->retro_get_memory_size(id);
    void *memory = core->retro_get_memory_data(id);

    if (memory == nullptr || memorySize == 0) {
        // Most cores have no clock, so a missing RTC is normal.
        if (memory == nullptr && id != RETRO_MEMORY_RTC) {
            LOGE("Cannot load memory %u: nullptr in retro_get_memory_data", id);
        }
        return false;
    }

    // As minarch's SRAM_read: at most the core's size is read; the rest of a longer file (a VBA/mGBA clock footer after a
    // Game Boy save) is ignored, and the next write is the core's size.
    if (size > memorySize) {
        LOGI("Memory %u: file is %zu bytes, the core's is %zu; loading the first %zu", id, size, memorySize, memorySize);
        size = memorySize;
    }

    memcpy(memory, data, size);

    return true;
}

bool LibretroDroid::serializeMemory(unsigned id, const MemoryReader& read) {
    std::lock_guard<std::mutex> lock(coreLock);

    // Nothing when there is no game (a quit racing the native destroy, a stale view racing the next game's load) or no
    // such memory.
    if (core == nullptr || !gameLoaded) return false;

    void* memory = core->retro_get_memory_data(id);
    size_t size = memory != nullptr ? core->retro_get_memory_size(id) : 0;
    if (size == 0) return false;

    read(static_cast<const int8_t*>(memory), size);
    return true;
}

jboolean LibretroDroid::unserializeSRAM(int8_t* data, size_t size) { return unserializeMemory(RETRO_MEMORY_SAVE_RAM, data, size); }
bool LibretroDroid::serializeSRAM(const MemoryReader& read) { return serializeMemory(RETRO_MEMORY_SAVE_RAM, read); }

// The clock (gambatte, mGBA, ...): minarch keeps it in Saves/<TAG>/<rom.ext>.rtc (ma_saves.c RTC_read/RTC_write).
jboolean LibretroDroid::unserializeRTC(int8_t* data, size_t size) { return unserializeMemory(RETRO_MEMORY_RTC, data, size); }
bool LibretroDroid::serializeRTC(const MemoryReader& read) { return serializeMemory(RETRO_MEMORY_RTC, read); }

void LibretroDroid::onSurfaceChanged(unsigned int width, unsigned int height) {
    LOGD("Performing libretrodroid onSurfaceChanged");
    if (video) video->updateScreenSize(width, height);   // no Video when the game failed to load
}

void LibretroDroid::onSurfaceCreated() {
    LOGD("Performing libretrodroid onSurfaceCreated");

    struct retro_system_av_info system_av_info {};
    core->retro_get_system_av_info(&system_av_info);

    const bool vulkan = Environment::getInstance().isUseVulkan();

    // A context created after the first one: the old one is gone with every GL name in it. Tell a GL core first, as
    // RetroArch does on a context loss, so its context_reset rebuilds instead of reusing dead names. Nothing exists in
    // the new context yet, so whatever it deletes there is a no-op. The old Video skips its GL deletes (not its context).
    // A Vulkan core's device does not die with the EGL context: only the Video (and its AHB imports) is rebuilt.
    if (!vulkan) {
        if (hwContextLive && Environment::getInstance().getHwContextDestroy() != nullptr) {
            Environment::getInstance().getHwContextDestroy()();
        }
        hwContextLive = false;
    }
    video = nullptr;
    TeardownContext::remember();

    // The old context's fences died with it (the Vulkan device lives on): never wait on them in the new one.
    if (vulkan) VulkanBridge::get().onGlContextLost();
    if (vulkan) VulkanBridge::get().setMaxFrame(system_av_info.geometry.max_width, system_av_info.geometry.max_height);
    if (vulkan && !VulkanBridge::get().isReady()) {
        // Before context_reset, where the core asks for the interface. Dolphin sizes its swapchain to its base geometry.
        if (!VulkanBridge::get().initialize(system_av_info.geometry.base_width, system_av_info.geometry.base_height)) {
            throw LibretroDroidError("Vulkan bridge initialization failed", ERROR_GL_NOT_COMPATIBLE);
        }
    }

    Video::RenderingOptions renderingOptions {
        Environment::getInstance().isUseHwAcceleration(),
        system_av_info.geometry.base_width,
        system_av_info.geometry.base_height,
        Environment::getInstance().isUseDepth(),
        Environment::getInstance().isUseStencil(),
        Environment::getInstance().getPixelFormat(),
        vulkan
    };

    geometryRotation = Environment::getInstance().getScreenRotation();
    auto newVideo = new Video(
        renderingOptions,
        fragmentShaderConfig,
        Environment::getInstance().isBottomLeftOrigin(),
        Environment::getInstance().getScreenRotation(),
        viewportRect
    );

    video = std::unique_ptr<Video>(newVideo);
    video->updateContentSize(system_av_info.geometry.base_width, system_av_info.geometry.base_height);
    video->updateScaleMode(scaleMode);
    video->updateScreenOffset(screenOffsetX, screenOffsetY);
    video->setPictureHeld(pictureHeld);
    video->updateScreenRegions(screenRegions);
    video->setComposition(compositionWidth, compositionHeight, compositionParts);
    video->setShaderSourceScale(shaderSourceScale, shaderSourceFrameHeight);
    video->updateSecondaryRegions(secondaryRegions);
    video->setPresetChain(presetChain);
    geometryWidth = (float) system_av_info.geometry.base_width;
    geometryHeight = (float) system_av_info.geometry.base_height;
    // A re-created Video (new context after load) gets the running game's aspect ratio; resume() does it the first time.
    if (gameLoaded) {
        refreshAspectRatio();
        geometryChanged = true;
    }

    if (Environment::getInstance().getHwContextReset() != nullptr && !(vulkan && hwContextLive)) {
        Environment::getInstance().getHwContextReset()();
        hwContextLive = true;
    }
}

Input* LibretroDroid::currentInput() {
    if (inputResetPending.exchange(false) || !input) {
        auto fresh = std::make_unique<Input>();
        for (unsigned port = 0; port < 4; port++) {
            // Velocity is deliberately not carried: after a pause the pointer must not drift; the host re-sends it.
            PointerState old = input ? input->pointerOf(port) : PointerState();
            old.sticky = old.sticky || stickyPointers[port];
            fresh->restorePointer(port, carryOver(old));
        }
        fresh->setTurboCadence(turboPeriod, turboPressedFrames);
        input = std::move(fresh);
    }
    return input.get();
}

Input LibretroDroid::inputSnapshot() {
    std::lock_guard<std::mutex> guard(inputLock);
    return *currentInput();
}

void LibretroDroid::onMotionEvent(
    unsigned int port,
    unsigned int source,
    float xAxis,
    float yAxis
) {
    LOGD("Received motion event: %d %.2f, %.2f", source, xAxis, yAxis);
    std::lock_guard<std::mutex> guard(inputLock);
    currentInput()->onMotionEvent(port, source, xAxis, yAxis);
}

void LibretroDroid::onTouchEvent(float xAxis, float yAxis) {
    LOGD("Received touch event: %.2f, %.2f", xAxis, yAxis);
    if (video) {
        auto [rx, ry] = video->getLayout().getRelativePosition(xAxis, yAxis);
        auto [x, y] = video->mapCompositionPoint(rx, ry);
        std::lock_guard<std::mutex> guard(inputLock);
        currentInput()->onMotionEvent(0, Input::MOTION_SOURCE_POINTER, x, y);
    }
}

void LibretroDroid::onTriggerEvent(unsigned int port, float l2, float r2) {
    std::lock_guard<std::mutex> guard(inputLock);
    currentInput()->onTriggerEvent(port, l2, r2);
}

void LibretroDroid::setTurboCadence(unsigned period, unsigned pressedFrames) {
    std::lock_guard<std::mutex> guard(inputLock);
    turboPeriod = period;
    turboPressedFrames = pressedFrames;
    currentInput()->setTurboCadence(period, pressedFrames);
}

void LibretroDroid::onKeyEvent(unsigned int port, int action, int keyCode, bool turbo) {
    LOGD("Received key event with action (%d), keycode (%d) and turbo (%d)", action, keyCode, turbo);
    std::lock_guard<std::mutex> guard(inputLock);
    currentInput()->onKeyEvent(port, action, keyCode, turbo);
}

void LibretroDroid::create(
    const std::string& soFilePath,
    const std::string& systemDir,
    const std::string& savesDir,
    std::vector<Variable> variables,
    const ShaderManager::Config& shaderConfig,
    float refreshRate,
    bool enableVirtualFileSystem,
    bool enableMicrophone,
    const std::string& language
) {
    LOGD("Performing libretrodroid create");

    CoreLog::clear();

    // Held until the new core is initialised: a previous view that was only stopped (never destroyed) may still save
    // SRAM, RTC or a state through coreLock, and must never see the old core mid-teardown or the new one before
    // retro_init. Released before the game loads, so those paths also check gameLoaded: a new core with no game yet is
    // never read. Nothing below takes coreLock again; videoViewsLock nests inside it, as in step().
    std::unique_lock<std::mutex> lock(coreLock);

    // Achievements is a process-wide singleton that outlives a session: a previous view that was only stopped
    // (never destroyed) leaves its client, loaded game and region table here, all pointing into the core about to
    // be released. Drop them first so no later step() reads through the old core's memory. The host enables
    // achievements before the view exists, so an enabled client is replaced by a fresh one, not dropped.
    Achievements::getInstance().resetSession(true);

    // Before resetGlobalVariables(), which would otherwise dlclose a leftover core without retro_deinit().
    releaseCore();

    resetGlobalVariables();

    Environment::getInstance().initialize(systemDir, savesDir, &callback_get_current_framebuffer);
    Environment::getInstance().setVideoViewsEnabled(videoViewsEnabled);
    {
        std::lock_guard<std::mutex> guard(videoViewsLock);
        videoViews.clear();
    }
    // A failed load never reaches destroy(); releaseCore() above deinitialised its core, drop its VFS files too.
    VFS::getInstance().deinitialize();
    // Again after releaseCore(): the old core may have set a memory map from retro_unload_game/retro_deinit, and a new
    // core that never sets one would otherwise build its region table from those stale descriptors.
    Achievements::getInstance().setMemoryMap(nullptr);
    Environment::getInstance().setLanguage(language);
    Environment::getInstance().setEnableVirtualFileSystem(enableVirtualFileSystem);
    Environment::getInstance().setEnableMicrophone(enableMicrophone);
    // A previous session that never reached destroy() (released above, bridge included) leaves no live context behind:
    // a new Vulkan core must get its context_reset, a GL core no stray context_destroy.
    hwContextLive = false;
    // One-shot: the host sets it before every view, so a later session never inherits it. Offered only where the bridge
    // can run, so a core that picks Vulkan always gets it; otherwise the core stays on GLES.
    const bool offerVulkan = preferVulkan && VulkanBridge::isSupported();
    preferVulkan = false;
    VulkanBridge::get().setSwapchainFrames(vulkanSwapchainFrames);
    vulkanSwapchainFrames = false;
    VulkanBridge::get().setDriver(vulkanDriverDir, vulkanDriverLibrary, vulkanDriverHookLibDir, vulkanDriverTmpDir,
                                  vulkanDriverReader ? HandoffMode::Reader : HandoffMode::Import);
    vulkanDriverReader = false;
    vulkanDriverDir.clear();
    vulkanDriverLibrary.clear();
    vulkanDriverHookLibDir.clear();
    vulkanDriverTmpDir.clear();
    Environment::getInstance().setPreferVulkan(offerVulkan);

    screenRefreshRate = refreshRate;
    audioEnabled = true;
    frameSpeed = 1;
    // A new view starts without FF; GLRetroView re-applies its own value right after create().
    fastForwardSpeed = 0;
    fastForwardAudible = false;
    fastForwardPacer.stop();
    appliedFastForwardSpeed = 0;
    appliedFastForwardAudible = false;
    fastForwardDropAudio = false;
    fastForwardPlaybackSpeed = 0.0;
    // Rewind likewise: off until GLRetroView re-applies it.
    rewindWanted = false;
    rewindingWanted = false;
    rewindAudible = false;
    rewindState = REWIND_STATUS_OFF;
    appliedRewinding = false;
    appliedRewindMuted = false;
    rewindEmptyLatched = false;
    rewindDropAudio = false;
    // scaleMode, screenOffset and viewportRect are not reset here: setters may arrive (on the GL thread) before
    // create(), and GLRetroView re-applies its own values right after create().
    geometryWidth = 0.0F;
    geometryHeight = 0.0F;
    geometryAspect = 0.0F;
    geometryRotation = 0.0F;
    geometryChanged = false;
    hardwareFrame.store(false);

    gbalink::forgetCore();   // the new core registers its netpacket interface itself (retro_init or load)
    psplink::forgetCore();
    dslink::forgetCore();
    core = std::make_unique<Core>(soFilePath);
    {
        struct retro_system_info info {};
        core->retro_get_system_info(&info);
        Environment::setCoreWarningsLogged(info.library_name == nullptr || strcmp(info.library_name, "melonDS DS") != 0);
        std::lock_guard<std::mutex> lock(coreIdentityLock);
        coreName = info.library_name ? info.library_name : "";
        coreVersion = info.library_version ? info.library_version : "";
    }

    core->retro_set_video_refresh(&callback_hw_video_refresh);
    core->retro_set_environment(&Environment::callback_environment);
    core->retro_set_audio_sample(&callback_audio_sample);
    core->retro_set_audio_sample_batch(&callback_set_audio_sample_batch);
    core->retro_set_input_poll(&callback_retro_set_input_poll);
    core->retro_set_input_state(&callback_set_input_state);

    std::for_each(variables.begin(), variables.end(), [&](const Variable& v) {
        updateVariable(v);
    });

    core->retro_init();
    coreInitialized = true;
    lock.unlock();

    fragmentShaderConfig = shaderConfig;

    rumble = std::make_unique<Rumble>();
}

bool LibretroDroid::coreNeedsFullPath() {
    struct retro_system_info system_info {};
    core->retro_get_system_info(&system_info);
    return system_info.need_fullpath;
}

void LibretroDroid::loadGame(const retro_game_info* gameInfo) {
    threadsBeforeLoad = ThreadList::list();   // ADPF: the core's threads are the ones after this
    if (!core->retro_load_game(gameInfo)) {
        LOGE("Cannot load game. Leaving.");
        throw std::runtime_error("Cannot load game");
    }

    afterGameLoad();
    // After the load: melonDS DS registers its netpacket interface during it.
    dsLinkVariablesSeen = Environment::getInstance().getVariablesGeneration();
    dslink::configure(getVariables());
    psplink::configure(getVariables());
}

void LibretroDroid::loadGameFromPath(const std::string& gamePath) {
    LOGD("Performing libretrodroid loadGameFromPath");

    this->gamePath = gamePath;
    struct retro_game_info game_info {};
    game_info.path = this->gamePath.c_str();
    game_info.meta = nullptr;

    if (coreNeedsFullPath()) {
        game_info.data = nullptr;
        game_info.size = 0;
    } else {
        struct Utils::ReadResult file = Utils::readFileAsBytes(gamePath);
        gameFileData.reset(file.data);
        game_info.data = file.data;
        game_info.size = file.size;
    }

    loadGame(&game_info);
}

void LibretroDroid::loadGameFromBytes(std::unique_ptr<int8_t[]> data, size_t size) {
    LOGD("Performing libretrodroid loadGameFromBytes");
    gameBytes = std::move(data);


    struct retro_game_info game_info {};
    game_info.path = nullptr;
    game_info.meta = nullptr;

    if (coreNeedsFullPath()) {
        game_info.data = nullptr;
        game_info.size = 0;
    } else {
        game_info.data = gameBytes.get();
        game_info.size = size;
    }

    loadGame(&game_info);
}

void LibretroDroid::loadGameFromVirtualFiles(std::vector<VFSFile> virtualFiles) {
    LOGD("Performing libretrodroid loadGameFromVirtualFiles");

    if (virtualFiles.empty()) {
        LOGE("Calling loadGameFromVirtualFiles without any file.");
        throw std::runtime_error("Calling loadGameFromVirtualFiles without any file.");
    }

    std::string firstFilePath = virtualFiles[0].getFileName();
    int firstFileFD = virtualFiles[0].getFD();

    bool loadUsingVFS = coreNeedsFullPath() || virtualFiles.size() > 1;

    gamePath = firstFilePath;
    struct retro_game_info game_info {};
    game_info.path = gamePath.c_str();
    game_info.meta = nullptr;

    if (loadUsingVFS) {
        VFS::getInstance().add(std::move(virtualFiles));
    }

    if (loadUsingVFS) {
        game_info.data = nullptr;
        game_info.size = 0;
    } else {
        // readFileAsBytes owns the fd from here and closes it even when it throws: released first, so the VFSFile
        // destructor never closes it a second time.
        virtualFiles[0].releaseFD();
        struct Utils::ReadResult file = Utils::readFileAsBytes(firstFileFD);
        gameFileData.reset(file.data);
        game_info.data = file.data;
        game_info.size = file.size;
    }

    loadGame(&game_info);
}

// A core that starts without content (melonDS DS boots the DS menu) is handed no game info at all.
void LibretroDroid::loadNoContent() {
    LOGD("Performing libretrodroid loadNoContent");
    loadGame(nullptr);
}

void LibretroDroid::addVirtualFiles(std::vector<VFSFile> virtualFiles) {
    VFS::getInstance().add(std::move(virtualFiles));
}

void LibretroDroid::releaseCore() {
    // Before the core's teardown, so the PSP finder's thread is joined while the core's code is still loaded.
    psplink::forgetCore();
    if (core != nullptr) {
        if (gameLoaded) core->retro_unload_game();
        if (coreInitialized) core->retro_deinit();
    }
    // After retro_deinit, before the library closes: the bridge calls the core's destroy_device, and its negotiation
    // struct lives in the core's .so.
    VulkanBridge::get().destroy();

    core = nullptr;
    coreInitialized = false;
    gameLoaded = false;
    // Its rewind history and buffers too (the worker joined, the memory freed).
    rewind.configure(false, 0);
    rewindSize = 0;
    rewindGivenUp = false;
    rewindProbe.reset();
    rewindPlayed = 0;
    rewindBuilt = false;
    // The patches and the RAM they point into belong to that core.
    memoryCheats.clear();
    memoryCheatList.clear();
    cheatMemReady = false;
    cheatMemLogged = false;
    // After retro_unload_game: the core may point into these until then (also a load that failed).
    gamePath.clear();
    gameFileData.reset();
    gameBytes.reset();
}

void LibretroDroid::destroy() {
    netplay::shutdown();   // before the lock: it joins the engine thread; a no-op without a session
    gbalink::shutdown();   // the GBA link too: DISCONNECT, join its thread; a no-op without a session
    dslink::leaveNow();    // the DS room hears this phone leave now; the link itself ends with the core below
    std::lock_guard<std::mutex> lock(coreLock);

    LOGD("Performing libretrodroid destroy");

    // GLSurfaceView paused first and left no context current: make the session's current again for the core's
    // teardown and our deletes. Without one (GL thread gone) the core tears down without a context.
    TeardownContext context;
    if (!context.isCurrent()) LOGW("Destroying the session without its GL context");

    if (hwContextLive && Environment::getInstance().getHwContextDestroy() != nullptr) {
        Environment::getInstance().getHwContextDestroy()();
    }
    hwContextLive = false;

    Achievements::getInstance().resetSession(false);   // under coreLock: no later step() can touch a client of a destroyed view

    gbalink::stopCore();   // the core hears the link end (disconnected, stop) before retro_unload_game
    dslink::stopCore();
    releaseCore();
    SharedContexts::destroyAll();   // worker contexts the core left, while the session's is still current
    gbalink::forgetCore();   // no netpacket callback may point into an unloaded core
    psplink::forgetCore();
    dslink::forgetCore();

    video = nullptr;
    rumble = nullptr;
    fpsSync = nullptr;
    contentFps.store(0.0, std::memory_order_relaxed);
    audio = nullptr;
    {
        std::lock_guard<std::mutex> guard(inputLock);
        input = nullptr;
    }
    perfHint.close();   // ADPF
    perfHintSteps = 0;

    Environment::getInstance().deinitialize();
    // Reset on unload only (initialize() runs deinitialize() too): the next core never sees a previous game's motion; the host sets it before each launch.
    SensorState::get().reset();
    {
        // Likewise: the next game's view sets its own (Wii only) before its first frame.
        std::lock_guard<std::mutex> guard(inputLock);
        stickyPointers.fill(false);
    }
    VFS::getInstance().deinitialize();
    TeardownContext::forget();
}

// ADPF: two seconds in (the core has started its threads by then) open a session for the GL
// thread and the emulation threads started since the load (not audio, Java or binder ones), with one content frame
// as the budget; then report each running step's work
// (its run and draw, not the pacing sleep). A step that ran two frames reports both against one frame's budget, which is
// the point: it was late.
void LibretroDroid::updatePerfHint(std::chrono::steady_clock::time_point stepStart, unsigned runs) {
    if (!fpsSync || runs == 0) return;
    const auto budget = static_cast<int64_t>(1e9 / fpsSync->getContentRefreshRate());
    if (!perfHint.isOpen()) {
        // Tried at 2, 4 and 8 seconds: a listed thread that exits before the session is made fails the whole request.
        ++perfHintSteps;
        if (perfHintSteps != 120 && perfHintSteps != 240 && perfHintSteps != 480) return;
        auto threads = ThreadList::emulation(ThreadList::added(threadsBeforeLoad, ThreadList::list()));
        threads.push_back(gettid());
        perfHint.open(threads, budget);
        return;
    }
    perfHint.updateTarget(budget);
    perfHint.report(std::chrono::duration_cast<std::chrono::nanoseconds>(std::chrono::steady_clock::now() - stepStart).count());
}

void LibretroDroid::resume() {
    LOGD("Performing libretrodroid resume");
    hitchResetPending = true;

    inputResetPending = true;

    if (fpsSync) fpsSync->reset();
    if (audio) audio->start();
    // The Video is the GL thread's: the ratio is applied there at the next step.
    float aspect = getAspectRatio();
    if (aspect != geometryAspect) geometryChanged = true;
    geometryAspect = aspect;
    aspectRatioPending = true;
}

void LibretroDroid::pause() {
    LOGD("Performing libretrodroid pause");
    if (audio) audio->stop();

    // Keys held when the game paused are released when it resumes. The GL thread drops the state itself: queued
    // key events may be using it right now.
    inputResetPending = true;
}

void LibretroDroid::step() {
    std::unique_lock<std::mutex> lock(coreLock);
    // Timed once the core lock is held, so an off-thread save's hold on it never counts as the core's work.
    const auto stepStart = std::chrono::steady_clock::now();
    // Diag: a step that stayed on screen too long, split into its parts (Debug log only).
    if (hitchResetPending.exchange(false)) hitchProbe.reset();
    if (fpsSync) {
        const double frameMs = 1000.0 / fpsSync->getContentRefreshRate();
        if (auto hitch = hitchProbe.begin(stepStart, frameMs)) {
            LOGW("NXHITCH period=%.1f run=%.1f render=%.1f wait=%.1f outside=%.1f frames=%u screen=%.2f content=%.3f",
                 hitch->periodMs, hitch->runMs, hitch->renderMs, hitch->waitMs, hitch->outsideMs, hitch->frames,
                 screenRefreshRate, fpsSync->getContentRefreshRate());
        }
        if (hitchProbe.steps() % 600 == 0) {
            const auto run = hitchProbe.takeRunStats();
            LOGW("NXHITCH summary steps=%lu hitches=%lu run_avg=%.2f run_worst=%.1f", hitchProbe.steps(),
                 hitchProbe.hitches(), run.averageMs, run.worstMs);
            if (audio) {
                const auto f = audio->takeFifoStats();
                LOGW("NXAUDIO underrun=%ld overrun=%ld min_fill=%ld capacity=%ld xruns_total=%ld slowdown=%.3f", f.underrun, f.overrun, f.minFill, f.capacity, f.xruns, slowdownMeter.speed());
            }
        }
    }

    LOGD("Stepping into retro_run()");

    if (video && aspectRatioPending.exchange(false)) video->updateAspectRatio(geometryAspect);

    // Read once: the UI thread can change it mid-step, and the run loop and the paused redraw must agree.
    unsigned int speed = frameSpeed;
    // Here, not in setFrameSpeed: the GL thread creates audio (loadGame) and frees it (destroy()), and a speed can be
    // set at any point of the view's life, so it is applied on that thread. pause() and resume() reach audio from the
    // lifecycle thread: ON_PAUSE and ON_RESUME come before ON_DESTROY, which waits for the GL thread's destroy, so it is
    // never freed under them. A paused step runs too.
    if (audio) audio->setPlaybackSpeed(speed);
    const bool lk = gbalink::active();               // GBA link: speed 1, held while either side pauses
    const bool dsRoom = dslink::inRoom();            // DS room: no rewind, it would replace state the others rely on
    const bool npSession = netplay::active();
    const bool np = !lk && npSession;                // netplay: one lockstep frame per step
    stepNetplayActive = npSession ? 1 : 0;
    struct StepNetplayReset {
        std::atomic<int>& flag;
        ~StepNetplayReset() { flag = -1; }   // a step left by a core's exception too
    } stepNetplayReset { stepNetplayActive };
    const bool paused = speed == 0 && !np && !lk;
    if (np || lk) speed = 1;

    // Neither rewind nor fast forward runs in netplay or a link session: the peers would desync. Rewinding wins over
    // FF, which stops (its clock resynced) and picks up again when the rewind ends. Paused while rewinding (speed 0)
    // takes the paused path below.
    applyRewindConfig();
    const bool rewindHeld = !np && !lk && !dsRoom && rewindingWanted.load() && rewind.enabled();
    const bool rewinding = rewindHeld && speed > 0;
    if (!rewindHeld) rewindEmptyLatched = false;
    applyRewinding(rewinding);
    applyFastForward((np || lk || rewindHeld) ? 0 : fastForwardSpeed.load(), fastForwardAudible.load());
    if (audio) audio->setResamplingQuality(resamplingQuality.load());
    // Paused during FF (speed 0) takes the normal paused path below; FF picks up again on resume, its clock resynced.
    const bool fastForward = fastForwardPacer.active() && speed > 0;

    unsigned frames = 1;
    if (fpsSync && !fastForward) {
        unsigned requestedFrames = fpsSync->advanceFrames();

        // If the application runs too slow it's better to just skip those frames. A rewind never catches up: one
        // step back per frame at most.
        frames = (np || lk || rewinding) ? 1 : std::min(requestedFrames, 2u);
    }
    if (np) {
        Input local = inputSnapshot();
        if (!netplay::preFrame(*core, local)) speed = 0;   // waiting: redraw the last frame
    }
    if (lk && !gbalink::preFrame()) speed = 0;                         // a pause: redraw the last frame
    // The sheet's Leave arrives as a variable: picked up here, on the core's thread, between frames.
    const unsigned variablesGeneration = Environment::getInstance().getVariablesGeneration();
    if (variablesGeneration != dsLinkVariablesSeen) {
        dsLinkVariablesSeen = variablesGeneration;
        dslink::configure(getVariables());
        psplink::configure(getVariables());
    }
    dslink::preFrame();

    // A stick-driven pointer moves once per emulated frame, so its speed is per second of game time.
    const float frameSeconds = fpsSync ? 1.0f / static_cast<float>(fpsSync->getContentRefreshRate()) : 1.0f / 60.0f;
    // FF runs the frames its pacer has due, never fpsSync's catch-up × a speed, which would make the speed follow the display.
    unsigned runs = frames * speed;
    const unsigned videoCallbacksBefore = videoCallbacks;
    presentInCallback = true;   // a step left by a core's exception may have left these set
    presentOwed = false;
    secondaryOwed = false;
    if (rewinding) {
        runs = stepRewinding(frameSeconds);
        hitchProbe.ranCore(HitchProbe::Clock::now(), runs);
    } else {
        if (fastForward) {
            runs = fastForwardPacer.framesFor(std::chrono::steady_clock::now());
            if (appliedFastForwardAudible) {
                // The core's audio comes at the speed it actually ran; vsync mode had stretched the rate to the screen.
                const double stretch = fpsSync ? fpsSync->getTimeStretchFactor() : 1.0;
                fastForwardPlaybackSpeed = fastForwardPacer.effectiveSpeed() / stretch;
                updateFastForwardAudioSpeed();
            }
        }
        for (size_t i = 0; i < runs; i++) {
            // Only the last frame of the step reaches the screen: the draws of the ones before it (the composition,
            // every shader pass, the second surface) would be drawn over unseen.
            presentInCallback = i + 1 == runs;
            runFrame(np, lk, frameSeconds);
            if (!np && !lk && !dsRoom) rewind.capture(rewindSerialize);
        }
        presentInCallback = true;
        rewindPlayed += runs;   // the probe's clock (RewindProbe): a paused step plays none
        hitchProbe.ranCore(HitchProbe::Clock::now(), runs);
        // Fill Audio Gaps: a game that falls behind (Frame Skip Off lets it slow down) makes its sound slower than real
        // time; the audio plays at the speed it reaches, as a slower tempo at the same pitch (time stretch), instead of
        // running dry. Auto does it with Frame Skip Off; never in netplay or a link, and FF plays at its own speed.
        if (audio) {
            const int gaps = fillAudioGaps.load();
            const bool fill = !np && !lk && (gaps == FILL_GAPS_ON || (gaps == FILL_GAPS_AUTO && !FPSSync::frameSkip));
            audio->setTimeStretch(fill);
            const bool measure = fill && fpsSync && !fastForward && speed > 0;
            if (measure) {
                audio->setSlowdownSpeed(slowdownMeter.add(SlowdownMeter::Clock::now(), runs, fpsSync->getContentRefreshRate()));
            } else {
                slowdownMeter.reset();
                audio->setSlowdownSpeed(1.0);
            }
        }
        if (speed > 0) rewindState = (np || lk || dsRoom) ? REWIND_STATUS_OFF : rewind.enabled() ? REWIND_STATUS_READY : offStatus();
    }
    auto& achievements = Achievements::getInstance();
    if (speed == 0 && achievements.isEnabled()) achievements.onFrame(true);   // menu open: keep the session alive
    if (np && speed) netplay::postFrame();

    if (video) {
        if (runs == 0) {
            // Paused, or an FF step with no frame due: the core doesn't run, so redraw its last frame with the current
            // shader and layout. GL cores otherwise draw only inside their video callback, leaving the picture stale.
            // An FF step that ran frames shows its last one like any step.
            video->renderFrame();
            // A hw core's second surface is drawn from inside its frame (frameDrawnHook); the paused redraw is that
            // frame here, so a shader picked from the menu shows on the second display at once.
            if (video->rendersInVideoCallback() && frameDrawnHook) frameDrawnHook();
        } else if (!video->rendersInVideoCallback()) {
            video->renderFrame();
        } else if (videoCallbacks == videoCallbacksBefore || presentOwed) {
            // The core ran without a video callback at all, not even a duplicate (Dolphin on Vulkan between a 30 fps
            // game's frames), or its last run made none after an earlier one left its draw: draw its last frame, or
            // the swap shows a buffer that doesn't hold it (flicker).
            video->renderFrame();
            if (Environment::getInstance().isUseVulkan()) VulkanBridge::get().afterGlDraw();
            if (secondaryOwed && frameDrawnHook) frameDrawnHook();
            presentOwed = false;
            secondaryOwed = false;
        }
    }

    hitchProbe.rendered(HitchProbe::Clock::now());
    if (!fastForward) updatePerfHint(stepStart, runs);   // FF runs many frames against one frame's budget
    if (runs == 0) hitchProbe.reset();   // paused or an FF step with nothing due: its gap is no hitch

    // The frame sleep runs without the core lock, so achievements and the off-thread save calls aren't held up by it.
    lock.unlock();
    frameDeadlineNanos = 0;   // set below for a sleep-timer frame only
    bool stamped = false;
    if (fastForward) {
        auto ahead = fastForwardPacer.sleepFor(std::chrono::steady_clock::now());
        if (ahead > Duration::zero()) std::this_thread::sleep_for(ahead);
    } else if (fpsSync) {
        fpsSync->wait();
        // The sleep timer's frame goes on screen at a steady time (its deadline + the display's
        // presentation deadline and a margin: no later than a frame queued then could show), not at the first refresh
        // after this step happened to end (8/25 ms frames of a 60 fps game on a 120 Hz screen).
        if (runs > 0) {
            if (auto at = fpsSync->presentAt(std::chrono::microseconds(presentationLeadMicros.load()))) stamped = PresentTime::set(*at);
        }
        // The second surface stamps its frame from the same deadline with its own display's lead (SecondaryOutput).
        frameDeadlineNanos = (runs > 0 && fpsSync->presentAt(std::chrono::microseconds(0)))
            ? std::chrono::duration_cast<std::chrono::nanoseconds>(fpsSync->deadline().time_since_epoch()).count() : 0;
    }
    // Paused, the picture doesn't change; redrawing it at the screen's rate only burns GPU and battery.
    if (paused) {
        std::this_thread::sleep_until(pausedRedrawAt + PAUSED_REDRAW_INTERVAL);
        pausedRedrawAt = std::chrono::steady_clock::now();
    }
    // The surface keeps its last stamp for every later frame: an unstamped frame after a stamped one goes back to auto.
    if (!stamped && presentStamped) PresentTime::clear();
    presentStamped = stamped;
    hitchProbe.waited(HitchProbe::Clock::now());
    if (fastForward) hitchProbe.reset();
    lock.lock();

    // A core that changed its frame rate mid-game (SET_SYSTEM_AV_INFO) is paced at the new rate from the next step.
    // Swapped after wait(): a fresh FPSSync has no start time until advanceFrames(), and sleep_until(min) never returns.
    // Audio keeps its stream: the sample rate is unchanged and its rate controller absorbs the vsync stretch change.
    double fps = 0.0;
    const float screenRate = pendingScreenRate.exchange(0.0f, std::memory_order_relaxed);
    if (fpsSync && screenRate > 0.0f && std::abs(screenRate - screenRefreshRate) > 0.5f) {
        screenRefreshRate = screenRate;
        fpsSync = std::make_unique<FPSSync>(fpsSync->getContentRefreshRate(), screenRefreshRate);
    }
    if (fpsSync && Environment::getInstance().consumeTimingUpdate(fps)) {
        if (std::abs(fps - fpsSync->getContentRefreshRate()) > 0.01) {
            LOGI("Core changed its frame rate from %f to %f", fpsSync->getContentRefreshRate(), fps);
            contentFps.store(fps, std::memory_order_relaxed);
            fpsSync = std::make_unique<FPSSync>(fps, screenRefreshRate);
            if (fastForwardPacer.active()) {
                fastForwardPacer.start(fps, appliedFastForwardSpeed, std::chrono::steady_clock::now());
            }
        }
    }

    if (rumble && rumbleEnabled) {
        rumble->fetchFromEnvironment();
    }

    // Some games override the core geometry at runtime. These fields get updated in retro_run().
    unsigned gameWidth = 0, gameHeight = 0;
    if (video && Environment::getInstance().consumeGameGeometryUpdate(gameWidth, gameHeight)) {
        video->updateRendererSize(gameWidth, gameHeight);
        geometryWidth = (float) gameWidth;
        geometryHeight = (float) gameHeight;
        geometryChanged = true;

        dirtyVideo = true;
    }

    std::vector<VideoView> views;
    if (Environment::getInstance().takeVideoViews(views)) {
        {
            std::lock_guard<std::mutex> guard(videoViewsLock);
            videoViews = std::move(views);
        }
        geometryChanged = true;
    }

    if (video && Environment::getInstance().isScreenRotationUpdated()) {
        Environment::getInstance().clearScreenRotationUpdated();

        geometryRotation = Environment::getInstance().getScreenRotation();
        geometryChanged = true;
        video->updateRotation(geometryRotation);
    }

}

float LibretroDroid::getAspectRatio() {
    float gameAspectRatio = Environment::getInstance().retrieveGameSpecificAspectRatio();
    return gameAspectRatio > 0 ? gameAspectRatio : defaultAspectRatio;
}

void LibretroDroid::refreshAspectRatio() {
    float aspectRatio = getAspectRatio();
    geometryAspect = aspectRatio;
    if (video) video->updateAspectRatio(aspectRatio);
}

void LibretroDroid::setRumbleEnabled(bool enabled) {
    rumbleEnabled = enabled;
}

bool LibretroDroid::isRumbleEnabled() const {
    return rumbleEnabled;
}

void LibretroDroid::setFrameSpeed(unsigned int speed) {
    frameSpeed = speed;
}

void LibretroDroid::runFrame(bool np, bool lk, float frameSeconds) {
    {
        std::lock_guard<std::mutex> guard(inputLock);
        currentInput()->advancePointers(frameSeconds);
    }
    if (!np && !lk && !memoryCheats.empty()) applyMemoryCheats();   // never in netplay or link: the peer's RAM would differ
    Environment::getInstance().deliverKeyboardKey();
    dslink::frameBegin();
    core->retro_run();
    {
        std::lock_guard<std::mutex> guard(inputLock);
        currentInput()->advanceTurbo();
    }
    dslink::frameEnd();
    gldebug::pollErrors();
    rethrowVideoCallbackError();
    auto& achievements = Achievements::getInstance();
    if (achievements.isEnabled()) achievements.onFrame(false);
}

void LibretroDroid::setRewindEnabled(bool enabled) {
    rewindWanted = enabled;
}

void LibretroDroid::setRewinding(bool rewinding) {
    rewindingWanted = rewinding;
}

void LibretroDroid::setRewindAudio(bool audible) {
    rewindAudible = audible;
}

void LibretroDroid::applyRewindConfig() {
    if (!rewindWanted.load() || core == nullptr || !gameLoaded) {
        rewind.configure(false, rewindSize);   // a no-op once off
        rewindBuilt = false;
        rewindPlayed = 0;   // the probe counts only frames played while probing
        return;
    }
    if (rewind.enabled() || rewindGivenUp) { rewindPlayed = 0; return; }
    if (rewindBuilt) {
        // Built, then a capture was refused (Rewind turned itself off): counted like a refused probe.
        rewindBuilt = false;
        rewindPlayed = 0;
        noteRewindRefusal();
        return;
    }
    // Built only once the core can serialize: booting cores (mupen64plus, pcsx) report 0 or refuse for a while.
    // Asked again every RewindProbe::INTERVAL played frames, not every frame, and less often after each refusal.
    if (!rewindProbe.advance(std::exchange(rewindPlayed, 0u))) return;
    const size_t size = core->retro_serialize_size();
    if (size == 0) {
        // One that stays at 0 has no states at all (melonDS DS in DSi mode): given up on, and the app hides Rewind.
        const double fps = fpsSync ? fpsSync->getContentRefreshRate() : 60.0;
        const auto limit = static_cast<unsigned>(REWIND_ZERO_SECONDS * std::max(fps, 1.0));
        if (rewindProbe.sizeZero(limit)) {
            LOGW("Rewind: no state after %u s of play; rewind off for this game", REWIND_ZERO_SECONDS);
            rewindGivenUp = true;
        }
        return;
    }
    rewindProbe.sizeKnown();
    if (rewindSize != 0 && size != rewindSize) {
        // Its last capture was refused because the state grew (or shrank): rebuilding per change would churn many MB.
        LOGW("Rewind: the state size changed from %zu to %zu bytes; rewind off for this game", rewindSize, size);
        rewindGivenUp = true;
        return;
    }
    // One serialize before building: a core that reports a size but refuses would otherwise build and free the whole
    // buffer (tens of MB, a thread) on every ask, a hitch on this thread each time.
    try {
        std::vector<uint8_t> probe(size);
        if (!core->retro_serialize(probe.data(), size)) {
            noteRewindRefusal();
            return;
        }
    } catch (const std::bad_alloc&) {
        LOGW("Rewind: no memory for a %zu-byte state; rewind off for this game", size);
        rewindGivenUp = true;
        return;
    }
    rewindSize = size;
    rewind.configure(true, size);
    rewindBuilt = rewind.enabled();
    // No room in RAM (or none for the buffers): asking again would only retry the same budget.
    if (!rewindBuilt) rewindGivenUp = true;
}

void LibretroDroid::noteRewindRefusal() {
    // 2, 4, 8 ... up to 32 probe intervals: a core still booting is soon caught, one that never serializes costs little.
    if (rewindProbe.refused()) {
        LOGW("Rewind: the core refused to serialize %u times; rewind off for this game", rewindProbe.refusalCount());
        rewindGivenUp = true;
    }
}

int LibretroDroid::offStatus() const {
    return rewindWanted.load() && rewindGivenUp ? REWIND_STATUS_UNAVAILABLE : REWIND_STATUS_OFF;
}

void LibretroDroid::applyRewinding(bool rewinding) {
    if (rewinding != appliedRewinding) {
        appliedRewinding = rewinding;
        rewindTick = 0;   // the first frame of a rewind steps back at once
    }
    const bool muted = rewinding && !rewindAudible.load();
    if (muted != appliedRewindMuted) {
        appliedRewindMuted = muted;
        rewindDropAudio = muted;
        if (audio) audio->setRewind(rewinding, !muted);
    }
}

unsigned LibretroDroid::stepRewinding(float frameSeconds) {
    // One snapshot per capture interval, as recorded: never faster than the game ran. In between, the last frame is
    // redrawn. The core isn't polled for input here, but our input state comes from key events queued between steps,
    // so a shortcut's release is seen whether or not the core runs.
    const unsigned interval = static_cast<unsigned>(std::max(rewind.interval(), 1));
    if (rewindTick++ % interval != 0) return 0;

    // EMPTY stays latched until the rewind ends: a held rewind on an empty buffer alternates EMPTY and REWOUND steps,
    // and the app (polling) must not miss it.
    switch (rewind.stepBack(rewindUnserialize)) {
        case Rewind::Step::REWOUND:
        case Rewind::Step::SKIPPED:
            rewindState = rewindEmptyLatched ? REWIND_STATUS_EMPTY : REWIND_STATUS_REWINDING;
            // A restored state draws nothing until the core runs: one frame shows it. Not captured, or the next step
            // would land on it again (after SKIPPED, on the refused state's successor: still not captured, so the
            // next step restores the state before the refused one).
            runFrame(false, false, frameSeconds);
            return 1;
        case Rewind::Step::EMPTY:
            rewindEmptyLatched = true;
            rewindState = REWIND_STATUS_EMPTY;
            // Nothing older: play this frame (captured, as in play) so a held rewind never freezes the game; the next
            // step goes back to it, alternating. A toggled rewind reads EMPTY and the app turns it off.
            runFrame(false, false, frameSeconds);
            rewind.capture(rewindSerialize);
            rewindTick = 0;
            return 1;
        case Rewind::Step::OFF:
            break;
    }
    rewindState = offStatus();
    runFrame(false, false, frameSeconds);
    return 1;
}

void LibretroDroid::setFastForward(unsigned maxSpeed, bool audible) {
    fastForwardSpeed = maxSpeed;
    fastForwardAudible = audible;
}

void LibretroDroid::applyFastForward(unsigned maxSpeed, bool audible) {
    if (maxSpeed == appliedFastForwardSpeed && audible == appliedFastForwardAudible) return;

    const bool on = maxSpeed > 0;
    if (on && maxSpeed != appliedFastForwardSpeed) {
        const double fps = fpsSync ? fpsSync->getContentRefreshRate() : 60.0;
        fastForwardPacer.start(fps, maxSpeed, std::chrono::steady_clock::now());
    } else if (!on && fastForwardPacer.active()) {
        fastForwardPacer.stop();
        // fpsSync's clock stood still through FF: restart it, or the first normal step sleeps off the gap.
        if (fpsSync) fpsSync->reset();
    }
    appliedFastForwardSpeed = maxSpeed;
    appliedFastForwardAudible = audible;

    fastForwardDropAudio = on && !audible;
    fastForwardPlaybackSpeed = on && audible ? fastForwardPacer.effectiveSpeed() : 0.0;
    Environment::getInstance().setFastForwarding(on);
    if (audio) audio->setFastForward(on, audible);
    updateFastForwardAudioSpeed();
}

void LibretroDroid::setAudioEnabled(bool enabled) {
    audioEnabled = enabled;
}

void LibretroDroid::setShaderConfig(ShaderManager::Config shaderConfig) {
    fragmentShaderConfig = std::move(shaderConfig);
    if (video) {
        video->updateShaderType(fragmentShaderConfig);
    }
}

void LibretroDroid::setPresetChain(std::optional<PresetChain> chain) {
    presetChain = std::move(chain);
    presetError.reset();
    if (!video) return;

    // Drop a stale error from an earlier build so it isn't reported against this chain.
    video->takePresetError();
    video->setPresetChain(presetChain);

    // GLSurfaceView runs queued events while paused with no context current; every GL call would no-op and the
    // build would fail with a bogus compile error. Leave it to the next renderFrame, whose error takePresetError reads.
    if (eglGetCurrentContext() == EGL_NO_CONTEXT) return;

    video->updatePresetRenderer();
    presetError = video->takePresetError();
    if (presetError) {
        // Video already fell back to the built-in shader; don't retry the broken chain on the next Video.
        presetChain.reset();
    }
}

void LibretroDroid::setPresetParameter(const std::string& id, float value) {
    if (presetChain) presetChain->params[id] = value;
    if (video) video->setPresetParameter(id, value);
}

std::optional<std::string> LibretroDroid::takePresetError() {
    auto error = presetError;
    presetError.reset();
    if (!error && video) error = video->takePresetError();
    return error;
}

void LibretroDroid::handleVideoRefresh(
    const void *data,
    unsigned int width,
    unsigned int height,
    size_t pitch
) {
    // Runs inside the core's retro_run: a C++ exception must not unwind through the core's C frames. Keep the
    // first one and rethrow it from step() once retro_run has returned.
    if (videoCallbackError) return;
    videoCallbacks++;
    try {
        // A duplicate frame (data == nullptr) says nothing about how the core renders.
        if (data != nullptr) hardwareFrame.store(data == RETRO_HW_FRAME_BUFFER_VALID);
        gldebug::onVideoRefresh(data, width, height, video ? (unsigned) video->getCurrentFramebuffer() : 0);

        const bool vulkan = Environment::getInstance().isUseVulkan();
        if (video && vulkan && data == RETRO_HW_FRAME_BUFFER_VALID) {
            // Copy the core's image into the next AHardwareBuffer; Video draws that as the frame.
            VulkanBridge::Frame frame;
            if (VulkanBridge::get().bridgeFrame(width, height, frame)) {
                video->setExternalFrame(frame.buffer, frame.id, frame.width, frame.height, frame.syncFd, frame.liveBuffers,
                                        frame.oldestLiveId);
                VulkanBridge::get().noteGlImport(!video->takeExternalImportFailure());
                width = frame.width;
                height = frame.height;
            } else {
                data = nullptr;   // nothing bridged: redraw the last frame
            }
            if (VulkanBridge::get().takeCustomSlotFailure()) {
                // A custom driver that cannot share its frames with the display: as a failed start (the host relaunches
                // on the system driver). Raised after retro_run returns, like any error here.
                throw LibretroDroidError("The custom Vulkan driver cannot share frames with the display", ERROR_GL_NOT_COMPATIBLE);
            }
        }

        if (video) {
            video->onNewFrame(data, width, height, pitch);

            if (video->rendersInVideoCallback()) {
                if (!presentInCallback && video->frameOutlivesRun()) {
                    presentOwed = true;
                    if (data != nullptr) secondaryOwed = true;
                } else {
                    video->renderFrame();
                    if (vulkan) VulkanBridge::get().afterGlDraw();
                    // The second surface gets the frame now, while it is whole (see setFrameDrawnHook). A duplicate
                    // leaves its last frame up, unless a frame before it in this step was never given to it.
                    if (frameDrawnHook && (data != nullptr || secondaryOwed)) frameDrawnHook();
                    presentOwed = false;
                    secondaryOwed = false;
                }
            }
        }
    } catch (...) {
        LOGE("Exception in the video callback; reported after retro_run returns");
        videoCallbackError = std::current_exception();
    }
}

void LibretroDroid::rethrowVideoCallbackError() {
    if (!videoCallbackError) return;
    auto error = videoCallbackError;
    videoCallbackError = nullptr;
    std::rethrow_exception(error);
}

size_t LibretroDroid::handleAudioCallback(const int16_t *data, size_t frames) {
    gldebug::onAudio(data, frames);
    // Muted FF drops the samples but still reports them consumed: mupen64plus spins on a short count. The FIFO write
    // never blocks either; what doesn't fit (audible FF outrunning playback) is dropped.
    if (audio && audioEnabled && !fastForwardDropAudio.load() && !rewindDropAudio.load()) {
        audio->write(data, frames);
    }
    return frames;
}

int16_t LibretroDroid::handleSetInputState(
    unsigned int port,
    unsigned int device,
    unsigned int index,
    unsigned int id
) {
    const int stepNetplay = stepNetplayActive.load(std::memory_order_relaxed);
    if (stepNetplay >= 0 ? stepNetplay == 1 : netplay::active()) return netplay::inputState(port, device, index, id);
    std::lock_guard<std::mutex> guard(inputLock);
    return currentInput()->getInputState(port, device, index, id);
}

uintptr_t LibretroDroid::handleGetCurrentFrameBuffer() {
    if (video) {
        return video->getCurrentFramebuffer();
    }
    return 0;
}

void LibretroDroid::reset() {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core == nullptr) return;
    dslink::leaveNow();   // a reset DS starts with its radio off: it leaves the room as the game would
    core->retro_reset();
    // The snapshots from before the reset must not be rewound into, and fpsSync's clock restarts.
    rewind.clear();
    if (fpsSync) fpsSync->reset();
}

bool LibretroDroid::serializeState(const StateSink& sink) {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core == nullptr || !gameLoaded) return false;

    // A core may run emulation (and GL) inside retro_serialize_size (Azahar drains its async work with RunLoop): on
    // the GL thread while the view is paused (onStop's auto state), the paused view's context is made current for it.
    TeardownContext context;
    size_t size = core->retro_serialize_size();
    if (size == 0) return false;

    // Zeroed by the sink: a core may write less than the size it reported (PPSSPP rounds it up to 8 MB).
    int8_t* data = sink(size);
    if (data == nullptr) return false;

    if (!core->retro_serialize(data, size)) {
        LOGE("Cannot save state: retro_serialize refused");
        return false;
    }
    return true;
}

void LibretroDroid::resetCheat() {
    std::lock_guard<std::mutex> lock(coreLock);

    if (core) core->retro_cheat_reset();
}

void LibretroDroid::setCheat(unsigned index, bool enabled, const std::string& code) {
    std::lock_guard<std::mutex> lock(coreLock);

    // The code is only read during the call (RetroArch passes a temporary too).
    if (core) core->retro_cheat_set(index, enabled, code.c_str());
}

void LibretroDroid::setMemoryCheats(std::vector<CheatMemPatch> patches) {
    std::lock_guard<std::mutex> lock(coreLock);

    memoryCheats = std::move(patches);
    memoryCheatList.clear();
    for (const auto& p : memoryCheats) memoryCheatList.push_back(&p);
}

// RetroArch's choice of RAM: the SYSTEM_RAM regions of the core's memory map in order, or else
// RETRO_MEMORY_SYSTEM_RAM. The database's addresses are offsets into that.
void LibretroDroid::applyMemoryCheats() {
    auto& achievements = Achievements::getInstance();
    if (!cheatMemReady || cheatMemMapVersion != achievements.memoryMapVersion()) {
        CheatMem_reset(&cheatMem);
        bool fromMap = false;
        unsigned dropped = 0;
        if (const auto* map = achievements.currentMemoryMap()) {
            for (unsigned i = 0; i < map->num_descriptors; i++) {
                const auto& d = map->descriptors[i];
                if ((d.flags & RETRO_MEMDESC_SYSTEM_RAM) && d.ptr && d.len && !CheatMem_addRegion(&cheatMem, d.ptr, d.len))
                    dropped++;
            }
            fromMap = cheatMem.count > 0;
        }
        if (!cheatMem.count && core->retro_get_memory_data && core->retro_get_memory_size)
            CheatMem_addRegion(&cheatMem, core->retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM),
                               core->retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM));
        if (!cheatMemLogged) {
            if (dropped) LOGW("cheats: %u system RAM region(s) past the first %d are left out", dropped, CHEAT_MEM_MAX_REGIONS);
            if (!cheatMem.count) LOGW("cheats: the core exposes no system RAM, RAM cheats can't apply");
            else LOGI("cheats: RAM cheats apply to %d region(s), %zu bytes (%s)", cheatMem.count, cheatMem.total,
                      fromMap ? "memory map" : "RETRO_MEMORY_SYSTEM_RAM");
            cheatMemLogged = true;
        }
        cheatMemReady = fromMap;   // only a memory map's regions stay put
        cheatMemMapVersion = achievements.memoryMapVersion();
    }
    CheatMem_apply(&cheatMem, memoryCheatList.data(), (int) memoryCheatList.size());
}

bool LibretroDroid::requiresVideoRefresh() const {
    return dirtyVideo;
}

void LibretroDroid::clearRequiresVideoRefresh() {
    dirtyVideo = false;
}

void LibretroDroid::afterGameLoad() {
    gameLoaded = true;

    struct retro_system_av_info system_av_info {};
    core->retro_get_system_av_info(&system_av_info);

    const double fps = avtiming::fpsOrDefault(system_av_info.timing.fps);
    const double sampleRate = avtiming::sampleRateOrDefault(system_av_info.timing.sample_rate);
    if (fps != system_av_info.timing.fps || sampleRate != system_av_info.timing.sample_rate) {
        LOGW("Core reported fps %f, sample rate %f; using %f, %f", system_av_info.timing.fps,
             system_av_info.timing.sample_rate, fps, sampleRate);
    }

    fpsSync = std::make_unique<FPSSync>(fps, screenRefreshRate);
    contentFps.store(fps, std::memory_order_relaxed);

    double inputSampleRate = sampleRate * fpsSync->getTimeStretchFactor();

    audio = std::make_unique<Audio>(
        (int32_t) std::lround(inputSampleRate),
        fps,
        audioBufferMs.load()
    );
    audio->setResamplingQuality(resamplingQuality.load());
    audio->setPlaybackSpeed(frameSpeed.load());
    updateFastForwardAudioSpeed();

    defaultAspectRatio = findDefaultAspectRatio(system_av_info);
    geometryWidth = (float) system_av_info.geometry.base_width;
    geometryHeight = (float) system_av_info.geometry.base_height;
    geometryAspect = defaultAspectRatio;

    Achievements::getInstance().setCoreMemoryAccessors(core->retro_get_memory_size, core->retro_get_memory_data);

    CoreLog::close();   // the lines explain a failed load only
}

void LibretroDroid::achievementsEnable(bool enabled) {
    std::lock_guard<std::mutex> lock(coreLock);
    if (enabled) Achievements::getInstance().enable(); else Achievements::getInstance().disable();
}

void LibretroDroid::achievementsLogin(const std::string& user, const std::string& token) {
    std::lock_guard<std::mutex> lock(coreLock);
    Achievements::getInstance().login(user, token);
}

void LibretroDroid::achievementsLoadGame(const std::string& hash, uint32_t consoleId) {
    std::lock_guard<std::mutex> lock(coreLock);
    Achievements::getInstance().loadGame(hash, consoleId);
}

void LibretroDroid::achievementsUnloadGame() {
    std::lock_guard<std::mutex> lock(coreLock);
    Achievements::getInstance().unloadGame();
}

std::vector<AchievementInfo> LibretroDroid::achievementsList() {
    std::lock_guard<std::mutex> lock(coreLock);
    return Achievements::getInstance().list();
}

float LibretroDroid::findDefaultAspectRatio(const retro_system_av_info& system_av_info) {
    float result = system_av_info.geometry.aspect_ratio;
    // libretro: an aspect_ratio <= 0 means base_width / base_height (gearcoleco's default "1:1 PAR" reports 0).
    if (result <= 0) {
        result =
            (float) system_av_info.geometry.base_width / (float) system_av_info.geometry.base_height;
    }
    return result;
}

void LibretroDroid::handleRumbleUpdates(const std::function<void(int, float, float)> &handler) {
    if (rumble && rumbleEnabled) {
        rumble->handleRumbleUpdates(handler);
    }
}

void LibretroDroid::setViewport(Rect viewportRect) {
    this->viewportRect = viewportRect;

    if (video != nullptr) {
        video->updateViewportSize(viewportRect);
    }
}

void LibretroDroid::setScaleMode(unsigned int scaleMode) {
    this->scaleMode = scaleMode;

    if (video) {
        video->updateScaleMode(scaleMode);
    }
}

void LibretroDroid::setScreenOffset(float x, float y) {
    screenOffsetX = x;
    screenOffsetY = y;

    if (video) {
        video->updateScreenOffset(x, y);
    }
}

void LibretroDroid::setPictureHeld(bool held) {
    pictureHeld = held;

    if (video) {
        video->setPictureHeld(held);
    }
}

void LibretroDroid::setComposition(int width, int height, std::vector<ScreenRegion> parts) {
    compositionWidth = width;
    compositionHeight = height;
    compositionParts = std::move(parts);
    if (video) video->setComposition(compositionWidth, compositionHeight, compositionParts);
}

void LibretroDroid::setShaderSourceScale(int scale, int frameHeight) {
    shaderSourceScale = scale < 1 ? 1 : scale;
    shaderSourceFrameHeight = frameHeight < 0 ? 0 : frameHeight;
    if (video) video->setShaderSourceScale(shaderSourceScale, shaderSourceFrameHeight);
}

void LibretroDroid::setScreenRegions(std::vector<ScreenRegion> regions) {
    screenRegions = std::move(regions);

    if (video) {
        video->updateScreenRegions(screenRegions);
    }
}

void LibretroDroid::setSecondaryRegions(std::vector<ScreenRegion> regions) {
    secondaryRegions = std::move(regions);

    if (video) {
        video->updateSecondaryRegions(secondaryRegions);
    }
}

void LibretroDroid::renderSecondaryInFrame(unsigned width, unsigned height) {
    if (!video) return;
    try {
        video->renderSecondary(width, height);
    } catch (const std::exception& e) {
        LOGE("Error rendering the second screen: %s", e.what());
    }
}

std::optional<std::vector<uint8_t>> LibretroDroid::readFrame(float left, float top, float right, float bottom,
                                                             unsigned width, unsigned height, bool afterDraw) {
    std::lock_guard<std::mutex> lock(coreLock);
    if (!video) return std::vector<uint8_t>();
    if (afterDraw) {
        video->readFrameAfterDraw(left, top, right, bottom, width, height);
        return std::nullopt;
    }
    TeardownContext context;
    if (!context.isCurrent()) return std::vector<uint8_t>();
    try {
        return video->readFrame(left, top, right, bottom, width, height);
    } catch (const std::exception& e) {
        LOGE("Frame read failed: %s", e.what());
        return std::vector<uint8_t>();
    }
}

std::optional<std::vector<uint8_t>> LibretroDroid::takeFrameRead() {
    std::lock_guard<std::mutex> lock(coreLock);
    if (!video) return std::vector<uint8_t>();
    return video->takeFrameRead();
}

void LibretroDroid::renderSecondary(unsigned width, unsigned height) {
    std::lock_guard<std::mutex> lock(coreLock);
    renderSecondaryInFrame(width, height);
}

std::vector<VideoView> LibretroDroid::getVideoViews() {
    std::lock_guard<std::mutex> guard(videoViewsLock);
    return videoViews;
}

std::array<float, 4> LibretroDroid::getGameGeometry() const {
    return { geometryWidth.load(), geometryHeight.load(), geometryAspect.load(), geometryRotation.load() };
}

bool LibretroDroid::isHardwareRendered() const {
    return hardwareFrame.load();
}

std::pair<std::string, std::string> LibretroDroid::getCoreIdentity() {
    std::lock_guard<std::mutex> lock(coreIdentityLock);
    return { coreName, coreVersion };
}

} //namespace libretrodroid
