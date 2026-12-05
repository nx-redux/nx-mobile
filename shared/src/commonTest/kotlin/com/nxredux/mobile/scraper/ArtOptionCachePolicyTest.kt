package com.nxredux.mobile.scraper

import com.nxredux.mobile.scraper.ArtOptionCachePolicy.Entry
import kotlin.test.Test
import kotlin.test.assertEquals

class ArtOptionCachePolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day
    private val mb = 1024L * 1024

    @Test fun keepsEverythingWithinThirtyDaysAndUnderTheCap() {
        val e = listOf(Entry("a", 10 * mb, now - 29 * day), Entry("b", 10 * mb, now))
        assertEquals(emptyList(), ArtOptionCachePolicy.evict(e, now))
    }

    @Test fun deletesWhatWasNotShownForMoreThanThirtyDays() {
        val e = listOf(Entry("old", mb, now - 31 * day), Entry("edge", mb, now - 30 * day), Entry("new", mb, now))
        assertEquals(listOf("old"), ArtOptionCachePolicy.evict(e, now))
    }

    @Test fun overTheCapDeletesTheLongestUnseenFirstUntilUnder() {
        val e = listOf(
            Entry("c", 20 * mb, now - 1 * day), Entry("a", 20 * mb, now - 20 * day),
            Entry("b", 20 * mb, now - 10 * day), Entry("d", 20 * mb, now),
        )
        assertEquals(listOf("a", "b"), ArtOptionCachePolicy.evict(e, now))
    }

    @Test fun expiredOnesCountTowardsFreeingBeforeTheCapIsChecked() {
        val e = listOf(Entry("old", 40 * mb, now - 40 * day), Entry("a", 30 * mb, now - 2 * day), Entry("b", 15 * mb, now))
        assertEquals(listOf("old"), ArtOptionCachePolicy.evict(e, now))
    }

    @Test fun exactlyTheCapStays() {
        assertEquals(emptyList(), ArtOptionCachePolicy.evict(listOf(Entry("a", 50 * mb, now)), now))
    }

    @Test fun touchIsDueOnlyOncePerDay() {
        assertEquals(false, ArtOptionCachePolicy.dueTouch(now - day + 1, now))
        assertEquals(true, ArtOptionCachePolicy.dueTouch(now - day, now))
    }
}
