package com.nxredux.mobile.scraper

import com.nxredux.mobile.scraper.LenientJson.bool
import com.nxredux.mobile.scraper.LenientJson.int
import com.nxredux.mobile.scraper.LenientJson.str
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull

/** A `search/autocomplete` result; [year] from its `release_date`. */
data class SgdbGame(val id: Int, val name: String, val verified: Boolean = false, val year: String? = null)

/** A grid or logo; absent fields take these defaults (0 width / height fails every shape check); [thumb]: its small version. */
data class SgdbAsset(
    val id: Int, val url: String, val width: Int = 0, val height: Int = 0, val mime: String? = null, val score: Int = 0,
    val nsfw: Boolean = false, val humor: Boolean = false, val epilepsy: Boolean = false, val style: String? = null,
    val thumb: String? = null,
)

/** The answer of a key check ([SteamGridDbSource.check]). */
enum class KeyResult { OK, BAD_KEY, OFFLINE, UNAVAILABLE }

/**
 * SteamGridDB API v2's pure rules: request URLs, lenient parsers, the exact-name match and the ranking. Shapes from
 * the official OpenAPI file (`https://www.steamgriddb.com/static/openapi.yml`, 2.10.0) plus the fields the live API
 * carries beyond it (`width`, `height`, `mime`, `nsfw`, `humor`, `epilepsy`).
 * Size never filters or ranks; only the slot's shape does.
 */
object Sgdb {
    const val API = "https://www.steamgriddb.com/api/v2"
    private const val FILTERS = "types=static&mimes=image/png,image/jpeg&nsfw=false&humor=false&epilepsy=false"
    /** The term a key check searches for (any common name; only the status matters). */
    const val CHECK_TERM = "tetris"

    /** The request header carrying [key]. */
    fun auth(key: String): Map<String, String> = mapOf("Authorization" to "Bearer $key")

    fun search(name: String): String = "$API/search/autocomplete/${Libretro.pathEncode(name)}"

    // SteamGridDB answers at most 50 grids a page: one request for every size would leave a popular game's square
    // art off the first page behind its portraits, so each kind is asked on its own.

    /** The square grids (both square sizes the site takes), any style. */
    fun squares(gameId: Int): String = "$API/grids/game/$gameId?dimensions=512x512,1024x1024&$FILTERS"

    /** The Steam horizontal grids (both sizes the site takes), any style. */
    fun landscapes(gameId: Int): String = "$API/grids/game/$gameId?dimensions=920x430,460x215&$FILTERS"

    /** The Steam vertical grids, any style. */
    fun portraits(gameId: Int): String = "$API/grids/game/$gameId?dimensions=600x900&$FILTERS"

    /** The heroes (wide banners: 1920x620, 3840x1240 and 1600x650, the sizes the site takes), any style. */
    fun heroes(gameId: Int): String = "$API/heroes/game/$gameId?dimensions=1920x620,3840x1240,1600x650&$FILTERS"

    /** The game's logos (the wheel): still PNGs only (logos come as PNG or WebP), any style. */
    fun logos(gameId: Int): String = "$API/logos/game/$gameId?types=static&mimes=image/png&nsfw=false&humor=false&epilepsy=false"

    private fun data(body: String?): JsonArray? = LenientJson.parseObject(body)
        ?.takeIf { (it["success"] as? JsonPrimitive)?.booleanOrNull != false }
        ?.get("data") as? JsonArray

    /** A `search/autocomplete` body; anything unreadable (or `success:false`) is empty, never a throw. */
    fun parseGames(body: String?): List<SgdbGame> = data(body).orEmpty().mapNotNull { e ->
        val g = e as? JsonObject ?: return@mapNotNull null
        val released = (g["release_date"] as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }
        SgdbGame(g["id"].int() ?: return@mapNotNull null, g["name"].str() ?: return@mapNotNull null, g["verified"].bool(), released?.let { yearOf(it).toString() })
    }

    /** The UTC year of [epochSeconds] (days to civil date, proleptic Gregorian). */
    private fun yearOf(epochSeconds: Long): Long {
        val z = epochSeconds.floorDiv(86_400L) + 719_468L
        val era = z.floorDiv(146_097L)
        val doe = z - era * 146_097L
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        return yoe + era * 400 + if (mp >= 10) 1 else 0
    }

    /** A grids or logos answer for a game that exists (a 404 or `success:false` is none). */
    fun resolves(body: String?): Boolean = data(body) != null

    /** A `grids/game` or `logos/game` body; anything unreadable (or `success:false`) is empty, never a throw. */
    fun parseAssets(body: String?): List<SgdbAsset> = data(body).orEmpty().mapNotNull { e ->
        val a = e as? JsonObject ?: return@mapNotNull null
        SgdbAsset(
            id = a["id"].int() ?: return@mapNotNull null, url = a["url"].str()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null,
            width = a["width"].int() ?: 0, height = a["height"].int() ?: 0, mime = a["mime"].str(), score = a["score"].int() ?: 0,
            nsfw = a["nsfw"].bool(), humor = a["humor"].bool(), epilepsy = a["epilepsy"].bool(), style = a["style"].str(),
            thumb = a["thumb"].str()?.takeIf { it.isNotEmpty() },
        )
    }

    /**
     * The game whose name matches [name]: equal once both are normalised ([normaliseTitle]), else in [TitleMatch]'s
     * looser tier; within the tier verified first, then API order.
     */
    fun match(games: List<SgdbGame>, name: String): SgdbGame? {
        val same = TitleMatch.pick(games, name) { it.name }
        return same.firstOrNull { it.verified } ?: same.firstOrNull()
    }

    private val STATIC_MIMES = setOf("image/png", "image/jpeg")
    private val STATIC_EXTS = listOf(".png", ".jpg", ".jpeg")

    /** A still PNG / JPEG (never `.webm` / `.gif` / WebP), not tagged nsfw, humor or epilepsy. */
    private fun eligible(a: SgdbAsset): Boolean {
        val path = a.url.substringBefore('?').lowercase()
        val still = if (a.mime != null) a.mime.lowercase() in STATIC_MIMES else STATIC_EXTS.any { path.endsWith(it) }
        return still && !path.endsWith(".webm") && !path.endsWith(".gif") && !a.nsfw && !a.humor && !a.epilepsy
    }

    private val BY_SCORE = compareByDescending<SgdbAsset> { it.score }.thenBy { it.id }

    /** Landscape: width / height from 1.9 to 2.4 (the Steam horizontal grid's 2.14, give or take a site's rounding). */
    fun landscape(a: SgdbAsset): Boolean = a.height > 0 && a.width * 10L >= a.height * 19L && a.width * 10L <= a.height * 24L

    /** Portrait: height / width from 1.4 to 1.6 (the Steam vertical grid's 1.5). */
    fun portrait(a: SgdbAsset): Boolean = a.width > 0 && a.height * 10L >= a.width * 14L && a.height * 10L <= a.width * 16L

    /** Hero: width / height from 2.4 to 3.3 (the site's 1600x650 is 2.46, its 1920x620 and 3840x1240 3.1). */
    fun hero(a: SgdbAsset): Boolean = a.height > 0 && a.width * 10L >= a.height * 24L && a.width * 10L <= a.height * 33L

    /** Still, untagged, width equal to height (any style); score descending, then id ascending. Never by size. */
    fun rankSquares(assets: List<SgdbAsset>): List<SgdbAsset> =
        assets.filter { eligible(it) && it.width > 0 && it.width == it.height }.sortedWith(BY_SCORE)

    /** Still, untagged, landscape-shaped (any style); score descending, then id ascending. Never by size. */
    fun rankLandscapes(assets: List<SgdbAsset>): List<SgdbAsset> =
        assets.filter { eligible(it) && landscape(it) }.sortedWith(BY_SCORE)

    /** Still, untagged, portrait-shaped (any style); score descending, then id ascending. Never by size. */
    fun rankPortraits(assets: List<SgdbAsset>): List<SgdbAsset> =
        assets.filter { eligible(it) && portrait(it) }.sortedWith(BY_SCORE)

    /** Still, untagged, hero-shaped (any style); score descending, then id ascending. Never by size. */
    fun rankHeroes(assets: List<SgdbAsset>): List<SgdbAsset> =
        assets.filter { eligible(it) && hero(it) }.sortedWith(BY_SCORE)

    /** Still, untagged logos of any style and shape; score descending, then id ascending. Never by size. */
    fun rankLogos(assets: List<SgdbAsset>): List<SgdbAsset> = assets.filter { eligible(it) }.sortedWith(BY_SCORE)
}

/**
 * SteamGridDB as an [ArtSource]: the user's own API key ([key], from Apps → Artwork → Account; none = off), sent only
 * as the `Authorization: Bearer` header (never in a URL, so never logged). Per game its saved id
 * ([LibraryGameRef.match]), else one paced `search/autocomplete`; then a `grids/game` by size for each of
 * [ArtSlot.SQUARE], [ArtSlot.LANDSCAPE] and [ArtSlot.PORTRAIT] wanted (the engine's want rule), `heroes/game` when
 * [ArtSlot.HERO] is, and `logos/game` when
 * [ArtSlot.WHEEL] is. A
 * saved automatic id the site no longer knows falls back to the name; a picked one never does. 401 / 403 (the key
 * refused) stop the source for the job, as 429 and 5xx do when asked again once after [BUSY_WAIT_MS]; no connection
 * pauses the job. The API publishes no rate limit: paced
 * [RATE_MS]. A job asks each request once ([answers]): regional variants share the search and the game.
 */
class SteamGridDbSource(
    private val http: ScraperHttp, private val key: () -> String?, now: () -> Long, private val sleep: suspend (Long) -> Unit,
) : ArtSource {
    companion object {
        const val RATE_MS = 1_000L
        const val TRIES = 3
        private val BACKOFF = listOf(2_000L, 5_000L)
        const val KEY_REFUSED = "SteamGridDB refused the key"
        const val TOO_MANY = "SteamGridDB: too many requests, try later"
        const val UNAVAILABLE = "SteamGridDB is unavailable right now"
        /** A 429 or 5xx is asked again once after this wait; a second one stops the source for the job. */
        const val BUSY_WAIT_MS = 5_000L
        /** Each picture kind in hit order: its request ([Sgdb.squares] and the others) and the ranking that checks its shape. */
        private val GRID_KINDS: List<Triple<ArtSlot, (Int) -> String, (List<SgdbAsset>) -> List<SgdbAsset>>> = listOf(
            Triple(ArtSlot.SQUARE, Sgdb::squares, Sgdb::rankSquares),
            Triple(ArtSlot.LANDSCAPE, Sgdb::landscapes, Sgdb::rankLandscapes),
            Triple(ArtSlot.PORTRAIT, Sgdb::portraits, Sgdb::rankPortraits),
            Triple(ArtSlot.HERO, Sgdb::heroes, Sgdb::rankHeroes),
        )
    }

    override val id = SourceId.SGDB
    override val label = "SteamGridDB"
    override val enabled: Boolean get() = !key().isNullOrEmpty()
    override val slots: Set<ArtSlot> = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL)
    /** SteamGridDB has no platform filter: any ROM game outside the excluded tags. */
    override fun knows(ref: LibraryGameRef): Boolean = !ref.android && ref.tag.trim().uppercase() !in ScraperSystems.EXCLUDED_TAGS

    private val pacer = Pacer(RATE_MS, now, sleep)
    private val calls = PacedGet(pacer, http, sleep, TRIES, BACKOFF, BUSY_WAIT_MS)
    /** A stop met on a game's later call after other assets were in hand: that game keeps them, the next call stops. */
    private val pendingStop = PendingStop()
    private val answers = JobAnswers()

    override suspend fun startJob() { pendingStop.clear(); answers.clear() }
    override suspend fun endJob() { pendingStop.clear(); answers.clear() }

    override suspend fun find(ref: LibraryGameRef, wanted: Set<ArtSlot>): List<ArtHit> = findAnswered(ref, wanted).hits

    override suspend fun findAnswered(ref: LibraryGameRef, wanted: Set<ArtSlot>): SourceAnswer {
        val k = key()?.ifEmpty { null } ?: return SourceAnswer(emptyList(), emptySet())
        if (slots.none { it in wanted }) return SourceAnswer(emptyList(), emptySet())
        pendingStop.throwIfHeld()
        // The site has no such game: it has none of any kind.
        val none = SourceAnswer(emptyList(), wanted intersect slots)
        val saved = ref.match.sgdbId?.toIntOrNull()
        if (saved != null) {
            assets(saved, wanted, k)?.let { return it }
            if (ref.match.sgdbPicked) return none
        }
        val game = Sgdb.match(Sgdb.parseGames(api(Sgdb.search(TitleMatch.searchTerm(ref.name)), k)), ref.name) ?: return none
        if (game.id == saved) return none   // the same game the site just said it has not
        return assets(game.id, wanted, k) ?: none
    }

    /** [gameId]'s hits in [wanted] and the kinds answered; null when its first answer says the site has no such game. */
    private suspend fun assets(gameId: Int, wanted: Set<ArtSlot>, k: String): SourceAnswer? {
        val hits = ArrayList<ArtHit>()
        val answered = HashSet<ArtSlot>()
        var first = true
        /** False when this is the game's first answer and it does not resolve. */
        suspend fun add(slot: ArtSlot, url: String, rank: (List<SgdbAsset>) -> List<SgdbAsset>): Boolean {
            val body = try { api(url, k) } catch (e: SourceStop) { pendingStop.hold(e, hits); return true }
            if (first && !Sgdb.resolves(body)) return false
            first = false
            answered += slot
            rank(Sgdb.parseAssets(body)).mapTo(hits) { ArtHit(slot, it.url, ArtOrigin(SourceId.SGDB, gameId.toString(), it.id.toString()), thumb = it.thumb) }
            return true
        }
        for ((slot, url, rank) in GRID_KINDS) {
            if (slot in wanted && !pendingStop.held() && !add(slot, url(gameId), rank)) return null
        }
        if (ArtSlot.WHEEL in wanted && !pendingStop.held() && !add(ArtSlot.WHEEL, Sgdb.logos(gameId), Sgdb::rankLogos)) return null
        return SourceAnswer(hits, answered)
    }

    /**
     * The games [name] finds, for the user to pick from (not cached: Search again asks again); null when SteamGridDB
     * could not be asked (no key, no connection, the key refused, busy).
     */
    suspend fun games(name: String): List<GameChoice>? {
        val k = key()?.ifEmpty { null } ?: return null
        val body = try { get(Sgdb.search(TitleMatch.searchTerm(name)), k) } catch (_: SourceStop) { return null } catch (_: JobPause) { return null }
        return Sgdb.parseGames(body).map { GameChoice(SourceId.SGDB, it.id.toString(), it.name, it.year, it.verified) }
    }

    /** Checks [candidate] with one paced search: 200 = OK, 401 / 403 = refused; the key is not stored here. */
    suspend fun check(candidate: String): KeyResult {
        val r = pacer.paced { http.get(Sgdb.search(Sgdb.CHECK_TERM), Sgdb.auth(candidate)) }
        return when (r.status) {
            200 -> KeyResult.OK
            401, 403 -> KeyResult.BAD_KEY
            -1 -> KeyResult.OFFLINE
            else -> KeyResult.UNAVAILABLE
        }
    }

    /** A paced call with the key's header (once per job: [answers]): the body of a 200, null for a not-found or other answer. */
    private suspend fun api(url: String, k: String): String? = answers.get("$k $url") { get(url, k) }.first

    /** A paced call with the key's header: the body of a 200, null for a not-found or other answer. */
    private suspend fun get(url: String, k: String): String? = calls.get(
        url, Sgdb.auth(k), busyNote = { if (it == 429) TOO_MANY else UNAVAILABLE },
        stop = { if (it == 401 || it == 403) KEY_REFUSED else null },
    )?.decodeToString()
}
