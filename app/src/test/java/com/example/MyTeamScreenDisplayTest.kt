package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.data.local.SampleDataProvider
import com.example.data.model.Formation
import com.example.data.model.FormationEngine
import com.example.data.model.Position
import com.example.ui.screens.MyTeamScreen
import com.example.ui.theme.FantasyLigueTheme
import com.example.ui.viewmodel.FantasyUiState
import com.example.ui.viewmodel.SquadPlayerUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class MyTeamScreenDisplayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val verticalScrollContainer: SemanticsMatcher =
        hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun buildState(formation: Formation): FantasyUiState {
        val playersById = SampleDataProvider.players.associateBy { it.id }
        val team = SampleDataProvider.defaultUserTeam.copy(formationName = formation.name)
        val rawMembers = SampleDataProvider.defaultTeamMembers
        val reconciled = FormationEngine.reconcile(
            formation = formation,
            items = rawMembers,
            getId = { it.playerId },
            getPosition = { Position.fromName(playersById.getValue(it.playerId).position) },
            getIsStarter = { it.isStarter },
            getFantasyPoints = { playersById.getValue(it.playerId).fantasyPoints },
            getPriceTnd = { playersById.getValue(it.playerId).priceTnd },
            getName = { playersById.getValue(it.playerId).name },
            captainId = team.captainPlayerId,
            viceCaptainId = team.viceCaptainPlayerId,
        )
        val squad = reconciled.starters.mapIndexed { idx, m ->
            val p = playersById.getValue(m.playerId)
            SquadPlayerUi(p, isStarter = true, slotOrder = idx, isCaptain = p.id == reconciled.captainId, isViceCaptain = p.id == reconciled.viceCaptainId)
        } + reconciled.bench.mapIndexed { idx, m ->
            val p = playersById.getValue(m.playerId)
            SquadPlayerUi(p, isStarter = false, slotOrder = reconciled.starters.size + idx, isCaptain = p.id == reconciled.captainId, isViceCaptain = p.id == reconciled.viceCaptainId)
        }
        return FantasyUiState(
            isLoading = false,
            userTeam = team.copy(captainPlayerId = reconciled.captainId, viceCaptainPlayerId = reconciled.viceCaptainId),
            allPlayers = SampleDataProvider.players,
            squad = squad,
        )
    }

    @Test
    fun mobile433_renders3Fwds11Starters4BenchAndJerseysWithin48x58dp() {
        val state = buildState(Formation.F_433)
        assertEquals(11, state.starters.size)
        assertEquals(4, state.bench.size)
        assertEquals(3, state.starters.count { Position.fromName(it.player.position) == Position.FWD })
        assertEquals(3, state.starters.count { Position.fromName(it.player.position) == Position.MID })
        assertEquals(4, state.starters.count { Position.fromName(it.player.position) == Position.DEF })
        assertEquals(1, state.starters.count { Position.fromName(it.player.position) == Position.GK })

        composeTestRule.setContent {
            FantasyLigueTheme {
                Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                    MyTeamScreen(
                        state = state,
                        onSelectFormation = {},
                        onSetCaptain = {},
                        onSwapPlayerTap = {},
                        onCancelSwap = {},
                        onOpenTransferForPlayer = {},
                        onOpenTransfers = {},
                        onUpdateTeamName = {},
                        onResetDemoTeam = {},
                        onOpenReminders = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("11 tit. • 4 remp.").assertIsDisplayed()
        composeTestRule.onNode(verticalScrollContainer).performScrollToNode(hasTestTag("pitch_row_4-3-3_3"))
        for (i in 0..3) {
            composeTestRule.onNodeWithTag("pitch_row_4-3-3_$i").assertIsDisplayed()
        }

        // Verify all 11 starter jerseys <= 48x58dp
        for (sp in state.starters) {
            val bounds = composeTestRule.onNodeWithTag("pitch_jersey_${sp.player.id}", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue("Starter jersey ${sp.player.id} width ${bounds.width} <= 48.5.dp", bounds.width <= 48.5.dp)
            assertTrue("Starter jersey ${sp.player.id} height ${bounds.height} <= 58.5.dp", bounds.height <= 58.5.dp)
        }

        // Scroll to bench and verify all 4 substitutes and jerseys <= 48x58dp
        composeTestRule.onNode(verticalScrollContainer).performScrollToNode(hasTestTag("bench_row"))
        composeTestRule.onNodeWithText("REMPLAÇANTS (4)").assertIsDisplayed()
        for (sp in state.bench) {
            composeTestRule.onNodeWithTag("bench_player_${sp.player.id}").assertIsDisplayed()
            val bounds = composeTestRule.onNodeWithTag("bench_jersey_${sp.player.id}", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue("Bench jersey ${sp.player.id} width ${bounds.width} <= 48.5.dp", bounds.width <= 48.5.dp)
            assertTrue("Bench jersey ${sp.player.id} height ${bounds.height} <= 58.5.dp", bounds.height <= 58.5.dp)
        }
    }

    @Test
    @Config(sdk = [34], qualifiers = "w960dp-h800dp-xhdpi")
    fun desktop4231_rendersAll5RowsAndJerseysWithin58x68dp() {
        val state = buildState(Formation.F_4231)
        assertEquals(11, state.starters.size)
        assertEquals(4, state.bench.size)

        composeTestRule.setContent {
            FantasyLigueTheme {
                Box(modifier = Modifier.width(960.dp).height(800.dp)) {
                    MyTeamScreen(
                        state = state,
                        onSelectFormation = {},
                        onSetCaptain = {},
                        onSwapPlayerTap = {},
                        onCancelSwap = {},
                        onOpenTransferForPlayer = {},
                        onOpenTransfers = {},
                        onUpdateTeamName = {},
                        onResetDemoTeam = {},
                        onOpenReminders = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("11 tit. • 4 remp.").assertIsDisplayed()
        composeTestRule.onNode(verticalScrollContainer).performScrollToNode(hasTestTag("pitch_row_4-2-3-1_4"))
        for (i in 0..4) {
            composeTestRule.onNodeWithTag("pitch_row_4-2-3-1_$i").assertIsDisplayed()
        }
        for (sp in state.starters) {
            val starterBounds = composeTestRule.onNodeWithTag("pitch_jersey_${sp.player.id}", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue("Desktop starter jersey ${sp.player.id} width ${starterBounds.width} <= 58.5.dp", starterBounds.width <= 58.5.dp)
            assertTrue("Desktop starter jersey ${sp.player.id} height ${starterBounds.height} <= 68.5.dp", starterBounds.height <= 68.5.dp)
        }

        composeTestRule.onNode(verticalScrollContainer).performScrollToNode(hasTestTag("bench_row"))
        composeTestRule.onAllNodesWithTag("bench_row").assertCountEquals(1)
        composeTestRule.onNodeWithText("REMPLAÇANTS (4)").assertIsDisplayed()
        for (sp in state.bench) {
            composeTestRule.onNodeWithTag("bench_player_${sp.player.id}").assertIsDisplayed()
            val benchBounds = composeTestRule.onNodeWithTag("bench_jersey_${sp.player.id}", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
            assertTrue("Desktop bench jersey ${sp.player.id} width ${benchBounds.width} <= 58.5.dp", benchBounds.width <= 58.5.dp)
            assertTrue("Desktop bench jersey ${sp.player.id} height ${benchBounds.height} <= 68.5.dp", benchBounds.height <= 68.5.dp)
        }
    }
}
