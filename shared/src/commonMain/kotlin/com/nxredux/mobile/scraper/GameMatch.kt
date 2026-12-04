package com.nxredux.mobile.scraper

import kotlinx.serialization.Serializable

/**
 * The game ids a game was matched to at ScreenScraper and SteamGridDB, kept in its info file. A picked id is the
 * user's choice: an automatic match ([found]) never replaces it.
 */
@Serializable
data class GameMatch(
    val ssId: String? = null, val sgdbId: String? = null,
    val ssPicked: Boolean = false, val sgdbPicked: Boolean = false,
) {
    /** [id] found automatically by [source] ([SourceId]); a picked id, or another source's, stays. */
    fun found(source: String, id: String): GameMatch = when (source) {
        SourceId.SS -> if (ssPicked) this else copy(ssId = id)
        SourceId.SGDB -> if (sgdbPicked) this else copy(sgdbId = id)
        else -> this
    }

    /** Only the ids the user picked, the automatic ones dropped; null when neither was picked. */
    fun pickedOnly(): GameMatch? =
        if (!ssPicked && !sgdbPicked) null else GameMatch(ssId.takeIf { ssPicked }, sgdbId.takeIf { sgdbPicked }, ssPicked, sgdbPicked)

    /** [id] picked by the user for [source] ([SourceId]). */
    fun picked(source: String, id: String): GameMatch = when (source) {
        SourceId.SS -> copy(ssId = id, ssPicked = true)
        SourceId.SGDB -> copy(sgdbId = id, sgdbPicked = true)
        else -> this
    }
}

/**
 * A game a source offers for "Which game is this?": [source] ([SourceId]), its [id] there, [name] and [year] if known;
 * [verified]: SteamGridDB marks the game checked by its moderators (the strict match prefers it).
 */
data class GameChoice(val source: String, val id: String, val name: String, val year: String?, val verified: Boolean = false)
