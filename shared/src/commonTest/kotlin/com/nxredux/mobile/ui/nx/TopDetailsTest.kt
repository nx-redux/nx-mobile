package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.path
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.RaPanel
import com.nxredux.mobile.ui.RaPanelContent
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TopDetailsTest {
    private fun entry(): Listed {
        val g = GameEntry(
            ContentRef("Home/Roms/GBA/Mario.gba"), "Mario.gba", "Mario",
            folder = ContentRef("Home/Roms/GBA"), sourceId = GamePath.HOME, relativeDir = "Roms/GBA",
        )
        return Listed(SystemFolder("Game Boy Advance", "GBA", CoreRegistry.forTag("GBA"), emptyList()), g)
    }

    private fun achievement(id: Int, state: RaAchievementState) = RaAchievement(id, "A$id", "", 5, "", state, null, null, 0f, 0f, null)

    private fun panel(content: RaPanelContent) = RaPanel("path", "Mario", content)

    @Test fun only_the_highlighted_games_achievements_count() {
        val e = entry()
        val mine = RaPanel(e.game.path, "Mario", RaPanelContent.Downloading)
        assertEquals(mine, detailsRaFor(e, mine))
        assertNull(detailsRaFor(e, mine.copy(path = "home/Roms/GBA/Zelda.gba")))
        assertNull(detailsRaFor(e, mine.copy(path = null)))
        assertNull(detailsRaFor(e, null))
    }

    @Test fun the_body_lists_a_games_achievements_says_downloading_else_nothing() {
        val list = listOf(achievement(1, RaAchievementState.LOCKED))
        val badges = mapOf("b" to "file://b.png")
        assertEquals(DetailsBody.Rows(list, badges), detailsBody(panel(RaPanelContent.Game("h", list, badges))))
        assertEquals(DetailsBody.Downloading, detailsBody(panel(RaPanelContent.Downloading)))
        assertEquals(DetailsBody.None, detailsBody(null))   // signed out
        assertEquals(DetailsBody.None, detailsBody(panel(RaPanelContent.NoData)))
        assertEquals(DetailsBody.None, detailsBody(panel(RaPanelContent.Loading)))
        assertEquals(DetailsBody.None, detailsBody(panel(RaPanelContent.Failed("no connection"))))
        assertEquals(DetailsBody.None, detailsBody(panel(RaPanelContent.Game("h", emptyList(), emptyMap()))))
    }

    @Test fun no_placeholder_text_exists() {
        assertNull(synopsisOf(null))
        assertNull(synopsisOf(stored(synopsis = "  ")))
        assertEquals("A hero.", synopsisOf(stored(synopsis = " A hero. ")))
    }

    private fun stored(synopsis: String? = null, genre: String? = null, year: String? = null, publisher: String? = null) =
        StoredGameInfo(synopsis, genre, year, publisher, null, null, 0L)

    private val day = 86_400_000L
    private val now = 10 * day

    @Test fun the_play_line_leaves_out_what_has_no_data() {
        assertEquals("41 m played · 25 sessions · last played today", playLine(GameInfo(now, 41 * 60_000L, null, 25L), now))
        assertEquals("3 h played · 1 session · last played yesterday", playLine(GameInfo(now - day, 3 * 3_600_000L, null, 1L), now))
        assertEquals("< 1 m played · 1 session", playLine(GameInfo(null, 20_000L, null, 1L), now))
        assertEquals("Last played today", playLine(GameInfo(now, null, null, null), now))   // alone: it starts the line
    }

    @Test fun a_game_never_played_says_so() {
        assertEquals("Never played", playLine(null, now))
        // No play record but a resume save: when it was saved, not "Never played".
        assertEquals("Last played today", playLine(null, now, savedAt = now))
        assertEquals("Last played today", playLine(GameInfo(now, null, null, null), now, savedAt = now - 40 * day))   // the record wins
        assertEquals("Never played", playLine(GameInfo(null, 0L, null, 0L), now))
        assertEquals("Never played", playLine(GameInfo(null, null, RaProgress(0, 10, "A"), null), now))
    }

    @Test fun genre_line_includes_publisher_and_omits_missing_parts() {
        assertEquals("Game Boy Advance", genreLine(null, "Game Boy Advance"))
        assertEquals("RPG · 2004 · Nintendo · Game Boy Advance", genreLine(stored(genre = "RPG", year = "2004", publisher = "Nintendo"), "Game Boy Advance"))
        assertEquals("2004 · Game Boy Advance", genreLine(stored(year = "2004", genre = " "), "Game Boy Advance"))
        assertEquals("Nintendo · Game Boy Advance", genreLine(stored(publisher = "Nintendo"), "Game Boy Advance"))
    }

    @Test fun achievements_count_unlocked_and_name_the_first_locked() {
        val list = listOf(achievement(1, RaAchievementState.UNLOCKED), achievement(2, RaAchievementState.PENDING), achievement(3, RaAchievementState.LOCKED), achievement(4, RaAchievementState.LOCKED))
        assertEquals(DetailsAchievements(2, 4, "A3"), detailsAchievements(DetailsBody.Rows(list, emptyMap()), null))
        val done = list.take(2)
        assertEquals(DetailsAchievements(2, 2, null), detailsAchievements(DetailsBody.Rows(done, emptyMap()), null))
    }

    // The rows still downloading (or never read): the menus' cached progress stands in; no set, no block.
    @Test fun achievements_fall_back_to_the_cached_progress_and_need_a_set() {
        assertEquals(DetailsAchievements(13, 61, "I Choose You!"), detailsAchievements(DetailsBody.Downloading, RaProgress(13, 61, "I Choose You!")))
        assertNull(detailsAchievements(DetailsBody.None, RaProgress(0, 0, null)))
        assertNull(detailsAchievements(DetailsBody.None, null))
    }

    @Test fun the_picture_is_the_resume_then_the_screenshot_then_the_box() {
        assertEquals(ShelfImage.Shot("resume"), detailsImage("resume", "shot", "box"))
        assertEquals(ShelfImage.Shot("shot"), detailsImage(null, "shot", "box"))
        assertEquals(ShelfImage.Box("box"), detailsImage(null, null, "box"))
        assertEquals(ShelfImage.Placeholder, detailsImage(null, null, null))
    }

    @Test fun only_a_resume_picture_has_a_caption() {
        assertEquals("Continue · yesterday", resumeCaption(ShelfImage.Shot("resume"), "resume", now - day, now))
        assertEquals("Continue", resumeCaption(ShelfImage.Shot("resume"), "resume", null, now))
        assertNull(resumeCaption(ShelfImage.Shot("shot"), null, null, now))
        assertNull(resumeCaption(ShelfImage.Box("box"), null, null, now))
    }

    // A small top screen (inside its padding) gives the text the width first, then drops the next goal.
    @Test fun a_small_top_screen_drops_the_picture_then_the_next_goal() {
        assertEquals(DetailsFit(picture = true, next = true), detailsFit(560.dp, 320.dp))
        assertEquals(DetailsFit(picture = true, next = true), detailsFit(400.dp, 220.dp))
        assertEquals(DetailsFit(picture = false, next = true), detailsFit(399.dp, 320.dp))   // narrow: the text takes the width
        assertEquals(DetailsFit(picture = false, next = true), detailsFit(560.dp, 219.dp))
        assertEquals(DetailsFit(picture = false, next = true), detailsFit(560.dp, 176.dp))
        assertEquals(DetailsFit(picture = false, next = false), detailsFit(560.dp, 175.dp))
    }

    // The mark takes its band above the content only where the content loses nothing to it.
    @Test fun the_mark_shows_only_where_the_details_keep_all_they_would_without_it() {
        val band = TOP_MARK_BAND.value
        assertTrue(detailsMark(560.dp, 400.dp))
        assertTrue(detailsMark(560.dp, 300.dp))                 // the synopsis is beside the picture, not under the mark
        assertFalse(detailsMark(560.dp, (220 + band - 1).dp))   // it would cost the picture
        assertFalse(detailsMark(560.dp, 150.dp))                // too short for the content's least
    }

    // The synopsis takes the lines the other details leave: none below one line, never more than eight.
    @Test fun the_synopsis_fits_the_space_left() {
        assertEquals(0, synopsisLines(20.dp, 21.dp))    // the 10 dp gap leaves less than a line
        assertEquals(1, synopsisLines(31.dp, 21.dp))
        assertEquals(3, synopsisLines(80.dp, 21.dp))
        assertEquals(5, synopsisLines(400.dp, 21.dp))
        assertEquals(0, synopsisLines(0.dp, 21.dp))
        assertEquals(0, synopsisLines((-5).dp, 21.dp))
    }

    @Test fun a_picture_keeps_its_own_aspect() {
        val shot = ShelfImage.Shot("/x.png")
        assertEquals(4f / 3f, detailsPictureRatio(shot, 640f, 480f))
        assertEquals(1.5f, detailsPictureRatio(shot, 240f, 160f))   // GBA
        assertEquals(16f / 9f, detailsPictureRatio(shot, 1920f, 1080f))
    }

    @Test fun a_picture_is_16_9_until_its_size_is_known() {
        val shot = ShelfImage.Shot("/x.png")
        assertEquals(16f / 9f, detailsPictureRatio(shot, null, null))
        assertEquals(16f / 9f, detailsPictureRatio(shot, 0f, 480f))
        assertEquals(16f / 9f, detailsPictureRatio(shot, Float.NaN, 480f))
        assertEquals(16f / 9f, detailsPictureRatio(shot, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY))
    }

    @Test fun a_portrait_or_very_wide_picture_is_clamped() {
        val shot = ShelfImage.Shot("/x.png")
        assertEquals(1f, detailsPictureRatio(shot, 256f, 384f))   // a DS stack
        assertEquals(2f, detailsPictureRatio(shot, 800f, 240f))
    }

    @Test fun box_art_and_the_placeholder_stay_16_9() {
        assertEquals(16f / 9f, detailsPictureRatio(ShelfImage.Box("/b.png"), 300f, 420f))
        assertEquals(16f / 9f, detailsPictureRatio(ShelfImage.Placeholder, null, null))
    }

    @Test fun a_versioned_picture_is_cached_by_its_versioned_ref() {
        val shot = FileRefs.versioned("/Home/Saves/GBA/Mario.gba.9.bmp", 42L)
        assertEquals(shot, topPictureCacheKey(ShelfImage.Shot(shot)))
        val box = FileRefs.versioned("/data/android-art/com.game.box2d.png", 7L)
        assertEquals(box, topPictureCacheKey(ShelfImage.Box(box)))
    }

    @Test fun an_unversioned_picture_and_the_placeholder_keep_coils_own_key() {
        assertNull(topPictureCacheKey(ShelfImage.Shot("file:///Home/Roms/GBA/.media/Mario.png")))
        assertNull(topPictureCacheKey(ShelfImage.Box("https://example.com/box.png")))
        assertNull(topPictureCacheKey(ShelfImage.Placeholder))
    }

    @Test fun firstParagraphIsUpToTheFirstLineBreak() {
        assertEquals("Mario saves the day.", firstParagraph("Mario saves the day.\n\nBowser returns."))
        assertEquals("One line.", firstParagraph("\n  One line.  \nTwo."))
        assertEquals("Only one.", firstParagraph("Only one."))
        assertEquals(null, firstParagraph("  \n "))
        assertEquals(null, firstParagraph(null))
    }

    @Test fun aHyphenBetweenLettersTakesABreak() {
        assertEquals("an ultra-\u200Bhigh-\u200Btech ship", breakAfterHyphens("an ultra-high-tech ship"))
        assertEquals("1-2 players - co-\u200Bop", breakAfterHyphens("1-2 players - co-op"))
    }
}
