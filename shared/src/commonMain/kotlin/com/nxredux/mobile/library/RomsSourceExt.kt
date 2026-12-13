package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef

/**
 * The folder at [segments] below [home], each segment reused when it is a folder and created when missing. Null when
 * [home] has no write grant, a file is in the way, or a create fails. Provider exceptions (a revoked or odd
 * provider) propagate: callers catch them.
 */
suspend fun RomsSource.ensurePath(home: ContentRef, segments: List<String>): ContentRef? =
    if (!canWrite(home)) null else ensureDirs(home, segments)

/** [ensurePath] from [from], a folder inside a home whose write grant the caller has checked. */
internal suspend fun RomsSource.ensureDirs(from: ContentRef, segments: List<String>): ContentRef? {
    var dir = from
    for (segment in segments) {
        val existing = child(dir, segment)
        dir = when {
            existing == null -> createDirectory(dir, segment)?.takeIf { it.isDirectory }?.ref ?: return null
            existing.isDirectory -> existing.ref
            else -> return null   // a file is in the way
        }
    }
    return dir
}

/** The existing folder at [segments] below [home] (nothing created); null when any part is missing or a file. */
internal suspend fun RomsSource.findDir(home: ContentRef, segments: List<String>): ContentRef? {
    var dir = home
    for (s in segments) dir = child(dir, s)?.takeIf { it.isDirectory }?.ref ?: return null
    return dir
}

/**
 * Files in [dir] by path (`sub/name` looks in subfolder `sub`): a direct lookup first (one query, and it still answers
 * when the provider hides the listing), then the folder's listing, read once on the first miss, by name in any case
 * ([DiscSheet.Listing]).
 */
internal class FileLookup(private val source: RomsSource, private val dir: ContentRef) {
    private var children: List<Entry>? = null
    private var listing: DiscSheet.Listing? = null

    suspend fun find(name: String): Entry? = locate(name)?.second

    /** [find]'s entry with its path below [dir] as spelled there (the folders' and file's names as listed). */
    suspend fun locate(name: String): Pair<String, Entry>? {
        val slash = name.indexOf('/')
        if (slash >= 0) {
            val (folder, lookup) = subfolder(name.substring(0, slash)) ?: return null
            return lookup.locate(name.substring(slash + 1))?.let { (path, e) -> "$folder/$path" to e }
        }
        source.child(dir, name)?.takeIf { !it.isDirectory }?.let { return it.name to it }
        val all = listing ?: DiscSheet.Listing(children().filter { !it.isDirectory }).also { listing = it }
        return all.find(name)?.let { it.name to it }
    }

    private val subfolders = HashMap<String, Pair<String, FileLookup>?>()   // by lowercased name

    private suspend fun subfolder(name: String): Pair<String, FileLookup>? {
        val key = name.lowercase()
        if (key in subfolders) return subfolders[key]
        val found = source.child(dir, name)?.takeIf { it.isDirectory }
            ?: children().firstOrNull { it.isDirectory && it.name.lowercase() == key }
        return found?.let { it.name to FileLookup(source, it.ref) }.also { subfolders[key] = it }
    }

    private suspend fun children(): List<Entry> = children
        ?: (try { source.listChildren(dir) } catch (e: ListingUnavailable) { emptyList() }).also { children = it }
}
