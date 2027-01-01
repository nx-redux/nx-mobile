package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Collections
import com.nxredux.mobile.library.rewriteLines
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Every saved line naming a game in [moved] (old path → new) follows it: Recents (under [recentsLock]), pins, hidden
 * games, badge choices, marks, collections, and its play time. A game time failure does not hold back the lines (they would be
 * rewritten again by a caller that retries); its games then only start a new total at the new path.
 */
internal suspend fun rewriteGameLines(deps: AppDeps, recentsLock: Mutex, collections: Collections, moved: Map<String, String>) {
    if (moved.isEmpty()) return
    recentsLock.withLock {
        val recents = deps.userData.readRecents()
        val next = recents.map { r -> moved[r.path]?.let { r.copy(path = it) } ?: r }
        if (next != recents) deps.userData.writeRecents(next)
    }
    val pins = deps.userData.readPins()
    pins.map { p -> moved[p.path]?.let { p.copy(path = it) } ?: p }.takeIf { it != pins }?.let { deps.userData.writePins(it) }
    val hidden = deps.userData.readHidden()
    rewriteLines(hidden, moved).takeIf { it != hidden }?.let { deps.userData.writeHidden(it) }
    val badges = deps.userData.readBadges()
    badges.mapKeys { (path, _) -> moved[path] ?: path }.takeIf { it != badges }?.let { deps.userData.writeBadges(it) }
    val marks = deps.userData.readMarks()
    marks.mapKeys { (path, _) -> moved[path] ?: path }.takeIf { it != marks }?.let { deps.userData.writeMarks(it) }
    for (name in collections.names()) {
        val lines = collections.readOrNull(name) ?: continue
        val next = rewriteLines(lines, moved)
        if (next != lines) collections.writeMerged(name, next, lines)
    }
    deps.gameTime?.let { gameTime -> tryQuietly { gameTime.renamePaths(moved) } }
}
