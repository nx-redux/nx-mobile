package com.nxredux.mobile.storage

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Brings a data root from [OldLayout] to today's: every file of an old state or settings folder, every slot picture and
 * marker under `.minui/<TAG>/`, and the recents and pins move to where [OldLayout.current] puts them, by renames within
 * the root. Where the new place already holds a file of that name, the newer of the two (by modified time; the one
 * already there on a tie) stays and the other is deleted. `.minui` is then removed with whatever has no place now, and
 * the emptied old folders go. A file that could not be moved stays where it is, with its folder, for the next run.
 * No logging: JVM-tested.
 */
object LayoutMove {
    /** True when [root] holds something [run] would move: a few listings, no file read. */
    fun due(root: File): Boolean =
        File(root, "${OldLayout.SHARED}/${OldLayout.MINUI}").exists() || oldFolders(root).isNotEmpty()

    /**
     * Returns the files moved. [games] is the library's games by console ([SharedSaves.gamesByConsole]), read only when a
     * folder several consoles shared has files.
     */
    fun run(root: File, games: () -> Map<String, Set<String>>): Int {
        val library by lazy(games)
        var moved = 0
        var stuck = false

        fun place(from: File, to: File) {
            if (from.isDirectory) {
                if (to.isFile) { stuck = true; return }
                from.listFiles().orEmpty().forEach { place(it, File(to, it.name)) }
                from.delete()
                return
            }
            val done = when {
                to.isDirectory -> false
                !to.exists() -> { to.parentFile?.mkdirs(); from.renameTo(to) }
                from.lastModified() > to.lastModified() ->
                    runCatching { Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING) }.isSuccess
                else -> from.delete()
            }
            if (done) moved++ else stuck = true
        }

        /** Each of [dir]'s children to its place now; one with none stays. */
        fun moveChildren(dir: File) {
            for (child in dir.listFiles().orEmpty()) {
                val path = child.relativeTo(root).invariantSeparatorsPath
                val to = OldLayout.current(path) { library } ?: continue
                if (to != path) place(child, File(root, to))
            }
        }

        for (dir in oldFolders(root)) {
            moveChildren(dir)
            dir.delete()
        }
        val minui = File(root, "${OldLayout.SHARED}/${OldLayout.MINUI}")
        if (minui.isDirectory) {
            for (child in minui.listFiles().orEmpty()) {
                if (child.isDirectory) moveChildren(child)
                else OldLayout.current(child.relativeTo(root).invariantSeparatorsPath) { library }?.let { place(child, File(root, it)) }
            }
            // What is left has no place in today's layout; a file whose move failed keeps the folder for the next run.
            if (!stuck) minui.deleteRecursively()
        }
        return moved
    }

    private fun oldFolders(root: File): List<File> = listOf(OldLayout.SHARED, OldLayout.SETTINGS).flatMap { parent ->
        File(root, parent).listFiles { f -> f.isDirectory && OldLayout.isOldFolder(f.name) }.orEmpty().toList()
    }
}
