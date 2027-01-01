package com.nxredux.mobile.storage

import com.nxredux.mobile.library.GameMarks

/**
 * The app's nx-redux user data (recents, pins, hidden games, save-slot markers), implemented per platform over the data root.
 *
 * Recents, pins and hidden: a file that is there but cannot be read reads as empty, and its write is then refused until
 * a read of it works again, so a list changed from a failed read never replaces the lines the file holds.
 */
interface UserDataStore {
    suspend fun readRecents(): List<Recent>
    suspend fun writeRecents(list: List<Recent>)
    /** `shortcuts.txt`: the main-menu pins. */
    suspend fun readPins(): List<Shortcut>
    /** False when the file could not be written (a full disk). */
    suspend fun writePins(list: List<Shortcut>): Boolean
    /** `hidden.txt`: game paths hidden from every list. */
    suspend fun readHidden(): List<String>
    suspend fun writeHidden(list: List<String>): Boolean

    /** `badges.txt`: each game's own badge choice by game path ([com.nxredux.mobile.library.GameBadges.parse]). */
    suspend fun readBadges(): Map<String, String> = emptyMap()
    suspend fun writeBadges(choices: Map<String, String>): Boolean = true

    /** `marks.txt`: the games marked favourite or finished, by game path ([GameMarks.parse]). */
    suspend fun readMarks(): Map<String, GameMarks> = emptyMap()
    suspend fun writeMarks(marks: Map<String, GameMarks>): Boolean = true
    /** From `<rom.ext>.txt` / `<rom.ext>.<slot>.bmp` (PNG data; older files BMP) in the state folder of [tag]'s own emulator ([NxPaths.statesDir]). */
    suspend fun resumeInfo(tag: String, fileName: String): ResumeInfo
    /**
     * The hidden (auto) save state's frame, `<rom.ext>.9.bmp`, as a coil-loadable URI: what Save & Quit leaves;
     * null when none, or when it is a black screen.
     */
    suspend fun hiddenStateShot(tag: String, fileName: String): String? = null
}

/** No persistence (tests / previews). */
object NoUserData : UserDataStore {
    override suspend fun readRecents(): List<Recent> = emptyList()
    override suspend fun writeRecents(list: List<Recent>) = Unit
    override suspend fun readPins(): List<Shortcut> = emptyList()
    override suspend fun writePins(list: List<Shortcut>) = true
    override suspend fun readHidden(): List<String> = emptyList()
    override suspend fun writeHidden(list: List<String>) = true
    override suspend fun resumeInfo(tag: String, fileName: String) = ResumeInfo.NONE
}
