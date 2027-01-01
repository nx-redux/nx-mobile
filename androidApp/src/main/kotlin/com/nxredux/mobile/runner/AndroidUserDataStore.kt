package com.nxredux.mobile.runner

import android.content.Context
import com.nxredux.mobile.library.GameBadges
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.storage.PathLines
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.storage.UserDataStore
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * nx-redux user data under the data root (recent.txt, shortcuts.txt, hidden.txt, badges.txt, marks.txt, slot markers and screenshots):
 * [rootOf] ([DataRoot.of]), read per call (on the IO dispatcher), so a home change is followed.
 */
class AndroidUserDataStore(private val rootOf: () -> File) : UserDataStore {
    constructor(context: Context) : this(dataRoot(context.applicationContext))

    private val root: File get() = rootOf()

    /**
     * The list files whose last read failed. The menu keeps what it read and writes it back changed, so a write after a
     * failed read would replace every line the file holds with the one being added.
     */
    private val unread: MutableSet<File> = ConcurrentHashMap.newKeySet()

    override suspend fun readRecents(): List<Recent> = readList(NxPaths.RECENTS, Recents::parse)

    override suspend fun writeRecents(list: List<Recent>) {
        writeText(NxPaths.RECENTS, "recents") { Recents.render(list) }
    }

    override suspend fun readPins(): List<Shortcut> = readList(NxPaths.SHORTCUTS, Shortcuts::parse)

    override suspend fun writePins(list: List<Shortcut>): Boolean = writeText(NxPaths.SHORTCUTS, "pins") { Shortcuts.render(list) }

    override suspend fun readHidden(): List<String> = readList(NxPaths.HIDDEN, PathLines::parse)

    override suspend fun writeHidden(list: List<String>): Boolean = writeText(NxPaths.HIDDEN, "hidden") { PathLines.render(list) }

    /** A file that is there but cannot be read throws, so a rewrite never drops the other games' lines. */
    override suspend fun readBadges(): Map<String, String> = withContext(Dispatchers.IO) {
        File(root, NxPaths.BADGES).takeIf { it.exists() }?.readText()?.let(GameBadges::parse) ?: emptyMap()
    }

    override suspend fun writeBadges(choices: Map<String, String>): Boolean = writeText(NxPaths.BADGES, "badges") { GameBadges.render(choices) }

    override suspend fun readMarks(): Map<String, GameMarks> = readList(NxPaths.MARKS) { GameMarks.parse(it).toList() }.toMap()

    override suspend fun writeMarks(marks: Map<String, GameMarks>): Boolean = writeText(NxPaths.MARKS, "marks") { GameMarks.render(marks) }

    private suspend fun <T> readList(path: String, parse: (String) -> List<T>): List<T> = withContext(Dispatchers.IO) {
        var file: File? = null
        try {
            file = File(root, path)
            val list = file.takeIf { it.exists() }?.readText()?.let(parse) ?: emptyList()
            unread -= file
            list
        } catch (e: Exception) {
            NxLog.w("UserData", "reading $path failed", e)
            file?.let { unread += it }
            emptyList()
        }
    }

    private suspend fun writeText(path: String, what: String, render: () -> String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(root, path)
            if (file in unread) {
                NxLog.w("UserData", "$what not written: the file could not be read")
                return@runCatching false
            }
            file.writeAtomically(render().encodeToByteArray())
            true
        }.onFailure { NxLog.e("UserData", "writing $what failed", it) }.getOrDefault(false)
    }

    override suspend fun resumeInfo(tag: String, fileName: String): ResumeInfo = withContext(Dispatchers.IO) {
        val paths = menuPaths(tag, fileName)
        val root = this@AndroidUserDataStore.root   // one root for the marker and its screenshot
        val slotText = runCatching { File(root, paths.lastSlot).takeIf { it.exists() }?.readSmallText() }.getOrNull()
        val slot = ResumeInfo.slotFrom(slotText) ?: return@withContext ResumeInfo.NONE
        // NxPaths.thumb accepts 0..7 and 9; slot 8 has no screenshot in minarch's scheme.
        val bmp = slot.takeIf { it != 8 }?.let { File(root, paths.thumb(it)) }?.takeIf { it.exists() }
        val place = bmp?.let { placeOf(it, File(root, paths.thumbPlace(slot))) }
        ResumeInfo(slot, bmp?.let { FileRefs.versioned(it.absolutePath, it.contentStamp()) }, bmp?.lastModified(), place, blackPreview = bmp != null && isBlackPicture(bmp))
    }

    /**
     * Where [frame] was on screen, from the file [beside] it; null when that is older than the frame: a game writes the
     * place last, so the frame has been replaced since (Device Sync brings frames alone).
     */
    private fun placeOf(frame: File, beside: File): PicturePlace? = runCatching {
        beside.takeIf { it.exists() && it.lastModified() >= frame.lastModified() }?.readSmallText()
    }.getOrNull()?.let(PicturePlace::decode)

    override suspend fun hiddenStateShot(tag: String, fileName: String): String? = withContext(Dispatchers.IO) {
        val bmp = File(root, menuPaths(tag, fileName).thumb(NxPaths.AUTO_SLOT)).takeIf { it.exists() && !isBlackPicture(it) }
        bmp?.let { FileRefs.versioned(it.absolutePath, it.contentStamp()) }
    }

    /**
     * The marker and pictures sit with the states of the emulator that wrote them, so the menu reads the ones of [tag]'s
     * own emulator: the one a launch from the menu resumes with. A link session on another emulator has its own.
     */
    private fun menuPaths(tag: String, fileName: String) = NxPaths(tag, CoreRegistry.forTag(tag)?.id.orEmpty(), fileName)

    private companion object {
        /** Holds only the application context, never the activity the store was made from. */
        fun dataRoot(app: Context): () -> File = { DataRoot.of(app) }
    }
}
