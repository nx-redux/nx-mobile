package com.nxredux.mobile

import java.io.File

/** Writes [text] to [rel] under [root], making its folders; [mtime], when given, becomes the file's time. */
internal fun writeFile(root: File, rel: String, text: String = "x", mtime: Long? = null): File =
    writeFile(root, rel, text.toByteArray(), mtime)

/** Writes [bytes] to [rel] under [root], making its folders; [mtime], when given, becomes the file's time. */
internal fun writeFile(root: File, rel: String, bytes: ByteArray, mtime: Long? = null): File =
    File(root, rel).apply { parentFile!!.mkdirs(); writeBytes(bytes); mtime?.let { setLastModified(it) } }
