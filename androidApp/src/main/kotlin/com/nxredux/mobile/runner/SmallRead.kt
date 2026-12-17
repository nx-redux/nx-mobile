package com.nxredux.mobile.runner

import java.io.File

/** Above any stamp, marker or id file the app writes. */
const val SMALL_FILE_BYTES = 4096

/**
 * The text of a file the app keeps small (a stamp, a marker, an id). Null for one over [max] bytes: that is not such a
 * file (a damaged file system, a foreign file), and reading it whole could run the heap out. Throws as readText does.
 */
fun File.readSmallText(max: Int = SMALL_FILE_BYTES): String? =
    inputStream().use { it.readUpTo(max + 1) }.takeIf { it.size <= max }?.decodeToString()
