/*
 *     Copyright (C) 2025  Filippo Scognamiglio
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

#include "videolayout.h"
#include "log.h"

#include <algorithm>
#include <cmath>
#include <limits>
#include <utility>

namespace libretrodroid {

VideoLayout::VideoLayout(bool bottomLeftOrigin, float rotation, Rect viewportRect) :
    bottomLeftOrigin(bottomLeftOrigin),
    rotation(rotation),
    viewportRect(viewportRect)
{
    updateBuffers();
}

void VideoLayout::updateBuffers() {
    updateForegroundVertices();
    updateRegionQuads();
}

void VideoLayout::updateForegroundVertices() {
    float cosTheta = cos(-rotation);
    float sinTheta = sin(-rotation);

    LOGD(
        "Computing foreground vertices from screen (%d x %d), aspect ratio (%f) with rotation (%f radians)",
        screenWidth,
        screenHeight,
        aspectRatio,
        rotation
    );

    float screenW = screenWidth * viewportRect.getWidth();
    float screenH = screenHeight * viewportRect.getHeight();
    float screenAspect = screenW / screenH;
    float contentAspect = aspectRatio;

    float scaleX = viewportRect.getWidth();
    float scaleY = viewportRect.getHeight();

    // INTEGER: the largest whole multiple of the core's base size that fits the viewport (square pixels),
    // measured after a quarter-turn rotation swaps its sides. 0 = doesn't fit or unknown: use FIT.
    bool sideways = std::fabs(std::sin(rotation)) > 0.5F;
    float pixelW = (float) (sideways ? contentHeight : contentWidth);
    float pixelH = (float) (sideways ? contentWidth : contentHeight);
    float integerScale = 0.0F;
    if (scaleMode == SCALE_MODE_INTEGER && pixelW > 0.0F && pixelH > 0.0F && screenW > 0.0F && screenH > 0.0F) {
        // Tiny epsilon guards exact-fit normalized viewports (e.g. 959.99994 / 160 = 5.9999996) from snapping down.
        integerScale = std::floor(std::min(screenW / pixelW, screenH / pixelH) + 1e-4F);
    }

    if (scaleMode == SCALE_MODE_STRETCH) {
        // Fill the viewport: scaleX/scaleY already cover it.
    } else if (integerScale >= 1.0F) {
        scaleX = integerScale * pixelW / (float) screenWidth;
        scaleY = integerScale * pixelH / (float) screenHeight;
    } else if (contentAspect > screenAspect) {
        scaleY *= screenAspect / contentAspect;
    } else {
        scaleX *= contentAspect / screenAspect;
    }

    float viewportXOffset = (viewportRect.getX() * 2.0f) - (1.0F - viewportRect.getWidth());
    float viewportYOffset = (viewportRect.getY() * 2.0f) - (1.0F - viewportRect.getHeight());

    // Screen offset in pixels (positive = right / down), applied after scaling: the picture may leave the viewport.
    float offsetX = screenWidth > 0 ? 2.0F * screenOffsetX / (float) screenWidth : 0.0F;
    float offsetY = screenHeight > 0 ? 2.0F * screenOffsetY / (float) screenHeight : 0.0F;

    float factorX = scaleX / (scaleX * fabs(cosTheta) + scaleY * fabs(sinTheta));
    float factorY = scaleY / (scaleX * fabs(sinTheta) + scaleY * fabs(cosTheta));

    float uv[4][2] = {
        { -1.0F, bottomLeftOrigin ? -1.0F : +1.0F },
        { -1.0F, bottomLeftOrigin ? +1.0F : -1.0F },
        { +1.0F, bottomLeftOrigin ? -1.0F : +1.0F },
        { +1.0F, bottomLeftOrigin ? +1.0F : -1.0F }
    };

    float rotatedQuad[4][2];
    for (int i = 0; i < 4; i++) {
        float u = uv[i][0];
        float v = uv[i][1];

        float origX = u * scaleX;
        float origY = v * scaleY;

        float rawX = origX * cosTheta - origY * sinTheta;
        float rawY = origX * sinTheta + origY * cosTheta;

        float finalX = rawX * factorX + viewportXOffset + offsetX;
        float finalY = rawY * factorY - viewportYOffset - offsetY;

        rotatedQuad[i][0] = finalX;
        rotatedQuad[i][1] = finalY;
    }

    foregroundVertices[0] = rotatedQuad[0][0];
    foregroundVertices[1] = rotatedQuad[0][1];

    foregroundVertices[2] = rotatedQuad[1][0];
    foregroundVertices[3] = rotatedQuad[1][1];

    foregroundVertices[4] = rotatedQuad[2][0];
    foregroundVertices[5] = rotatedQuad[2][1];

    foregroundVertices[6] = rotatedQuad[2][0];
    foregroundVertices[7] = rotatedQuad[2][1];

    foregroundVertices[8] = rotatedQuad[1][0];
    foregroundVertices[9] = rotatedQuad[1][1];

    foregroundVertices[10] = rotatedQuad[3][0];
    foregroundVertices[11] = rotatedQuad[3][1];
}

void libretrodroid::VideoLayout::updateAspectRatio(float aspectRatio) {
    LOGD("Updated aspect ratio to : %f", aspectRatio);

    this->aspectRatio = aspectRatio;
    updateBuffers();
}

void libretrodroid::VideoLayout::updateScreenSize(unsigned int width,unsigned int height) {
    LOGD("Updating screen size: %d x %d", screenWidth, screenHeight);

    this->screenWidth = width;
    this->screenHeight = height;
    updateBuffers();
}

void libretrodroid::VideoLayout::updateViewportSize(Rect viewport) {
    LOGD(
        "Updating viewport size: (%f, %f, %f, %f)",
        viewport.getX(),
        viewport.getY(),
        viewport.getWidth(),
        viewport.getHeight()
    );

    this->viewportRect = viewport;
    updateBuffers();
}

void VideoLayout::updateRotation(float rotation) {
    LOGD("Updated rotation to : %f", rotation);

    this->rotation = rotation;
    updateBuffers();
}

void VideoLayout::updateScaleMode(unsigned int scaleMode) {
    LOGD("Updated scale mode to : %d", scaleMode);

    this->scaleMode = scaleMode;
    updateBuffers();
}

void VideoLayout::updateScreenOffset(float x, float y) {
    LOGD("Updated screen offset to : %f, %f", x, y);

    this->screenOffsetX = x;
    this->screenOffsetY = y;
    updateBuffers();
}

void VideoLayout::updateContentSize(unsigned width, unsigned height) {
    LOGD("Updated content size to : %d x %d", width, height);

    this->contentWidth = width;
    this->contentHeight = height;
    updateBuffers();
}

std::pair<float, float> VideoLayout::getRelativePosition(float touchX, float touchY) {
    float xMin = std::numeric_limits<float>::max();
    float xMax = std::numeric_limits<float>::lowest();
    float yMin = std::numeric_limits<float>::max();
    float yMax = std::numeric_limits<float>::lowest();

    for (size_t i = 0; i < foregroundVertices.size(); i += 2) {
        float x = foregroundVertices[i];
        float y = foregroundVertices[i + 1];
        xMin = std::min(xMin, x);
        xMax = std::max(xMax, x);
        yMin = std::min(yMin, -y);
        yMax = std::max(yMax, -y);
    }

    if (touchX < xMin || touchX > xMax || touchY < yMin || touchY > yMax) {
        return {-10.0f, -10.0f};
    }

    float relativeX = (touchX - xMin) / (xMax - xMin);
    float relativeY = (touchY - yMin) / (yMax - yMin);

    LOGD("Computed relative touch position: %.2f, %.2f", relativeX, relativeY);

    return {relativeX, relativeY};
}

void VideoLayout::updateScreenRegions(std::vector<ScreenRegion> regions) {
    LOGD("Updated screen regions: %zu", regions.size());
    screenRegions = std::move(regions);
    updateRegionQuads();
}

void VideoLayout::updateRegionQuads() {
    regionQuads.clear();
    const int quarterTurns = (int) std::lround(rotation / (float) (-M_PI / 2.0));
    for (const auto& region : screenRegions) {
        regionQuads.push_back(buildRegionQuad(
            region, viewportRect.getX(), viewportRect.getY(), viewportRect.getWidth(), viewportRect.getHeight(), bottomLeftOrigin, quarterTurns));
    }
}

}