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

#ifndef LIBRETRODROID_LIBRETRODROID_H
#define LIBRETRODROID_LIBRETRODROID_H

#include <functional>
#include <jni.h>

#include <EGL/egl.h>

#include <string>
#include <vector>
#include <unordered_set>
#include <mutex>
#include "videoviews.h"
#include <memory>
#include <optional>
#include <array>
#include <atomic>
#include <exception>
#include <cstdlib>

#include "log.h"
#include "core.h"
#include "audio.h"
#include "video.h"
#include "renderers/renderer.h"
#include "fpssync.h"
#include "slowdown.h"
#include "fastforward.h"
#include "hitchprobe.h"
#include "perfhint.h"
#include "rewind.h"
#include "rewindprobe.h"
#include "input.h"
#include "rumble.h"
#include "shadermanager.h"
#include "utils/javautils.h"
#include "environment.h"
#include "vfs/vfsfile.h"
#include "renderers/es3/framebufferrenderer.h"
#include "renderers/es3/imagerendereres3.h"
#include "utils/rect.h"
#include "achievements/achievements.h"
#include "cheatmem.h"

namespace libretrodroid {

class LibretroDroid {
public:
    static LibretroDroid& getInstance()
    {
        static LibretroDroid instance;
        return instance;
    }
    LibretroDroid(LibretroDroid const&) = delete;
    void operator=(LibretroDroid const&) = delete;

    void setViewport(Rect viewportRect);

private:
    LibretroDroid() {}

public:
    void setCheat(unsigned index, bool enabled, const std::string& code);
    void resetCheat();
    /** RetroArch RAM-patch cheats (handler 1), applied to the core's system RAM before every retro_run; empty = none. */
    void setMemoryCheats(std::vector<CheatMemPatch> patches);

    // The buffer serializeState writes into: [size] bytes, zeroed (a core may write less than the size it reported, and
    // the rest is saved too), or nullptr when none can be had. Called under coreLock.
    using StateSink = std::function<int8_t*(size_t size)>;
    // True when the core filled sink's buffer. False when there is nothing to save: no core (quit racing the native
    // destroy), a core reporting no size or refusing retro_serialize (mupen64plus/ppsspp while booting), or no buffer
    // from sink. A buffer the core did not fill must never be written as a save state.
    bool serializeState(const StateSink& sink);
    bool unserializeState(int8_t *data, size_t size);

    // Netplay pair mode for the next session (netplay::setPairMode). False when on and the core cannot hash its pair.
    bool setNetplayPairMode(bool on);

    // read(data, size) gets the core's memory while coreLock holds the core still; it must copy what it keeps. False
    // (read not called) when there is no core or no such memory.
    using MemoryReader = std::function<void(const int8_t* data, size_t size)>;
    bool serializeSRAM(const MemoryReader& read);
    jboolean unserializeSRAM(int8_t *data, size_t size);

    // The clock (RETRO_MEMORY_RTC). Like the battery save (and minarch), a longer file loads only the core's size;
    // unserializeRTC is quiet when a core has no clock, which most cores don't.
    bool serializeRTC(const MemoryReader& read);
    jboolean unserializeRTC(int8_t *data, size_t size);

    bool serializeMemory(unsigned id, const MemoryReader& read);
    jboolean unserializeMemory(unsigned id, int8_t *data, size_t size);

    // GL thread, on every new EGL context (GLSurfaceView only calls it for one): (re)creates the Video and resets a GL
    // core's context. A second call means the old context was lost with every GL name in it.
    void onSurfaceCreated();
    void onSurfaceChanged(unsigned int width, unsigned int height);

    void create(
        const std::string& soFilePath,
        const std::string& systemDir,
        const std::string& savesDir,
        std::vector<Variable> variables,
        const ShaderManager::Config& shaderConfig,
        float refreshRate,
        bool enableVirtualFileSystem,
        bool enableMicrophone,
        const std::string& language
    );
    // resume() and pause() run on the UI thread while the GL thread is paused, though its queued events still run:
    // they touch no GL-thread object, only flag the input reset and the aspect ratio for the GL thread to apply.
    void resume();
    void step();
    void pause();
    // GL thread (GLRetroView queues it and waits) so the core's context_destroy, retro_unload_game and retro_deinit
    // run with the session's context current; on the caller's thread only when the GL thread has exited.
    void destroy();

    void reset();

    void loadGameFromPath(const std::string &gamePath);
    // Takes the buffer: it lives until retro_unload_game, as the core may keep pointing into it.
    void loadGameFromBytes(std::unique_ptr<int8_t[]> data, size_t size);
    void loadGameFromVirtualFiles(std::vector<VFSFile> virtualFiles);
    void loadNoContent();
    // Files the core opens by name through the VFS beside the game, however the game itself loads. Before the load.
    void addVirtualFiles(std::vector<VFSFile> virtualFiles);

    // GL thread (queued): the input state is the GL thread's, read by the core inside retro_run.
    void onKeyEvent(unsigned int port, int action, int keyCode, bool turbo);
    void onMotionEvent(unsigned int port, unsigned int source, float xAxis, float yAxis);
    void onTouchEvent(float xAxis, float yAxis);
    void onTriggerEvent(unsigned int port, float l2, float r2);
    // Any thread: sets the turbo keys' cadence (Input::setTurboCadence), kept across input resets.
    void setTurboCadence(unsigned period, unsigned pressedFrames);

    void refreshAspectRatio();
    float getAspectRatio();

    bool requiresVideoRefresh() const;
    void clearRequiresVideoRefresh();

    std::vector<Variable> getVariables();
    void updateVariable(const Variable& variable);

    void setControllerType(unsigned int port, unsigned int type);

    // Wii: GL thread (queued), like the other input setters.
    void setStickyPointer(unsigned int port, bool sticky);
    void setPointerVelocity(unsigned int port, float vx, float vy);

    int availableDisks();
    int currentDisk();
    void changeDisk(unsigned int index);

    void setRumbleEnabled(bool enabled);
    bool isRumbleEnabled() const;

    // The next create() offers the core Vulkan (bridged into the GLES presentation). Set before create().
    void setPreferVulkan(bool value) { preferVulkan = value; }
    void setVulkanSwapchainFrames(bool value) { vulkanSwapchainFrames = value; }
    // The next create()'s Vulkan bridge loads [libraryName] from [driverDir] through libadrenotools (empty: the system
    // driver). [hookLibDir]: the app's nativeLibraryDir; [tmpDir]: patched libraries below API 29. [reader]: its frames
    // go through a swapchain on an image reader (it cannot import a shared buffer). Set before create().
    void setVulkanDriver(std::string driverDir, std::string libraryName, std::string hookLibDir, std::string tmpDir,
                         bool reader) {
        vulkanDriverReader = reader;
        vulkanDriverDir = std::move(driverDir);
        vulkanDriverLibrary = std::move(libraryName);
        vulkanDriverHookLibDir = std::move(hookLibDir);
        vulkanDriverTmpDir = std::move(tmpDir);
    }
    // Offer video views to the next core loaded (GET_VIDEO_VIEWS_STATUS answers PRESENTS).
    void setVideoViewsEnabled(bool value) { videoViewsEnabled = value; }
    // The core's last accepted view map (empty: none), any thread. A change also raises takeGameGeometryChanged().
    std::vector<VideoView> getVideoViews();
    void handleRumbleUpdates(const std::function<void(int, float, float)> &handler);

    void setFrameSpeed(unsigned int speed);
    // Frame Skip (Auto true, Off false): see FPSSync::frameSkip. Any thread, live.
    void setFrameSkip(bool skip) { FPSSync::frameSkip = skip; }
    // Frame Skip Off: the game's achieved speed, which the audio plays at (SlowdownMeter). GL thread.
    SlowdownMeter slowdownMeter;

    // The display's presentation deadline (how early a frame must be queued to show at a refresh);
    // a sleep-timer frame is stamped to show at its deadline + this + 1.5 ms. 0 = unknown: one frame. Any thread.
    void setPresentationDeadline(int64_t nanos) { presentationLeadMicros = nanos > 0 ? nanos / 1000 + 1500 : 0; }
    // The game's frame rate (0 before a game runs), for the app to ask the display for a mode that fits it. Any thread.
    double getContentFps() const { return contentFps.load(std::memory_order_relaxed); }
    // The display switched refresh rate: the pacer is rebuilt for it at the next step. Any thread.
    void setScreenRefreshRate(float rate) { pendingScreenRate.store(rate, std::memory_order_relaxed); }

    // Fast forward up to maxSpeed × the content's rate (0 = off), with or without its audio.
    // Separate from frameSpeed, which stays pause (0) / run (1): a pause and resume never drop FF. Not applied in
    // netplay or a GBA link session. Any thread; step() picks it up.
    void setFastForward(unsigned maxSpeed, bool audible);

    // The Audio Resampling Quality row, 0 Low to 3 Max (Audio::Quality). Any thread; step()
    // hands it to the audio, as afterGameLoad does a new one.
    void setResamplingQuality(int quality) { resamplingQuality.store(quality); }
    // Audio Buffer (ms kept ready, 0 default), read when the game's audio starts; Fill Audio Gaps
    // (FILL_GAPS_*), live. Any thread.
    void setAudioBufferMs(int ms) { audioBufferMs.store(ms); }
    void setFillAudioGaps(int mode) { fillAudioGaps.store(mode); }
    static constexpr int FILL_GAPS_AUTO = 0;   // with Frame Skip Off, where the game slows down
    static constexpr int FILL_GAPS_ON = 1;
    static constexpr int FILL_GAPS_OFF = 2;

    // Rewind. Enabled, step() snapshots the game after each frame (once the core can serialize);
    // rewinding, it steps back through those snapshots instead of playing, one per capture interval, and wins over
    // fast forward. Rewind audio off mutes the rewound frames. Never in netplay or a GBA link session. Any thread;
    // step() picks them up.
    void setRewindEnabled(bool enabled);
    void setRewinding(bool rewinding);
    void setRewindAudio(bool audible);
    // REWIND_STATUS_*: what step() last did; a toggled rewind that reads EMPTY turns itself off. Any thread.
    int rewindStatus() const { return rewindState.load(); }
    static constexpr int REWIND_STATUS_OFF = 0;        // off, or no buffer built yet (the core can't serialize yet)
    static constexpr int REWIND_STATUS_READY = 1;
    static constexpr int REWIND_STATUS_REWINDING = 2;
    static constexpr int REWIND_STATUS_EMPTY = 3;      // rewinding with nothing older left
    static constexpr int REWIND_STATUS_UNAVAILABLE = 4;   // wanted, but given up for this game (rewindGivenUp): no buffer will come

    // RetroAchievements: taken under the core lock so they never race the run loop's onFrame().
    void achievementsEnable(bool enabled);
    void achievementsLogin(const std::string& user, const std::string& token);
    void achievementsLoadGame(const std::string& hash, uint32_t consoleId);
    void achievementsUnloadGame();
    std::vector<AchievementInfo> achievementsList();

    void setAudioEnabled(bool enabled);

    void setShaderConfig(ShaderManager::Config shaderConfig);

    // GL thread only. Remembered so a re-created Video draws the same chain; with a Video the chain builds now,
    // so takePresetError can be read right after. A chain that fails to build is forgotten.
    void setPresetChain(std::optional<PresetChain> chain);
    void setPresetParameter(const std::string& id, float value);
    // The last chain build error, cleared on read. GL thread only.
    std::optional<std::string> takePresetError();

    void setScaleMode(unsigned int scaleMode);

    void setScreenOffset(float x, float y);

    // While held the main output draws no picture, only black (Video::setPictureHeld). Remembered for a later Video. GL thread.
    void setPictureHeld(bool held);

    // Regions of the core frame drawn at places in the view (empty = one picture). Remembered, like the viewport, so a
    // Video created later (a new surface) gets them. GL thread.
    void setScreenRegions(std::vector<ScreenRegion> regions);
    // The frame composed from the core's (Video::setComposition); width 0 clears it. Remembered like the regions. GL thread.
    void setComposition(int width, int height, std::vector<ScreenRegion> parts);
    // The whole scale the core draws its screens at (Video::setShaderSourceScale). Remembered like the regions. GL thread.
    void setShaderSourceScale(int scale, int frameHeight);

    // Regions drawn on a second surface (dst 0..1 of that whole surface). Remembered like setScreenRegions. GL thread.
    void setSecondaryRegions(std::vector<ScreenRegion> regions);

    // Draws the last frame's secondary regions into the current default framebuffer, width x height, after step().
    // Never runs the core; errors are logged, never thrown (the second screen must not end the game). GL thread.
    void renderSecondary(unsigned width, unsigned height);
    // The second surface drawn from inside the core's frame (hw cores): the view's hook runs right
    // after the main draw in handleVideoRefresh, while the frame is whole and the step holds the core lock, so no lock.
    void renderSecondaryInFrame(unsigned width, unsigned height);
    // Part of the core's own frame as RGBA rows, top row first (Video::readFrame); empty without a frame. With
    // [afterDraw] it is read after the next draw instead (a GL core while it runs) and nullopt comes back: takeFrameRead
    // hands it over. GL thread; also while the view is paused (its context is made current for it).
    std::optional<std::vector<uint8_t>> readFrame(float left, float top, float right, float bottom, unsigned width,
                                                  unsigned height, bool afterDraw);
    std::optional<std::vector<uint8_t>> takeFrameRead();
    // Set by the step's JNI call for its duration: runs after a hw core's frame is drawn (the view draws its second
    // surface then). Cleared after the step.
    void setFrameDrawnHook(std::function<void()> hook) { frameDrawnHook = std::move(hook); }
    // A hw core draws inside its video callback: its framebuffer is only whole then (Dolphin's dual core starts the next
    // frame before retro_run returns), so nothing may sample it after the step. False before a game.
    bool rendersInVideoCallback() { return video && video->rendersInVideoCallback(); }
    // The last step's frame deadline on the sleep timer (CLOCK_MONOTONIC ns), 0 under vsync pacing,
    // fast forward or a step that ran no frame: the second surface stamps its frame from it. GL thread.
    int64_t getFrameDeadlineNanos() const { return frameDeadlineNanos; }

    // Base width, base height, aspect ratio and the core's rotation (radians, SET_ROTATION) of the running game; zeros
    // before it loads. Any thread.
    std::array<float, 4> getGameGeometry() const;

    // True when getGameGeometry() changed (SET_GEOMETRY's size, SET_ROTATION) since the last call; cleared by this call.
    // Read after step(), whose own aspect refresh has run by then. Any thread.
    bool takeGameGeometryChanged() { return geometryChanged.exchange(false); }

    // True once the running core delivered a frame as RETRO_HW_FRAME_BUFFER_VALID (its own GL framebuffer); false
    // before any frame and while frames are software. Any thread.
    bool isHardwareRendered() const;

    // The running core's retro_system_info library_name and library_version, empty before the first create(). Any thread.
    std::pair<std::string, std::string> getCoreIdentity();

    void resetGlobalVariables();

    void handleVideoRefresh(const void *data, unsigned width, unsigned height, size_t pitch);
    void rethrowVideoCallbackError();
    size_t handleAudioCallback(const int16_t* data, size_t frames);
    int16_t handleSetInputState(unsigned port, unsigned device, unsigned index, unsigned id);
    uintptr_t handleGetCurrentFrameBuffer();

private:
    // GL thread: the audible-FF playback speed. Kept apart from frameSpeed's so a pause always wins.
    void updateFastForwardAudioSpeed();
    // GL thread, in step(): starts/stops the pacer and tells audio and the core (GET_FASTFORWARDING) on a change.
    void applyFastForward(unsigned maxSpeed, bool audible);
    // GL thread, in step(): builds or frees the rewind buffers for what setRewindEnabled asked.
    void applyRewindConfig();
    // GL thread: a refused serialize (probe or capture): backs off, or gives up after RewindProbe::MAX_REFUSALS.
    void noteRewindRefusal();
    // GL thread, in step(): tells audio when rewinding starts or stops muting.
    void applyRewinding(bool rewinding);
    // GL thread: the status when no buffer is built: UNAVAILABLE once given up on while wanted, else OFF.
    int offStatus() const;
    // GL thread, in step(): one frame while rewinding (a step back, or a cadence frame); returns the frames it ran.
    unsigned stepRewinding(float frameSeconds);
    // GL thread: retro_run with the per-frame work around it (pointers, RAM cheats, achievements).
    void runFrame(bool np, bool lk, float frameSeconds);
    float findDefaultAspectRatio(const retro_system_av_info &system_av_info);
    bool coreNeedsFullPath();
    // retro_load_game, then afterGameLoad; throws when the core refuses the game.
    void loadGame(const retro_game_info* gameInfo);
    void afterGameLoad();
    void releaseCore();
    // The input state, replaced by a fresh one when pause()/resume() asked for it. Caller holds inputLock, and the
    // pointer is good only while it does.
    Input* currentInput();
    // A copy of the input state, for code that must not run under inputLock (netplay's preFrame may block on the
    // peer or the core's own threads).
    Input inputSnapshot();

protected:
    static void callback_hw_video_refresh(const void *data, unsigned width, unsigned height, size_t pitch);
    static size_t callback_set_audio_sample_batch(const int16_t* data, size_t frames);
    static void callback_audio_sample(int16_t left, int16_t right);
    static int16_t callback_set_input_state(unsigned port, unsigned device, unsigned index, unsigned id);
    static uintptr_t callback_get_current_framebuffer();
    static void callback_retro_set_input_poll();

private:
    // UI thread (setFrameSpeed) writes it; the GL thread (step) reads it and hands it to the audio.
    std::atomic<unsigned> frameSpeed { 1 };
    // Whether a netplay session runs, read once per step for every input_state call in it (asking the engine takes its
    // mutex); -1 outside a step, where input_state asks the engine. An atomic: a threaded core polls from its own thread.
    std::atomic<int> stepNetplayActive { -1 };
    static constexpr std::chrono::milliseconds PAUSED_REDRAW_INTERVAL { 50 };
    std::chrono::steady_clock::time_point pausedRedrawAt {};   // GL thread
    unsigned dsLinkVariablesSeen = 0;   // GL thread: the variables generation the DS link last read
    // UI thread writes it; a threaded core's audio callback reads it.
    std::atomic<bool> audioEnabled { true };
    bool rumbleEnabled = false;
    bool preferVulkan = false;
    bool vulkanSwapchainFrames = false;
    std::string vulkanDriverDir;
    std::string vulkanDriverLibrary;
    std::string vulkanDriverHookLibDir;
    std::string vulkanDriverTmpDir;
    bool vulkanDriverReader = false;

    ShaderManager::Config fragmentShaderConfig = ShaderManager::Config {
        ShaderManager::Type::SHADER_DEFAULT, { }
    };

    std::optional<PresetChain> presetChain;
    std::optional<std::string> presetError;

    Rect viewportRect = Rect(0.0F, 0.0F, 1.0F, 1.0F);

    // Remembered so values set before the Video exists apply once it is created.
    unsigned int scaleMode = SCALE_MODE_FIT;
    float screenOffsetX = 0.0F;
    float screenOffsetY = 0.0F;
    bool pictureHeld = false;
    std::vector<ScreenRegion> screenRegions;
    int compositionWidth = 0;
    int compositionHeight = 0;
    std::vector<ScreenRegion> compositionParts;
    int shaderSourceScale = 1;
    int shaderSourceFrameHeight = 0;
    std::vector<ScreenRegion> secondaryRegions;

    std::atomic<float> geometryWidth { 0.0F };
    std::atomic<float> geometryHeight { 0.0F };
    std::atomic<float> geometryAspect { 0.0F };
    std::atomic<float> geometryRotation { 0.0F };
    std::atomic<bool> geometryChanged { false };
    bool videoViewsEnabled = false;
    std::mutex videoViewsLock;
    std::vector<VideoView> videoViews;   // guarded by videoViewsLock
    std::atomic<bool> hardwareFrame { false };
    // Set on the GL thread by handleVideoRefresh, rethrown by step() after retro_run returns.
    std::exception_ptr videoCallbackError = nullptr;

    float screenRefreshRate = 60.0;
    std::function<void()> frameDrawnHook;   // GL thread, for one step
    int64_t frameDeadlineNanos = 0;          // GL thread
    bool presentStamped = false;             // GL thread

    float defaultAspectRatio = 1.0;
    bool dirtyVideo = false;

    std::mutex coreLock;

    // Under coreLock. A memory map's RAM is found on first use and again when the map changes; without one,
    // RETRO_MEMORY_SYSTEM_RAM is asked for every frame, in case the core moves it.
    std::vector<CheatMemPatch> memoryCheats;
    std::vector<const CheatMemPatch*> memoryCheatList;
    CheatMem cheatMem {};
    bool cheatMemReady = false;
    bool cheatMemLogged = false;
    unsigned cheatMemMapVersion = 0;
    void applyMemoryCheats();

    std::unique_ptr<Core> core;
    bool coreInitialized = false;
    // Set on the GL thread once retro_load_game returns; read under coreLock by the off-thread state and memory paths,
    // which a stale view may call between create()'s retro_init and the load.
    std::atomic<bool> gameLoaded { false };
    std::unique_ptr<Audio> audio;
    std::unique_ptr<Video> video;
    std::unique_ptr<FPSSync> fpsSync;

    // Fast forward as asked (setFastForward, any thread) and as applied by step() (GL thread).
    std::atomic<unsigned> fastForwardSpeed { 0 };
    std::atomic<bool> fastForwardAudible { false };
    std::atomic<int> resamplingQuality { 2 };
    std::atomic<int> audioBufferMs { 0 };
    std::atomic<int> fillAudioGaps { FILL_GAPS_AUTO };
    FastForwardPacer fastForwardPacer;
    HitchProbe hitchProbe;   // diag: GL thread
    std::atomic<bool> hitchResetPending { false };   // resume() (UI thread) asks step() to restart it
    // ADPF: the threads before the game loaded, so the session can name the core's own; GL thread.
    std::vector<int> threadsBeforeLoad;
    PerfHint perfHint;
    std::atomic<long> presentationLeadMicros { 0 };
    std::atomic<double> contentFps { 0.0 };
    unsigned videoCallbacks = 0;   // the core's video callbacks so far (GL thread): a step with none drew nothing
    // A step that runs several frames (fast forward, a catch-up) shows only its last one. While false, a video callback
    // whose frame outlives the run (Video::frameOutlivesRun) takes its frame and leaves the draw to the last run's
    // callback, or to the step if that run makes none. GL thread.
    bool presentInCallback = true;
    bool presentOwed = false;     // a callback of this step left its draw
    bool secondaryOwed = false;   // and it had a new frame, which the second surface has not been given
    std::atomic<float> pendingScreenRate { 0.0f };
    unsigned perfHintSteps = 0;
    void updatePerfHint(std::chrono::steady_clock::time_point stepStart, unsigned runs);
    unsigned appliedFastForwardSpeed = 0;
    bool appliedFastForwardAudible = false;
    // Read by the audio callback, which threaded cores call off the GL thread: drop the samples (muted FF).
    std::atomic<bool> fastForwardDropAudio { false };
    // Audio playback speed while audible FF runs (the game's achieved speed); 0 otherwise.
    std::atomic<double> fastForwardPlaybackSpeed { 0.0 };

    // Rewind as asked (any thread) and as run by step() (GL thread, core lock held).
    std::atomic<bool> rewindWanted { false };
    std::atomic<bool> rewindingWanted { false };
    std::atomic<bool> rewindAudible { false };
    std::atomic<int> rewindState { REWIND_STATUS_OFF };
    Rewind rewind;
    Rewind::SerializeFn rewindSerialize = [this](uint8_t* data, size_t size) {
        return core->retro_serialize(data, size);
    };
    Rewind::UnserializeFn rewindUnserialize = [this](const uint8_t* data, size_t size) {
        return core->retro_unserialize(data, size);
    };
    // The state size rewind was built for; a core whose size changes mid-game can't rewind this session.
    size_t rewindSize = 0;
    bool rewindGivenUp = false;
    // When to ask again while rewind can't build (booting cores report 0 or refuse), and when to give up.
    RewindProbe rewindProbe;
    // Frames played since applyRewindConfig last ran: the probe counts played frames, not steps (a pause plays none).
    unsigned rewindPlayed = 0;
    // A state size of 0 for this long of play is a core with no states (melonDS DS in DSi mode).
    static constexpr unsigned REWIND_ZERO_SECONDS = 15;
    // Rewind was built for this game and still is, as far as the last applyRewindConfig saw.
    bool rewindBuilt = false;
    // Set by an EMPTY step, cleared when the rewind ends: rewindStatus keeps reporting EMPTY meanwhile.
    bool rewindEmptyLatched = false;
    bool appliedRewinding = false;
    bool appliedRewindMuted = false;
    unsigned rewindTick = 0;
    // Read by the audio callback, like fastForwardDropAudio.
    std::atomic<bool> rewindDropAudio { false };
    // Guards input and stickyPointers: key/motion events (UI or GL thread), the GL thread's frame and a threaded
    // core's own thread (input_state) all reach them. A leaf lock: nothing else is taken while it is held, so it nests
    // inside coreLock (input_state from retro_run) without an order to keep.
    std::mutex inputLock;
    std::unique_ptr<Input> input;
    std::array<bool, 4> stickyPointers {};   // survive an input reset (pause/resume), see currentInput()
    // The turbo cadence, carried into every fresh Input as stickyPointers; guarded by inputLock.
    unsigned turboPeriod = Input::DEFAULT_TURBO_PERIOD;
    unsigned turboPressedFrames = Input::DEFAULT_TURBO_PERIOD / 2;
    std::unique_ptr<Rumble> rumble;

    // Set by pause()/resume() (UI thread): every held key is dropped on the next input access (under inputLock).
    std::atomic<bool> inputResetPending { false };
    // Set by resume() (UI thread): the GL thread pushes geometryAspect to the Video on its next step.
    std::atomic<bool> aspectRatioPending { false };
    // context_reset was called and context_destroy not yet. GL thread.
    bool hwContextLive = false;

    std::mutex coreIdentityLock;
    std::string coreName;
    std::string coreVersion;

    // What the loaded game's retro_game_info points at, kept until retro_unload_game.
    std::string gamePath;
    std::unique_ptr<char[]> gameFileData;
    std::unique_ptr<int8_t[]> gameBytes;
};

} //namespace libretrodroid

#endif //LIBRETRODROID_LIBRETRODROID_H
