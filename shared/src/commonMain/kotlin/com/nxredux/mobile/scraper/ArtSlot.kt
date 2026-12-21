package com.nxredux.mobile.scraper

/**
 * One kind of typed art and its `.media/<folder>/`. The 2D box is NX Redux's `boxart2d/` (the older `box2d/` is still
 * read, [LEGACY_BOX2D_FOLDER]); the wheel and the device-made mix are optional ([ArtExtras]). [SQUARE], [LANDSCAPE],
 * [PORTRAIT] and [HERO] are SteamGridDB's kinds, each in its own folder; landscape art also stands in for a missing
 * screenshot ([ArtHave]), a hero is drawn only as a game list's background. [GRID] is a hit kind written as a 2D box
 * ([fileSlot]): its own `grid/` folder is read only by the one-time moves ([LegacyArtMove], [ExtraArtMove]) and in an
 * extra folder's own `.media`, and never written. A hero on file as the screenshot is still drawn as one
 * ([ArtRefs.heroShot]).
 */
enum class ArtSlot(val folder: String) {
    BOX_3D("boxart"), BOX_2D("boxart2d"), SCREENSHOT("screenshot"), GRID("grid"), HERO("hero"), WHEEL("wheel"), MIX("mix"),
    SQUARE("square"), LANDSCAPE("landscape"), PORTRAIT("portrait"),
}

/** The slot whose folder a hit of this kind is written to: a grid is a 2D box; any other, itself. */
val ArtSlot.fileSlot: ArtSlot get() = when (this) {
    ArtSlot.GRID -> ArtSlot.BOX_2D
    else -> this
}

/** The 2D box's older folder: still read (`boxart2d/` wins), never written; Reset deletes the app's files there. */
const val LEGACY_BOX2D_FOLDER = "box2d"

/**
 * Apps → Artwork → Settings' optional art (NX Redux `scraper_prefs.h`): [box2d] the 2D box art as an extra download
 * beside the 3D box, [wheel] the game's logo, [mix] the handheld's mix picture (ScreenScraper's, else the device-made
 * one of the screenshot, box and wheel). With [mix] on a game has art only with its mix ([ArtHave.complete]).
 * [square], [landscape], [portrait] and [hero] are SteamGridDB's kinds ([fetches]). The settings have every one on by
 * default; the defaults here leave the first three off for a caller that passes none.
 */
data class ArtExtras(
    val box2d: Boolean = false, val wheel: Boolean = false, val mix: Boolean = false,
    val square: Boolean = true, val landscape: Boolean = true, val portrait: Boolean = true, val hero: Boolean = true,
) {
    /** Whether [slot] is fetched: a SteamGridDB kind only while its switch is on; every other kind is not switched here. */
    fun fetches(slot: ArtSlot): Boolean = when (slot) {
        ArtSlot.SQUARE -> square
        ArtSlot.LANDSCAPE -> landscape
        ArtSlot.PORTRAIT -> portrait
        ArtSlot.HERO -> hero
        else -> true
    }
}

/** How the app writes a fitted image; [ext] is the file extension. [WEBP] is lossy, alpha kept; [WEBP_LOSSLESS] keeps every pixel. */
enum class ArtEncoding(val ext: String) {
    PNG("png"), JPEG("jpg"), WEBP("webp"), WEBP_LOSSLESS("webp");

    val webp: Boolean get() = this == WEBP || this == WEBP_LOSSLESS
}

enum class ImageType { PNG, JPEG, WEBP, GIF, UNKNOWN }

/** A download's type by its magic bytes: `89 50 4E 47`, `FF D8 FF`, `RIFF....WEBP`, `GIF8`. */
fun imageTypeOf(bytes: ByteArray): ImageType {
    fun at(i: Int, vararg b: Int) = bytes.size >= i + b.size && b.indices.all { bytes[i + it] == b[it].toByte() }
    return when {
        at(0, 0x89, 0x50, 0x4E, 0x47) -> ImageType.PNG
        at(0, 0xFF, 0xD8, 0xFF) -> ImageType.JPEG
        at(0, 'R'.code, 'I'.code, 'F'.code, 'F'.code) && at(8, 'W'.code, 'E'.code, 'B'.code, 'P'.code) -> ImageType.WEBP
        at(0, 'G'.code, 'I'.code, 'F'.code, '8'.code) -> ImageType.GIF
        else -> ImageType.UNKNOWN
    }
}

/**
 * Fit within [maxW] x [maxH], never upscaled; [force] = always this encoding, else as the source (PNG unless the source
 * is JPEG without alpha). [quality] for a lossy encode (JPEG, WebP).
 */
data class ArtCap(val maxW: Int, val maxH: Int, val force: ArtEncoding? = null, val quality: Int = 90)

/**
 * The per-slot caps. Pixel size never filters or ranks a pick; it only bounds what is written. The 2D box and the wheel
 * within NX Redux's 480x576 (`scraper_compositor.h`), never grown; the mix is made on its canvas
 * ([MixCompositor.create], or [MixCompositor.onCanvas] for a downloaded one) and written with the canvas's clear sides
 * cut off ([MixCompositor.trimClear]), so its cap only names the encoding.
 *
 * Every kind is written as WebP: far smaller than PNG for the same look, and art folders are shared across devices, so
 * one size for all. Lossy at quality 80 with alpha kept, but the screenshot: lossless, so pixel art stays sharp (PNG
 * where the platform has no lossless WebP, [ImageFitter.losslessWebp]). A source that is WebP already and within the
 * cap is written as it came.
 *
 * The rest follow the largest place each is drawn sharp on a 1080-tall screen. A box (3D, or a grid written as the 2D
 * box) is at most the List art's box, 70% of the screen's height (756 px): 768 px. A screenshot fills the Game
 * Switcher, a 4:3 handheld's whole 1280 x 960. A hero is kept at SteamGridDB's standard 1920 x 620 (its 3840 x 1240
 * halved): drawn only as a dimmed full-screen background, so sharper buys nothing; a hero on file as the screenshot is
 * fitted to it too, and never grown. A square's largest tile (Carousel's selected card) is about 424 px on a handheld
 * and up to ~740 px on phones: 512 px. Portrait is kept at 400 x 600 and landscape at SteamGridDB's own 920 x 430;
 * none is ever grown.
 */
object ArtCaps {
    fun of(slot: ArtSlot): ArtCap = when (slot) {
        ArtSlot.BOX_3D -> ArtCap(768, 768, ArtEncoding.WEBP, 80)          // alpha cut-out
        ArtSlot.BOX_2D, ArtSlot.WHEEL -> ArtCap(480, 576, ArtEncoding.WEBP, 80)
        ArtSlot.MIX -> ArtCap(MixCompositor.W, MixCompositor.H, ArtEncoding.WEBP, 80)
        ArtSlot.SCREENSHOT -> ArtCap(1280, 960, ArtEncoding.WEBP_LOSSLESS)
        ArtSlot.GRID -> ArtCap(512, 768, ArtEncoding.WEBP, 80)
        ArtSlot.HERO -> ArtCap(1920, 620, ArtEncoding.WEBP, 80)
        ArtSlot.SQUARE -> ArtCap(512, 512, ArtEncoding.WEBP, 80)
        ArtSlot.LANDSCAPE -> ArtCap(920, 430, ArtEncoding.WEBP, 80)
        ArtSlot.PORTRAIT -> ArtCap(400, 600, ArtEncoding.WEBP, 80)
    }
}

/** The pure numbers of the platform fitter ([ImageFitter]). */
object ArtFit {
    /** [w] x [h] fitted within the cap: at least 1x1, aspect kept, never upscaled. */
    fun size(w: Int, h: Int, cap: ArtCap): Pair<Int, Int> {
        if (w <= cap.maxW && h <= cap.maxH) return maxOf(1, w) to maxOf(1, h)
        val ww = w.toLong(); val hh = h.toLong()
        return if (ww * cap.maxH >= hh * cap.maxW) {   // width-bound
            cap.maxW to maxOf(1L, (hh * cap.maxW + ww / 2) / ww).toInt()
        } else {
            maxOf(1L, (ww * cap.maxH + hh / 2) / hh).toInt() to cap.maxH
        }
    }

    /** The cap's forced encoding; else JPEG for a JPEG source without alpha, PNG otherwise. */
    fun encoding(type: ImageType, hasAlpha: Boolean, cap: ArtCap): ArtEncoding =
        cap.force ?: if (type == ImageType.JPEG && !hasAlpha) ArtEncoding.JPEG else ArtEncoding.PNG

    /** True when the download can be written as-is: within the cap and already in the target encoding. */
    fun passThrough(type: ImageType, w: Int, h: Int, hasAlpha: Boolean, cap: ArtCap): Boolean {
        if (w > cap.maxW || h > cap.maxH) return false
        return when (encoding(type, hasAlpha, cap)) {
            ArtEncoding.PNG -> type == ImageType.PNG
            ArtEncoding.JPEG -> type == ImageType.JPEG
            ArtEncoding.WEBP, ArtEncoding.WEBP_LOSSLESS -> type == ImageType.WEBP
        }
    }
}

/** Where a written file came from (the written-art log's origin): the source id, its game id and its asset id. */
data class ArtOrigin(val source: String, val gameId: String? = null, val assetId: String? = null)

/**
 * One artwork slot the active layout displays, with its ordered fallback slots ([slots], best first).
 * [satisfiedBy]: any slot already on disk/index that also satisfies this display slot without downloading
 * (e.g. a Hero already on file satisfies a List background that only downloads a Screenshot).
 */
data class ArtChain(
    val slots: List<ArtSlot>,
    val satisfiedBy: Set<ArtSlot> = emptySet(),
)
