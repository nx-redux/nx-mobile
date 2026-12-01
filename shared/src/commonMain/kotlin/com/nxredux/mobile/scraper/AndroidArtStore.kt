package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.ContentRef

/** The Android games console's tag ([com.nxredux.mobile.ui.ANDROID_TAG]): Tools -> Artwork's Fetch and Reset scope for it. */
const val ANDROID_CONSOLE_TAG = "ANDROID"

/**
 * The Android games console's pictures, per app ([com.nxredux.mobile.launcher.InstalledApp.id]): a screenshot, a 2D and
 * a 3D box and a wheel ([SLOTS]), and the mix while Mix is on ([STORED]), kept in app-private storage (never the home
 * tree: they are not ROM data). The screenshot is fetched from ScreenScraper by Tools -> Artwork; every slot of [SLOTS]
 * can be picked in Change art; the mix is built from the others, unless a fetched or picked one is stored ([fetchedMix]):
 * a searched app on a console platform is offered mixes, and the one picked is stored as fetched.
 */
interface AndroidArtStore {
    companion object {
        /** The slots an Android game's pictures are fetched, offered and picked in (no mix). */
        val SLOTS: Set<ArtSlot> = setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.WHEEL)

        /** The slots the store holds a picture in: [SLOTS] and the mix (offered only for a searched app on a console platform; otherwise built, a fetched or picked one stored as it came: [fetchedMix]). */
        val STORED: Set<ArtSlot> = SLOTS + ArtSlot.MIX
    }

    /** [appId]'s stored picture in [slot], or null when none is stored. A quick lookup the console build calls per game. */
    fun art(appId: String, slot: ArtSlot): ContentRef?

    /** [appId]'s stored screenshot is a SteamGridDB hero (written with `hero`). */
    fun heroShot(appId: String): Boolean

    /**
     * [appId]'s stored mix was downloaded or picked, not built by the app, so a changed input must not replace it. A mix
     * stored without the mark counts as built.
     */
    fun fetchedMix(appId: String): Boolean

    /**
     * Stores [bytes] as [appId]'s picture in [slot] (replacing one; a slot outside [STORED] is never written); its ref,
     * or null when the write failed. A screenshot written with [hero] is marked a hero, one written without it is not;
     * a mix written with [fetched] is marked fetched ([fetchedMix]), one written without it is not.
     */
    suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean = false, fetched: Boolean = false): ContentRef?

    /** Deletes [appId]'s picture in [slot] with its mark; true when the slot ends empty (deleted, or none was stored). */
    suspend fun delete(appId: String, slot: ArtSlot): Boolean

    /** [appId]'s stored picture in [slot] as bytes; null when none is stored or it cannot be read. */
    suspend fun read(appId: String, slot: ArtSlot): ByteArray?

    /** Deletes every stored picture and hero mark (Tools -> Artwork -> Reset of Android or All); how many pictures went. */
    suspend fun deleteAll(): Int
}
