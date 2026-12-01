package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.CoreRegistry

/** A platform the art search can name: [key] is a ROM folder tag, a port key or [ArtPlatforms.ANDROID]; [ssId] is its ScreenScraper system id. */
data class ArtPlatform(val key: String, val label: String, val ssId: Int)

/** What an art search asks the sources for: a free [name] on a [platform] key; [strict] keeps only matches of the name. */
data class ArtSearch(val name: String, val platform: String, val strict: Boolean = true)

/**
 * The platforms of the art search: Android, the nine ports (platforms no console of the app emulates, so no ROM folder
 * tag reaches their ids), then the registry's consoles that ScreenScraper knows.
 */
object ArtPlatforms {
    const val ANDROID = "ANDROID"

    val PORTS: List<ArtPlatform> = listOf(
        ArtPlatform("SWITCH", "Nintendo Switch", 225), ArtPlatform("PC", "PC (Windows)", 138),
        ArtPlatform("X360", "Xbox 360", 33), ArtPlatform("XBOX", "Xbox", 32), ArtPlatform("XONE", "Xbox One", 34),
        ArtPlatform("PS3", "PlayStation 3", 59), ArtPlatform("PS4", "PlayStation 4", 60),
        ArtPlatform("VITA", "PlayStation Vita", 62), ArtPlatform("MAC", "Mac", 146),
    )

    val all: List<ArtPlatform> = buildList {
        add(ArtPlatform(ANDROID, "Android", ScraperSystems.ANDROID))
        addAll(PORTS)
        for (c in CoreRegistry.consoles) {
            val id = ScraperSystems.baseIdFor(c.defaultTag) ?: continue
            add(ArtPlatform(c.defaultTag, c.displayName, id))
        }
    }

    /** The platform of [key] (a GPGX_ tag as its base, any case), or null. */
    fun of(key: String): ArtPlatform? {
        val k = CoreRegistry.baseTag(key)
        return all.firstOrNull { it.key.equals(k, ignoreCase = true) }
            ?: CoreRegistry.consoleOf(k)?.let { c -> all.firstOrNull { it.key == c.defaultTag } }
    }

    fun systemId(key: String): Int? = of(key)?.ssId
}
