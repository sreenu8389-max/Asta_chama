package com.example.engine

import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.LegalMove
import com.example.model.MatchMode
import com.example.model.PieceType
import com.example.model.PlayerId
import kotlin.random.Random

data class BotMoveChoice(
    val scoreIndex: Int,
    val move: LegalMove
)

/**
 * Fair, rule-compliant Asta Chamma bot AI.
 * Evaluates only public board positions and scores already rolled fairly by JiggyEngine.
 * Never rigs dice outcomes or peers into future rolls.
 */
object JiggyBotAI {

    fun chooseBestMove(
        pieces: List<GamePiece>,
        botPlayerId: PlayerId,
        pendingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true,
        random: Random = Random.Default
    ): BotMoveChoice? {
        if (pendingScores.isEmpty()) return null

        val candidates = mutableListOf<Pair<BotMoveChoice, Double>>()
        val seenKeys = HashSet<String>()

        for (scoreIdx in pendingScores.indices) {
            val score = pendingScores[scoreIdx]
            val validMoves = JiggyEngine.computeValidatedMovesForScore(
                pieces = pieces,
                currentTurn = botPlayerId,
                scoreToPlay = score,
                remainingScores = pendingScores,
                playerHasStarted = playerHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner
            )

            for (move in validMoves) {
                val dedupeKey = "${score}_${move.pieceId}_${move.isYardEntry}_${move.consumedScores.size}_${move.producedScores.size}_${move.toPathIndex}"
                if (!seenKeys.add(dedupeKey)) continue

                val nextPieces = JiggyEngine.applyMove(pieces, move, gameLevel)
                val nextRemaining = JiggyEngine.nextRemainingScores(pendingScores, move.consumedScores, move.producedScores)
                val nextStarted = playerHasStarted || move.consumedScores.any { JiggyEngine.isEntryScore(it, gameLevel) }
                val nextUnlockedInner = hasUnlockedInner || move.capturedPieceIds.isNotEmpty()

                val immediateBonus = tacticalMoveBonus(
                    piecesBefore = pieces,
                    move = move,
                    botPlayerId = botPlayerId,
                    wasStarted = playerHasStarted,
                    matchMode = matchMode,
                    gameLevel = gameLevel,
                    wasInnerUnlocked = hasUnlockedInner
                )

                val turnContinuationValue = if (nextRemaining.isEmpty()) {
                    evaluateBoardPosition(nextPieces, botPlayerId, matchMode, gameLevel, nextUnlockedInner)
                } else {
                    evaluateBestContinuation(
                        pieces = nextPieces,
                        botPlayerId = botPlayerId,
                        remainingScores = nextRemaining,
                        playerHasStarted = nextStarted,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = nextUnlockedInner,
                        depthRemaining = 3
                    )
                }

                // Small random tie-breaker so symmetric opening choices feel natural
                val tieNoise = random.nextDouble(0.0, 2.5)
                candidates += BotMoveChoice(scoreIdx, move) to (turnContinuationValue + immediateBonus + tieNoise)
            }
        }

        return candidates.maxByOrNull { it.second }?.first
    }

    /**
     * Picks the stronger score choice for Hard Level dual-choice rolls (1 vs 11).
     */
    fun chooseBestRollChoice(
        pieces: List<GamePiece>,
        botPlayerId: PlayerId,
        choices: List<Int>,
        pendingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.HARD,
        hasUnlockedInner: Boolean = true
    ): Int {
        if (choices.size <= 1) return choices.firstOrNull() ?: 0
        // If one choice grants a bonus roll (e.g. 12 in Hard Level), strongly prefer it when playable
        val bonusChoices = choices.filter { JiggyEngine.isBonusScore(it, gameLevel) }
        if (bonusChoices.isNotEmpty()) {
            return bonusChoices.maxOrNull() ?: choices.last()
        }
        var bestChoice = choices.last()
        var bestValue = Double.NEGATIVE_INFINITY
        for (option in choices) {
            val scoresWithOption = pendingScores + option
            val canComplete = JiggyEngine.canCompleteAllScores(
                pieces = pieces,
                currentTurn = botPlayerId,
                remainingScores = scoresWithOption,
                playerHasStarted = playerHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner
            )
            if (!canComplete) continue
            val value = evaluateBestContinuation(
                pieces = pieces,
                botPlayerId = botPlayerId,
                remainingScores = scoresWithOption,
                playerHasStarted = playerHasStarted || JiggyEngine.isEntryScore(option, gameLevel),
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner,
                depthRemaining = 1
            )
            if (value > bestValue) {
                bestValue = value
                bestChoice = option
            }
        }
        return bestChoice
    }

    private fun evaluateBestContinuation(
        pieces: List<GamePiece>,
        botPlayerId: PlayerId,
        remainingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode,
        gameLevel: GameLevel,
        hasUnlockedInner: Boolean,
        depthRemaining: Int
    ): Double {
        if (remainingScores.isEmpty() || depthRemaining <= 0) {
            return evaluateBoardPosition(pieces, botPlayerId, matchMode, gameLevel, hasUnlockedInner)
        }

        var bestScore = Double.NEGATIVE_INFINITY
        val distinctScores = remainingScores.distinct()

        for (score in distinctScores) {
            val validMoves = JiggyEngine.computeValidatedMovesForScore(
                pieces = pieces,
                currentTurn = botPlayerId,
                scoreToPlay = score,
                remainingScores = remainingScores,
                playerHasStarted = playerHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner
            )

            for (move in validMoves) {
                val nextPieces = JiggyEngine.applyMove(pieces, move, gameLevel)
                val nextRemaining = JiggyEngine.nextRemainingScores(remainingScores, move.consumedScores, move.producedScores)
                val nextStarted = playerHasStarted || move.consumedScores.any { JiggyEngine.isEntryScore(it, gameLevel) }
                val nextUnlockedInner = hasUnlockedInner || move.capturedPieceIds.isNotEmpty()

                val moveBonus = tacticalMoveBonus(
                    piecesBefore = pieces,
                    move = move,
                    botPlayerId = botPlayerId,
                    wasStarted = playerHasStarted,
                    matchMode = matchMode,
                    gameLevel = gameLevel,
                    wasInnerUnlocked = hasUnlockedInner
                ) * 0.85

                val childVal = if (nextRemaining.isEmpty()) {
                    evaluateBoardPosition(nextPieces, botPlayerId, matchMode, gameLevel, nextUnlockedInner)
                } else {
                    evaluateBestContinuation(
                        pieces = nextPieces,
                        botPlayerId = botPlayerId,
                        remainingScores = nextRemaining,
                        playerHasStarted = nextStarted,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = nextUnlockedInner,
                        depthRemaining = depthRemaining - 1
                    )
                }

                bestScore = maxOf(bestScore, childVal + moveBonus)
            }
        }

        return if (bestScore == Double.NEGATIVE_INFINITY) {
            evaluateBoardPosition(pieces, botPlayerId, matchMode, gameLevel, hasUnlockedInner)
        } else {
            bestScore
        }
    }

    private fun tacticalMoveBonus(
        piecesBefore: List<GamePiece>,
        move: LegalMove,
        botPlayerId: PlayerId,
        wasStarted: Boolean,
        matchMode: MatchMode,
        gameLevel: GameLevel,
        wasInnerUnlocked: Boolean
    ): Double {
        var bonus = 0.0
        val movingPiece = piecesBefore.firstOrNull { it.id == move.pieceId }

        if (!wasStarted && move.consumedScores.any { JiggyEngine.isEntryScore(it, gameLevel) }) {
            bonus += 320.0
        }

        if (move.reachesGoal) {
            bonus += if (movingPiece?.type == PieceType.KING) 1600.0 else 1350.0
        }

        if (move.isYardEntry) {
            bonus += 360.0 * move.allMovingPieceIds.size
        } else if (move.isReEntry) {
            bonus += if (movingPiece?.type == PieceType.KING) 680.0 else 460.0
        }

        if (move.capturedPieceIds.isNotEmpty()) {
            // In Medium & Hard Levels, the first capture unlocks inner circles — huge priority!
            if ((gameLevel == GameLevel.MEDIUM || gameLevel == GameLevel.HARD) && !wasInnerUnlocked) {
                bonus += 950.0
            }
            for (capId in move.capturedPieceIds) {
                val victim = piecesBefore.firstOrNull { it.id == capId }
                if (victim != null) {
                    val baseCapture = if (victim.type == PieceType.KING) 880.0 else 560.0
                    val progressSwing = victim.pathIndex.coerceAtLeast(0) * 18.0
                    bonus += baseCapture + progressSwing
                }
            }
        }

        val innerThreshold = (JiggyEngine.centerGoalIndexFor(gameLevel) * 2) / 3
        if (!move.isReEntry && move.fromPathIndex < innerThreshold && move.toPathIndex >= innerThreshold) {
            bonus += 240.0
        }

        // Landing on a safe house protects the piece from capture
        if (!move.reachesGoal && JiggyEngine.isSafeHouse(move.targetCoord, gameLevel)) {
            bonus += if (move.toPathIndex > 0) 150.0 else 45.0
        }

        // Moving King efficiently on large even scores or advancing lagging pieces
        if (movingPiece?.type == PieceType.KING && !move.isReEntry) {
            bonus += (move.toPathIndex - move.fromPathIndex) * 24.0
        }

        // Slight preference for escaping an active threat if leaving a non-safe square
        if (!move.isReEntry && move.fromPathIndex > 0) {
            val fromCoord = JiggyEngine.pathFor(JiggyEngine.controlledPieceOwner(botPlayerId, matchMode), gameLevel)
                .getOrNull(move.fromPathIndex)
            if (fromCoord != null && !JiggyEngine.isSafeHouse(fromCoord, gameLevel) && movingPiece != null) {
                val threatBefore = captureRiskAt(movingPiece, fromCoord, piecesBefore, botPlayerId, matchMode, gameLevel)
                if (threatBefore > 0.0) {
                    bonus += threatBefore * 0.55
                }
            }
        }

        return bonus
    }

    internal fun evaluateBoardPosition(
        pieces: List<GamePiece>,
        botPlayerId: PlayerId,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): Double {
        if (JiggyEngine.hasPlayerFinishedAllPieces(pieces, botPlayerId, matchMode, gameLevel)) {
            return 100_000.0
        }

        val activeSeats = JiggyEngine.activePlayersFor(matchMode)
        for (seat in activeSeats) {
            if (!JiggyEngine.areAllies(seat, botPlayerId, matchMode) &&
                JiggyEngine.hasPlayerFinishedAllPieces(pieces, seat, matchMode, gameLevel)
            ) {
                return -100_000.0
            }
        }

        val myOwner = JiggyEngine.controlledPieceOwner(botPlayerId, matchMode)
        val innerThreshold = (JiggyEngine.centerGoalIndexFor(gameLevel) * 2) / 3
        var score = if ((gameLevel == GameLevel.MEDIUM || gameLevel == GameLevel.HARD) && hasUnlockedInner) 650.0 else 0.0

        val myPieces = pieces.filter { it.owner == myOwner }
        for (piece in myPieces) {
            when {
                piece.isFinished -> {
                    score += if (piece.type == PieceType.KING) 1800.0 else 1500.0
                }
                piece.isInStagingYard -> {
                    score -= 220.0
                }
                piece.isCapturedWaiting -> {
                    score -= if (piece.type == PieceType.KING) 520.0 else 280.0
                }
                piece.isActiveOnBoard -> {
                    val stepWeight = if (piece.type == PieceType.KING) 34.0 else 28.0
                    score += piece.pathIndex * stepWeight
                    if (piece.pathIndex >= innerThreshold) {
                        score += 110.0 // Inner ring security & proximity to goal
                    }
                    val coord = JiggyEngine.coordForPiece(piece, gameLevel)
                    if (coord != null) {
                        if (JiggyEngine.isSafeHouse(coord, gameLevel)) {
                            score += if (piece.pathIndex > 0) 135.0 else 30.0
                        } else {
                            score -= captureRiskAt(piece, coord, pieces, botPlayerId, matchMode, gameLevel)
                        }
                    }
                }
            }
        }

        // Factor enemy progress & captured penalties (summed once per enemy coin set)
        val enemyCoinOwners = pieces.map { it.owner }.distinct()
            .filter { !JiggyEngine.areAllies(it, botPlayerId, matchMode) }
        for (enemyOwner in enemyCoinOwners) {
            val enemyPieces = pieces.filter { it.owner == enemyOwner }
            for (opp in enemyPieces) {
                when {
                    opp.isFinished -> score -= 720.0
                    opp.isInStagingYard -> score += 160.0
                    opp.isCapturedWaiting -> score += if (opp.type == PieceType.KING) 480.0 else 290.0
                    opp.isActiveOnBoard -> score -= opp.pathIndex * 14.0
                }
            }
        }

        return score
    }

    /**
     * Estimates capture vulnerability at [coord] using only public piece positions and fair 4-coin odds.
     */
    private fun captureRiskAt(
        piece: GamePiece,
        coord: com.example.model.BoardCoord,
        allPieces: List<GamePiece>,
        botPlayerId: PlayerId,
        matchMode: MatchMode,
        gameLevel: GameLevel
    ): Double {
        if (JiggyEngine.isSafeHouse(coord, gameLevel)) return 0.0

        var risk = 0.0
        val pieceValue = (160.0 + piece.pathIndex * 14.0) * if (piece.type == PieceType.KING) 1.45 else 1.0

        for (opp in allPieces) {
            if (JiggyEngine.areAllies(opp.owner, botPlayerId, matchMode)) continue
            if (!opp.isActiveOnBoard || opp.type != piece.type) continue

            val oppPath = JiggyEngine.pathFor(opp.owner, gameLevel)
            val targetIdxOnOppPath = oppPath.indexOf(coord)
            if (targetIdxOnOppPath <= opp.pathIndex) continue

            val stepDiff = targetIdxOnOppPath - opp.pathIndex
            val rollProbability = if (gameLevel == GameLevel.HARD) {
                when (stepDiff) {
                    1, 11 -> 8.0 / 256.0
                    2, 12 -> 28.0 / 256.0
                    3 -> 56.0 / 256.0
                    4 -> 70.0 / 256.0
                    5 -> 56.0 / 256.0
                    6 -> 28.0 / 256.0
                    7 -> 8.0 / 256.0
                    8, 16 -> 1.0 / 256.0
                    else -> 0.0
                }
            } else when (opp.type) {
                PieceType.PAWN -> when (stepDiff) {
                    1 -> 4.0 / 16.0
                    2 -> 6.0 / 16.0
                    3 -> 4.0 / 16.0
                    4 -> 1.0 / 16.0
                    8 -> 1.0 / 16.0
                    else -> 0.0
                }
                PieceType.KING -> when (stepDiff) {
                    1 -> 6.0 / 16.0 // roll 2
                    2 -> 1.0 / 16.0 // roll 4
                    4 -> 1.0 / 16.0 // roll 8
                    else -> 0.0
                }
            }

            if (rollProbability > 0.0) {
                risk += pieceValue * rollProbability
            }
        }
        return risk
    }
}

