package com.example

import com.example.data.local.SampleDataProvider
import com.example.data.local.TeamMemberEntity
import com.example.data.model.Formation
import com.example.data.model.FormationEngine
import com.example.data.model.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormationEngineTest {

    private val playersById = SampleDataProvider.players.associateBy { it.id }

    private fun reconcileMembers(
        formation: Formation,
        members: List<TeamMemberEntity>,
        captainId: String,
        viceCaptainId: String,
    ): Pair<FormationEngine.LineupResult<TeamMemberEntity>, List<TeamMemberEntity>> {
        val result = FormationEngine.reconcile(
            formation = formation,
            items = members,
            getId = { it.playerId },
            getPosition = { Position.fromName(playersById.getValue(it.playerId).position) },
            getIsStarter = { it.isStarter },
            getFantasyPoints = { playersById.getValue(it.playerId).fantasyPoints },
            getPriceTnd = { playersById.getValue(it.playerId).priceTnd },
            getName = { playersById.getValue(it.playerId).name },
            captainId = captainId,
            viceCaptainId = viceCaptainId,
        )
        val updated = result.starters.mapIndexed { idx, m ->
            m.copy(isStarter = true, slotOrder = idx)
        } + result.bench.mapIndexed { idx, m ->
            m.copy(isStarter = false, slotOrder = result.starters.size + idx)
        }
        return result to updated
    }

    @Test
    fun formationFromNameSupportsAllFiveTacticalSystems() {
        assertEquals(Formation.F_433, Formation.fromName("4-3-3"))
        assertEquals(Formation.F_442, Formation.fromName("4-4-2"))
        assertEquals(Formation.F_352, Formation.fromName("3-5-2"))
        assertEquals(Formation.F_4231, Formation.fromName("4-2-3-1"))
        assertEquals(Formation.F_343, Formation.fromName("3-4-3"))
        assertEquals(Formation.F_4231, Formation.fromName("  4-2-3-1  "))
        assertEquals(Formation.F_4231, Formation.fromName("F_4231"))
        assertEquals(Formation.F_343, Formation.fromName("F_343"))
    }

    @Test
    fun everyFormationHasExact11Starters4SubstitutesAndExactPitchRows() {
        val baseMembers = SampleDataProvider.defaultTeamMembers
        val originalIds = baseMembers.map { it.playerId }.toSet()
        assertEquals(15, originalIds.size)

        val expectedRows = mapOf(
            Formation.F_433 to listOf(3, 3, 4, 1),
            Formation.F_442 to listOf(2, 4, 4, 1),
            Formation.F_352 to listOf(2, 5, 3, 1),
            Formation.F_4231 to listOf(1, 3, 2, 4, 1),
            Formation.F_343 to listOf(3, 4, 3, 1),
        )

        for (formation in Formation.entries) {
            val (result, updated) = reconcileMembers(
                formation = formation,
                members = baseMembers,
                captainId = SampleDataProvider.defaultUserTeam.captainPlayerId,
                viceCaptainId = SampleDataProvider.defaultUserTeam.viceCaptainPlayerId,
            )

            assertEquals("${formation.displayName} starters size", 11, result.starters.size)
            assertEquals("${formation.displayName} bench size", 4, result.bench.size)
            assertEquals("${formation.displayName} total squad size", 15, updated.size)
            assertEquals(
                "${formation.displayName} preserves exact squad players",
                originalIds,
                updated.map { it.playerId }.toSet(),
            )
            assertTrue(
                "${formation.displayName} matches formation quotas",
                FormationEngine.matchesFormation(
                    formation = formation,
                    starters = result.starters,
                    getPosition = { Position.fromName(playersById.getValue(it.playerId).position) },
                ),
            )

            val starterIds = result.starters.map { it.playerId }.toSet()
            assertTrue(result.captainId in starterIds)
            assertTrue(result.viceCaptainId in starterIds)
            assertNotEquals(result.captainId, result.viceCaptainId)

            val rows = FormationEngine.buildPitchRows(
                formation = formation,
                starters = updated.filter { it.isStarter },
                getPosition = { Position.fromName(playersById.getValue(it.playerId).position) },
                getSlotOrder = { it.slotOrder },
            )
            assertEquals(
                "${formation.displayName} exact pitch row counts",
                expectedRows[formation],
                rows.map { it.size },
            )
        }
    }

    @Test
    fun switchingSuccessivelyAcrossAllFormationsPreservesSquadAndSubstitutes() {
        val sequence = listOf(
            Formation.F_433,
            Formation.F_4231,
            Formation.F_352,
            Formation.F_442,
            Formation.F_343,
            Formation.F_433,
            Formation.F_4231,
            Formation.F_442,
            Formation.F_352,
            Formation.F_343,
            Formation.F_433,
        )

        var currentMembers = SampleDataProvider.defaultTeamMembers
        val originalIds = currentMembers.map { it.playerId }.toSet()
        var currentCap = SampleDataProvider.defaultUserTeam.captainPlayerId
        var currentVice = SampleDataProvider.defaultUserTeam.viceCaptainPlayerId

        for (formation in sequence) {
            val (result, updated) = reconcileMembers(formation, currentMembers, currentCap, currentVice)
            assertEquals(11, result.starters.size)
            assertEquals(4, result.bench.size)
            assertEquals(originalIds, updated.map { it.playerId }.toSet())
            assertEquals(
                formation.fwd,
                result.starters.count { Position.fromName(playersById.getValue(it.playerId).position) == Position.FWD },
            )
            assertEquals(
                formation.mid,
                result.starters.count { Position.fromName(playersById.getValue(it.playerId).position) == Position.MID },
            )
            assertEquals(
                formation.def,
                result.starters.count { Position.fromName(playersById.getValue(it.playerId).position) == Position.DEF },
            )
            assertEquals(
                formation.gk,
                result.starters.count { Position.fromName(playersById.getValue(it.playerId).position) == Position.GK },
            )
            currentMembers = updated
            currentCap = result.captainId
            currentVice = result.viceCaptainId
        }
    }

    @Test
    fun repairsStaleLineupWithOnlyTwoAttackersIn433() {
        // Simulate corrupted state: 4-3-3 but one FWD was mistakenly marked bench (2 FWDs, 4 MIDs)
        val corrupted = SampleDataProvider.defaultTeamMembers.map { m ->
            when (m.playerId) {
                "ca_fwd_01" -> m.copy(isStarter = false)
                "cab_mid_01" -> m.copy(isStarter = true)
                else -> m
            }
        }
        val (result, updated) = reconcileMembers(
            formation = Formation.F_433,
            members = corrupted,
            captainId = "est_fwd_04",
            viceCaptainId = "est_mid_01",
        )

        assertEquals(11, result.starters.size)
        assertEquals(4, result.bench.size)
        assertEquals(15, updated.map { it.playerId }.toSet().size)
        assertEquals(
            3,
            result.starters.count { Position.fromName(playersById.getValue(it.playerId).position) == Position.FWD },
        )
        assertEquals("est_fwd_04", result.captainId)
        assertEquals("est_mid_01", result.viceCaptainId)
    }

    @Test
    fun guarantees11StartersAnd4BenchEvenWhenSquadHasOnlyTwoForwards() {
        // Replace one FWD with an extra MID (15 unique players, only 2 FWDs total)
        val extraMidId = SampleDataProvider.players
            .first { p ->
                Position.fromName(p.position) == Position.MID &&
                    SampleDataProvider.defaultTeamMembers.none { it.playerId == p.id }
            }.id
        val shortFwdSquad = SampleDataProvider.defaultTeamMembers.map { m ->
            if (m.playerId == "ca_fwd_01") m.copy(playerId = extraMidId, isStarter = true) else m
        }
        val originalIds = shortFwdSquad.map { it.playerId }.toSet()
        assertEquals(15, originalIds.size)

        val (result, updated) = reconcileMembers(
            formation = Formation.F_433,
            members = shortFwdSquad,
            captainId = "est_fwd_04",
            viceCaptainId = "est_mid_01",
        )

        assertEquals("Must still display 11 starters", 11, result.starters.size)
        assertEquals("Must still display 4 substitutes", 4, result.bench.size)
        assertEquals("Must preserve all 15 unique players", originalIds, updated.map { it.playerId }.toSet())

        val rows = FormationEngine.buildPitchRows(
            formation = Formation.F_433,
            starters = updated.filter { it.isStarter },
            getPosition = { Position.fromName(playersById.getValue(it.playerId).position) },
            getSlotOrder = { it.slotOrder },
        )
        assertEquals("buildPitchRows must never silently drop any starter", 11, rows.sumOf { it.size })
    }
}
