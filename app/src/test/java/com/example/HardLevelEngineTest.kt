package com.example

import com.example.engine.JiggyEngine
import com.example.model.BoardCoord
import com.example.model.GameLevel
import com.example.model.JuvvaRank
import com.example.model.MatchMode
import com.example.model.PlayerId
import com.example.model.ResolvedDiceTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HardLevelEngineTest {

    @Test
    fun playerOneHardPath_matchesAnnotatedDiagramWithDiagonalJumpAndZuvvaPoint() {
        val path = JiggyEngine.pathFor(PlayerId.ONE, GameLevel.HARD)
        assertEquals(81, path.size)
        assertEquals(81, path.toSet().size)
        assertEquals(BoardCoord(8, 4), path.first())
        assertEquals(BoardCoord(8, 3), path[31])
        assertEquals("Diagonal jump must land on safe house (7,1)", BoardCoord(7, 1), path[32])
        assertEquals(BoardCoord(6, 2), path[56])
        assertEquals("P1 Zuvva point must be (6,6)", BoardCoord(6, 6), path[68])
        assertEquals(BoardCoord(6, 3), path[71])
        assertEquals(BoardCoord(5, 4), path[79])
        assertEquals(BoardCoord(4, 4), path.last())

        for (i in 0 until path.lastIndex) {
            if (i == 31) continue // Special diagonal jump (8,3) -> (7,1)
            val a = path[i]
            val b = path[i + 1]
            val manhattan = abs(a.row - b.row) + abs(a.col - b.col)
            assertEquals("Step $i ($a -> $b) must be orthogonal", 1, manhattan)
            assertTrue("Row out of bounds: $a", a.row in 0..8)
            assertTrue("Col out of bounds: $a", a.col in 0..8)
        }
    }

    @Test
    fun allFourRotatedHardPaths_haveUniqueHomesAndZuvvaPoints() {
        val expectedHomes = mapOf(
            PlayerId.ONE to BoardCoord(8, 4),
            PlayerId.TWO to BoardCoord(0, 4),
            PlayerId.THREE to BoardCoord(4, 8),
            PlayerId.FOUR to BoardCoord(4, 0)
        )
        val expectedZuvvas = mapOf(
            PlayerId.ONE to BoardCoord(6, 6),
            PlayerId.TWO to BoardCoord(2, 2),
            PlayerId.THREE to BoardCoord(2, 6),
            PlayerId.FOUR to BoardCoord(6, 2)
        )
        expectedHomes.forEach { (player, expectedHome) ->
            val path = JiggyEngine.pathFor(player, GameLevel.HARD)
            assertEquals(81, path.size)
            assertEquals(81, path.toSet().size)
            assertEquals(expectedHome, path.first())
            assertEquals(expectedZuvvas[player], JiggyEngine.juvvaPointCoordFor(player))
            assertTrue("Zuvva point must be a safe house", JiggyEngine.isSafeHouse(JiggyEngine.juvvaPointCoordFor(player), GameLevel.HARD))
            assertEquals(BoardCoord(4, 4), path.last())
        }
    }

    private fun fixedFaceRandom(faceUps: List<Boolean>): kotlin.random.Random =
        object : kotlin.random.Random() {
            private var boolIdx = 0
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextBoolean(): Boolean = faceUps.getOrElse(boolIdx++) { false }
            override fun nextFloat(): Float = 0.5f
        }

    @Test
    fun hardScoring_oneCanBe11AndTwoIsOnlyTwoAndAllDownIs16() {
        val allDown = JiggyEngine.generateRoll(
            tool = ResolvedDiceTool.COWRIE_SHELLS,
            random = fixedFaceRandom(List(8) { false }),
            gameLevel = GameLevel.HARD
        )
        assertEquals(16, allDown.score)
        assertTrue(allDown.allSameSide)

        val oneUp = JiggyEngine.generateRoll(
            tool = ResolvedDiceTool.COWRIE_SHELLS,
            random = fixedFaceRandom(listOf(true) + List(7) { false }),
            gameLevel = GameLevel.HARD
        )
        assertTrue(oneUp.requiresScoreChoice)
        assertEquals(listOf(1, 11), oneUp.scoreChoices)

        val twoUp = JiggyEngine.generateRoll(
            tool = ResolvedDiceTool.TAMARIND_SEEDS,
            random = fixedFaceRandom(listOf(true, true) + List(6) { false }),
            gameLevel = GameLevel.HARD
        )
        assertFalse("2 must NOT offer 12", twoUp.requiresScoreChoice)
        assertEquals(listOf(2), twoUp.scoreChoices)

        listOf(4, 6, 8, 11, 16).forEach { score ->
            assertTrue("Expected bonus for $score", JiggyEngine.isBonusScore(score, GameLevel.HARD))
        }
        listOf(1, 2, 3, 5, 7, 12).forEach { score ->
            assertFalse("Did not expect single-roll bonus for $score", JiggyEngine.isBonusScore(score, GameLevel.HARD))
        }
    }

    @Test
    fun hardDirectInHouseStart_movesImmediatelyWithoutEntryScore() {
        val pieces4P = JiggyEngine.createInitialPieces(MatchMode.FOUR_PLAYERS, GameLevel.HARD)
        assertEquals(32, pieces4P.size)
        assertTrue(pieces4P.all { it.isAtHome && it.pathIndex == 0 })

        val movesOnThree = JiggyEngine.computeLegalMovesForScore(
            pieces = pieces4P,
            currentTurn = PlayerId.ONE,
            score = 3,
            playerHasStarted = false,
            matchMode = MatchMode.FOUR_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = false
        )
        assertTrue("Direct in-house pawns must move on score 3", movesOnThree.isNotEmpty())
        assertTrue(movesOnThree.all { it.toPathIndex == 3 })
    }

    @Test
    fun hardRing0Loop_cyclesOuterCircleUntilFirstKillThenJumpsTo71() {
        val base = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD)
        val atEdge = base.map { p ->
            if (p.id == "p1_pawn_1") p.copy(pathIndex = 30) else p
        }
        // Locked (no kill yet): rolling 4 wraps 30 -> 31 -> 0 -> 1 -> 2
        val loopMove = JiggyEngine.computeLegalMovesForScore(
            pieces = atEdge,
            currentTurn = PlayerId.ONE,
            score = 4,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = false
        ).first { it.pieceId == "p1_pawn_1" }
        assertEquals(2, loopMove.toPathIndex)
        assertEquals(BoardCoord(8, 6), loopMove.targetCoord)

        // Unlocked (has kill): rolling 2 jumps diagonally from 31 (8,3) to 32 (7,1)
        val jumpMove = JiggyEngine.computeLegalMovesForScore(
            pieces = atEdge,
            currentTurn = PlayerId.ONE,
            score = 2,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = true
        ).first { it.pieceId == "p1_pawn_1" }
        assertEquals(32, jumpMove.toPathIndex)
        assertEquals(BoardCoord(7, 1), jumpMove.targetCoord)
    }

    @Test
    fun hardZuvvaFormationAndSixPlusSixMovement_workCorrectly() {
        val base = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD)
        // Place 3 pawns at Zuvva point 68 and 1 pawn at 66
        val setup = base.map { p ->
            when (p.id) {
                "p1_pawn_1", "p1_pawn_2", "p1_pawn_3" -> p.copy(pathIndex = 68)
                "p1_pawn_4" -> p.copy(pathIndex = 66)
                else -> p
            }
        }
        // Pawn at 68 cannot move ahead in isolation before Big Juvva forms
        val movesOn2 = JiggyEngine.computeLegalMovesForScore(
            pieces = setup,
            currentTurn = PlayerId.ONE,
            score = 2,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = true
        )
        assertFalse(movesOn2.any { it.pieceId in setOf("p1_pawn_1", "p1_pawn_2", "p1_pawn_3") })
        val landOnZuvva = movesOn2.first { it.pieceId == "p1_pawn_4" }
        assertEquals(68, landOnZuvva.toPathIndex)

        // Applying the 4th pawn landing on 68 forms BIG_JUVVA (x4)
        val afterBig = JiggyEngine.applyMove(setup, landOnZuvva, GameLevel.HARD)
        assertEquals(4, afterBig.count { it.owner == PlayerId.ONE && it.juvvaRank == JuvvaRank.BIG_JUVVA })

        // Big Juvva cannot move on score 6 alone, but moves 3 steps on 6+6=12!
        assertFalse(
            JiggyEngine.computeLegalMovesForScore(
                pieces = afterBig,
                currentTurn = PlayerId.ONE,
                score = 6,
                matchMode = MatchMode.TWO_PLAYERS,
                gameLevel = GameLevel.HARD,
                hasUnlockedInner = true
            ).any { it.isJuvvaMove }
        )
        val twelveMoves = JiggyEngine.computeValidatedMovesForScore(
            pieces = afterBig,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 6,
            remainingScores = listOf(6, 6),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = true
        ).filter { it.isJuvvaMove }
        assertEquals(1, twelveMoves.size)
        assertEquals(12, twelveMoves.first().scoreUsed)
        assertEquals(listOf(6, 6), twelveMoves.first().consumedScores)
        assertEquals(71, twelveMoves.first().toPathIndex) // 68 + 3 steps
    }

    @Test
    fun hardZuvvaOrderingAndKillHierarchy_enforceAllRules() {
        val base = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD)
        // P1 has Big Juvva at 70 (non-safe (6,4)), Small Juvva at 69 (non-safe (6,5)), Single at 68
        val pieces = base.map { p ->
            when (p.id) {
                "p1_pawn_1", "p1_pawn_2", "p1_pawn_3", "p1_pawn_4" ->
                    p.copy(pathIndex = 70, juvvaGroupId = "p1_big_juvva", juvvaRank = JuvvaRank.BIG_JUVVA)
                "p1_pawn_5", "p1_pawn_6" ->
                    p.copy(pathIndex = 69, juvvaGroupId = "p1_small_juvva", juvvaRank = JuvvaRank.SMALL_JUVVA)
                "p1_pawn_7" -> p.copy(pathIndex = 68)
                else -> p
            }
        }
        // Small Juvva cannot overtake Big Juvva (69 + 2 = 71 > 70)
        assertFalse(
            JiggyEngine.computeLegalMovesForScore(
                pieces = pieces,
                currentTurn = PlayerId.ONE,
                score = 4, // 2 steps for Small Juvva -> 71 > 70
                matchMode = MatchMode.TWO_PLAYERS,
                gameLevel = GameLevel.HARD,
                hasUnlockedInner = true
            ).any { it.pieceId == "p1_pawn_5" }
        )
        // Single cannot overtake Small Juvva (68 + 2 = 70 > 69)
        assertFalse(
            JiggyEngine.computeLegalMovesForScore(
                pieces = pieces,
                currentTurn = PlayerId.ONE,
                score = 2,
                matchMode = MatchMode.TWO_PLAYERS,
                gameLevel = GameLevel.HARD,
                hasUnlockedInner = true
            ).any { it.pieceId == "p1_pawn_7" }
        )
    }

    @Test
    fun hardScoreSeven_cannotKillOpponent() {
        val base = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD)
        val targetCoord = JiggyEngine.pathFor(PlayerId.ONE, GameLevel.HARD)[10] // (2,8), non-safe
        val p2Idx = JiggyEngine.pathFor(PlayerId.TWO, GameLevel.HARD).indexOf(targetCoord)
        val pieces = base.map { p ->
            when (p.id) {
                "p1_pawn_1" -> p.copy(pathIndex = 3)
                "p2_pawn_1" -> p.copy(pathIndex = p2Idx)
                else -> p
            }
        }
        val sevenMoves = JiggyEngine.computeLegalMovesForScore(
            pieces = pieces,
            currentTurn = PlayerId.ONE,
            score = 7,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = true
        )
        assertFalse("Score 7 must NOT kill p2_pawn_1", sevenMoves.any { it.pieceId == "p1_pawn_1" })
        assertTrue("Other pawns without a kill can still move validly on 7", sevenMoves.any { it.pieceId == "p1_pawn_2" })
    }

    @Test
    fun hardWinner_requiresAll8PawnsAtGoalIndex80() {
        val pieces = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD)
        val sevenFinished = pieces.map { p ->
            if (p.owner == PlayerId.ONE && p.id != "p1_pawn_8") {
                p.copy(pathIndex = 80, isFinished = true)
            } else p
        }
        assertFalse(JiggyEngine.hasPlayerFinishedAllPieces(sevenFinished, PlayerId.ONE, MatchMode.TWO_PLAYERS, GameLevel.HARD))

        val eightFinished = sevenFinished.map { p ->
            if (p.id == "p1_pawn_8") p.copy(pathIndex = 80, isFinished = true) else p
        }
        assertTrue(JiggyEngine.hasPlayerFinishedAllPieces(eightFinished, PlayerId.ONE, MatchMode.TWO_PLAYERS, GameLevel.HARD))
        assertEquals(PlayerId.ONE, JiggyEngine.checkWinner(eightFinished, GameLevel.HARD))
    }

    @Test
    fun hardInnerRingLock_opponentCaptureDoesNotUnlockPlayerAndBonusChainStaysOnRing0() {
        // Player 2 (bot) captured Player 1, so only Player 2 is in innerUnlockedPlayers.
        val uiState = com.example.model.JiggyUiState(
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            innerUnlockedPlayers = setOf(PlayerId.TWO)
        )
        assertTrue("Player 2 who made a capture should have inner ring unlocked", uiState.hasUnlockedInner(PlayerId.TWO))
        assertFalse("Player 1 with 0 captures must stay locked out of inner squares", uiState.hasUnlockedInner(PlayerId.ONE))

        // Player 1 has a pawn at index 29 on outer Ring 0 and rolls a bonus chain [4, 3].
        val pieces = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD).map { p ->
            if (p.id == "p1_pawn_1") p.copy(pathIndex = 29) else p
        }
        val firstMoves = JiggyEngine.computeValidatedMovesForScore(
            pieces = pieces,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 4,
            remainingScores = listOf(4, 3),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = uiState.hasUnlockedInner(PlayerId.ONE)
        )
        val firstMove = firstMoves.first { it.pieceId == "p1_pawn_1" }
        assertTrue("First move in bonus chain must wrap on Ring 0 (< 32)", firstMove.toPathIndex < JiggyEngine.HARD_RING0_SIZE)
        assertEquals(1, firstMove.toPathIndex)

        val afterFirst = JiggyEngine.applyMove(pieces, firstMove, GameLevel.HARD)
        val secondMoves = JiggyEngine.computeValidatedMovesForScore(
            pieces = afterFirst,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 3,
            remainingScores = listOf(3),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = uiState.hasUnlockedInner(PlayerId.ONE)
        )
        assertTrue(
            "Every move while unlocked=false must stay on outer Ring 0 (0..31)",
            secondMoves.all { it.toPathIndex < JiggyEngine.HARD_RING0_SIZE }
        )
    }

    @Test
    fun hardInnerUnlock_onceOnePawnInsideRemainingPawnsEnterInnerRingInsteadOfRevolving() {
        // Player 1 has pawn 1 already inside Ring 1 (index 35) and pawn 2 at outer Ring 0 (index 30).
        val pieces = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS, GameLevel.HARD).map { p ->
            when (p.id) {
                "p1_pawn_1" -> p.copy(pathIndex = 35)
                "p1_pawn_2" -> p.copy(pathIndex = 30)
                else -> p
            }
        }
        val uiState = com.example.model.JiggyUiState(
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            pieces = pieces,
            innerUnlockedPlayers = emptySet() // Even if set were stale/empty, pawn 1 inside guarantees unlock
        )
        assertTrue(
            "Having any pawn inside Ring 1 must guarantee inner ring is unlocked for all remaining pawns",
            uiState.hasUnlockedInner(PlayerId.ONE)
        )

        val moves = JiggyEngine.computeLegalMovesForScore(
            pieces = pieces,
            currentTurn = PlayerId.ONE,
            score = 3,
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS,
            gameLevel = GameLevel.HARD,
            hasUnlockedInner = uiState.hasUnlockedInner(PlayerId.ONE)
        )
        val pawn2Move = moves.first { it.pieceId == "p1_pawn_2" }
        assertEquals(
            "Second pawn at index 30 rolling 3 must enter inner Ring 1 (index 33) instead of wrapping to index 1",
            33,
            pawn2Move.toPathIndex
        )
    }
}
