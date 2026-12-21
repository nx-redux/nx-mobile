package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.ContentRef

/**
 * The Android games console's tag ([com.nxredux.mobile.ui.ANDROID_TAG]): Apps -> Artwork's Fetch and Reset scope for
 * it.
 */
const val ANDROID_CONSOLE_TAG = "ANDROID"

/**
 * The Android games console's pictures and info files, per app ([com.nxredux.mobile.launcher.InstalledApp.id]): a
 * screenshot, a 3D and a 2D box, a wheel and SteamGridDB's square, landscape, portrait and hero art ([SLOTS]), and the
 * app-built mix while Mix is on ([STORED]). Apps -> Artwork fetches the screenshot, boxes and wheel from ScreenScraper
 * (the wheel else from SteamGridDB's logos) and the SteamGridDB kinds from SteamGridDB; every slot of [SLOTS] can be
 * picked in Change art; the mix is only ever built from the others.
 */
interface AndroidArtStore {
    companion object {
        /** The slots an Android game's pictures are fetched, offered and picked in (no mix). */
        val SLOTS: Set<ArtSlot> = setOf(
            ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO,
        )

        /** The slots the store holds a picture in: [SLOTS] and the app-built mix (never offered or picked). */
        val STORED: Set<ArtSlot> = SLOTS + ArtSlot.MIX
    }

    /**
     * Reads what is stored, when not read yet for where the store keeps it now, or again when [fresh] (a file manager
     * may have changed it). [art] and [heroShot] answer from that read.
     */
    suspend fun load(fresh: Boolean = false) {}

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

    /**
     * [appId]'s stored picture in [slot] is one the app wrote (fetched, picked, made or moved in), not one the user put
     * there by hand: only those are Reset and sized for Reset. False when none is stored.
     */
    suspend fun appWritten(appId: String, slot: ArtSlot): Boolean = art(appId, slot) != null

    /**
     * Deletes [appId]'s pictures in [slot] the app wrote, whatever their extension, and leaves the user's (Reset of one
     * kind); how many went.
     */
    suspend fun deleteWritten(appId: String, slot: ArtSlot): Int = if (appWritten(appId, slot) && delete(appId, slot)) 1 else 0

    /**
     * Deletes every stored picture the app wrote ([appWritten]) and their hero marks (Apps -> Artwork -> Reset of
     * Android or All); how many pictures went. One the user put there by hand is kept.
     */
    suspend fun deleteAll(): Int

    /** A picture stored in the home tree: [appId]'s in its slot, at the home-relative [path], [bytes] and [modified] as listed. */
    data class HomePicture(val appId: String, val path: String, val bytes: Long, val modified: Long?)

    /** Every picture in [slot] this store keeps in the home tree, the app's and the user's; none without a home. */
    suspend fun homePictures(slot: ArtSlot): List<HomePicture> = emptyList()

    /**
     * Stores [bytes] as [appId]'s picture in [slot] in place of the one there, which stays the app's or the user's as it
     * was ([appWritten]): Optimize images re-encodes a picture without taking it over.
     */
    suspend fun rewrite(appId: String, slot: ArtSlot, bytes: ByteArray): ContentRef? =
        write(appId, slot, bytes, hero = slot == ArtSlot.SCREENSHOT && heroShot(appId))

    /** [appId]'s info file ([GameInfoStore]); null when absent. Throws when it is there but cannot be read. */
    suspend fun readInfo(appId: String): String? = null

    /** Writes [appId]'s info file; false when it cannot be written. */
    suspend fun writeInfo(appId: String, text: String): Boolean = false

    /** Deletes [appId]'s info file; true when none is left. */
    suspend fun deleteInfo(appId: String): Boolean = false
}

/** An app-private [AndroidArtStore] whose files can be listed, so they can move into the home tree ([HomeAndroidArt]). */
interface PrivateAndroidArt : AndroidArtStore {
    /**
     * One stored file: a picture in [slot], or the info file when [slot] is null; [modified] in epoch millis. [file]: its
     * name, when one name is read as more than one app's picture (each reading is listed; the file is deleted once all
     * of them moved).
     */
    data class Stored(val pkg: String, val slot: ArtSlot?, val modified: Long, val file: String? = null)

    suspend fun stored(): List<Stored>

    /** Removes what is left after a move: hero marks without a screenshot, interrupted writes, empty folders. */
    suspend fun tidy() {}
}
