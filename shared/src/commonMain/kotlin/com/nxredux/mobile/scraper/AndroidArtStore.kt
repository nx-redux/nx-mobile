package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.ContentRef

/** The Android games console's tag ([com.nxredux.mobile.ui.ANDROID_TAG]): Tools -> Artwork's Fetch and Reset scope for it. */
const val ANDROID_CONSOLE_TAG = "ANDROID"

/**
 * The Android games console's pictures, per app ([com.nxredux.mobile.launcher.InstalledApp.id]): a screenshot, a 2D box,
 * a wheel and SteamGridDB's square, landscape and portrait art ([SLOTS]), and the app-built mix while Mix is on
 * ([STORED]), kept in app-private storage (never the home tree: they are not ROM data). Tools -> Artwork fetches the
 * screenshot from ScreenScraper and the SteamGridDB kinds from SteamGridDB; every slot of [SLOTS] can be picked in
 * Change art; the mix is only ever built from the others.
 */
interface AndroidArtStore {
    companion object {
        /** The slots an Android game's pictures are fetched, offered and picked in (no 3D box, no mix). */
        val SLOTS: Set<ArtSlot> = setOf(
            ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT,
        )

        /** The slots the store holds a picture in: [SLOTS] and the app-built mix (never offered or picked). */
        val STORED: Set<ArtSlot> = SLOTS + ArtSlot.MIX
    }

    /** [appId]'s stored picture in [slot], or null when none is stored. A quick lookup the console build calls per game. */
    fun art(appId: String, slot: ArtSlot): ContentRef?

    /** [appId]'s stored screenshot is a SteamGridDB hero (written with `hero`). */
    fun heroShot(appId: String): Boolean

    /**
     * Stores [bytes] as [appId]'s picture in [slot] (replacing one; a slot outside [STORED] is never written); its ref,
     * or null when the write failed. A screenshot written with [hero] is marked a hero, one written without it is not.
     */
    suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean = false): ContentRef?

    /** [appId]'s stored picture in [slot] as bytes; null when none is stored or it cannot be read. */
    suspend fun read(appId: String, slot: ArtSlot): ByteArray?

    /**
     * Deletes [appId]'s picture in [slot] (Change art's Delete; a screenshot's hero mark with it); true when none is
     * stored now. A store that cannot delete one picture says false.
     */
    suspend fun delete(appId: String, slot: ArtSlot): Boolean = false

    /** The bytes [appId]'s stored picture in [slot] takes; 0 when none is stored. */
    suspend fun size(appId: String, slot: ArtSlot): Long = 0L

    /** Deletes every stored picture and hero mark (Tools -> Artwork -> Reset of Android or All); how many pictures went. */
    suspend fun deleteAll(): Int
}
