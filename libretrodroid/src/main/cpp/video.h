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

#ifndef LIBRETRODROID_VIDEO_H
#define LIBRETRODROID_VIDEO_H

#include <GLES2/gl2.h>
#include <EGL/egl.h>
#include <android/hardware_buffer.h>
#include <optional>
#include <array>
#include <memory>
#include <string>
#include <vector>

#include "renderers/renderer.h"
#include "shadermanager.h"
#include "utils/rect.h"
#include "videolayout.h"
#include "presetchain.h"
#include "filtercache.h"

namespace libretrodroid {

class Video {
public:

    struct RenderingOptions {
        bool hardwareAccelerated = false;
        unsigned int width;
        unsigned int height;
        bool useDepth;
        bool useStencil;
        int pixelFormat;
        bool vulkanBridge = false;   // frames arrive as AHardwareBuffers (AhbRenderer)
    };

    struct ShaderChainEntry {
        GLint gProgram = 0;
        GLint gvPositionHandle = 0;
        GLint gvCoordinateHandle = 0;
        GLint gTextureHandle = 0;
        GLint gPreviousPassTextureHandle = 0;
        GLint gScreenDensityHandle = 0;
        GLint gTextureSizeHandle = 0;
    };

    Video(
        RenderingOptions renderingOptions,
        ShaderManager::Config shaderConfig,
        bool bottomLeftOrigin,
        float rotation,
        Rect viewportRect
    );

    // Deletes the GL objects when the context that made them is current; otherwise (no context, or a new one after
    // the old was lost) only the CPU side is freed: the names died with their context or now belong to another's.
    ~Video();
    Video(const Video&) = delete;
    Video& operator=(const Video&) = delete;

    VideoLayout& getLayout() { return videoLayout; }

    void updateAspectRatio(float aspectRatio);
    void updateScreenSize(unsigned screenWidth, unsigned screenHeight);
    void updateViewportSize(Rect viewportRect);
    void updateRendererSize(unsigned width, unsigned height);
    void updateRotation(float rotation);
    void updateShaderType(ShaderManager::Config shaderConfig);
    void updateScaleMode(unsigned int scaleMode);
    void updateScreenOffset(float x, float y);
    // Held: frames clear to black and draw no picture (the frontend hasn't placed it yet). Release redraws.
    void setPictureHeld(bool held);
    void updateContentSize(unsigned width, unsigned height);
    void updateScreenRegions(std::vector<ScreenRegion> regions);
    // While set, the core frame is first composed into a width x height frame from its parts (src: 0..1 of
    // the core frame, dst: 0..1 of the composed one), and that composed frame is what every draw samples.
    void setComposition(int width, int height, std::vector<ScreenRegion> parts);
    // The whole scale the core draws its screens at (1 = native). A preset is written for a console's own pixels (a CRT
    // preset puts one scanline per row and drops them on a tall source), so each shaded screen is shrunk back to native first.
    // [frameHeight]: the core frame height the scale was worked out for (0 = not known).
    void setShaderSourceScale(int scale, int frameHeight) {
        shaderSourceScale = scale < 1 ? 1 : scale;
        shaderSourceFrameHeight = frameHeight < 0 ? 0 : frameHeight;
    }
    // A point (0..1) of the composed frame mapped back into the core frame through the touch part under it; outside
    // every touch part (-10, -10). Unchanged while not composing. ScreenRegions.mapCompositionTouch is its Kotlin twin.
    std::pair<float, float> mapCompositionPoint(float x, float y) const;
    // Regions drawn on a second surface by renderSecondary; dst is 0..1 of that whole surface. Doesn't redraw the main
    // output.
    void updateSecondaryRegions(std::vector<ScreenRegion> regions);

    // Draws the last frame's secondary regions into the bound default framebuffer, width x height, shielding a GL core's
    // state as renderFrame does. Never runs the core nor touches the main output's state (frame count, layout,
    // preset FBOs). Black when there are no secondary regions or no frame yet.
    void renderSecondary(unsigned width, unsigned height);

    void renderFrame();

    // A part of the core's own frame for a picture of it: [srcLeft]..[srcBottom] (0..1 of the frame, y down) drawn at
    // width x height, as RGBA rows top row first. No shader, layout, composition or hold: the frame as the core made
    // it. Empty without a frame. GL thread, with this Video's context current.
    std::vector<uint8_t> readFrame(float srcLeft, float srcTop, float srcRight, float srcBottom, unsigned width, unsigned height);
    // readFrame done right after the next draw instead: a GL core's framebuffer is whole only then (it may start its
    // next frame before its step returns). takeFrameRead hands it over once, nullopt until then.
    void readFrameAfterDraw(float srcLeft, float srcTop, float srcRight, float srcBottom, unsigned width, unsigned height);
    std::optional<std::vector<uint8_t>> takeFrameRead();

    void onNewFrame(const void *data, unsigned width, unsigned height, size_t pitch);

    // The next frame's buffer, for a Video created with vulkanBridge. Owns [syncFd]. [liveBuffers]: how many buffers the
    // bridge cycles through, each imported once; [oldestLiveId]: imports with a lower id are dropped (0: none).
    void setExternalFrame(AHardwareBuffer* buffer, uint64_t id, unsigned width, unsigned height, int syncFd,
                          unsigned liveBuffers, uint64_t oldestLiveId);
    // True once after a setExternalFrame whose buffer the GLES side could not import.
    bool takeExternalImportFailure();

    uintptr_t getCurrentFramebuffer() {
        return renderer->getFramebuffer();
    };

    bool rendersInVideoCallback() {
        return renderer->rendersInVideoCallback();
    }

    // The frame is a copy that stays whole after the core's run (a Vulkan core's bridged buffer), so it may be drawn
    // later than its video callback. A GL core's framebuffer may not: the core can be drawing the next frame into it.
    bool frameOutlivesRun() const {
        return ahbRenderer != nullptr;
    }

    bool hasCoreGlState() {
        return renderer->hasCoreGlState();
    }

    // A RetroArch preset chain drawn instead of the built-in shader; nullopt returns to it.
    void setPresetChain(std::optional<PresetChain> chain);
    void setPresetParameter(const std::string& id, float value);
    // The last chain build error, cleared on read. Empty when the chain built.
    std::optional<std::string> takePresetError();
    // Builds the requested chain now (on the GL thread) so a caller can read takePresetError right after.
    void updatePresetRenderer();

private:
    void drawFrame();
    // The frame's picture, by whichever path the layout and shader call for.
    void drawPicture();
    void updateProgram();

    float getScreenDensity(float screenWidth, float screenHeight);
    float pictureDensity(const std::array<float, 12>& vertices, const std::array<float, 12>& coordinates,
                         unsigned screenWidth, unsigned screenHeight);
    // The last frame's size: the part of the texture the core drew.
    float getTextureWidth();
    float getTextureHeight();
    // The texture's own size in texels (larger than the frame for a GL core rendering a smaller frame).
    float getTextureStorageWidth();
    float getTextureStorageHeight();
    // coordinates (0..1 of the frame) mapped onto the frame's corner of the texture.
    std::array<float, 12> frameCoordinates(const std::array<float, 12>& coordinates);

    void initializeRenderer(RenderingOptions renderingOptions);

    // The texture units a draw may sample this frame, for CoreGlStateGuard's sampler unbinding.
    unsigned sampledTextureUnits() const;

    // Compiles one shader pass and looks up the handles the built-in draw loops use. Throws when the program fails.
    static ShaderChainEntry createShaderChainEntry(const ShaderManager::Pass& pass);

    // A screen cut from the frame, copied into its own texture so a preset sees it as a whole frame of its own.
    struct RegionCrop { GLuint framebuffer = 0; GLuint texture = 0; unsigned width = 0; unsigned height = 0; };
    // layout's region quads on framebuffer 0 at layout's screen size; preset (may be null) draws the shaded ones.
    void renderRegions(VideoLayout& layout, ChainRenderer* preset, std::vector<RegionCrop>& crops);
    void renderQuads(const std::vector<RegionQuad>& quads, VideoLayout& layout, ChainRenderer* preset,
                     std::vector<RegionCrop>& crops);
    // While composing: a quad of the whole composed frame cut into its screens (each shaded as its part says),
    // appended to out.
    void appendComposition(const RegionQuad& whole, std::vector<RegionQuad>& out) const;
    // The quads of the draw in progress; a member so a frame allocates nothing once it has grown.
    std::vector<RegionQuad> quadScratch;
    GLuint cropRegion(RegionCrop& crop, const std::array<float, 12>& coordinates, unsigned width, unsigned height);
    void releaseCrops();
    std::vector<RegionCrop> mainCrops;
    std::vector<RegionCrop> secondaryCrops;
    void drawBuiltInChain(const std::array<float, 12>& vertices, const std::array<float, 12>& coordinates,
                          unsigned screenWidth, unsigned screenHeight);
    void drawPlain(const RegionQuad& quad, unsigned screenWidth, unsigned screenHeight);
    // Sets filter on the frame texture, bound on the active unit, unless this draw already set it there.
    void applyFrameFilter(GLint filter);
    // applyFrameFilter with the frame texture bound on unit 0 for the call, left unbound after.
    void setFrameFilter(GLint filter);
    TextureFilterCache frameFilter;
    // Builds secondaryPresetRenderer from the requested chain when the main one is live and it isn't yet.
    void updateSecondaryPresetRenderer();

private:
    ShaderManager::Config requestedShaderConfig = ShaderManager::Config {
        ShaderManager::Type::SHADER_DEFAULT
    };
    std::optional<ShaderManager::Config> loadedShaderType = std::nullopt;

    bool pictureHeld = false;
    bool linearTexture = true;

    std::vector<ShaderChainEntry> shadersChain;

    std::optional<PresetChain> requestedPreset;
    bool presetDirty = false;
    std::unique_ptr<ChainRenderer> presetRenderer;
    std::optional<std::string> presetError;
    unsigned frameCount = 0;
    // The nearest default shader for unshaded regions, built on first use.
    std::optional<ShaderChainEntry> plainShader;
    const ShaderChainEntry& ensurePlainShader();
    // The sharp bilinear one for an unshaded region upscaled while the view's shader is Sharp (the app's fill at a
    // fractional scale: a DS touch screen beside a sharp top screen), so its pixels come out even too.
    std::optional<ShaderChainEntry> plainSharpShader;
    const ShaderChainEntry& ensurePlainSharpShader();

    unsigned coreContentWidth = 0;
    unsigned coreContentHeight = 0;
    float coreAspectRatio = 0.0F;
    int shaderSourceScale = 1;
    int shaderSourceFrameHeight = 0;
    // shaderSourceScale for the frame being drawn: a core frame of another height than the scale was set for (a new
    // internal resolution, drawn before the app lays out again) scales it by the same ratio.
    int sourceScale();
    int compositionWidth = 0;
    int compositionHeight = 0;
    std::vector<ScreenRegion> compositionParts;
    GLuint compositionFramebuffer = 0;
    GLuint compositionTexture = 0;
    int compositionTextureWidth = 0;
    int compositionTextureHeight = 0;
    bool composing() const { return compositionWidth > 0 && compositionHeight > 0 && !compositionParts.empty(); }
    GLuint frameTexture();
    void composeFrame();
    struct FrameReadRequest { float left, top, right, bottom; unsigned width, height; };
    std::optional<FrameReadRequest> pendingFrameRead;
    std::optional<std::vector<uint8_t>> frameReadResult;
    void releaseComposition();

    VideoLayout videoLayout;

    // The second surface: its own layout (viewport = the whole surface) and its own preset chain instance, so its
    // size never resizes the main chain's FBOs. The chain is built on the first secondary draw that needs it, not
    // with the main one: no second compile while there is no second surface.
    VideoLayout secondaryLayout;
    std::unique_ptr<ChainRenderer> secondaryPresetRenderer;
    bool secondaryPresetFailed = false;   // don't retry a failed build every frame; cleared with the main chain

    std::unique_ptr<Renderer> renderer;
    class AhbRenderer* ahbRenderer = nullptr;   // renderer, when it is one
    // The context current when this Video was made: its GL objects live there.
    EGLContext glContext = EGL_NO_CONTEXT;
};

}

#endif //LIBRETRODROID_VIDEO_H
