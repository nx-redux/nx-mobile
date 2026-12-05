package com.nxredux.mobile.storage

import com.nxredux.mobile.runner.ContentRef

/**
 * A folder or file read with All files access is `ContentRef("file://" + absolutePath)`, the path raw (never
 * percent-encoded: a ROM name may hold '#', '?' or '%', so a file ref is never parsed as a URI). A child is the parent's
 * value + "/" + name, so refs built by a listing and by [child] compare equal.
 */
object FileRefs {
    /** The error for a file home read while All files access is off (shown by the library, Import and the like). */
    const val ACCESS_OFF_MESSAGE = "All files access is off. Turn it on in Settings → Library → All files access, or pick the home folder again."

    const val SCHEME = "file://"

    /** True for a folder or file ref read by path. App-private art `file://` models are art, not folder refs: they are never passed here. */
    fun isFile(ref: ContentRef): Boolean = ref.value.startsWith(SCHEME)

    /** True when [home] is a file ref and All files access is not [granted]: its folder cannot be read now. */
    fun accessOff(home: ContentRef?, granted: Boolean): Boolean = home != null && isFile(home) && !granted

    /** True when [ref] is the file ref [dir] or lies inside it (no `..` segment, which could climb out). */
    fun within(dir: ContentRef, ref: ContentRef): Boolean {
        if (!isFile(dir) || !isFile(ref)) return false
        val v = ref.value
        if (v.split('/').any { it == ".." }) return false
        return v == dir.value || v.startsWith(dir.value.trimEnd('/') + "/")
    }

    /** The absolute path of a file ref (the caller checked [isFile]). */
    fun path(ref: ContentRef): String = ref.value.removePrefix(SCHEME)

    /** The file ref of [path]; a trailing '/' is dropped so [child] never doubles it. */
    fun of(path: String): ContentRef = ContentRef(SCHEME + path.trimEnd('/').ifEmpty { "/" })

    /** The ref of [name] inside [ref] (a plain name; see [isPlainName]). */
    fun child(ref: ContentRef, name: String): ContentRef =
        ContentRef(if (ref.value.endsWith("/")) ref.value + name else ref.value + "/" + name)

    /** True when [name] is one path segment: not empty, no '/', not "." or ".." (anything else would address another file). */
    fun isPlainName(name: String): Boolean = name.isNotEmpty() && '/' !in name && name != "." && name != ".."

    /**
     * An image model for the file at [path] that changes when the file does: the raw file ref with `?v=<[modified]>`, so
     * a rewritten file (a save state's screenshot) is a new model and loads again. [artPath] drops the version.
     */
    fun versioned(path: String, modified: Long): String = "$SCHEME$path?v=$modified"

    /**
     * The path Coil should read for an image model that is a file ref (a ROM folder's `.media`, a save state's
     * screenshot, app-private art), without a trailing `?v=<digits>` ([versioned]); null for any other model. Coil's own
     * `file://` handling would parse the raw path as a URI and lose a name's tail at '#' or '?'.
     */
    fun artPath(model: String): String? = model.takeIf { it.startsWith(SCHEME) }?.removePrefix(SCHEME)?.replace(VERSION, "")

    /** [value] without a file ref's [versioned] stamp: the file it names. Any other ref as it is. */
    fun unversioned(value: String): String = if (value.startsWith(SCHEME)) value.replace(VERSION, "") else value

    /** True for a file ref carrying a [versioned] stamp. */
    fun isVersioned(model: String): Boolean = model.startsWith(SCHEME) && VERSION.containsMatchIn(model)

    private val VERSION = Regex("\\?v=\\d+$")
}
