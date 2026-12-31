package com.example

import com.example.data.local.FantasyDatabase
import com.example.data.local.SampleDataProvider
import com.example.data.remote.PlayerOverrideValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdminPlayerOverridesTest {

    @Test
    fun validator_acceptsValidIdsAndPrices_rejectsForbiddenOrInvalidValues() {
        assertNull(
            PlayerOverrideValidator.validate(
                playerId = "ca_def_03",
                name = "Ammar Abdelhak",
                shortName = "Abdelhak",
                priceTnd = 3_000_000L,
            )
        )
        assertNotNull(PlayerOverrideValidator.validate("bad_id", "Nom Valide", "Valide", 3_000_000L))
        assertNotNull(PlayerOverrideValidator.validate("EST_GK_01", "Nom Valide", "Valide", 3_000_000L))
        assertNotNull(PlayerOverrideValidator.validate("ca_def_03", "A", "A", 3_000_000L))
        assertNotNull(PlayerOverrideValidator.validate("ca_def_03", "Ammar Abdelhak", "", 3_000_000L))
        assertNotNull(PlayerOverrideValidator.validate("ca_def_03", "Ammar Abdelhak", "Abdelhak", 1_500_000L))
        assertNotNull(PlayerOverrideValidator.validate("ca_def_03", "Ammar Abdelhak", "Abdelhak", 12_500_000L))
        assertNotNull(PlayerOverrideValidator.validate("ca_def_03", "Ammar Abdelhak", "Abdelhak", 3_250_000L))
        assertEquals(5_500_000L, PlayerOverrideValidator.parseMillionsToTnd("5,5"))
        assertEquals("Ben Ali", PlayerOverrideValidator.deriveShortName("Mohamed Ben Ali"))
    }

    @Test
    fun roomPartialUpdate_changesOnlyNameShortNameAndPrice_preservesIdClubPositionAndStats() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = FantasyDatabase.getInstance(context)
        val dao = db.playerDao()
        val sample = SampleDataProvider.players.first { it.id == "ca_def_03" }.copy(
            fantasyPoints = 42,
            goals = 3,
            assists = 1,
        )
        dao.insertPlayer(sample)
        val countBefore = dao.countPlayers()

        dao.updatePlayerNameAndPrice(
            playerId = "ca_def_03",
            name = "Ammar Abdelhak",
            shortName = "Abdelhak",
            priceTnd = 3_500_000L,
        )

        val updated = dao.getPlayerById("ca_def_03")
        assertNotNull(updated)
        assertEquals(countBefore, dao.countPlayers())
        assertEquals("ca_def_03", updated!!.id)
        assertEquals("Ammar Abdelhak", updated.name)
        assertEquals("Abdelhak", updated.shortName)
        assertEquals(3_500_000L, updated.priceTnd)
        assertEquals(sample.club, updated.club)
        assertEquals(sample.clubCode, updated.clubCode)
        assertEquals(sample.position, updated.position)
        assertEquals(42, updated.fantasyPoints)
        assertEquals(3, updated.goals)
        assertEquals(1, updated.assists)
        assertTrue(updated.verificationStatus == sample.verificationStatus)
    }
}
