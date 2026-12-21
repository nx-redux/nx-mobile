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

#include <GLES2/gl2.h>
#include <GLES3/gl3.h>
#include <EGL/egl.h>
#include <cstdlib>
#include <string>
#include <cmath>
#include <algorithm>
#include <utility>
#include <sstream>
#include <stdexcept>

#include "log.h"

#include "video.h"
#include "gldebug.h"
#include "renderers/es3/framebufferrenderer.h"
#include "renderers/es3/ahbrenderer.h"
#include <unistd.h>
#include "renderers/es3/imagerendereres3.h"

namespace libretrodroid {

static void printGLString(const char *name, GLenum s) {
    const char *v = (const char *) glGetString(s);
    LOGI("GL %s = %s\n", name, v);
}

namespace {
struct UvBounds { float u0, u1, v0, v1; };

// coordinates holds (u, v) pairs.
UvBounds uvBounds(const std::array<float, 12>& coordinates) {
    UvBounds b { coordinates[0], coordinates[0], coordinates[1], coordinates[1] };
    for (size_t i = 0; i < coordinates.size(); i += 2) {
        b.u0 = std::min(b.u0, coordinates[i]); b.u1 = std::max(b.u1, coordinates[i]);
        b.v0 = std::min(b.v0, coordinates[i + 1]); b.v1 = std::max(b.v1, coordinates[i + 1]);
    }
    return b;
}
}

GLuint loadShader(GLenum shaderType, const char* pSource) {
    GLuint shader = glCreateShader(shaderType);
    if (shader) {
        glShaderSource(shader, 1, &pSource, nullptr);
        glCompileShader(shader);
        GLint compiled = 0;
        glGetShaderiv(shader, GL_COMPILE_STATUS, &compiled);
        if (!compiled) {
            GLint infoLen = 0;
            glGetShaderiv(shader, GL_INFO_LOG_LENGTH, &infoLen);
            if (infoLen) {
                char* buf = (char*) malloc(infoLen);
                if (buf) {
                    glGetShaderInfoLog(shader, infoLen, nullptr, buf);
                    LOGE("Could not compile shader %d:\n%s\n",
                         shaderType, buf);
                    free(buf);
                }
                glDeleteShader(shader);
                shader = 0;
            }
        }
    }
    return shader;
}

GLuint createProgram(const char* pVertexSource, const char* pFragmentSource) {
    GLuint vertexShader = loadShader(GL_VERTEX_SHADER, pVertexSource);
    if (!vertexShader) {
        return 0;
    }

    GLuint pixelShader = loadShader(GL_FRAGMENT_SHADER, pFragmentSource);
    if (!pixelShader) {
        glDeleteShader(vertexShader);
        return 0;
    }

    GLuint program = glCreateProgram();
    if (program) {
        glAttachShader(program, vertexShader);
        glAttachShader(program, pixelShader);
        glLinkProgram(program);
        GLint linkStatus = GL_FALSE;
        glGetProgramiv(program, GL_LINK_STATUS, &linkStatus);
        if (linkStatus != GL_TRUE) {
            GLint bufLength = 0;
            glGetProgramiv(program, GL_INFO_LOG_LENGTH, &bufLength);
            if (bufLength) {
                char* buf = (char*) malloc(bufLength);
                if (buf) {
                    glGetProgramInfoLog(program, bufLength, nullptr, buf);
                    LOGE("Could not link program:\n%s\n", buf);
                    free(buf);
                }
            }
            glDeleteProgram(program);
            program = 0;
        }
    }
    // Flagged for deletion now: a linked program keeps them alive until glDeleteProgram, then both go.
    glDeleteShader(vertexShader);
    glDeleteShader(pixelShader);
    return program;
}

void Video::updateProgram() {
    if (loadedShaderType.has_value() && loadedShaderType.value() == requestedShaderConfig) {
        return;
    }

    // Marked loaded before building: a config that fails is not retried on every frame, only when a new one is set.
    loadedShaderType = requestedShaderConfig;

    auto shaders = ShaderManager::getShader(requestedShaderConfig);
    std::vector<ShaderChainEntry> chain;
    try {
        for (const auto& pass : shaders.passes) chain.push_back(createShaderChainEntry(pass));
    } catch (const std::exception& e) {
        // A shader the driver rejects falls back to the built-in default instead of ending the session.
        for (const auto& entry : chain) glDeleteProgram(entry.gProgram);
        chain.clear();
        if (requestedShaderConfig.type == ShaderManager::Type::SHADER_DEFAULT) throw;
        LOGE("Shader failed (%s); falling back to the default shader", e.what());
        shaders = ShaderManager::getShader({ ShaderManager::Type::SHADER_DEFAULT, { } });
        for (const auto& pass : shaders.passes) chain.push_back(createShaderChainEntry(pass));
    }

    linearTexture = shaders.linearTexture;
    for (const auto& entry : shadersChain) glDeleteProgram(entry.gProgram);
    shadersChain = std::move(chain);

    renderer->setShaders(shaders);
}

Video::ShaderChainEntry Video::createShaderChainEntry(const ShaderManager::Pass& pass) {
    auto shader = ShaderChainEntry { };

    shader.gProgram = createProgram(pass.vertex.data(), pass.fragment.data());
    if (!shader.gProgram) {
        LOGE("Could not create gl program.");
        throw std::runtime_error("Cannot create gl program");
    }

    shader.gvPositionHandle = glGetAttribLocation(shader.gProgram, "vPosition");

    shader.gvCoordinateHandle = glGetAttribLocation(shader.gProgram, "vCoordinate");

    shader.gTextureHandle = glGetUniformLocation(shader.gProgram, "texture");

    shader.gPreviousPassTextureHandle = glGetUniformLocation(shader.gProgram, "previousPass");

    shader.gTextureSizeHandle = glGetUniformLocation(shader.gProgram, "textureSize");

    shader.gScreenDensityHandle = glGetUniformLocation(shader.gProgram, "screenDensity");

    return shader;
}

void Video::setPresetChain(std::optional<PresetChain> chain) {
    requestedPreset = std::move(chain);
    presetDirty = true;
}

void Video::setPresetParameter(const std::string& id, float value) {
    // Not presetDirty: a parameter change updates the live renderer instead of rebuilding it.
    if (requestedPreset) requestedPreset->params[id] = value;
    if (presetRenderer) presetRenderer->setParameter(id, value);
    if (secondaryPresetRenderer) secondaryPresetRenderer->setParameter(id, value);
}

std::optional<std::string> Video::takePresetError() {
    auto e = presetError;
    presetError.reset();
    return e;
}

void Video::updatePresetRenderer() {
    if (!presetDirty) return;
    presetDirty = false;
    presetRenderer.reset();
    secondaryPresetRenderer.reset();
    secondaryPresetFailed = false;
    if (!requestedPreset) return;
    try {
        presetRenderer = makeChainRenderer(*requestedPreset);
        presetRenderer->setPreserveTextureBindings(hasCoreGlState());
    } catch (const std::exception& e) {
        LOGE("Preset chain failed: %s", e.what());
        presetError = e.what();
        requestedPreset.reset();
        presetDirty = true;
    }
}

// A GL core draws inside its video callback and hands back whatever state it left: flycast leaves GL_ARRAY_BUFFER
// bound, which turns the client-side vertex pointers of these passes into offsets into its buffer (nothing shows).
// While alive (and active), this neutralises that state and then restores it, so the core resumes with exactly the
// state it left (GL cores cache their state).
class CoreGlStateGuard {
public:
    // GLES 3.0's minimum GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS: every device has at least these.
    static constexpr unsigned MAX_SAMPLER_UNITS = 32;

    // sampledUnits: the texture units this draw samples (0 up); a sampler bound past them changes nothing it draws.
    CoreGlStateGuard(bool active, unsigned sampledUnits)
        : active(active), units(std::min(sampledUnits, MAX_SAMPLER_UNITS)) {
        if (!active) return;
        scissor = glIsEnabled(GL_SCISSOR_TEST);
        blend = glIsEnabled(GL_BLEND);
        stencil = glIsEnabled(GL_STENCIL_TEST);
        cull = glIsEnabled(GL_CULL_FACE);
        depth = glIsEnabled(GL_DEPTH_TEST);
        glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &arrayBuffer);
        glGetBooleanv(GL_COLOR_WRITEMASK, colorMask);
        // Only a GL core (ES3 framebuffer renderer) can leave a vertex array object bound; a bound VAO would reject
        // the client-side attribute arrays (and the draw would clobber the core's VAO).
        glGetIntegerv(GL_VERTEX_ARRAY_BINDING, &vertexArray);
        // A sampler object bound on a unit overrides the textures' own filtering: Azahar leaves one on unit 0 between
        // frames (paused), and our textures (no mipmaps) then sample black.
        glGetIntegerv(GL_ACTIVE_TEXTURE, &activeTexture);
        for (GLuint unit = 0; unit < units; ++unit) {
            glActiveTexture(GL_TEXTURE0 + unit);
            glGetIntegerv(GL_SAMPLER_BINDING, &samplers[unit]);
            if (samplers[unit] != 0) glBindSampler(unit, 0);
        }
        glActiveTexture(static_cast<GLenum>(activeTexture));

        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_BLEND);
        glDisable(GL_STENCIL_TEST);
        glDisable(GL_CULL_FACE);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
        glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE);
        glBindVertexArray(0);
    }

    ~CoreGlStateGuard() {
        if (!active) return;
        // Re-bind the core's objects only while they still exist: binding a deleted vertex array raises
        // GL_INVALID_OPERATION (and a deleted buffer name would be silently re-created as a fresh, empty buffer).
        auto savedVertexArray = static_cast<GLuint>(vertexArray);
        auto savedArrayBuffer = static_cast<GLuint>(arrayBuffer);
        glBindVertexArray(savedVertexArray != 0 && glIsVertexArray(savedVertexArray) ? savedVertexArray : 0);
        for (GLuint unit = 0; unit < units; ++unit) {
            auto sampler = static_cast<GLuint>(samplers[unit]);
            if (sampler != 0 && glIsSampler(sampler)) glBindSampler(unit, sampler);
        }
        glActiveTexture(static_cast<GLenum>(activeTexture));
        glColorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
        glBindBuffer(GL_ARRAY_BUFFER, savedArrayBuffer != 0 && glIsBuffer(savedArrayBuffer) ? savedArrayBuffer : 0);
        if (scissor) glEnable(GL_SCISSOR_TEST);
        if (blend) glEnable(GL_BLEND);
        if (stencil) glEnable(GL_STENCIL_TEST);
        if (cull) glEnable(GL_CULL_FACE);
        if (depth) glEnable(GL_DEPTH_TEST);  // the draws disable it
    }

    CoreGlStateGuard(const CoreGlStateGuard&) = delete;
    CoreGlStateGuard& operator=(const CoreGlStateGuard&) = delete;

private:
    bool active;
    GLboolean scissor = GL_FALSE, blend = GL_FALSE, stencil = GL_FALSE, cull = GL_FALSE, depth = GL_FALSE;
    GLint arrayBuffer = 0;
    GLboolean colorMask[4] = { GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE };
    GLint vertexArray = 0;
    unsigned units;
    GLint samplers[MAX_SAMPLER_UNITS] = {};
    GLint activeTexture = GL_TEXTURE0;
};

unsigned Video::sampledTextureUnits() const {
    // The built-in chain samples units 0 and 1.
    unsigned units = 2;
    // The chain is (re)built inside this draw, after the guard; it will sample what chainTextureUnits counts. A held
    // picture keeps it pending and the current chains alive (the second surface still draws with them), so both count.
    if (presetDirty && requestedPreset) units = std::max(units, chainTextureUnits(*requestedPreset));
    // The second surface's chain, when not built yet, is built from the main one's preset: the same units.
    if (presetRenderer) units = std::max(units, presetRenderer->textureUnits());
    if (secondaryPresetRenderer) units = std::max(units, secondaryPresetRenderer->textureUnits());
    return units;
}

void Video::renderFrame() {
    CoreGlStateGuard guard(hasCoreGlState(), sampledTextureUnits());
    drawFrame();
    if (pendingFrameRead) {
        const auto r = *pendingFrameRead;
        pendingFrameRead.reset();
        frameReadResult = readFrame(r.left, r.top, r.right, r.bottom, r.width, r.height);
    }
}

void Video::readFrameAfterDraw(float srcLeft, float srcTop, float srcRight, float srcBottom, unsigned width, unsigned height) {
    frameReadResult.reset();
    pendingFrameRead = FrameReadRequest { srcLeft, srcTop, srcRight, srcBottom, width, height };
}

std::optional<std::vector<uint8_t>> Video::takeFrameRead() {
    auto result = std::move(frameReadResult);
    frameReadResult.reset();
    return result;
}

std::vector<uint8_t> Video::readFrame(float srcLeft, float srcTop, float srcRight, float srcBottom, unsigned width,
                                      unsigned height) {
    // A newer read replaces one still waiting for its draw.
    pendingFrameRead.reset();
    const auto texture = (GLuint) renderer->getTexture();
    const auto [storageW, storageH] = renderer->getTextureSize();
    const auto [frameW, frameH] = renderer->lastFrameSize;
    if (texture == 0 || storageW <= 0 || storageH <= 0 || frameW <= 0 || frameH <= 0 || width == 0 || height == 0) return {};
    if (srcRight <= srcLeft || srcBottom <= srcTop) return {};

    CoreGlStateGuard guard(hasCoreGlState(), 1);
    // A GL core may leave a pixel pack buffer bound (glReadPixels would write into it) or its own pack layout.
    GLint packBuffer = 0, rowLength = 0, skipRows = 0, skipPixels = 0, alignment = 4;
    glGetIntegerv(GL_PIXEL_PACK_BUFFER_BINDING, &packBuffer);
    glGetIntegerv(GL_PACK_ROW_LENGTH, &rowLength);
    glGetIntegerv(GL_PACK_SKIP_ROWS, &skipRows);
    glGetIntegerv(GL_PACK_SKIP_PIXELS, &skipPixels);
    glGetIntegerv(GL_PACK_ALIGNMENT, &alignment);

    GLuint target = 0, framebuffer = 0;
    glGenTextures(1, &target);
    glBindTexture(GL_TEXTURE_2D, target);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, (GLsizei) width, (GLsizei) height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glGenFramebuffers(1, &framebuffer);
    glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target, 0);

    std::vector<uint8_t> pixels;
    if (glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) {
        // The frame sits in the bottom-left lastFrameSize texels of its storage; a GL core's rows run bottom up.
        const float scaleX = std::min(1.0F, (float) frameW / (float) storageW);
        const float scaleY = std::min(1.0F, (float) frameH / (float) storageH);
        const bool bottomLeft = videoLayout.isBottomLeftOrigin();
        auto texV = [&](float y) { return (bottomLeft ? 1.0F - y : y) * scaleY; };
        const float u0 = srcLeft * scaleX, u1 = srcRight * scaleX, vTop = texV(srcTop), vBottom = texV(srcBottom);
        // The picture's top row at clip y -1: glReadPixels starts at the bottom row, so the rows come out top first.
        const std::array<float, 12> vertices = { -1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1 };
        const std::array<float, 12> coordinates = { u0, vTop, u1, vTop, u0, vBottom, u0, vBottom, u1, vTop, u1, vBottom };

        // Shrunk: bilinear; enlarged: sharp bilinear, even pixels at a fractional scale; same size: texel for texel.
        const float texelsW = (srcRight - srcLeft) * (float) frameW;
        const float texelsH = (srcBottom - srcTop) * (float) frameH;
        const bool shrinks = texelsW > (float) width + 0.5F || texelsH > (float) height + 0.5F;
        const bool grows = !shrinks && ((float) width > texelsW + 0.5F || (float) height > texelsH + 0.5F);
        const auto& s = grows ? ensurePlainSharpShader() : ensurePlainShader();

        glDisable(GL_DEPTH_TEST);
        glViewport(0, 0, (GLsizei) width, (GLsizei) height);
        glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        glClear(GL_COLOR_BUFFER_BIT);
        // Alpha stays the clear's 1: a frame's padding byte (XRGB8888) is no transparency.
        glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_FALSE);
        glUseProgram(s.gProgram);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, texture);
        const GLint filter = shrinks || grows ? GL_LINEAR : GL_NEAREST;
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
        glUniform1i(s.gTextureHandle, 0);
        glUniform2f(s.gTextureSizeHandle, (float) storageW, (float) storageH);
        glUniform1f(s.gScreenDensityHandle, std::min((float) width / texelsW, (float) height / texelsH));
        glVertexAttribPointer(s.gvPositionHandle, 2, GL_FLOAT, GL_FALSE, 0, vertices.data());
        glEnableVertexAttribArray(s.gvPositionHandle);
        glVertexAttribPointer(s.gvCoordinateHandle, 2, GL_FLOAT, GL_FALSE, 0, coordinates.data());
        glEnableVertexAttribArray(s.gvCoordinateHandle);
        glDrawArrays(GL_TRIANGLES, 0, 6);
        glDisableVertexAttribArray(s.gvPositionHandle);
        glDisableVertexAttribArray(s.gvCoordinateHandle);
        glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE);

        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        glPixelStorei(GL_PACK_ROW_LENGTH, 0);
        glPixelStorei(GL_PACK_SKIP_ROWS, 0);
        glPixelStorei(GL_PACK_SKIP_PIXELS, 0);
        glPixelStorei(GL_PACK_ALIGNMENT, 4);
        pixels.resize((size_t) width * height * 4);
        // Only this read's own error counts, not one a core left unread.
        for (int i = 0; i < 16 && glGetError() != GL_NO_ERROR; ++i) {}
        glReadPixels(0, 0, (GLsizei) width, (GLsizei) height, GL_RGBA, GL_UNSIGNED_BYTE, pixels.data());
        if (glGetError() != GL_NO_ERROR) pixels.clear();
        glBindBuffer(GL_PIXEL_PACK_BUFFER, (GLuint) packBuffer);
        glPixelStorei(GL_PACK_ROW_LENGTH, rowLength);
        glPixelStorei(GL_PACK_SKIP_ROWS, skipRows);
        glPixelStorei(GL_PACK_SKIP_PIXELS, skipPixels);
        glPixelStorei(GL_PACK_ALIGNMENT, alignment);
    } else {
        LOGE("Frame read: framebuffer %d x %d incomplete", width, height);
    }

    glBindTexture(GL_TEXTURE_2D, 0);
    glUseProgram(0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glDeleteFramebuffers(1, &framebuffer);
    glDeleteTextures(1, &target);
    glViewport(0, 0, videoLayout.getScreenWidth(), videoLayout.getScreenHeight());
    // The frame texture's filter was set here: the next draw sets its own again.
    frameFilter.invalidate();
    return pixels;
}

void Video::drawFrame() {
    glDisable(GL_DEPTH_TEST);

    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
    glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

    // Composed even while held: the second display draws the composed frame with main covered.
    composeFrame();

    // Built even while held: the second display draws with these programs, and a shader picked from the menu must
    // reach it while main stays covered.
    updateProgram();
    updatePresetRenderer();

    // Not placed yet: black, as the surface was, rather than the picture somewhere it is about to leave.
    if (pictureHeld) return;
    // Set per draw, not only when a renderer (re)creates its texture: a paused frame and a GL core's
    // framebuffer keep their texture, and a sharpness change must still show on them.
    // Bind on unit 0: a GL core may leave another unit active with its own texture bound, and it caches
    // those bindings. Unit 0 is rebound and cleared by the pass loop below anyway.
    GLint filter = linearTexture ? GL_LINEAR : GL_NEAREST;
    frameFilter.invalidate();
    setFrameFilter(filter);

    drawPicture();
    frameCount++;
}

void Video::drawPicture() {
    if (!videoLayout.getRegionQuads().empty()) {
        renderRegions(videoLayout, presetRenderer.get(), mainCrops);
        return;
    }

    if (presetRenderer && composing()) {
        RegionQuad whole{ videoLayout.getForegroundVertices(), videoLayout.getTextureCoordinates(), true, 1.0F, 1.0F, 1.0F };
        quadScratch.clear();
        appendComposition(whole, quadScratch);
        renderQuads(quadScratch, videoLayout, presetRenderer.get(), mainCrops);
        return;
    }

    // A picture drawn above native size (setShaderSourceScale) goes the regions' way, which shrinks it for the preset.
    if (presetRenderer && sourceScale() > 1) {
        quadScratch.clear();
        quadScratch.push_back(RegionQuad{ videoLayout.getForegroundVertices(), videoLayout.getTextureCoordinates(), true, 1.0F, 1.0F, 1.0F });
        renderQuads(quadScratch, videoLayout, presetRenderer.get(), mainCrops);
        return;
    }

    if (presetRenderer) {
        presetRenderer->render(
            frameTexture(), (unsigned) getTextureStorageWidth(), (unsigned) getTextureStorageHeight(),
            (unsigned) getTextureWidth(), (unsigned) getTextureHeight(),
            frameCoordinates(videoLayout.getTextureCoordinates()), videoLayout.getForegroundVertices(),
            videoLayout.getFramebufferVertices(), videoLayout.getScreenWidth(), videoLayout.getScreenHeight(),
            linearTexture, frameCount, videoLayout.isBottomLeftOrigin(), 0);
        return;
    }

    drawBuiltInChain(videoLayout.getForegroundVertices(), frameCoordinates(videoLayout.getTextureCoordinates()),
                     videoLayout.getScreenWidth(), videoLayout.getScreenHeight());
}

void Video::renderRegions(VideoLayout& layout, ChainRenderer* preset, std::vector<RegionCrop>& crops) {
    quadScratch.clear();
    for (const auto& quad : layout.getRegionQuads()) {
        if (quad.shaded && preset && composing() && quad.srcWidth > 0.999F && quad.srcHeight > 0.999F) {
            appendComposition(quad, quadScratch);
        } else {
            quadScratch.push_back(quad);
        }
    }
    renderQuads(quadScratch, layout, preset, crops);
}

void Video::appendComposition(const RegionQuad& whole, std::vector<RegionQuad>& out) const {
    // The whole composed frame drawn as one quad, cut into its screens: each part's place in the frame is found on the
    // quad through its texture coordinates, so a rotated picture is cut the same way. The composed texture keeps the
    // core frame's row order: with a bottom-left origin its row 0 is the picture's bottom row.
    const auto [u0, u1, v0, v1] = uvBounds(whole.coordinates);
    if (u1 <= u0 || v1 <= v0) { out.push_back(whole); return; }
    // Corners of the frame on screen: (0,0), (1,0) and (0,1) of the frame give the frame -> vertex map.
    std::array<float, 2> p00{}, p10{}, p01{};
    bool f00 = false, f10 = false, f01 = false;
    for (size_t i = 0; i < whole.coordinates.size(); i += 2) {
        const bool left = whole.coordinates[i] == u0, top = whole.coordinates[i + 1] == v0;
        const bool right = whole.coordinates[i] == u1, bottom = whole.coordinates[i + 1] == v1;
        const std::array<float, 2> at = { whole.vertices[i], whole.vertices[i + 1] };
        if (left && top) { p00 = at; f00 = true; }
        if (right && top) { p10 = at; f10 = true; }
        if (left && bottom) { p01 = at; f01 = true; }
    }
    if (!f00 || !f10 || !f01) { out.push_back(whole); return; }
    const bool bottomLeft = videoLayout.isBottomLeftOrigin();
    for (const auto& part : compositionParts) {
        const float top = bottomLeft ? 1.0F - part.dstBottom : part.dstTop;
        const float bottom = bottomLeft ? 1.0F - part.dstTop : part.dstBottom;
        RegionQuad q = whole;
        for (size_t i = 0; i < whole.coordinates.size(); i += 2) {
            const float fx = (whole.coordinates[i] - u0) / (u1 - u0);
            const float fy = (whole.coordinates[i + 1] - v0) / (v1 - v0);
            const float x = part.dstLeft + fx * (part.dstRight - part.dstLeft);
            const float y = top + fy * (bottom - top);
            q.vertices[i] = p00[0] + x * (p10[0] - p00[0]) + y * (p01[0] - p00[0]);
            q.vertices[i + 1] = p00[1] + x * (p10[1] - p00[1]) + y * (p01[1] - p00[1]);
            q.coordinates[i] = u0 + x * (u1 - u0);
            q.coordinates[i + 1] = v0 + y * (v1 - v0);
        }
        q.shaded = part.shaded;
        q.srcWidth = whole.srcWidth * (part.dstRight - part.dstLeft);
        q.srcHeight = whole.srcHeight * (part.dstBottom - part.dstTop);
        out.push_back(q);
    }
}

void Video::renderQuads(const std::vector<RegionQuad>& quads, VideoLayout& layout, ChainRenderer* preset,
                        std::vector<RegionCrop>& crops) {
    auto screenW = (unsigned) layout.getScreenWidth();
    auto screenH = (unsigned) layout.getScreenHeight();
    auto texW = (unsigned) getTextureWidth();
    auto texH = (unsigned) getTextureHeight();
    if (crops.size() < quads.size()) crops.resize(quads.size());
    for (size_t index = 0; index < quads.size(); ++index) {
        const auto& quad = quads[index];
        if (!quad.shaded) {
            drawPlain(quad, screenW, screenH);
        } else if (preset) {
            // One chain serves every shaded region in turn, each under its own slot (a slang chain keeps every
            // region's past frames apart). A region that is part of the frame (one DS / 3DS screen) is copied into its
            // own texture first: presets place their effect from
            // texture coordinate 0 (crt-geom's curvature, a mask's edges) and later passes sample Original whole, so
            // each screen gets the effect as if it were the frame.
            auto frameW = (unsigned) std::lround(quad.srcWidth * (float) texW);
            auto frameH = (unsigned) std::lround(quad.srcHeight * (float) texH);
            const auto scale = (unsigned) sourceScale();
            const bool shrink = scale > 1 && frameW >= scale && frameH >= scale;
            if (shrink) {
                frameW = (unsigned) std::lround((float) frameW / (float) scale);
                frameH = (unsigned) std::lround((float) frameH / (float) scale);
            }
            auto coordinates = frameCoordinates(quad.coordinates);
            if (frameW > 0 && frameH > 0 && (shrink || quad.srcWidth < 0.999F || quad.srcHeight < 0.999F)) {
                GLuint cropped = cropRegion(crops[index], coordinates, frameW, frameH);
                const auto [u0, u1, v0, v1] = uvBounds(coordinates);
                for (size_t i = 0; i < coordinates.size(); i += 2) {
                    coordinates[i] = u1 > u0 ? (coordinates[i] - u0) / (u1 - u0) : 0.0F;
                    coordinates[i + 1] = v1 > v0 ? (coordinates[i + 1] - v0) / (v1 - v0) : 0.0F;
                }
                preset->render(cropped, frameW, frameH, frameW, frameH, coordinates, quad.vertices,
                               layout.getFramebufferVertices(), (int) screenW, (int) screenH, linearTexture, frameCount,
                               videoLayout.isBottomLeftOrigin(), (unsigned) index);
            } else {
                preset->render(
                    frameTexture(), (unsigned) getTextureStorageWidth(), (unsigned) getTextureStorageHeight(),
                    frameW, frameH, coordinates, quad.vertices, layout.getFramebufferVertices(),
                    (int) screenW, (int) screenH, linearTexture, frameCount,
                    videoLayout.isBottomLeftOrigin(), (unsigned) index);
                frameFilter.invalidate();   // its first pass sets the filter of the texture it samples
            }
        } else {
            // Built-in shaders: single-pass ones (all the app uses) draw each region exactly; the
            // multi-pass upscalers are not region-aware.
            // A downscaled region samples linearly whatever the sharpness; put back after, as drawPlain does.
            bool down = regionDownscales(quad, (float) texW, (float) texH, (float) screenW, (float) screenH);
            GLint filter = (linearTexture || down) ? GL_LINEAR : GL_NEAREST;
            setFrameFilter(filter);
            drawBuiltInChain(quad.vertices, frameCoordinates(quad.coordinates), screenW, screenH);
        }
    }
    GLint filter = linearTexture ? GL_LINEAR : GL_NEAREST;
    setFrameFilter(filter);
}

void Video::setFrameFilter(GLint filter) {
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, frameTexture());
    applyFrameFilter(filter);
    glBindTexture(GL_TEXTURE_2D, 0);
}

void Video::applyFrameFilter(GLint filter) {
    if (!frameFilter.needsSet(frameTexture(), filter)) return;
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
}

void Video::drawBuiltInChain(const std::array<float, 12>& vertices, const std::array<float, 12>& coordinates,
                             unsigned screenWidth, unsigned screenHeight) {
    for (int i = 0; i < shadersChain.size(); ++i) {
        auto shader = shadersChain[i];
        auto passData = renderer->getPassData(i);
        auto isLastPass = i == shadersChain.size() - 1;

        glBindFramebuffer(GL_FRAMEBUFFER, passData.framebuffer.value_or(0));

        glViewport(
            0,
            0,
            passData.width.value_or(screenWidth),
            passData.height.value_or(screenHeight)
        );

        glUseProgram(shader.gProgram);

        const auto& passVertices = isLastPass ? vertices : videoLayout.getFramebufferVertices();
        glVertexAttribPointer(shader.gvPositionHandle, 2, GL_FLOAT, GL_FALSE, 0, passVertices.data());
        glEnableVertexAttribArray(shader.gvPositionHandle);

        glVertexAttribPointer(shader.gvCoordinateHandle, 2, GL_FLOAT, GL_FALSE, 0, coordinates.data());
        glEnableVertexAttribArray(shader.gvCoordinateHandle);

        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, frameTexture());
        glUniform1i(shader.gTextureHandle, 0);

        if (shader.gPreviousPassTextureHandle != -1 && passData.texture.has_value()) {
            glActiveTexture(GL_TEXTURE0 + 1);
            glBindTexture(GL_TEXTURE_2D, passData.texture.value());
            glUniform1i(shader.gPreviousPassTextureHandle, 1);
        }

        glUniform2f(shader.gTextureSizeHandle, getTextureStorageWidth(), getTextureStorageHeight());

        // Screen px per frame px of the picture this draws (its own box, not the whole surface): what the sharp
        // shader's blend band is sized by.
        glUniform1f(shader.gScreenDensityHandle, pictureDensity(vertices, coordinates, screenWidth, screenHeight));

        glDrawArrays(GL_TRIANGLES, 0, 6);

        glDisableVertexAttribArray(shader.gvPositionHandle);
        glDisableVertexAttribArray(shader.gvCoordinateHandle);

        if (shader.gPreviousPassTextureHandle != -1 && passData.texture.has_value()) {
            glActiveTexture(GL_TEXTURE0 + 1);
            glBindTexture(GL_TEXTURE_2D, 0);
        }
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D, 0);

        glUseProgram(0);
    }
}

GLuint Video::cropRegion(RegionCrop& crop, const std::array<float, 12>& coordinates, unsigned width, unsigned height) {
    if (crop.width != width || crop.height != height || crop.texture == 0) {
        if (crop.framebuffer) glDeleteFramebuffers(1, &crop.framebuffer);
        if (crop.texture) glDeleteTextures(1, &crop.texture);
        glGenTextures(1, &crop.texture);
        glBindTexture(GL_TEXTURE_2D, crop.texture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, (GLsizei) width, (GLsizei) height, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glGenFramebuffers(1, &crop.framebuffer);
        glBindFramebuffer(GL_FRAMEBUFFER, crop.framebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, crop.texture, 0);
        crop.width = width;
        crop.height = height;
    }
    const auto& s = ensurePlainShader();
    const auto [u0, u1, v0, v1] = uvBounds(coordinates);
    // Texel row order kept: the crop's row 0 is the region's first row in the source texture.
    const std::array<float, 12> vertices = { -1, -1, 1, -1, -1, 1, -1, 1, 1, -1, 1, 1 };
    const std::array<float, 12> source = { u0, v0, u1, v0, u0, v1, u0, v1, u1, v0, u1, v1 };
    glBindFramebuffer(GL_FRAMEBUFFER, crop.framebuffer);
    glViewport(0, 0, (GLsizei) width, (GLsizei) height);
    glUseProgram(s.gProgram);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, frameTexture());
    // Shrunk to native (setShaderSourceScale): linear, so at 2x each native pixel is the mean of its four.
    const float srcW = (u1 - u0) * (float) getTextureStorageWidth();
    const float srcH = (v1 - v0) * (float) getTextureStorageHeight();
    applyFrameFilter(srcW > (float) width + 0.5F || srcH > (float) height + 0.5F ? GL_LINEAR : GL_NEAREST);
    glUniform1i(s.gTextureHandle, 0);
    glUniform2f(s.gTextureSizeHandle, (float) getTextureStorageWidth(), (float) getTextureStorageHeight());
    glUniform1f(s.gScreenDensityHandle, 1.0F);
    glVertexAttribPointer(s.gvPositionHandle, 2, GL_FLOAT, GL_FALSE, 0, vertices.data());
    glEnableVertexAttribArray(s.gvPositionHandle);
    glVertexAttribPointer(s.gvCoordinateHandle, 2, GL_FLOAT, GL_FALSE, 0, source.data());
    glEnableVertexAttribArray(s.gvCoordinateHandle);
    glDrawArrays(GL_TRIANGLES, 0, 6);
    glDisableVertexAttribArray(s.gvPositionHandle);
    glDisableVertexAttribArray(s.gvCoordinateHandle);
    glBindTexture(GL_TEXTURE_2D, 0);
    glUseProgram(0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    return crop.texture;
}

void Video::releaseCrops() {
    for (auto* crops : { &mainCrops, &secondaryCrops }) {
        for (auto& c : *crops) {
            if (c.framebuffer) glDeleteFramebuffers(1, &c.framebuffer);
            if (c.texture) glDeleteTextures(1, &c.texture);
        }
        crops->clear();
    }
}

const Video::ShaderChainEntry& Video::ensurePlainShader() {
    if (!plainShader) {
        auto chain = ShaderManager::getShader({ ShaderManager::Type::SHADER_DEFAULT, { { "LINEAR", "0" } } });
        plainShader = createShaderChainEntry(chain.passes.front());
    }
    return *plainShader;
}

const Video::ShaderChainEntry& Video::ensurePlainSharpShader() {
    if (!plainSharpShader) {
        auto chain = ShaderManager::getShader({ ShaderManager::Type::SHADER_SHARP, { } });
        plainSharpShader = createShaderChainEntry(chain.passes.front());
    }
    return *plainSharpShader;
}

void Video::drawPlain(const RegionQuad& quad, unsigned screenWidth, unsigned screenHeight) {
    bool down = regionDownscales(quad, getTextureWidth(), getTextureHeight(), (float) screenWidth, (float) screenHeight);
    // Upscaled while the view's shader is Sharp: sharp bilinear too, so a fractional scale draws even pixels.
    bool sharp = !down && loadedShaderType.has_value() && loadedShaderType->type == ShaderManager::Type::SHADER_SHARP;
    const auto& s = sharp ? ensurePlainSharpShader() : ensurePlainShader();

    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, (GLsizei) screenWidth, (GLsizei) screenHeight);
    glUseProgram(s.gProgram);

    glVertexAttribPointer(s.gvPositionHandle, 2, GL_FLOAT, GL_FALSE, 0, quad.vertices.data());
    glEnableVertexAttribArray(s.gvPositionHandle);
    auto coordinates = frameCoordinates(quad.coordinates);
    glVertexAttribPointer(s.gvCoordinateHandle, 2, GL_FLOAT, GL_FALSE, 0, coordinates.data());
    glEnableVertexAttribArray(s.gvCoordinateHandle);

    // The unshaded screen samples nearest, or linearly when it is downscaled or drawn sharp bilinear; the sharpness
    // the other regions use is put back afterwards.
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, frameTexture());
    GLint plainFilter = (down || sharp) ? GL_LINEAR : GL_NEAREST;
    applyFrameFilter(plainFilter);
    glUniform1i(s.gTextureHandle, 0);
    glUniform2f(s.gTextureSizeHandle, getTextureStorageWidth(), getTextureStorageHeight());
    glUniform1f(s.gScreenDensityHandle, pictureDensity(quad.vertices, coordinates, screenWidth, screenHeight));

    // A translucent region (the inset) is blended over what the regions before it drew. Only the blend state is
    // touched, and put back as found: a GL core caches its own.
    bool translucent = quad.alpha < 1.0F;
    GLboolean blend = GL_FALSE;
    GLint blendSrcRgb = GL_ONE, blendDstRgb = GL_ZERO, blendSrcAlpha = GL_ONE, blendDstAlpha = GL_ZERO;
    GLint blendEquationRgb = GL_FUNC_ADD, blendEquationAlpha = GL_FUNC_ADD;
    GLfloat blendColor[4] = { 0.0F, 0.0F, 0.0F, 0.0F };
    if (translucent) {
        blend = glIsEnabled(GL_BLEND);
        glGetIntegerv(GL_BLEND_SRC_RGB, &blendSrcRgb);
        glGetIntegerv(GL_BLEND_DST_RGB, &blendDstRgb);
        glGetIntegerv(GL_BLEND_SRC_ALPHA, &blendSrcAlpha);
        glGetIntegerv(GL_BLEND_DST_ALPHA, &blendDstAlpha);
        glGetFloatv(GL_BLEND_COLOR, blendColor);
        glGetIntegerv(GL_BLEND_EQUATION_RGB, &blendEquationRgb);
        glGetIntegerv(GL_BLEND_EQUATION_ALPHA, &blendEquationAlpha);
        glEnable(GL_BLEND);
        glBlendEquation(GL_FUNC_ADD);
        glBlendColor(0.0F, 0.0F, 0.0F, quad.alpha);
        glBlendFunc(GL_CONSTANT_ALPHA, GL_ONE_MINUS_CONSTANT_ALPHA);
    }

    glDrawArrays(GL_TRIANGLES, 0, 6);

    if (translucent) {
        glBlendColor(blendColor[0], blendColor[1], blendColor[2], blendColor[3]);
        glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        glBlendEquationSeparate(blendEquationRgb, blendEquationAlpha);
        if (!blend) glDisable(GL_BLEND);
    }

    glDisableVertexAttribArray(s.gvPositionHandle);
    glDisableVertexAttribArray(s.gvCoordinateHandle);
    applyFrameFilter(linearTexture ? GL_LINEAR : GL_NEAREST);
    glBindTexture(GL_TEXTURE_2D, 0);
    glUseProgram(0);
}

void Video::updateScreenRegions(std::vector<ScreenRegion> regions) {
    videoLayout.updateScreenRegions(std::move(regions));
}

void Video::updateSecondaryRegions(std::vector<ScreenRegion> regions) {
    secondaryLayout.updateScreenRegions(std::move(regions));
}

void Video::updateSecondaryPresetRenderer() {
    if (!presetRenderer || secondaryPresetRenderer || secondaryPresetFailed || !requestedPreset) return;
    try {
        secondaryPresetRenderer = makeChainRenderer(*requestedPreset);
        secondaryPresetRenderer->setPreserveTextureBindings(hasCoreGlState());
    } catch (const std::exception& e) {
        // The main chain built from the same source, so this is unexpected; the second surface then draws its shaded
        // regions with the built-in shader. Not reported as presetError: that belongs to the main chain.
        LOGE("Secondary preset chain failed: %s", e.what());
        secondaryPresetFailed = true;
    }
}

void Video::renderSecondary(unsigned width, unsigned height) {
    if (width == 0 || height == 0) return;
    if ((unsigned) secondaryLayout.getScreenWidth() != width || (unsigned) secondaryLayout.getScreenHeight() != height) {
        secondaryLayout.updateScreenSize(width, height);
    }

    CoreGlStateGuard guard(hasCoreGlState(), sampledTextureUnits());

    glDisable(GL_DEPTH_TEST);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, (GLsizei) width, (GLsizei) height);
    glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
    glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

    // Nothing to sample before the core's first frame, nor before the main draw built the built-in shader.
    if (secondaryLayout.getRegionQuads().empty() || shadersChain.empty()) return;
    if (getTextureWidth() <= 0.0F || getTextureHeight() <= 0.0F) return;

    updateSecondaryPresetRenderer();
    frameFilter.invalidate();
    renderRegions(secondaryLayout, secondaryPresetRenderer.get(), secondaryCrops);
}

void Video::setComposition(int width, int height, std::vector<ScreenRegion> parts) {
    compositionWidth = width;
    compositionHeight = height;
    compositionParts = std::move(parts);
    // The layout fits the frame it draws: the composed one while composing, the core's again after.
    if (composing()) {
        videoLayout.updateContentSize((unsigned) compositionWidth, (unsigned) compositionHeight);
        videoLayout.updateAspectRatio((float) compositionWidth / (float) compositionHeight);
    } else if (coreContentWidth > 0 && coreContentHeight > 0) {
        videoLayout.updateContentSize(coreContentWidth, coreContentHeight);
        if (coreAspectRatio > 0.0F) videoLayout.updateAspectRatio(coreAspectRatio);
    }
}

std::pair<float, float> Video::mapCompositionPoint(float x, float y) const {
    if (!composing() || x < 0.0F || y < 0.0F) return { x, y };
    for (auto it = compositionParts.rbegin(); it != compositionParts.rend(); ++it) {
        const auto& p = *it;
        if (x < p.dstLeft || x > p.dstRight || y < p.dstTop || y > p.dstBottom) continue;
        const float w = p.dstRight - p.dstLeft;
        const float h = p.dstBottom - p.dstTop;
        if (!p.touch || w <= 0.0F || h <= 0.0F) break;
        return { p.srcLeft + (x - p.dstLeft) / w * (p.srcRight - p.srcLeft), p.srcTop + (y - p.dstTop) / h * (p.srcBottom - p.srcTop) };
    }
    return { -10.0F, -10.0F };
}

GLuint Video::frameTexture() {
    return composing() && compositionTexture != 0 ? compositionTexture : renderer->getTexture();
}

void Video::releaseComposition() {
    if (compositionFramebuffer) glDeleteFramebuffers(1, &compositionFramebuffer);
    if (compositionTexture) glDeleteTextures(1, &compositionTexture);
    compositionFramebuffer = 0;
    compositionTexture = 0;
    compositionTextureWidth = 0;
    compositionTextureHeight = 0;
}

void Video::composeFrame() {
    if (!composing()) return;
    if (compositionTextureWidth != compositionWidth || compositionTextureHeight != compositionHeight) {
        releaseComposition();
        glGenTextures(1, &compositionTexture);
        glBindTexture(GL_TEXTURE_2D, compositionTexture);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, compositionWidth, compositionHeight, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glGenFramebuffers(1, &compositionFramebuffer);
        glBindFramebuffer(GL_FRAMEBUFFER, compositionFramebuffer);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, compositionTexture, 0);
        compositionTextureWidth = compositionWidth;
        compositionTextureHeight = compositionHeight;
    }
    const auto& s = ensurePlainShader();

    glBindFramebuffer(GL_FRAMEBUFFER, compositionFramebuffer);
    glViewport(0, 0, compositionWidth, compositionHeight);
    glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
    glClear(GL_COLOR_BUFFER_BIT);
    glUseProgram(s.gProgram);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, renderer->getTexture());
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
    glUniform1i(s.gTextureHandle, 0);
    glUniform2f(s.gTextureSizeHandle, (float) renderer->getTextureSize().first, (float) renderer->getTextureSize().second);
    glUniform1f(s.gScreenDensityHandle, 1.0F);

    // The core frame sits in the bottom-left lastFrameSize texels of its storage (frameCoordinates' rule, for the core).
    const float storageW = (float) renderer->getTextureSize().first;
    const float storageH = (float) renderer->getTextureSize().second;
    const float scaleX = storageW > 0.0F ? std::min(1.0F, renderer->lastFrameSize.first / storageW) : 1.0F;
    const float scaleY = storageH > 0.0F ? std::min(1.0F, renderer->lastFrameSize.second / storageH) : 1.0F;
    const bool bottomLeft = videoLayout.isBottomLeftOrigin();
    for (const auto& part : compositionParts) {
        RegionQuad quad = buildRegionQuad(part, 0.0F, 0.0F, 1.0F, 1.0F, bottomLeft);
        // The composed frame keeps the core frame's row order, so later draws sample it as they sample the core's.
        if (!bottomLeft) for (size_t i = 1; i < quad.vertices.size(); i += 2) quad.vertices[i] = -quad.vertices[i];
        for (size_t i = 0; i < quad.coordinates.size(); i += 2) {
            quad.coordinates[i] *= scaleX;
            quad.coordinates[i + 1] *= scaleY;
        }
        glVertexAttribPointer(s.gvPositionHandle, 2, GL_FLOAT, GL_FALSE, 0, quad.vertices.data());
        glEnableVertexAttribArray(s.gvPositionHandle);
        glVertexAttribPointer(s.gvCoordinateHandle, 2, GL_FLOAT, GL_FALSE, 0, quad.coordinates.data());
        glEnableVertexAttribArray(s.gvCoordinateHandle);
        glDrawArrays(GL_TRIANGLES, 0, 6);
    }
    glDisableVertexAttribArray(s.gvPositionHandle);
    glDisableVertexAttribArray(s.gvCoordinateHandle);
    glBindTexture(GL_TEXTURE_2D, 0);
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glViewport(0, 0, videoLayout.getScreenWidth(), videoLayout.getScreenHeight());
}

float Video::pictureDensity(const std::array<float, 12>& vertices, const std::array<float, 12>& coordinates,
                           unsigned screenWidth, unsigned screenHeight) {
    auto box = foregroundRect(vertices, (int) screenWidth, (int) screenHeight);
    const auto [minU, maxU, minV, maxV] = uvBounds(coordinates);
    float texelsX = (maxU - minU) * getTextureStorageWidth();
    float texelsY = (maxV - minV) * getTextureStorageHeight();
    if (texelsX <= 0.0F || texelsY <= 0.0F) return getScreenDensity((float) screenWidth, (float) screenHeight);
    return std::min((float) box[2] / texelsX, (float) box[3] / texelsY);
}

float Video::getScreenDensity(float screenWidth, float screenHeight) {
    return std::min(screenWidth / getTextureWidth(), screenHeight / getTextureHeight());
}

int Video::sourceScale() {
    const auto frameHeight = (int) renderer->lastFrameSize.second;
    if (shaderSourceFrameHeight <= 0 || frameHeight <= 0 || frameHeight == shaderSourceFrameHeight) return shaderSourceScale;
    const auto scale = (int) std::lround((double) shaderSourceScale * frameHeight / shaderSourceFrameHeight);
    return scale < 1 ? 1 : scale;
}

float Video::getTextureWidth() {
    if (composing()) return (float) compositionWidth;
    return renderer->lastFrameSize.first;
}

float Video::getTextureHeight() {
    if (composing()) return (float) compositionHeight;
    return renderer->lastFrameSize.second;
}

float Video::getTextureStorageWidth() {
    if (composing()) return (float) compositionWidth;
    return renderer->getTextureSize().first;
}

float Video::getTextureStorageHeight() {
    if (composing()) return (float) compositionHeight;
    return renderer->getTextureSize().second;
}

std::array<float, 12> Video::frameCoordinates(const std::array<float, 12>& coordinates) {
    // A GL core draws its frame into the bottom-left width x height texels of a framebuffer sized to the largest
    // frame it has delivered (at least its base geometry, clamped to the GPU limit; not libretro's max_width x
    // max_height), so sampling the whole texture would show the frame shrunk into a corner. Both origins agree: texel row 0 is the frame's first row in memory either way.
    float storageW = getTextureStorageWidth();
    float storageH = getTextureStorageHeight();
    float scaleX = storageW > 0.0F ? std::min(1.0F, getTextureWidth() / storageW) : 1.0F;
    float scaleY = storageH > 0.0F ? std::min(1.0F, getTextureHeight() / storageH) : 1.0F;
    if (scaleX <= 0.0F || scaleY <= 0.0F) return coordinates;  // no frame yet
    std::array<float, 12> result = coordinates;
    for (size_t i = 0; i < result.size(); i += 2) {
        result[i] *= scaleX;
        result[i + 1] *= scaleY;
    }
    return result;
}

void Video::onNewFrame(const void *data, unsigned width, unsigned height, size_t pitch) {
    if (data != nullptr) {
        renderer->onNewFrame(data, width, height, pitch);
    }
}

void Video::setExternalFrame(AHardwareBuffer* buffer, uint64_t id, unsigned width, unsigned height, int syncFd,
                             unsigned liveBuffers, uint64_t oldestLiveId) {
    if (ahbRenderer == nullptr) {
        if (syncFd >= 0) close(syncFd);
        return;
    }
    ahbRenderer->setFrame(buffer, id, width, height, syncFd, liveBuffers, oldestLiveId);
}

bool Video::takeExternalImportFailure() {
    return ahbRenderer != nullptr && ahbRenderer->takeImportFailure();
}

void Video::updateScreenSize(unsigned width, unsigned height) {
    videoLayout.updateScreenSize(width, height);
}

void Video::updateViewportSize(Rect viewportRect) {
    videoLayout.updateViewportSize(viewportRect);
}

void Video::updateRendererSize(unsigned int width, unsigned int height) {
    LOGD("Updating renderer size: %d x %d", width, height);
    renderer->updateRenderedResolution(width, height);
    updateContentSize(width, height);
}

void Video::updateScaleMode(unsigned int scaleMode) {
    videoLayout.updateScaleMode(scaleMode);
}

void Video::setPictureHeld(bool held) {
    if (pictureHeld == held) return;
    pictureHeld = held;
}

void Video::updateScreenOffset(float x, float y) {
    videoLayout.updateScreenOffset(x, y);
}

void Video::updateContentSize(unsigned width, unsigned height) {
    coreContentWidth = width;
    coreContentHeight = height;
    if (!composing()) videoLayout.updateContentSize(width, height);
}

void Video::updateRotation(float rotation) {
    videoLayout.updateRotation(rotation);
    secondaryLayout.updateRotation(rotation);
}

Video::Video(
    RenderingOptions renderingOptions,
    ShaderManager::Config shaderConfig,
    bool bottomLeftOrigin,
    float rotation,
    Rect viewportRect
) :
    requestedShaderConfig(std::move(shaderConfig)),
    videoLayout(bottomLeftOrigin, rotation, viewportRect),
    secondaryLayout(bottomLeftOrigin, rotation, Rect(0.0F, 0.0F, 1.0F, 1.0F)) {

    glContext = eglGetCurrentContext();

    printGLString("Version", GL_VERSION);
    printGLString("Vendor", GL_VENDOR);
    printGLString("Renderer", GL_RENDERER);
    printGLString("Extensions", GL_EXTENSIONS);
    gldebug::install();

    LOGI("Initializing graphics");

    glViewport(0, 0, videoLayout.getScreenWidth(), videoLayout.getScreenHeight());

    glUseProgram(0);

    initializeRenderer(renderingOptions);
}

Video::~Video() {
    if (glContext != EGL_NO_CONTEXT && eglGetCurrentContext() == glContext) {
        for (const auto& entry : shadersChain) glDeleteProgram(entry.gProgram);
        if (plainShader) glDeleteProgram(plainShader->gProgram);
        if (plainSharpShader) glDeleteProgram(plainSharpShader->gProgram);
        if (renderer) renderer->releaseGlObjects();
        releaseComposition();
        releaseCrops();
    } else {
        if (renderer) renderer->abandonGlObjects();
        if (presetRenderer) presetRenderer->abandonGlObjects();
        if (secondaryPresetRenderer) secondaryPresetRenderer->abandonGlObjects();
    }
    // Destroyed after the checks above: a chain deletes its objects in its destructor unless abandoned.
    presetRenderer.reset();
    secondaryPresetRenderer.reset();
}

void Video::updateShaderType(ShaderManager::Config shaderConfig) {
    requestedShaderConfig = std::move(shaderConfig);
}

void Video::initializeRenderer(RenderingOptions renderingOptions) {
    auto shaders = ShaderManager::getShader(requestedShaderConfig);

    if (renderingOptions.vulkanBridge) {
        auto ahb = std::make_unique<AhbRenderer>(std::move(shaders));
        ahbRenderer = ahb.get();
        renderer = std::move(ahb);
    } else if (renderingOptions.hardwareAccelerated) {
        renderer = std::make_unique<FramebufferRenderer>(
            renderingOptions.width,
            renderingOptions.height,
            renderingOptions.useDepth,
            renderingOptions.useStencil,
            std::move(shaders)
        );
    } else {
        renderer = std::make_unique<ImageRendererES3>();
    }

    renderer->setPixelFormat(renderingOptions.pixelFormat);
    updateProgram();
}

void Video::updateAspectRatio(float aspectRatio) {
    coreAspectRatio = aspectRatio;
    if (!composing()) videoLayout.updateAspectRatio(aspectRatio);
}

} //namespace libretrodroid
