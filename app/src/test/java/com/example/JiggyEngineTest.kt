package com.example

import com.example.audio.OnlineVoiceChatManager
import com.example.engine.JiggyBotAI
import com.example.engine.JiggyEngine
import com.example.guide.GuideLanguage
import com.example.guide.HowToPlayContent
import com.example.model.BoardCoord
import com.example.model.GamePiece
import com.example.model.MatchMode
import com.example.model.PieceType
import com.example.model.PlayerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JiggyEngineTest {

    @Test
    fun `paths cover 25 cells anti-clockwise outer then clockwise inner to center`() {
        val p1 = JiggyEngine.PLAYER_ONE_PATH
        val p2 = JiggyEngine.PLAYER_TWO_PATH
        assertEquals(25, p1.size)
        assertEquals(25, p2.size)
        assertEquals(25, p1.toSet().size)
        assertEquals(25, p2.toSet().size)

        assertEquals(BoardCoord(4, 2), p1[0])
        assertEquals(BoardCoord(4, 1), p1[15])
        assertEquals(BoardCoord(3, 1), p1[16])
        assertEquals(BoardCoord(2, 2), p1[24])

        assertEquals(BoardCoord(0, 2), p2[0])
        assertEquals(BoardCoord(0, 3), p2[15])
        assertEquals(BoardCoord(1, 3), p2[16])
        assertEquals(BoardCoord(2, 2), p2[24])
    }

    @Test
    fun `initial pieces create 4 pawns per player at home and move only after initial 4 or 8`() {
        val initial = JiggyEngine.createInitialPieces()
        assertEquals(8, initial.size)
        assertTrue(initial.all { it.type == PieceType.PAWN && it.pathIndex == 0 && !it.needsReEntry && !it.isFinished })
        assertEquals(4, initial.count { it.owner == PlayerId.ONE })
        assertEquals(4, initial.count { it.owner == PlayerId.TWO })

        assertTrue(JiggyEngine.computeLegalMovesForScore(initial, PlayerId.ONE, 1, playerHasStarted = false).isEmpty())
        assertTrue(JiggyEngine.computeLegalMovesForScore(initial, PlayerId.ONE, 2, playerHasStarted = false).isEmpty())
        assertTrue(JiggyEngine.computeLegalMovesForScore(initial, PlayerId.ONE, 3, playerHasStarted = false).isEmpty())

        val movesOn4 = JiggyEngine.computeLegalMovesForScore(initial, PlayerId.ONE, 4, playerHasStarted = false)
        assertEquals(4, movesOn4.size)
        assertTrue(movesOn4.all { it.toPathIndex == 4 })

        val movesOn8 = JiggyEngine.computeLegalMovesForScore(initial, PlayerId.ONE, 8, playerHasStarted = false)
        assertEquals(4, movesOn8.size)
        assertTrue(movesOn8.all { it.toPathIndex == 8 })
    }

    @Test
    fun `all 4 pawns move 1 step per count on all scores 1, 2, 3, 4, and 8`() {
        assertEquals(1, JiggyEngine.stepsForPiece(PieceType.PAWN, 1))
        assertEquals(2, JiggyEngine.stepsForPiece(PieceType.PAWN, 2))
        assertEquals(3, JiggyEngine.stepsForPiece(PieceType.PAWN, 3))
        assertEquals(4, JiggyEngine.stepsForPiece(PieceType.PAWN, 4))
        assertEquals(8, JiggyEngine.stepsForPiece(PieceType.PAWN, 8))
    }

    @Test
    fun `captured pawn re-enters on 4 or 8 leaving remaining 4`() {
        val p1Pawn = GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 0)
        val p2Pawn = GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 10)
        val captureMove = JiggyEngine.computeLegalMovesForScore(listOf(p1Pawn, p2Pawn), PlayerId.ONE, 2, playerHasStarted = true).first()
        val afterCapture = JiggyEngine.applyMove(listOf(p1Pawn, p2Pawn), captureMove)

        val capturedP2Pawn = afterCapture.first { it.id == "p2_pawn_1" }
        assertTrue(capturedP2Pawn.isCapturedWaiting)
        assertEquals(-1, capturedP2Pawn.pathIndex)

        // Pawn cannot re-enter on 1, 2, or 3
        assertTrue(JiggyEngine.computeLegalMovesForScore(listOf(capturedP2Pawn), PlayerId.TWO, 1, playerHasStarted = true).isEmpty())
        assertTrue(JiggyEngine.computeLegalMovesForScore(listOf(capturedP2Pawn), PlayerId.TWO, 2, playerHasStarted = true).isEmpty())
        assertTrue(JiggyEngine.computeLegalMovesForScore(listOf(capturedP2Pawn), PlayerId.TWO, 3, playerHasStarted = true).isEmpty())

        // Pawn can re-enter on 4 (no leftover) OR on 8 (leaving remaining 4)
        val pawnReEntryOn4 = JiggyEngine.computeLegalMovesForScore(listOf(capturedP2Pawn), PlayerId.TWO, 4, playerHasStarted = true)
        assertEquals(1, pawnReEntryOn4.size)
        assertTrue(pawnReEntryOn4.first().isReEntry)
        assertEquals(0, pawnReEntryOn4.first().toPathIndex)
        assertTrue(pawnReEntryOn4.first().producedScores.isEmpty())

        val pawnReEntryOn8 = JiggyEngine.computeLegalMovesForScore(listOf(capturedP2Pawn), PlayerId.TWO, 8, playerHasStarted = true)
        assertEquals(1, pawnReEntryOn8.size)
        assertTrue(pawnReEntryOn8.first().isReEntry)
        assertEquals(0, pawnReEntryOn8.first().toPathIndex)
        assertEquals(listOf(4), pawnReEntryOn8.first().producedScores)
    }

    @Test
    fun `same player pawns cannot share non-safe cell but can share safe house`() {
        val pawn1 = GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 0)
        val pawn2At44 = GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 2)

        val blocked = JiggyEngine.computeLegalMovesForScore(listOf(pawn1, pawn2At44), PlayerId.ONE, 2, playerHasStarted = true)
        assertFalse(blocked.any { it.pieceId == "p1_pawn_1" })

        val pawn2AtSafe = GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 4)
        val allowed = JiggyEngine.computeLegalMovesForScore(listOf(pawn1, pawn2AtSafe), PlayerId.ONE, 4, playerHasStarted = true)
        assertEquals(4, allowed.firstOrNull { it.pieceId == "p1_pawn_1" }?.toPathIndex)
    }

    @Test
    fun `flexible score order - move blocking friendly pawn first so trailing pawn can advance`() {
        // P1 Pawn 1 at index 1, P1 Pawn 2 at index 5 (non-safe), P1 Pawn 3 at index 9 (non-safe), P1 Pawn 4 finished.
        // Scores = [4, 2]:
        // - Playing 4 first fails for Pawn 1 (blocked by Pawn 2 at 5), fails for Pawn 2 (blocked by Pawn 3 at 9),
        //   Wait: Pawn 3 could move 9->13, so let's place Pawn 3 at 22 (cannot move 4 -> 26 > 24).
        // Then on [4, 2]:
        //   - Playing 4 first: Pawn 1 blocked at 5, Pawn 2 at 5->9 ok... so put Pawn 2 at 5 and Pawn 3 at 9 with Pawn 3 at 22?
        // Simpler: Pawn 1 at 0 (Home), Pawn 2 at 2 (non-safe), Pawn 3 at 23, Pawn 4 at 24 (finished).
        // Scores = [2, 1]:
        //   - Pawn 1 at 0 cannot play 2 (blocked by Pawn 2 at 2).
        //   - Pawn 3 at 23 cannot play 2 (25 > 24), can only play 1 (23->24 Goal!).
        //   - Wait: Pawn 2 at 2 can play 2 (2->4) and Pawn 3 plays 1 (23->24).
        // Even cleaner: Pawn 1 at 1 (non-safe), Pawn 2 at 5 (non-safe), Pawn 3 at 24 (finished), Pawn 4 at 24 (finished),
        // with scores [4, 2] where Pawn 2 is at 21 (cannot play 4 -> 25) and Pawn 1 is at 17 (17+4=21 blocked by Pawn 2!).
        // Playing 4 first is IMPOSSIBLE! Player MUST play 2 first (Pawn 2: 21->23), then play 4 (Pawn 1: 17->21)!
        val p1Pawn1 = GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 17)
        val p1Pawn2 = GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 21)
        val p1Pawn3 = GamePiece("p1_pawn_3", PlayerId.ONE, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true)
        val p1Pawn4 = GamePiece("p1_pawn_4", PlayerId.ONE, PieceType.PAWN, "Pawn 4", pathIndex = 24, isFinished = true)

        val pieces = listOf(p1Pawn1, p1Pawn2, p1Pawn3, p1Pawn4)
        val scores = listOf(4, 2)

        assertTrue(JiggyEngine.canCompleteAllScores(pieces, PlayerId.ONE, scores, playerHasStarted = true))
        // Score 4 cannot go first yet; score 2 must clear Pawn 2 from index 21 -> 23 first
        assertTrue(JiggyEngine.computeValidatedMovesForScore(pieces, PlayerId.ONE, 4, scores, playerHasStarted = true).isEmpty())
        val movesFor2 = JiggyEngine.computeValidatedMovesForScore(pieces, PlayerId.ONE, 2, scores, playerHasStarted = true)
        val clearMove = movesFor2.firstOrNull { it.pieceId == "p1_pawn_2" }
        assertTrue(clearMove != null)

        val afterClear = JiggyEngine.applyMove(pieces, clearMove!!)
        val movesFor4After = JiggyEngine.computeValidatedMovesForScore(afterClear, PlayerId.ONE, 4, listOf(4), playerHasStarted = true)
        val pawn1Move4 = movesFor4After.firstOrNull { it.pieceId == "p1_pawn_1" }
        assertTrue(pawn1Move4 != null)
        assertEquals(21, pawn1Move4!!.toPathIndex)
    }

    @Test
    fun `winner detected only when all 4 pawns reach center and progress scales across 4 pawns`() {
        val threeFinished = listOf(
            GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_3", PlayerId.ONE, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_4", PlayerId.ONE, PieceType.PAWN, "Pawn 4", pathIndex = 0),
            GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 24, isFinished = true),
            GamePiece("p2_pawn_2", PlayerId.TWO, PieceType.PAWN, "Pawn 2", pathIndex = 0),
            GamePiece("p2_pawn_3", PlayerId.TWO, PieceType.PAWN, "Pawn 3", pathIndex = 0),
            GamePiece("p2_pawn_4", PlayerId.TWO, PieceType.PAWN, "Pawn 4", pathIndex = 0)
        )
        assertNull(JiggyEngine.checkWinner(threeFinished))
        assertEquals(0.75f, JiggyEngine.progressPercentage(threeFinished, PlayerId.ONE), 0.001f)
        assertEquals(0.25f, JiggyEngine.progressPercentage(threeFinished, PlayerId.TWO), 0.001f)

        val allFourFinished = threeFinished.map {
            if (it.id == "p1_pawn_4") it.copy(pathIndex = 24, isFinished = true) else it
        }
        assertEquals(4, JiggyEngine.countCenterPieces(allFourFinished, PlayerId.ONE))
        assertEquals(1, JiggyEngine.countCenterPieces(allFourFinished, PlayerId.TWO))
        assertEquals(5, JiggyEngine.totalCenterPieces(allFourFinished))
        assertEquals(1.0f, JiggyEngine.progressPercentage(allFourFinished, PlayerId.ONE), 0.001f)
        assertEquals(PlayerId.ONE, JiggyEngine.checkWinner(allFourFinished))
        assertNull(JiggyEngine.checkWinner(JiggyEngine.createInitialPieces()))
    }

    @Test
    fun `player three and four paths cover 25 unique cells and turn inward at immediate left of home`() {
        val p3 = JiggyEngine.PLAYER_THREE_PATH
        val p4 = JiggyEngine.PLAYER_FOUR_PATH
        assertEquals(25, p3.size)
        assertEquals(25, p4.size)
        assertEquals(25, p3.toSet().size)
        assertEquals(25, p4.toSet().size)

        assertEquals(BoardCoord(2, 4), p3[0])
        assertEquals(BoardCoord(3, 4), p3[15])
        assertEquals(BoardCoord(3, 3), p3[16])
        assertEquals(BoardCoord(2, 2), p3[24])

        assertEquals(BoardCoord(2, 0), p4[0])
        assertEquals(BoardCoord(1, 0), p4[15])
        assertEquals(BoardCoord(1, 1), p4[16])
        assertEquals(BoardCoord(2, 2), p4[24])
    }

    @Test
    fun `3 player and 4 player modes create 4 pawns each (12 and 16) and cycle anti-clockwise`() {
        assertEquals(
            listOf(PlayerId.ONE, PlayerId.THREE, PlayerId.TWO),
            JiggyEngine.activePlayersFor(MatchMode.THREE_PLAYERS)
        )
        assertEquals(12, JiggyEngine.createInitialPieces(MatchMode.THREE_PLAYERS).size)
        assertEquals(PlayerId.THREE, JiggyEngine.nextTurnPlayer(PlayerId.ONE, MatchMode.THREE_PLAYERS))
        assertEquals(PlayerId.TWO, JiggyEngine.nextTurnPlayer(PlayerId.THREE, MatchMode.THREE_PLAYERS))
        assertEquals(PlayerId.ONE, JiggyEngine.nextTurnPlayer(PlayerId.TWO, MatchMode.THREE_PLAYERS))

        assertEquals(
            listOf(PlayerId.ONE, PlayerId.THREE, PlayerId.TWO, PlayerId.FOUR),
            JiggyEngine.activePlayersFor(MatchMode.FOUR_PLAYERS)
        )
        assertEquals(16, JiggyEngine.createInitialPieces(MatchMode.FOUR_PLAYERS).size)
        assertEquals(PlayerId.FOUR, JiggyEngine.nextTurnPlayer(PlayerId.TWO, MatchMode.FOUR_PLAYERS))
        assertEquals(PlayerId.ONE, JiggyEngine.nextTurnPlayer(PlayerId.FOUR, MatchMode.FOUR_PLAYERS))
    }

    @Test
    fun `two teams mode has 2 sets of 4 pawns, P1 and P3 share Team 1 pawns, P2 and P4 share Team 2 pawns`() {
        val mode = MatchMode.TWO_TEAMS
        val initialPieces = JiggyEngine.createInitialPieces(mode)
        assertEquals(8, initialPieces.size)
        assertTrue(initialPieces.all { it.type == PieceType.PAWN })
        assertTrue(initialPieces.all { it.owner == PlayerId.ONE || it.owner == PlayerId.TWO })
        assertEquals(4, initialPieces.count { it.owner == PlayerId.ONE })
        assertEquals(4, initialPieces.count { it.owner == PlayerId.TWO })

        assertTrue(JiggyEngine.areAllies(PlayerId.ONE, PlayerId.THREE, mode))
        assertTrue(JiggyEngine.areAllies(PlayerId.TWO, PlayerId.FOUR, mode))
        assertFalse(JiggyEngine.areAllies(PlayerId.ONE, PlayerId.TWO, mode))

        assertEquals(PlayerId.TWO, JiggyEngine.nextTurnPlayer(PlayerId.ONE, mode))
        assertEquals(PlayerId.THREE, JiggyEngine.nextTurnPlayer(PlayerId.TWO, mode))
        assertEquals(PlayerId.FOUR, JiggyEngine.nextTurnPlayer(PlayerId.THREE, mode))
        assertEquals(PlayerId.ONE, JiggyEngine.nextTurnPlayer(PlayerId.FOUR, mode))

        // Even if Team 1 pawns were already advanced by P1, P3 cannot move on score 2 until P3 gets 4 or 8
        val p1MovedPawn = GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 4)
        val p3UnstartedOn2 = JiggyEngine.computeLegalMovesForScore(
            pieces = listOf(p1MovedPawn),
            currentTurn = PlayerId.THREE,
            score = 2,
            playerHasStarted = false,
            matchMode = mode
        )
        assertTrue(p3UnstartedOn2.isEmpty())

        // Once P3 has started, P3 moves Team 1's pawn and captures Team 2's pawn
        val p2OpponentPawnAt04 = GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 14)
        val p3MoveAndCapture = JiggyEngine.computeLegalMovesForScore(
            pieces = listOf(p1MovedPawn, p2OpponentPawnAt04),
            currentTurn = PlayerId.THREE,
            score = 2,
            playerHasStarted = true,
            matchMode = mode
        )
        assertEquals(1, p3MoveAndCapture.size)
        assertEquals("p1_pawn_1", p3MoveAndCapture.first().pieceId)
        assertEquals(6, p3MoveAndCapture.first().toPathIndex)
        assertEquals(listOf("p2_pawn_1"), p3MoveAndCapture.first().capturedPieceIds)

        // Team 1 wins when all 4 of Team 1's Pawns reach Center Goal
        val team1Finished = initialPieces.map { piece ->
            if (piece.owner == PlayerId.ONE) piece.copy(pathIndex = 24, isFinished = true) else piece
        }
        val names = mapOf(PlayerId.ONE to "A", PlayerId.TWO to "B", PlayerId.THREE to "C", PlayerId.FOUR to "D")
        val winner = JiggyEngine.checkMatchWinner(team1Finished, mode, names, "Team Surya", "Team Chandra")
        assertEquals(1, winner?.winningTeam)
        assertEquals("Team Surya", winner?.displayTitle)
    }

    @Test
    fun `fair bot chooses immediate winning move over non-winning moves`() {
        val botPieces = listOf(
            GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 24, isFinished = true),
            GamePiece("p2_pawn_2", PlayerId.TWO, PieceType.PAWN, "Pawn 2", pathIndex = 24, isFinished = true),
            GamePiece("p2_pawn_3", PlayerId.TWO, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true),
            GamePiece("p2_pawn_4", PlayerId.TWO, PieceType.PAWN, "Pawn 4", pathIndex = 22),
            GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 5)
        )
        val choice = JiggyBotAI.chooseBestMove(
            pieces = botPieces,
            botPlayerId = PlayerId.TWO,
            pendingScores = listOf(2),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS
        )
        assertTrue(choice != null)
        assertEquals("p2_pawn_4", choice!!.move.pieceId)
        assertTrue(choice.move.reachesGoal)
    }

    @Test
    fun `fair bot prioritizes capturing opponent pawn and respects flexible score ordering`() {
        // P2 Pawn 1 at 17, P2 Pawn 2 at 21 (cannot move 4), P2 Pawn 3 & 4 finished.
        // Pending scores [4, 2]: Bot MUST pick index 1 (score 2) first to clear Pawn 2 (21->23), then Pawn 1 moves 4 (17->21).
        val pieces = listOf(
            GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 17),
            GamePiece("p2_pawn_2", PlayerId.TWO, PieceType.PAWN, "Pawn 2", pathIndex = 21),
            GamePiece("p2_pawn_3", PlayerId.TWO, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true),
            GamePiece("p2_pawn_4", PlayerId.TWO, PieceType.PAWN, "Pawn 4", pathIndex = 24, isFinished = true)
        )
        val choice = JiggyBotAI.chooseBestMove(
            pieces = pieces,
            botPlayerId = PlayerId.TWO,
            pendingScores = listOf(4, 2),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS
        )
        assertTrue(choice != null)
        assertEquals(1, choice!!.scoreIndex)
        assertEquals(2, choice.move.scoreUsed)
        assertTrue(choice.move.pieceId in setOf("p2_pawn_1", "p2_pawn_2"))

        // Capturing check: P2 Pawn 1 at index 4 can capture P1 Pawn 1 at P2 index 6 = (4,0) (P1 index 14) on score 2
        val captureBoard = listOf(
            GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = 4),
            GamePiece("p2_pawn_2", PlayerId.TWO, PieceType.PAWN, "Pawn 2", pathIndex = 8),
            GamePiece("p2_pawn_3", PlayerId.TWO, PieceType.PAWN, "Pawn 3", pathIndex = 0),
            GamePiece("p2_pawn_4", PlayerId.TWO, PieceType.PAWN, "Pawn 4", pathIndex = 0),
            GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 14)
        )
        val capChoice = JiggyBotAI.chooseBestMove(
            pieces = captureBoard,
            botPlayerId = PlayerId.TWO,
            pendingScores = listOf(2),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS
        )
        assertTrue(capChoice != null)
        assertEquals("p2_pawn_1", capChoice!!.move.pieceId)
        assertEquals(listOf("p1_pawn_1"), capChoice.move.capturedPieceIds)
    }

    @Test
    fun `fair bot obeys unstarted gate and two-teams shared 4 pawns`() {
        val initial = JiggyEngine.createInitialPieces(MatchMode.TWO_PLAYERS)
        assertNull(
            JiggyBotAI.chooseBestMove(
                pieces = initial,
                botPlayerId = PlayerId.TWO,
                pendingScores = listOf(3),
                playerHasStarted = false,
                matchMode = MatchMode.TWO_PLAYERS
            )
        )

        // In TWO_TEAMS, Bot seat THREE moves Team 1's (PlayerId.ONE's) pawns fairly
        val teamPieces = JiggyEngine.createInitialPieces(MatchMode.TWO_TEAMS)
        val p3BotChoice = JiggyBotAI.chooseBestMove(
            pieces = teamPieces,
            botPlayerId = PlayerId.THREE,
            pendingScores = listOf(4),
            playerHasStarted = false,
            matchMode = MatchMode.TWO_TEAMS
        )
        assertTrue(p3BotChoice != null)
        assertTrue(p3BotChoice!!.move.pieceId.startsWith("p1_pawn_"))
    }

    @Test
    fun `pawn re-entry on 8 leaves remaining 4 usable by same pawn or any other active pawn`() {
        val capturedPawn1 = GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = -1, needsReEntry = true)
        val activePawn2 = GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 5)
        val activePawn3 = GamePiece("p1_pawn_3", PlayerId.ONE, PieceType.PAWN, "Pawn 3", pathIndex = 2)
        val finishedPawn4 = GamePiece("p1_pawn_4", PlayerId.ONE, PieceType.PAWN, "Pawn 4", pathIndex = 24, isFinished = true)
        val pieces = listOf(capturedPawn1, activePawn2, activePawn3, finishedPawn4)

        val scores = listOf(8, 1)
        val validatedFor8 = JiggyEngine.computeValidatedMovesForScore(
            pieces = pieces,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 8,
            remainingScores = scores,
            playerHasStarted = true
        )
        val reEntryMove = validatedFor8.firstOrNull { it.pieceId == "p1_pawn_1" && it.isReEntry }
        assertTrue(reEntryMove != null)
        assertEquals(listOf(4), reEntryMove!!.producedScores)

        val afterReEntry = JiggyEngine.applyMove(pieces, reEntryMove)
        val remaining = JiggyEngine.nextRemainingScores(scores, reEntryMove.consumedScores, reEntryMove.producedScores)
        assertEquals(listOf(1, 4), remaining)

        // Remaining 4 can validly move the SAME pawn (0->4), Pawn 2 (5->9), or Pawn 3 (2->6)
        val movesForRemaining4 = JiggyEngine.computeValidatedMovesForScore(
            pieces = afterReEntry,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 4,
            remainingScores = remaining,
            playerHasStarted = true
        )
        val movableIdsWith4 = movesForRemaining4.map { it.pieceId }.toSet()
        assertTrue("p1_pawn_1" in movableIdsWith4)
        assertTrue("p1_pawn_2" in movableIdsWith4)
        assertTrue("p1_pawn_3" in movableIdsWith4)

        // Fair Bot cleanly chooses Pawn re-entry with 8 and uses leftover 4
        val botChoice = JiggyBotAI.chooseBestMove(
            pieces = listOf(
                GamePiece("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, "Pawn 1", pathIndex = -1, needsReEntry = true),
                GamePiece("p2_pawn_2", PlayerId.TWO, PieceType.PAWN, "Pawn 2", pathIndex = 24, isFinished = true),
                GamePiece("p2_pawn_3", PlayerId.TWO, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true),
                GamePiece("p2_pawn_4", PlayerId.TWO, PieceType.PAWN, "Pawn 4", pathIndex = 24, isFinished = true)
            ),
            botPlayerId = PlayerId.TWO,
            pendingScores = listOf(8, 2),
            playerHasStarted = true,
            matchMode = MatchMode.TWO_PLAYERS
        )
        assertTrue(botChoice != null)
        assertEquals("p2_pawn_1", botChoice!!.move.pieceId)
        assertTrue(botChoice.move.isReEntry)
        assertEquals(listOf(4), botChoice.move.producedScores)
    }

    @Test
    fun `multilingual how to play guide covers all 9 requested languages for Asta Chamma`() {
        assertEquals(9, GuideLanguage.entries.size)
        val expectedLanguages = setOf(
            "English", "Telugu", "Tamil", "Kannada", "Odia",
            "Malayalam", "Marathi", "Bhojpuri", "Hindi"
        )
        assertEquals(expectedLanguages, GuideLanguage.entries.map { it.englishName }.toSet())

        GuideLanguage.entries.forEach { lang ->
            val guide = HowToPlayContent.guideFor(lang)
            assertTrue("${lang.englishName} title blank", guide.mainTitle.isNotBlank())
            assertTrue("${lang.englishName} title should mention Asta Chamma", guide.mainTitle.contains("Asta Chamma"))
            assertTrue("${lang.englishName} fairPlay blank", guide.fairPlayNotice.isNotBlank())
            assertTrue("${lang.englishName} downloadPdfLabel blank", guide.downloadPdfLabel.isNotBlank())
            assertEquals("${lang.englishName} sections count", 4, guide.sections.size)
            assertEquals("${lang.englishName} score rows count", 4, guide.scoreTableRows.size)
            guide.sections.forEach { sec ->
                assertTrue("${lang.englishName} section title blank", sec.title.isNotBlank())
                assertTrue("${lang.englishName} section body blank", sec.body.length > 60)
                assertTrue("${lang.englishName} section caption blank", sec.imageCaption.isNotBlank())
                assertTrue("${lang.englishName} section image missing", sec.imageResId != 0)
            }
        }
    }

    @Test
    fun `voice mu-law compression round trip preserves audio waveform envelope`() {
        val samples = listOf<Short>(0, 250, -250, 2400, -4800, 16000, -24000, 32000)
        samples.forEach { s ->
            val encoded = OnlineVoiceChatManager.linearToMuLaw(s)
            val decoded = OnlineVoiceChatManager.muLawToLinear(encoded)
            val tolerance = (kotlin.math.abs(s.toInt()) * 0.12).toInt().coerceAtLeast(32)
            assertTrue(
                "Sample $s decoded to $decoded outside tolerance $tolerance",
                kotlin.math.abs(s - decoded) <= tolerance
            )
        }
    }

    @Test
    fun `viewmodel initializes cleanly with 8 pawns for default 2-player Asta Chamma`() {
        val vm = com.example.viewmodel.JiggyViewModel()
        val initial = vm.uiState.value
        assertTrue(initial.soundEnabled)
        assertEquals(GuideLanguage.ENGLISH, initial.preferredGuideLanguage)
        assertEquals(8, initial.pieces.size)
        assertTrue(initial.pieces.all { it.type == PieceType.PAWN })

        vm.setGuideLanguage(GuideLanguage.TELUGU)
        assertEquals(GuideLanguage.TELUGU, vm.uiState.value.preferredGuideLanguage)
    }

    @Test
    fun `final coin reaching goal on 4 or 8 is invalid when follow-up score has no coin left to move`() {
        // 3 pawns already at Goal; last Pawn 4 is at step 20 (needs 4 to reach Goal 24).
        val lastCoinNeeds4 = listOf(
            GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_3", PlayerId.ONE, PieceType.PAWN, "Pawn 3", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_4", PlayerId.ONE, PieceType.PAWN, "Pawn 4", pathIndex = 20)
        )
        // Rolled 4 followed by 2 -> moving 4 finishes last coin, leaving 2 unplayable! Must be INVALID.
        assertFalse(
            JiggyEngine.canCompleteAllScores(
                pieces = lastCoinNeeds4,
                currentTurn = PlayerId.ONE,
                remainingScores = listOf(4, 2),
                playerHasStarted = true
            )
        )
        assertTrue(
            JiggyEngine.computeValidatedMovesForScore(
                pieces = lastCoinNeeds4,
                currentTurn = PlayerId.ONE,
                scoreToPlay = 4,
                remainingScores = listOf(4, 2),
                playerHasStarted = true
            ).isEmpty()
        )

        // Last Pawn 4 at step 16 (needs 8 to reach Goal 24); rolled 8 followed by 1 -> INVALID.
        val lastCoinNeeds8 = lastCoinNeeds4.map {
            if (it.id == "p1_pawn_4") it.copy(pathIndex = 16) else it
        }
        assertFalse(
            JiggyEngine.canCompleteAllScores(
                pieces = lastCoinNeeds8,
                currentTurn = PlayerId.ONE,
                remainingScores = listOf(8, 1),
                playerHasStarted = true
            )
        )
        assertTrue(
            JiggyEngine.computeValidatedMovesForScore(
                pieces = lastCoinNeeds8,
                currentTurn = PlayerId.ONE,
                scoreToPlay = 8,
                remainingScores = listOf(8, 1),
                playerHasStarted = true
            ).isEmpty()
        )

        // Last Pawn 4 at step 19 (needs 5 to reach Goal 24); rolled 4 + 1 -> VALID (consumes both 4 and 1).
        val lastCoinNeeds5 = lastCoinNeeds4.map {
            if (it.id == "p1_pawn_4") it.copy(pathIndex = 19) else it
        }
        assertTrue(
            JiggyEngine.canCompleteAllScores(
                pieces = lastCoinNeeds5,
                currentTurn = PlayerId.ONE,
                remainingScores = listOf(4, 1),
                playerHasStarted = true
            )
        )

        // When another Pawn is still on the board (Pawn 3 at step 10), Pawn 4 CAN finish on 4 while Pawn 3 consumes 2.
        val twoCoinsLeft = listOf(
            GamePiece("p1_pawn_1", PlayerId.ONE, PieceType.PAWN, "Pawn 1", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_2", PlayerId.ONE, PieceType.PAWN, "Pawn 2", pathIndex = 24, isFinished = true),
            GamePiece("p1_pawn_3", PlayerId.ONE, PieceType.PAWN, "Pawn 3", pathIndex = 10),
            GamePiece("p1_pawn_4", PlayerId.ONE, PieceType.PAWN, "Pawn 4", pathIndex = 20)
        )
        assertTrue(
            JiggyEngine.canCompleteAllScores(
                pieces = twoCoinsLeft,
                currentTurn = PlayerId.ONE,
                remainingScores = listOf(4, 2),
                playerHasStarted = true
            )
        )
        val movesFor4 = JiggyEngine.computeValidatedMovesForScore(
            pieces = twoCoinsLeft,
            currentTurn = PlayerId.ONE,
            scoreToPlay = 4,
            remainingScores = listOf(4, 2),
            playerHasStarted = true
        )
        assertTrue(movesFor4.any { it.pieceId == "p1_pawn_4" && it.reachesGoal })
    }

    @Test
    fun `online board rotation places every player's own home coins on the bottom side and is invertible`() {
        // Local mode (null perspective) uses 0 rotation
        assertEquals(0, JiggyEngine.boardRotationQuarterTurnsCW(null, MatchMode.TWO_PLAYERS))

        // Solo 2P/3P/4P: each player's Home maps to visual bottom (4, 2)
        PlayerId.entries.forEach { seat ->
            val turns = JiggyEngine.boardRotationQuarterTurnsCW(seat, MatchMode.FOUR_PLAYERS)
            val visualHome = JiggyEngine.logicalToVisualCoord(JiggyEngine.homeCoordFor(seat), turns)
            assertEquals("Seat $seat should see their own Home at bottom (4,2)", BoardCoord(4, 2), visualHome)
            assertEquals(BoardCoord(2, 2), JiggyEngine.logicalToVisualCoord(BoardCoord(2, 2), turns))
        }

        // 2-Player specific check: P1 red bottom (0 turns), P2 blue bottom (2 turns = 180 deg)
        assertEquals(0, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.ONE, MatchMode.TWO_PLAYERS))
        assertEquals(2, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.TWO, MatchMode.TWO_PLAYERS))
        assertEquals(BoardCoord(0, 2), JiggyEngine.logicalToVisualCoord(JiggyEngine.PLAYER_ONE_HOME, 2))
        assertEquals(BoardCoord(4, 2), JiggyEngine.logicalToVisualCoord(JiggyEngine.PLAYER_TWO_HOME, 2))

        // TWO_TEAMS mode: Team 1 (P1 & P3) both see Team 1 Home at bottom; Team 2 (P2 & P4) both see Team 2 Home at bottom
        assertEquals(0, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.ONE, MatchMode.TWO_TEAMS))
        assertEquals(0, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.THREE, MatchMode.TWO_TEAMS))
        assertEquals(2, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.TWO, MatchMode.TWO_TEAMS))
        assertEquals(2, JiggyEngine.boardRotationQuarterTurnsCW(PlayerId.FOUR, MatchMode.TWO_TEAMS))

        // Invertibility check across every cell and every quarter turn
        for (q in 0..3) {
            for (r in 0 until JiggyEngine.GRID_SIZE) {
                for (c in 0 until JiggyEngine.GRID_SIZE) {
                    val orig = BoardCoord(r, c)
                    val visual = JiggyEngine.logicalToVisualCoord(orig, q)
                    val back = JiggyEngine.visualToLogicalCoord(visual, q)
                    assertEquals("Round-trip failed for $orig with q=$q", orig, back)
                }
            }
        }
    }

    @Test
    fun `pawn animations walk on 1-2-3, run on 4, jump on 8, and extend duration for stabbing captures`() {
        assertEquals(com.example.model.MoveAnimKind.WALK, com.example.model.moveAnimKindForScore(1, isReEntry = false))
        assertEquals(com.example.model.MoveAnimKind.WALK, com.example.model.moveAnimKindForScore(2, isReEntry = false))
        assertEquals(com.example.model.MoveAnimKind.WALK, com.example.model.moveAnimKindForScore(3, isReEntry = false))
        assertEquals(com.example.model.MoveAnimKind.RUN, com.example.model.moveAnimKindForScore(4, isReEntry = false))
        assertEquals(com.example.model.MoveAnimKind.JUMP, com.example.model.moveAnimKindForScore(8, isReEntry = false))
        assertEquals(com.example.model.MoveAnimKind.RE_ENTRY, com.example.model.moveAnimKindForScore(4, isReEntry = true))

        val walkNoCapture = com.example.model.BoardMoveAnimation(
            id = "a1",
            pieceId = "p1_pawn_1",
            owner = PlayerId.ONE,
            type = PieceType.PAWN,
            scoreUsed = 2,
            kind = com.example.model.MoveAnimKind.WALK,
            waypoints = listOf(BoardCoord(4, 2), BoardCoord(4, 3), BoardCoord(4, 4))
        )
        val walkWithStab = walkNoCapture.copy(
            capturedVictims = listOf(
                com.example.model.CapturedVictimAnim("p2_pawn_1", PlayerId.TWO, PieceType.PAWN, BoardCoord(4, 4))
            )
        )
        val tNormal = com.example.ui.components.computeMoveAnimationTiming(walkNoCapture)
        val tStab = com.example.ui.components.computeMoveAnimationTiming(walkWithStab)
        assertEquals(0L, tNormal.stabMs)
        assertTrue(tStab.stabMs > 0L)
        assertTrue(tStab.totalMs > tNormal.totalMs)
    }
}
