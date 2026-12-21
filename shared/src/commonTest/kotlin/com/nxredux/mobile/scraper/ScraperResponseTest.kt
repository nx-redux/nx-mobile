package com.nxredux.mobile.scraper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScraperResponseTest {
    /** The media a write tries first per slot. */
    private fun best(medias: List<SsMedia>) = ScraperMedia.alternates(medias).mapValues { it.value.first() }

    @Test fun parsesMedias() {
        val g = assertIs<GameLookup.Found>(ScraperResponse.parseGame(200, ScraperFixtures.GAME_FOUND))
        assertEquals(7, g.medias.size); assertEquals(SsMedia("ss", "eu", "https://m/ss-eu.png"), g.medias[2])
        assertNull(g.medias[6].region)
    }
    @Test fun devLoginErrorIsToldFromTheUserOne() {
        assertTrue(ScraperResponse.isDevLoginError(ScraperFixtures.DEV_LOGIN_REFUSED))
        assertTrue(ScraperResponse.isDevLoginError("Erreur de login : Verifier vos identifiants developpeur !"))
        assertTrue(!ScraperResponse.isDevLoginError(ScraperFixtures.USER_LOGIN_REFUSED))
        assertTrue(!ScraperResponse.isDevLoginError(null))
    }
    @Test fun noJeuIsNotFound() { assertIs<GameLookup.NotFound>(ScraperResponse.parseGame(200, ScraperFixtures.GAME_NO_JEU)) }
    @Test fun garbageBodyIsNotFound() {
        assertIs<GameLookup.NotFound>(ScraperResponse.parseGame(200, ScraperFixtures.GARBAGE))
        assertIs<GameLookup.NotFound>(ScraperResponse.parseGame(200, ScraperFixtures.TRUNCATED))
        assertIs<GameLookup.NotFound>(ScraperResponse.parseGame(200, null))
    }
    @Test fun non200IsNotFound() { assertIs<GameLookup.NotFound>(ScraperResponse.parseGame(404, ScraperFixtures.GAME_FOUND)) }
    @Test fun quotaAsStringsOrNumbers() {
        assertEquals(SsQuota(1234, 20000), ScraperResponse.parseQuota(200, ScraperFixtures.QUOTA_STRINGS))
        assertEquals(SsQuota(5, 10000), ScraperResponse.parseQuota(200, ScraperFixtures.QUOTA_NUMBERS))
        assertNull(ScraperResponse.parseQuota(200, ScraperFixtures.GARBAGE))
    }
    @Test fun keepsTheGameId() {
        assertEquals("1", assertIs<GameLookup.Found>(ScraperResponse.parseGame(200, ScraperFixtures.GAME_FOUND)).id)
        assertNull(assertIs<GameLookup.Found>(ScraperResponse.parseGame(200, """{"response":{"jeu":{"medias":[]}}}""")).id)
    }
    @Test fun ranksBox3dThenBox2dSeparately() {
        val medias = (ScraperResponse.parseGame(200, ScraperFixtures.GAME_FOUND) as GameLookup.Found).medias
        val c = best(medias)
        assertEquals("https://m/box3d-wor.png", c[ArtSlot.BOX_3D]?.url)
        assertEquals("https://m/box2d-us.png", c[ArtSlot.BOX_2D]?.url)
        assertEquals("https://m/ss-eu.png", c[ArtSlot.SCREENSHOT]?.url)   // ss in any region beats sstitle
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL), c.keys)
        assertEquals(listOf("https://m/box2d-us.png"), ScraperMedia.rank(medias, ArtSlot.BOX_2D).map { it.url })
        assertTrue(ScraperMedia.rank(medias, ArtSlot.HERO).isEmpty())
    }
    @Test fun screenshotIsSsOnly() {
        val c = best(listOf(SsMedia("sstitle", "us", "t"), SsMedia("box-2D", "us", "b")))
        assertNull(c[ArtSlot.SCREENSHOT])
        assertEquals("b", c[ArtSlot.BOX_2D]?.url)
        assertNull(ScraperMedia.screenshotOnly(listOf(SsMedia("sstitle", "us", "t"))))
    }
    @Test fun wheelHdBeforeWheelThenRegion() {
        // As NX Redux's `scraper_api.c`: wheel-hd, then wheel; within each type us, wor, eu, the rest.
        val m = listOf(SsMedia("wheel", "us", "w-us"), SsMedia("wheel-hd", "jp", "hd-jp"), SsMedia("wheel-hd", "eu", "hd-eu"), SsMedia("wheel", "wor", "w-wor"))
        assertEquals("hd-eu", best(m)[ArtSlot.WHEEL]?.url)
        assertEquals(listOf("hd-eu", "hd-jp", "w-us", "w-wor"), ScraperMedia.rank(m, ArtSlot.WHEEL).map { it.url })
        assertEquals("w-us", best(listOf(SsMedia("wheel", "jp", "w-jp"), SsMedia("wheel", "us", "w-us")))[ArtSlot.WHEEL]?.url)
        // Every media of each type, ranked: a failed wheel-hd download falls back to the next, the plain wheel after them.
        assertEquals(listOf("hd-eu", "hd-jp", "w-us", "w-wor"), ScraperMedia.alternates(m)[ArtSlot.WHEEL]?.map { it.url })
        assertEquals(listOf("w-us", "w-wor"), ScraperMedia.alternates(m.filter { it.type == "wheel" })[ArtSlot.WHEEL]?.map { it.url })
        assertTrue(ScraperMedia.rank(m, ArtSlot.MIX).isEmpty())
    }
    @Test fun regionOrderWithinAType() {
        val m = listOf(SsMedia("ss", "jp", "jp"), SsMedia("ss", "eu", "eu"), SsMedia("ss", "wor", "wor"), SsMedia("ss", null, "none"), SsMedia("ss", "us", "us"))
        assertEquals("us", best(m)[ArtSlot.SCREENSHOT]?.url)
        assertEquals(listOf("us", "wor", "eu", "jp", "none"), ScraperMedia.rank(m, ArtSlot.SCREENSHOT).map { it.url })   // then API order
        assertEquals("jp", best(listOf(SsMedia("ss", "jp", "jp")))[ArtSlot.SCREENSHOT]?.url)
    }
    @Test fun jsonNullIsAbsent() {
        val body = """{"response":{"jeu":{"medias":[
            {"type":"ss","region":"us","url":null},
            {"type":"ss","region":null,"url":"https://m/ss-ok.png"},
            {"type":null,"url":"https://m/x.png"}
        ]}}}"""
        val g = assertIs<GameLookup.Found>(ScraperResponse.parseGame(200, body))
        assertEquals(listOf(SsMedia("ss", null, "https://m/ss-ok.png")), g.medias)
        assertEquals("https://m/ss-ok.png", best(g.medias)[ArtSlot.SCREENSHOT]?.url)
    }
    @Test fun nothingUseful() = assertTrue(best(listOf(SsMedia("fanart", null, "x"))).isEmpty())
    @Test fun alternates_keeps_every_screenshot_region() {
        val m = listOf(SsMedia("ss", "eu", "ss-eu"), SsMedia("ss", "us", "ss-us"), SsMedia("ss", "jp", "ss-jp"), SsMedia("box-2D", "us", "box-us"))
        val alt = ScraperMedia.alternates(m)
        assertEquals(listOf("us", "eu", "jp"), alt[ArtSlot.SCREENSHOT]!!.map { it.region })
        assertEquals(1, alt[ArtSlot.BOX_2D]!!.size)
    }
    @Test fun alternates_keep_every_region_of_every_type() {
        val m = listOf(SsMedia("box-2D", "jp", "b-jp"), SsMedia("box-2D", "us", "b-us"), SsMedia("wheel", "us", "w-us"), SsMedia("wheel-hd", "eu", "w-eu"))
        val alt = ScraperMedia.alternates(m)
        assertEquals(listOf("b-us", "b-jp"), alt[ArtSlot.BOX_2D]!!.map { it.url })
        assertEquals(listOf("w-eu", "w-us"), alt[ArtSlot.WHEEL]!!.map { it.url })
    }

    @Test fun mixIsMixrbv2ThenMixrbv1() {
        val m = listOf(SsMedia("mixrbv1", "wor", "u1"), SsMedia("mixrbv2", "eu", "u2"))
        assertEquals(listOf("u2", "u1"), ScraperMedia.rank(m, ArtSlot.MIX).map { it.url })
        assertEquals("u2", best(m)[ArtSlot.MIX]!!.url)
    }

    private fun info(jeu: String): SsGameInfo? {
        val g = assertIs<GameLookup.Found>(ScraperResponse.parseGame(200, """{"response":{"jeu":{"id":"1",$jeu}}}"""))
        return g.info
    }

    @Test fun info_prefers_english_then_french_then_japanese() {
        val fr = """{"langue":"fr","text":"Bonjour"}"""; val ja = """{"langue":"ja","text":"Konnichiwa"}"""
        val en = """{"langue":"en","text":"Hello"}"""; val de = """{"langue":"de","text":"Hallo"}"""
        assertEquals("Hello", info(""""synopsis":[$ja,$fr,$en]""")!!.synopsis)
        assertEquals("en", info(""""synopsis":[$ja,$fr,$en]""")!!.lang)
        assertEquals("Bonjour", info(""""synopsis":[$ja,$fr,$de]""")!!.synopsis)
        assertEquals("Konnichiwa", info(""""synopsis":[$de,$ja]""")!!.synopsis)
        assertEquals("Hallo", info(""""synopsis":[$de]""")!!.synopsis)
        assertEquals("de", info(""""synopsis":[$de]""")!!.lang)
    }

    @Test fun missing_fields_are_null_and_all_missing_is_no_info() {
        val i = info(""""editeur":{"id":"3","text":"Nintendo"},"synopsis":null,"genres":[],"dates":null""")!!
        assertNull(i.synopsis); assertNull(i.genre); assertNull(i.year); assertEquals("Nintendo", i.publisher)
        assertNull(info(""""synopsis":[],"genres":null,"editeur":{}"""))
        assertNull(info(""""synopsis":[{"langue":"en","text":"  "}]"""))
    }

    @Test fun html_entities_and_crlf_are_cleaned() {
        val i = info(""""synopsis":[{"langue":"en","text":"Link&#039;s &amp; Zelda\r\n"}],"editeur":{"text":"A&#x27;B &lt;&gt; &quot;C&quot; &apos;D&apos;&nbsp;E"}""")!!
        assertEquals("Link's & Zelda", i.synopsis)
        assertEquals("A'B <> \"C\" 'D' E", i.publisher)
        assertEquals("a\nb", info(""""synopsis":[{"langue":"en","text":"a\r\nb"}]""")!!.synopsis)
    }

    @Test fun year_is_the_earliest_date() {
        val d = """"dates":[{"region":"eu","text":"1994-03-01"},{"region":"jp","text":"1993"},{"region":"us","text":"1993-06-06"}]"""
        assertEquals("1993", info(d)!!.year)
    }

    @Test fun genre_takes_the_first_genres_english_name() {
        val g = """"genres":[{"id":"5","noms":[{"langue":"fr","text":"Aventure"},{"langue":"en","text":"Adventure"}]},{"id":"6","noms":[{"langue":"en","text":"RPG"}]}]"""
        assertEquals("Adventure", info(g)!!.genre)
    }
    @Test fun search_results_keep_id_and_year() {
        val games = ScraperResponse.parseSearch(200, ScreenScraperSourceTest.SEARCH)
        assertEquals(SsGame(listOf("Tetris"), emptyList(), id = "3", year = "1986"), games[0])
        assertNull(games[1].year)
        assertNull(games[2].id)
        assertEquals("12", ScraperResponse.parseSearch(200, """{"response":{"jeux":[{"id":12,"noms":[{"text":"N"}]}]}}""").single().id)
    }
}
