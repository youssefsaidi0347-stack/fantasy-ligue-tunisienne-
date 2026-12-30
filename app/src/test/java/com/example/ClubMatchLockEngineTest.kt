package com.example

import com.example.data.local.FixtureEntity
import com.example.data.local.SampleDataProvider
import com.example.data.model.ClubMatchLockEngine
import com.example.data.model.Formation
import com.example.data.model.FormationLockResolution
import com.example.data.model.Position
import com.example.data.model.RemoteClubLockConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

class ClubMatchLockEngineTest {

    private fun tunisMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ClubMatchLockEngine.TUNIS_ZONE)
            .toInstant()
            .toEpochMilli()

    private fun sampleFixture(
        id: String,
        homeCode: String,
        awayCode: String,
        kickoffLabel: String,
        statusLabel: String = "À venir",
        matchweek: Int = 10,
    ) = FixtureEntity(
        id = id,
        matchweekNumber = matchweek,
        homeClub = homeCode,
        homeCode = homeCode,
        homeColorHex = 0xFFFFFFFFL,
        awayClub = awayCode,
        awayCode = awayCode,
        awayColorHex = 0xFF000000L,
        homeScore = null,
        awayScore = null,
        statusLabel = statusLabel,
        kickoffLabel = kickoffLabel,
        stadiumName = "Stade",
        performancesSummary = "",
    )

    @Test
    fun exactScenario_est16h_ca14h_at09h_onlyCaIsLocked() {
        val fixtures = listOf(
            sampleFixture(
                id = "fx_est_cab",
                homeCode = "EST",
                awayCode = "CAB",
                kickoffLabel = "sam. 2 janv. 2027 • 16h00",
            ),
            sampleFixture(
                id = "fx_ob_ca",
                homeCode = "OB",
                awayCode = "CA",
                kickoffLabel = "sam. 2 janv. 2027 • 14h00",
            ),
        )

        // 09h00 Africa/Tunis : CA (match 14h00 -> verrou 08h00) EST verrouillé ;
        // EST (match 16h00 -> verrou 10h00) RESTE modifiable.
        val at09h00 = tunisMillis(2027, 1, 2, 9, 0)
        val locks09 = ClubMatchLockEngine.evaluateAllClubs(fixtures, at09h00)

        val caAt09 = locks09.getValue("CA")
        val obAt09 = locks09.getValue("OB")
        val estAt09 = locks09.getValue("EST")
        val cabAt09 = locks09.getValue("CAB")
        val essAt09 = locks09.getValue("ESS")

        assertTrue("CA doit être verrouillé à 09h00 (match à 14h00, limite 08h00)", caAt09.isLocked)
        assertEquals("08h00", caAt09.lockTimeLabel)
        assertEquals("14h00", caAt09.kickoffTimeLabel)
        assertTrue("OB (adversaire du CA) doit aussi être verrouillé à 09h00", obAt09.isLocked)

        assertFalse("EST doit rester modifiable à 09h00 (match à 16h00, limite 10h00)", estAt09.isLocked)
        assertEquals("10h00", estAt09.lockTimeLabel)
        assertEquals("16h00", estAt09.kickoffTimeLabel)
        assertFalse("CAB (adversaire de l'EST) doit rester modifiable à 09h00", cabAt09.isLocked)

        assertFalse("ESS (sans match imminent) doit rester modifiable", essAt09.isLocked)

        // À 09h59 : EST reste encore modifiable
        val at09h59 = tunisMillis(2027, 1, 2, 9, 59)
        val locks0959 = ClubMatchLockEngine.evaluateAllClubs(fixtures, at09h59)
        assertFalse(ClubMatchLockEngine.isClubLocked(locks0959, "EST"))
        assertTrue(ClubMatchLockEngine.isClubLocked(locks0959, "CA"))

        // À 10h00 pile : EST devient verrouillé à son tour (6h avant 16h00)
        val at10h00 = tunisMillis(2027, 1, 2, 10, 0)
        val locks10 = ClubMatchLockEngine.evaluateAllClubs(fixtures, at10h00)
        assertTrue("EST doit être verrouillé à 10h00 pile", ClubMatchLockEngine.isClubLocked(locks10, "EST"))
        assertTrue("CAB doit être verrouillé à 10h00 pile", ClubMatchLockEngine.isClubLocked(locks10, "CAB"))
        assertTrue("CA reste verrouillé à 10h00", ClubMatchLockEngine.isClubLocked(locks10, "CA"))
    }

    @Test
    fun resolveFormationWithLocks_keepsLockedCaFixedAndAllowsValidChangeOrBlocksWhenRequired() {
        val playersById = SampleDataProvider.players.associateBy { it.id }
        val baseMembers = SampleDataProvider.defaultTeamMembers
        val fixtures = listOf(
            sampleFixture("fx_est", "EST", "CAB", "sam. 2 janv. 2027 • 16h00"),
            sampleFixture("fx_ca", "OB", "CA", "sam. 2 janv. 2027 • 14h00"),
        )
        val locks09 = ClubMatchLockEngine.evaluateAllClubs(fixtures, tunisMillis(2027, 1, 2, 9, 0))

        val lockedCaStateBefore = baseMembers
            .filter { playersById[it.playerId]?.clubCode?.equals("CA", ignoreCase = true) == true }
            .associate { it.playerId to it.isStarter }

        // Test formation 4-2-3-1 (1 GK, 4 DEF, 5 MID, 1 FWD)
        val res = ClubMatchLockEngine.resolveFormationWithLocks(
            formation = Formation.F_4231,
            members = baseMembers,
            playersById = playersById,
            clubLocks = locks09,
        )

        when (res) {
            is FormationLockResolution.Allowed -> {
                assertEquals(11, res.updatedMembers.count { it.isStarter })
                assertEquals(4, res.updatedMembers.count { !it.isStarter })
                assertEquals(15, res.updatedMembers.size)
                // Aucun joueur du CA (verrouillé) ne doit avoir changé de rôle titulaire/remplaçant
                lockedCaStateBefore.forEach { (id, wasStarter) ->
                    val after = res.updatedMembers.first { it.playerId == id }
                    assertEquals("Le joueur CA verrouillé $id ne doit pas bouger", wasStarter, after.isStarter)
                }
            }
            is FormationLockResolution.Blocked -> {
                assertTrue(res.blockedClubs.any { it.normalizedClubCode == "CA" })
                assertTrue(res.messageFr.contains("CA"))
            }
        }

        // Vérifier le blocage explicite lorsqu'un seul club verrouillé a trop de titulaires pour la formation cible
        val caPlayers = SampleDataProvider.players.filter {
            it.clubCode.equals("CA", ignoreCase = true) && Position.fromName(it.position) == Position.FWD
        }
        if (caPlayers.isNotEmpty()) {
            // Vérification directe : avec 2 attaquants CA titulaires, passer à 4-2-3-1 (1 FWD) DOIT être bloqué
            val twoCaFwdIds = caPlayers.take(2).map { it.id }
            if (twoCaFwdIds.size == 2) {
                val otherMembers = baseMembers.filter {
                    val p = playersById[it.playerId]
                    !(p != null && Position.fromName(p.position) == Position.FWD && it.isStarter)
                }.take(13)
                val customSquad = (twoCaFwdIds.mapIndexed { idx, id ->
                    com.example.data.local.TeamMemberEntity(id, isStarter = true, slotOrder = idx)
                } + otherMembers).take(15)
                if (customSquad.size == 15) {
                    val blocked = ClubMatchLockEngine.resolveFormationWithLocks(
                        formation = Formation.F_4231,
                        members = customSquad,
                        playersById = playersById,
                        clubLocks = locks09,
                    )
                    assertTrue(
                        "Passer de 2 attaquants CA titulaires à 4-2-3-1 (1 FWD) doit être bloqué",
                        blocked is FormationLockResolution.Blocked,
                    )
                }
            }
        }
    }

    @Test
    fun liveFixtureIsLockedAndUnconfirmedStaysUnlocked() {
        val fixtures = listOf(
            sampleFixture("fx_live", "CSS", "ST", "À confirmer", statusLabel = "LIVE 34'"),
            sampleFixture("fx_tbd", "ESZ", "ESM", "À confirmer", statusLabel = "À venir"),
        )
        val locks = ClubMatchLockEngine.evaluateAllClubs(fixtures, tunisMillis(2027, 1, 2, 9, 0))
        assertTrue(ClubMatchLockEngine.isClubLocked(locks, "CSS"))
        assertTrue(ClubMatchLockEngine.isClubLocked(locks, "ST"))
        assertFalse(ClubMatchLockEngine.isClubLocked(locks, "ESZ"))
        assertFalse(ClubMatchLockEngine.isClubLocked(locks, "ESM"))
    }

    @Test
    fun remoteServerConfigOverridesLocalScheduleAndBuildsCanonicalMembersByClub() {
        val fixtures = listOf(
            sampleFixture("fx_est", "EST", "CAB", "sam. 2 janv. 2027 • 16h00"),
        )
        val at09h00 = tunisMillis(2027, 1, 2, 9, 0)
        val serverConfig = RemoteClubLockConfig(
            lockAtMillisByClub = mapOf("EST" to tunisMillis(2027, 1, 2, 8, 30)),
            kickoffAtMillisByClub = mapOf("EST" to tunisMillis(2027, 1, 2, 14, 30)),
            updatedAtMillis = at09h00 - 1000L,
        )
        val locks = ClubMatchLockEngine.evaluateAllClubs(fixtures, at09h00, serverConfig)
        val est = locks.getValue("EST")
        assertTrue(est.isLocked)
        assertEquals("server", est.source)
        assertEquals("08h30", est.lockTimeLabel)

        val playersById = SampleDataProvider.players.associateBy { it.id }
        val membersByClub = ClubMatchLockEngine.buildMembersByClub(SampleDataProvider.defaultTeamMembers, playersById)
        assertNotNull(membersByClub)
        assertEquals(membersByClub.keys.toList(), membersByClub.keys.sorted())
        membersByClub.values.forEach { entries ->
            assertEquals(entries, entries.sorted())
            assertTrue(entries.all { it.endsWith(":0") || it.endsWith(":1") })
        }
    }
}
