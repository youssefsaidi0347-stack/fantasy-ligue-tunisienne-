package com.example

import com.example.leaderboard.GlobalLeaderboardEntry
import com.example.leaderboard.GlobalLeaderboardRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalLeaderboardLogicTest {

    @Test
    fun `matchweek ids accept 1 through 30 and reject out of bounds`() {
        assertTrue(GlobalLeaderboardRules.isValidMatchweek(1))
        assertTrue(GlobalLeaderboardRules.isValidMatchweek(15))
        assertTrue(GlobalLeaderboardRules.isValidMatchweek(30))
        assertFalse(GlobalLeaderboardRules.isValidMatchweek(0))
        assertFalse(GlobalLeaderboardRules.isValidMatchweek(-3))
        assertFalse(GlobalLeaderboardRules.isValidMatchweek(31))

        assertEquals("mw_1", GlobalLeaderboardRules.matchweekId(1))
        assertEquals("mw_30", GlobalLeaderboardRules.matchweekId(30))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `matchweekId throws on invalid matchweek`() {
        GlobalLeaderboardRules.matchweekId(31)
    }

    @Test
    fun `resolveGoogleDisplayName preserves Google name and never exposes full email`() {
        assertEquals("Youssef Saidi", GlobalLeaderboardRules.resolveGoogleDisplayName("  Youssef Saidi  "))
        assertEquals("Entraîneur", GlobalLeaderboardRules.resolveGoogleDisplayName(null))
        assertEquals("Entraîneur", GlobalLeaderboardRules.resolveGoogleDisplayName("   "))
        val emailFallback = GlobalLeaderboardRules.resolveGoogleDisplayName("user@example.com")
        assertFalse("Email address must never be exposed", emailFallback.contains("@"))
        assertEquals("user", emailFallback)
    }

    @Test
    fun `sanitizeHttpsPhotoUrl only permits https URLs without whitespace`() {
        assertEquals(
            "https://lh3.googleusercontent.com/a/avatar123",
            GlobalLeaderboardRules.sanitizeHttpsPhotoUrl("https://lh3.googleusercontent.com/a/avatar123"),
        )
        assertNull(GlobalLeaderboardRules.sanitizeHttpsPhotoUrl("http://insecure.example.com/a.png"))
        assertNull(GlobalLeaderboardRules.sanitizeHttpsPhotoUrl("javascript:alert(1)"))
        assertNull(GlobalLeaderboardRules.sanitizeHttpsPhotoUrl("https://bad url with spaces"))
        assertNull(GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(""))
    }

    @Test
    fun `rankEntries orders descending by points with deterministic tie break and caps at Top 500`() {
        val sample = (1..620).map { i ->
            GlobalLeaderboardEntry(
                userId = "user_${i.toString().padStart(4, '0')}",
                displayName = "Joueur $i",
                matchweekNumber = 5,
                points = i, // 620 highest down to 1 lowest
                validatedByAdmin = true,
            )
        }
        val ranked = GlobalLeaderboardRules.rankEntries(sample)
        assertEquals(500, ranked.size)
        assertEquals(1, ranked.first().rank)
        assertEquals(620, ranked.first().entry.points)
        assertEquals("user_0620", ranked.first().entry.userId)
        assertEquals(2, ranked[1].rank)
        assertEquals(619, ranked[1].entry.points)
        assertEquals(500, ranked.last().rank)
        assertEquals(121, ranked.last().entry.points)

        // Personal rank for a user with 0 points when 540 users scored higher -> rank 541 (> Top 500)
        val outsideRank = GlobalLeaderboardRules.computePersonalRank(higherScoreCount = 540L)
        assertEquals(541, outsideRank)
        assertTrue(outsideRank > GlobalLeaderboardRules.TOP_LIMIT)

        // Tied scores tie-break deterministically by userId ascending
        val tied = GlobalLeaderboardRules.rankEntries(
            listOf(
                GlobalLeaderboardEntry(userId = "uid_b", displayName = "B", points = 75),
                GlobalLeaderboardEntry(userId = "uid_a", displayName = "A", points = 75),
                GlobalLeaderboardEntry(userId = "uid_c", displayName = "C", points = 90),
            )
        )
        assertEquals(listOf("uid_c", "uid_a", "uid_b"), tied.map { it.entry.userId })
        assertEquals(listOf(1, 2, 3), tied.map { it.rank })
    }
}
