package com.example.engine

import com.example.model.BoardCoord
import com.example.model.DieFace
import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.JuvvaRank
import com.example.model.LegalMove
import com.example.model.MatchMode
import com.example.model.MatchWinner
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.ResolvedDiceTool
import com.example.model.RollResult
import com.example.model.SafeHouseKind
import kotlin.random.Random

object JiggyEngine {

    const val GRID_SIZE = 5
    const val INNER_ENTRY_INDEX = 15
    val INNER_WAITING_QUEUE_INDICES: Set<Int> = setOf(
        INNER_ENTRY_INDEX - 3,
        INNER_ENTRY_INDEX - 2,
        INNER_ENTRY_INDEX - 1,
        INNER_ENTRY_INDEX
    )
    const val CENTER_GOAL_INDEX = 24
    val CENTER_COORD = BoardCoord(2, 2)

    val PLAYER_ONE_HOME = BoardCoord(4, 2)
    val PLAYER_TWO_HOME = BoardCoord(0, 2)
    val PLAYER_THREE_HOME = BoardCoord(2, 4)
    val PLAYER_FOUR_HOME = BoardCoord(2, 0)

    val SIDE_SAFE_HOUSES: Set<BoardCoord> = setOf(
        BoardCoord(0, 2),
        BoardCoord(2, 0),
        BoardCoord(2, 4),
        BoardCoord(4, 2)
    )

    val INNER_SAFE_HOUSES: Set<BoardCoord> = setOf(
        BoardCoord(1, 1),
        BoardCoord(1, 3),
        BoardCoord(3, 1),
        BoardCoord(3, 3)
    )

    val ALL_SAFE_HOUSES: Set<BoardCoord> = SIDE_SAFE_HOUSES + CENTER_COORD
    val MEDIUM_ALL_SAFE_HOUSES: Set<BoardCoord> = SIDE_SAFE_HOUSES + INNER_SAFE_HOUSES + CENTER_COORD

    // Bottom (4,2) -> anti-clockwise outer -> (4,1) immediate left of Home -> clockwise inner -> (2,2)
    val PLAYER_ONE_PATH: List<BoardCoord> = listOf(
        BoardCoord(4, 2), // 0: Home P1 (Bottom Safe)
        BoardCoord(4, 3), // 1
        BoardCoord(4, 4), // 2
        BoardCoord(3, 4), // 3
        BoardCoord(2, 4), // 4: Right Safe (Home P3)
        BoardCoord(1, 4), // 5
        BoardCoord(0, 4), // 6
        BoardCoord(0, 3), // 7
        BoardCoord(0, 2), // 8: Top Safe (Home P2)
        BoardCoord(0, 1), // 9
        BoardCoord(0, 0), // 10
        BoardCoord(1, 0), // 11
        BoardCoord(2, 0), // 12: Left Safe (Home P4)
        BoardCoord(3, 0), // 13
        BoardCoord(4, 0), // 14
        BoardCoord(4, 1), // 15: Immediate left of Home P1 -> turns inside
        BoardCoord(3, 1), // 16
        BoardCoord(2, 1), // 17
        BoardCoord(1, 1), // 18
        BoardCoord(1, 2), // 19
        BoardCoord(1, 3), // 20
        BoardCoord(2, 3), // 21
        BoardCoord(3, 3), // 22
        BoardCoord(3, 2), // 23
        BoardCoord(2, 2)  // 24: Central Goal
    )

    // Top (0,2): 180-degree rotation of PLAYER_ONE_PATH
    val PLAYER_TWO_PATH: List<BoardCoord> = PLAYER_ONE_PATH.map { (r, c) ->
        BoardCoord(4 - r, 4 - c)
    }

    // Right (2,4): 90-degree CCW rotation of PLAYER_ONE_PATH around (2,2)
    val PLAYER_THREE_PATH: List<BoardCoord> = PLAYER_ONE_PATH.map { (r, c) ->
        BoardCoord(4 - c, r)
    }

    // Left (2,0): 90-degree CW rotation of PLAYER_ONE_PATH around (2,2)
    val PLAYER_FOUR_PATH: List<BoardCoord> = PLAYER_ONE_PATH.map { (r, c) ->
        BoardCoord(c, 4 - r)
    }

    // --- Hard Level (Pedda Asta Chamma · 9×9 Gold & Silver Board) ---
    // Authentic Elders' Rules:
    // - 8 pawns start directly in Home (pathIndex = 0); no entry score required.
    // - 8 shells/seeds: 0 up = 16 (bonus), 1 up = 1 or 11 (11 grants bonus roll), 2 up = 2 (NOT 12), 4/6/8/11/16 = bonus rolls.
    // - Score 7 cannot kill; rolling 7 on a bonus turn cancels the pending kill & bonus roll.
    // - At least 1 kill required to leave outer Ring 0; pawns loop continuously on Ring 0 (0..31) until a kill.
    // - Diagonal jump into Ring 1: (8,3) [31] -> (7,1) [32] (next safe house on the left side).
    // - Zuvva point (6,6) [68] for P1: first 4 pawns form Big Juvva (J4), next 2 form Chinna Juvva (J2), last 2 move solely.
    // - Big Juvva moves on 4, 8, 12 (6+6), 16 (1 step per 4). Chinna Juvva moves on 2, 4, 6, 8, 12 (6+6), 16 (1 step per 2).
    const val HARD_GRID_SIZE = 9
    const val HARD_RING0_SIZE = 32
    const val HARD_RING0_LAST_INDEX = 31
    const val HARD_RING1_ENTRY_INDEX = 32
    const val HARD_JUVVA_POINT_INDEX = 68
    const val HARD_CENTER_GOAL_INDEX = 80
    const val HARD_PAWNS_PER_PLAYER = 8
    const val HARD_DICE_COUNT = 8
    val HARD_CENTER_COORD = BoardCoord(4, 4)

    val HARD_PLAYER_ONE_HOME = BoardCoord(8, 4)
    val HARD_PLAYER_TWO_HOME = BoardCoord(0, 4)
    val HARD_PLAYER_THREE_HOME = BoardCoord(4, 8)
    val HARD_PLAYER_FOUR_HOME = BoardCoord(4, 0)

    val HARD_BONUS_SCORES: Set<Int> = setOf(4, 6, 8, 11, 16)
    val HARD_ENTRY_SCORES: Set<Int> = setOf(4, 6, 8, 11, 16)

    // Exact 28 embossed 'X' safe-house squares mapped from the attached Gold & Silver 9×9 boards.
    val HARD_ALL_SAFE_HOUSES: Set<BoardCoord> = setOf(
        // Row 0
        BoardCoord(0, 0), BoardCoord(0, 4), BoardCoord(0, 8),
        // Row 1
        BoardCoord(1, 1), BoardCoord(1, 3), BoardCoord(1, 5), BoardCoord(1, 7),
        // Row 2
        BoardCoord(2, 2), BoardCoord(2, 6),
        // Row 3
        BoardCoord(3, 1), BoardCoord(3, 4), BoardCoord(3, 7),
        // Row 4 (center 4,4 is Goal Sanctuary)
        BoardCoord(4, 0), BoardCoord(4, 3), BoardCoord(4, 5), BoardCoord(4, 8),
        // Row 5
        BoardCoord(5, 1), BoardCoord(5, 4), BoardCoord(5, 7),
        // Row 6
        BoardCoord(6, 2), BoardCoord(6, 6),
        // Row 7
        BoardCoord(7, 1), BoardCoord(7, 3), BoardCoord(7, 5), BoardCoord(7, 7),
        // Row 8
        BoardCoord(8, 0), BoardCoord(8, 4), BoardCoord(8, 8)
    ) + HARD_CENTER_COORD

    // 81-cell Pedda Asta Chamma path matching the annotated diagram:
    // Ring 0 (32 cells, 0..31, CCW) -> Diagonal Jump (8,3)->(7,1) -> Ring 1 (24 cells, 32..55, CW)
    // -> Ring 2 (13 cells, 56..68, CW to Juvva Point (6,6)) -> Red Inner Path (12 cells, 69..80) -> Goal (4,4)
    val PLAYER_ONE_HARD_PATH: List<BoardCoord> = buildList {
        // Ring 0: bottom-center (8,4) CCW around outer border to (8,3)
        for (c in 4..8) add(BoardCoord(8, c))       // 0..4
        for (r in 7 downTo 0) add(BoardCoord(r, 8))  // 5..12
        for (c in 7 downTo 0) add(BoardCoord(0, c))  // 13..20
        for (r in 1..8) add(BoardCoord(r, 0))        // 21..28
        for (c in 1..3) add(BoardCoord(8, c))        // 29..31
        // Diagonal jump from (8,3) -> (7,1), then Ring 1 CW to (7,2)
        for (r in 7 downTo 1) add(BoardCoord(r, 1))  // 32..38
        for (c in 2..7) add(BoardCoord(1, c))        // 39..44
        for (r in 2..7) add(BoardCoord(r, 7))        // 45..50
        for (c in 6 downTo 2) add(BoardCoord(7, c))  // 51..55
        // Ring 2 outer (black arrows): (6,2) CW to Juvva Point (6,6)
        for (r in 6 downTo 2) add(BoardCoord(r, 2))  // 56..60
        for (c in 3..6) add(BoardCoord(2, c))        // 61..64
        for (r in 3..6) add(BoardCoord(r, 6))        // 65..68 (68 = Juvva Point)
        // Red Inner Path leaving Juvva Point (6,6) -> (6,3) -> (3,3) -> (3,5) -> (5,5) -> (5,4) -> Goal (4,4)
        for (c in 5 downTo 3) add(BoardCoord(6, c))  // 69..71
        for (r in 5 downTo 3) add(BoardCoord(r, 3))  // 72..74
        for (c in 4..5) add(BoardCoord(3, c))        // 75..76
        for (r in 4..5) add(BoardCoord(r, 5))        // 77..78
        add(BoardCoord(5, 4))                        // 79
        // Goal
        add(HARD_CENTER_COORD)                       // 80
    }

    val PLAYER_TWO_HARD_PATH: List<BoardCoord> = PLAYER_ONE_HARD_PATH.map { (r, c) ->
        BoardCoord(8 - r, 8 - c)
    }

    val PLAYER_THREE_HARD_PATH: List<BoardCoord> = PLAYER_ONE_HARD_PATH.map { (r, c) ->
        BoardCoord(8 - c, r)
    }

    val PLAYER_FOUR_HARD_PATH: List<BoardCoord> = PLAYER_ONE_HARD_PATH.map { (r, c) ->
        BoardCoord(c, 8 - r)
    }

    fun juvvaPointCoordFor(playerId: PlayerId): BoardCoord =
        pathFor(playerId, GameLevel.HARD)[HARD_JUVVA_POINT_INDEX]

    val HARD_JUVVA_POINTS: Set<BoardCoord> =
        PlayerId.entries.map { juvvaPointCoordFor(it) }.toSet()

    fun gridSizeFor(gameLevel: GameLevel): Int =
        if (gameLevel == GameLevel.HARD) HARD_GRID_SIZE else GRID_SIZE

    fun centerGoalIndexFor(gameLevel: GameLevel): Int =
        if (gameLevel == GameLevel.HARD) HARD_CENTER_GOAL_INDEX else CENTER_GOAL_INDEX

    fun pawnsPerPlayerFor(gameLevel: GameLevel): Int =
        if (gameLevel == GameLevel.HARD) HARD_PAWNS_PER_PLAYER else 4

    fun diceCountFor(gameLevel: GameLevel): Int =
        if (gameLevel == GameLevel.HARD) HARD_DICE_COUNT else 4

    fun centerCoordFor(gameLevel: GameLevel): BoardCoord =
        if (gameLevel == GameLevel.HARD) HARD_CENTER_COORD else CENTER_COORD

    fun isBonusScore(score: Int, gameLevel: GameLevel): Boolean =
        if (gameLevel == GameLevel.HARD) score in HARD_BONUS_SCORES else (score == 4 || score == 8)

    fun isEntryScore(score: Int, gameLevel: GameLevel): Boolean =
        if (gameLevel == GameLevel.HARD) score in HARD_ENTRY_SCORES else (score == 4 || score == 8)

    fun homeCoordFor(playerId: PlayerId, gameLevel: GameLevel = GameLevel.EASY): BoardCoord =
        if (gameLevel == GameLevel.HARD) {
            when (playerId) {
                PlayerId.ONE -> HARD_PLAYER_ONE_HOME
                PlayerId.TWO -> HARD_PLAYER_TWO_HOME
                PlayerId.THREE -> HARD_PLAYER_THREE_HOME
                PlayerId.FOUR -> HARD_PLAYER_FOUR_HOME
            }
        } else {
            when (playerId) {
                PlayerId.ONE -> PLAYER_ONE_HOME
                PlayerId.TWO -> PLAYER_TWO_HOME
                PlayerId.THREE -> PLAYER_THREE_HOME
                PlayerId.FOUR -> PLAYER_FOUR_HOME
            }
        }

    fun pathFor(playerId: PlayerId, gameLevel: GameLevel = GameLevel.EASY): List<BoardCoord> =
        if (gameLevel == GameLevel.HARD) {
            when (playerId) {
                PlayerId.ONE -> PLAYER_ONE_HARD_PATH
                PlayerId.TWO -> PLAYER_TWO_HARD_PATH
                PlayerId.THREE -> PLAYER_THREE_HARD_PATH
                PlayerId.FOUR -> PLAYER_FOUR_HARD_PATH
            }
        } else {
            when (playerId) {
                PlayerId.ONE -> PLAYER_ONE_PATH
                PlayerId.TWO -> PLAYER_TWO_PATH
                PlayerId.THREE -> PLAYER_THREE_PATH
                PlayerId.FOUR -> PLAYER_FOUR_PATH
            }
        }

    fun activePlayersFor(matchMode: MatchMode): List<PlayerId> = when (matchMode) {
        MatchMode.TWO_PLAYERS -> listOf(PlayerId.ONE, PlayerId.TWO)
        MatchMode.THREE_PLAYERS -> listOf(PlayerId.ONE, PlayerId.THREE, PlayerId.TWO)
        MatchMode.FOUR_PLAYERS -> listOf(PlayerId.ONE, PlayerId.THREE, PlayerId.TWO, PlayerId.FOUR)
        MatchMode.TWO_TEAMS -> listOf(PlayerId.ONE, PlayerId.TWO, PlayerId.THREE, PlayerId.FOUR)
    }

    fun nextTurnPlayer(
        current: PlayerId,
        matchMode: MatchMode,
        abandonedSeats: Set<PlayerId> = emptySet()
    ): PlayerId {
        val order = activePlayersFor(matchMode)
        val idx = order.indexOf(current)
        if (idx < 0) return order.firstOrNull { it !in abandonedSeats } ?: order.first()
        for (offset in 1..order.size) {
            val candidate = order[(idx + offset) % order.size]
            if (candidate !in abandonedSeats) return candidate
        }
        return order[(idx + 1) % order.size]
    }

    fun teammateOf(playerId: PlayerId, matchMode: MatchMode): PlayerId? =
        if (matchMode == MatchMode.TWO_TEAMS) {
            when (playerId) {
                PlayerId.ONE -> PlayerId.THREE
                PlayerId.THREE -> PlayerId.ONE
                PlayerId.TWO -> PlayerId.FOUR
                PlayerId.FOUR -> PlayerId.TWO
            }
        } else {
            null
        }

    fun teamOf(playerId: PlayerId, matchMode: MatchMode): Int = when (matchMode) {
        MatchMode.TWO_TEAMS -> when (playerId) {
            PlayerId.ONE, PlayerId.THREE -> 1 // Player 1 & Player 3 share Team 1 coins
            PlayerId.TWO, PlayerId.FOUR -> 2  // Player 2 & Player 4 share Team 2 coins
        }
        else -> playerId.ordinal + 1
    }

    /**
     * In TWO_TEAMS mode only 2 sets of coins exist on the board:
     * Team 1 (P1 & P3) move PlayerId.ONE's coins; Team 2 (P2 & P4) move PlayerId.TWO's coins.
     */
    fun controlledPieceOwner(playerId: PlayerId, matchMode: MatchMode): PlayerId =
        if (matchMode == MatchMode.TWO_TEAMS) {
            when (playerId) {
                PlayerId.ONE, PlayerId.THREE -> PlayerId.ONE
                PlayerId.TWO, PlayerId.FOUR -> PlayerId.TWO
            }
        } else {
            playerId
        }

    fun areAllies(a: PlayerId, b: PlayerId, matchMode: MatchMode): Boolean =
        a == b || (matchMode == MatchMode.TWO_TEAMS && teamOf(a, matchMode) == teamOf(b, matchMode))

    fun boardRotationQuarterTurnsCW(viewerSeat: PlayerId?, matchMode: MatchMode): Int {
        if (viewerSeat == null) return 0
        return when (controlledPieceOwner(viewerSeat, matchMode)) {
            PlayerId.ONE -> 0
            PlayerId.THREE -> 1
            PlayerId.TWO -> 2
            PlayerId.FOUR -> 3
        }
    }

    fun logicalToVisualCoord(
        logical: BoardCoord,
        quarterTurnsCW: Int,
        gridSize: Int = GRID_SIZE
    ): BoardCoord {
        val last = gridSize - 1
        return when (Math.floorMod(quarterTurnsCW, 4)) {
            1 -> BoardCoord(row = logical.col, col = last - logical.row)
            2 -> BoardCoord(row = last - logical.row, col = last - logical.col)
            3 -> BoardCoord(row = last - logical.col, col = logical.row)
            else -> logical
        }
    }

    fun visualToLogicalCoord(
        visual: BoardCoord,
        quarterTurnsCW: Int,
        gridSize: Int = GRID_SIZE
    ): BoardCoord {
        return logicalToVisualCoord(visual, -quarterTurnsCW, gridSize)
    }

    fun innerEntryCoordFor(playerId: PlayerId): BoardCoord = pathFor(playerId)[INNER_ENTRY_INDEX]

    fun isWaitingInInnerGateQueue(
        piece: GamePiece,
        allPieces: List<GamePiece>,
        hasUnlockedInner: Boolean
    ): Boolean {
        if (hasUnlockedInner || !piece.isActiveOnBoard) return false
        if (piece.pathIndex !in INNER_WAITING_QUEUE_INDICES) return false
        if (piece.pathIndex == INNER_ENTRY_INDEX) return true
        val friendlyOccupiedIndices = allPieces
            .asSequence()
            .filter { it.owner == piece.owner && it.isActiveOnBoard }
            .map { it.pathIndex }
            .toSet()
        return ((piece.pathIndex + 1)..INNER_ENTRY_INDEX).all { it in friendlyOccupiedIndices }
    }

    fun safeHouseKindAt(
        coord: BoardCoord,
        gameLevel: GameLevel = GameLevel.EASY
    ): SafeHouseKind = if (gameLevel == GameLevel.HARD) {
        when {
            coord == HARD_CENTER_COORD -> SafeHouseKind.CENTER_GOAL
            coord == HARD_PLAYER_ONE_HOME || coord == HARD_PLAYER_TWO_HOME ||
                coord == HARD_PLAYER_THREE_HOME || coord == HARD_PLAYER_FOUR_HOME -> SafeHouseKind.SIDE_SAFE
            coord in HARD_ALL_SAFE_HOUSES -> SafeHouseKind.INNER_SAFE
            else -> SafeHouseKind.NONE
        }
    } else {
        when {
            coord == CENTER_COORD -> SafeHouseKind.CENTER_GOAL
            coord in SIDE_SAFE_HOUSES -> SafeHouseKind.SIDE_SAFE
            gameLevel == GameLevel.MEDIUM && coord in INNER_SAFE_HOUSES -> SafeHouseKind.INNER_SAFE
            else -> SafeHouseKind.NONE
        }
    }

    fun isSafeHouse(
        coord: BoardCoord,
        gameLevel: GameLevel = GameLevel.EASY
    ): Boolean = when (gameLevel) {
        GameLevel.EASY -> coord in ALL_SAFE_HOUSES
        GameLevel.MEDIUM -> coord in MEDIUM_ALL_SAFE_HOUSES
        GameLevel.HARD -> coord in HARD_ALL_SAFE_HOUSES
    }

    fun coordForPiece(piece: GamePiece, gameLevel: GameLevel = GameLevel.EASY): BoardCoord? {
        if (piece.needsReEntry || piece.pathIndex < 0) return null
        return pathFor(piece.owner, gameLevel).getOrNull(piece.pathIndex)
    }

    /**
     * Easy Level: 4 Pawns per coin set start directly at Home (pathIndex = 0).
     * Medium Level: 4 Pawns start off the board in staging yard (pathIndex = -1).
     * Hard Level (Pedda Asta Chamma): 8 Pawns start directly in Home (pathIndex = 0) — no entry score required.
     */
    fun createInitialPieces(
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY
    ): List<GamePiece> {
        val coinSetOwners = if (matchMode == MatchMode.TWO_TEAMS) {
            listOf(PlayerId.ONE, PlayerId.TWO)
        } else {
            activePlayersFor(matchMode)
        }
        val initialPathIndex = if (gameLevel == GameLevel.MEDIUM) -1 else 0
        val pawnCount = pawnsPerPlayerFor(gameLevel)
        return coinSetOwners.flatMap { owner ->
            val prefix = when (owner) {
                PlayerId.ONE -> "p1"
                PlayerId.TWO -> "p2"
                PlayerId.THREE -> "p3"
                PlayerId.FOUR -> "p4"
            }
            (1..pawnCount).map { num ->
                GamePiece(
                    id = "${prefix}_pawn_$num",
                    owner = owner,
                    type = PieceType.PAWN,
                    label = "Pawn $num",
                    pathIndex = initialPathIndex
                )
            }
        }
    }

    private val IDLE_OFFSETS_4 = listOf(
        -0.38f to -0.22f,
        0.34f to -0.26f,
        -0.30f to 0.28f,
        0.36f to 0.24f
    )
    private val IDLE_ROTATIONS_4 = listOf(-24f, 18f, 14f, -16f)

    private val IDLE_OFFSETS_8 = listOf(
        -0.68f to -0.34f, -0.24f to -0.38f, 0.22f to -0.34f, 0.66f to -0.30f,
        -0.62f to 0.26f, -0.20f to 0.30f, 0.26f to 0.26f, 0.68f to 0.22f
    )
    private val IDLE_ROTATIONS_8 = listOf(-20f, 16f, -14f, 22f, 12f, -24f, 18f, -16f)

    fun createIdleFaces(tool: ResolvedDiceTool, gameLevel: GameLevel = GameLevel.EASY): List<DieFace> {
        val offsets = if (gameLevel == GameLevel.HARD) IDLE_OFFSETS_8 else IDLE_OFFSETS_4
        val rotations = if (gameLevel == GameLevel.HARD) IDLE_ROTATIONS_8 else IDLE_ROTATIONS_4
        return offsets.mapIndexed { idx, (ox, oy) ->
            DieFace(
                index = idx,
                isFaceUp = idx % 2 == 0,
                rotationDeg = rotations[idx],
                offsetXFraction = ox,
                offsetYFraction = oy
            )
        }
    }

    fun facesFromBoolList(tool: ResolvedDiceTool, facesUp: List<Boolean>): List<DieFace> {
        val isHard = facesUp.size == HARD_DICE_COUNT
        val offsets = if (isHard) IDLE_OFFSETS_8 else IDLE_OFFSETS_4
        val rotations = if (isHard) IDLE_ROTATIONS_8 else IDLE_ROTATIONS_4
        val count = if (isHard) HARD_DICE_COUNT else 4
        return (0 until count).map { idx ->
            val (ox, oy) = offsets[idx]
            DieFace(
                index = idx,
                isFaceUp = facesUp.getOrElse(idx) { idx % 2 == 0 },
                rotationDeg = rotations[idx],
                offsetXFraction = ox,
                offsetYFraction = oy
            )
        }
    }

    fun generateRoll(
        tool: ResolvedDiceTool,
        random: Random = Random.Default,
        gameLevel: GameLevel = GameLevel.EASY
    ): RollResult {
        if (gameLevel == GameLevel.HARD) {
            val slots = IDLE_OFFSETS_8.shuffled(random)
            val faces = (0 until HARD_DICE_COUNT).map { idx ->
                val (qx, qy) = slots[idx]
                DieFace(
                    index = idx,
                    isFaceUp = random.nextBoolean(),
                    rotationDeg = random.nextFloat() * 360f,
                    offsetXFraction = (qx + (random.nextFloat() - 0.5f) * 0.08f).coerceIn(-0.76f, 0.76f),
                    offsetYFraction = (qy + (random.nextFloat() - 0.5f) * 0.10f).coerceIn(-0.46f, 0.46f)
                )
            }
            val upCount = faces.count { it.isFaceUp }
            val choices = when (upCount) {
                0 -> listOf(16)
                1 -> listOf(1, 11)
                else -> listOf(upCount) // 2 is ONLY 2 (not 12)
            }
            val defaultScore = choices.first()
            return RollResult(
                tool = tool,
                faces = faces,
                score = defaultScore,
                allSameSide = defaultScore in HARD_BONUS_SCORES,
                scoreChoices = choices
            )
        }

        val quadrants = listOf(
            -0.42f to -0.28f,
            0.38f to -0.26f,
            -0.36f to 0.28f,
            0.40f to 0.26f
        ).shuffled(random)

        val faces = (0 until 4).map { idx ->
            val (qx, qy) = quadrants[idx]
            DieFace(
                index = idx,
                isFaceUp = random.nextBoolean(),
                rotationDeg = random.nextFloat() * 360f,
                offsetXFraction = (qx + (random.nextFloat() - 0.5f) * 0.14f).coerceIn(-0.62f, 0.62f),
                offsetYFraction = (qy + (random.nextFloat() - 0.5f) * 0.14f).coerceIn(-0.48f, 0.48f)
            )
        }
        val upCount = faces.count { it.isFaceUp }
        val score = if (upCount == 0) 8 else upCount
        val allSame = (upCount == 0 || upCount == 4)
        return RollResult(
            tool = tool,
            faces = faces,
            score = score,
            allSameSide = allSame,
            scoreChoices = listOf(score)
        )
    }

    fun stepsForPiece(pieceType: PieceType, rollScore: Int): Int = when (pieceType) {
        PieceType.PAWN -> rollScore
        PieceType.KING -> if (rollScore % 2 == 0) rollScore / 2 else 0
    }

    fun stepsForJuvva(rank: JuvvaRank, score: Int): Int = when (rank) {
        JuvvaRank.SINGLE -> score
        JuvvaRank.SMALL_JUVVA -> if (score in setOf(2, 4, 6, 8, 12, 16)) score / 2 else 0
        JuvvaRank.BIG_JUVVA -> if (score in setOf(4, 8, 12, 16)) score / 4 else 0
    }

    private fun hasFormedJuvvaRank(pieces: List<GamePiece>, owner: PlayerId, rank: JuvvaRank): Boolean =
        pieces.any { it.owner == owner && it.juvvaRank == rank && !it.needsReEntry && it.pathIndex >= HARD_JUVVA_POINT_INDEX }

    private fun activeJuvvaIndex(pieces: List<GamePiece>, owner: PlayerId, rank: JuvvaRank): Int? =
        pieces.firstOrNull { it.owner == owner && it.juvvaRank == rank && it.isActiveOnBoard }?.pathIndex

    fun hardJuvvaFormationSummary(
        before: List<GamePiece>,
        after: List<GamePiece>,
        owner: PlayerId
    ): String? {
        val hadBig = hasFormedJuvvaRank(before, owner, JuvvaRank.BIG_JUVVA)
        val hasBig = hasFormedJuvvaRank(after, owner, JuvvaRank.BIG_JUVVA)
        if (!hadBig && hasBig) return "Big Juvva (×4) formed at Zuvva point!"
        val hadSmall = hasFormedJuvvaRank(before, owner, JuvvaRank.SMALL_JUVVA)
        val hasSmall = hasFormedJuvvaRank(after, owner, JuvvaRank.SMALL_JUVVA)
        if (!hadSmall && hasSmall) return "Chinna Juvva (×2) formed at Zuvva point!"
        return null
    }

    private fun formPendingJuvvasAtPoint(pieces: List<GamePiece>, owner: PlayerId): List<GamePiece> {
        val owned = pieces.filter { it.owner == owner }
        val bigFormed = hasFormedJuvvaRank(pieces, owner, JuvvaRank.BIG_JUVVA)
        val smallFormed = hasFormedJuvvaRank(pieces, owner, JuvvaRank.SMALL_JUVVA)
        val waitingSingles = owned.filter {
            it.isActiveOnBoard && it.pathIndex == HARD_JUVVA_POINT_INDEX && it.juvvaRank == JuvvaRank.SINGLE
        }
        val prefix = when (owner) {
            PlayerId.ONE -> "p1"
            PlayerId.TWO -> "p2"
            PlayerId.THREE -> "p3"
            PlayerId.FOUR -> "p4"
        }
        val toBind: Pair<Set<String>, Pair<String, JuvvaRank>>? = when {
            !bigFormed && waitingSingles.size >= 4 ->
                waitingSingles.take(4).map { it.id }.toSet() to ("${prefix}_big_juvva" to JuvvaRank.BIG_JUVVA)
            bigFormed && !smallFormed && waitingSingles.size >= 2 ->
                waitingSingles.take(2).map { it.id }.toSet() to ("${prefix}_small_juvva" to JuvvaRank.SMALL_JUVVA)
            else -> null
        }
        if (toBind == null) return pieces
        val (ids, groupInfo) = toBind
        val (groupId, rank) = groupInfo
        return pieces.map { piece ->
            if (piece.id in ids) {
                piece.copy(juvvaGroupId = groupId, juvvaRank = rank)
            } else {
                piece
            }
        }
    }

    private fun computeHardJuvvaMove(
        leadPiece: GamePiece,
        members: List<GamePiece>,
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        score: Int,
        consumedScores: List<Int>,
        matchMode: MatchMode
    ): LegalMove? {
        val steps = stepsForJuvva(leadPiece.juvvaRank, score)
        if (steps <= 0) return null
        val effectiveOwner = controlledPieceOwner(currentTurn, matchMode)
        val playerPath = pathFor(effectiveOwner, GameLevel.HARD)
        val targetIndex = leadPiece.pathIndex + steps
        if (targetIndex > HARD_CENTER_GOAL_INDEX) return null

        // Small Juvva cannot move ahead of Big Juvva (Rule 4)
        val bigIdx = activeJuvvaIndex(pieces, effectiveOwner, JuvvaRank.BIG_JUVVA)
        if (leadPiece.juvvaRank == JuvvaRank.SMALL_JUVVA && bigIdx != null && targetIndex > bigIdx) {
            return null
        }

        val targetCoord = playerPath[targetIndex]
        val safeCell = isSafeHouse(targetCoord, GameLevel.HARD)
        val movingIds = members.map { it.id }.toSet()
        val occupantsAtTarget = pieces.filter { other ->
            other.id !in movingIds &&
                other.isActiveOnBoard &&
                coordForPiece(other, GameLevel.HARD) == targetCoord
        }

        if (!safeCell) {
            val hasBlockingAlly = occupantsAtTarget.any { areAllies(it.owner, currentTurn, matchMode) }
            if (hasBlockingAlly) return null
            val hasStrongerOpponent = occupantsAtTarget.any {
                !areAllies(it.owner, currentTurn, matchMode) &&
                    it.juvvaRank.size > leadPiece.juvvaRank.size
            }
            if (hasStrongerOpponent) return null
        }

        val capturedIds = checkCollisionAndCaptures(
            movingPiece = leadPiece,
            targetCoord = targetCoord,
            allPieces = pieces,
            matchMode = matchMode,
            gameLevel = GameLevel.HARD
        )

        val stepPath = (leadPiece.pathIndex + 1..targetIndex).map { playerPath[it] }
        return LegalMove(
            pieceId = leadPiece.id,
            scoreUsed = score,
            consumedScores = consumedScores,
            isReEntry = false,
            isYardEntry = false,
            groupMemberIds = members.drop(1).map { it.id },
            fromPathIndex = leadPiece.pathIndex,
            toPathIndex = targetIndex,
            stepPath = stepPath,
            targetCoord = targetCoord,
            capturedPieceIds = capturedIds,
            reachesGoal = targetIndex == HARD_CENTER_GOAL_INDEX
        )
    }

    private fun twoSixesHardJuvvaMoves(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        matchMode: MatchMode
    ): List<LegalMove> {
        val effectiveOwner = controlledPieceOwner(currentTurn, matchMode)
        val myActive = pieces.filter { it.owner == effectiveOwner && it.isActiveOnBoard && it.juvvaGroupId != null }
        val groups = myActive.groupBy { it.juvvaGroupId!! }
        return groups.values.mapNotNull { members ->
            val lead = members.first()
            computeHardJuvvaMove(
                leadPiece = lead,
                members = members,
                pieces = pieces,
                currentTurn = currentTurn,
                score = 12,
                consumedScores = listOf(6, 6),
                matchMode = matchMode
            )
        }
    }

    fun computeLegalMovesForScore(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        score: Int,
        playerHasStarted: Boolean = true,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): List<LegalMove> {
        val isEntry = isEntryScore(score, gameLevel)
        if (gameLevel == GameLevel.EASY && !playerHasStarted && !isEntry) {
            return emptyList()
        }

        val effectiveOwner = controlledPieceOwner(currentTurn, matchMode)
        val playerPath = pathFor(effectiveOwner, gameLevel)
        val goalIndex = centerGoalIndexFor(gameLevel)
        val moves = mutableListOf<LegalMove>()
        val myPieces = pieces.filter { it.owner == effectiveOwner && !it.isFinished }

        // Medium Level Ludo-style initial entry from staging yard:
        // Rolling 4 enters up to 2 yard pawns; rolling 8 enters up to 4 yard pawns.
        if (gameLevel == GameLevel.MEDIUM && isEntry) {
            val yardPawns = myPieces.filter { it.isInStagingYard }
            if (yardPawns.isNotEmpty()) {
                val maxToEnter = if (score == 8) 4 else 2
                val entering = yardPawns.take(maxToEnter)
                val leftover = if (score == 8 && yardPawns.size <= 2) listOf(4) else emptyList()
                val homeCoord = playerPath[0]
                moves += LegalMove(
                    pieceId = entering.first().id,
                    scoreUsed = score,
                    consumedScores = listOf(score),
                    producedScores = leftover,
                    isReEntry = true,
                    isYardEntry = true,
                    additionalEnteringPieceIds = entering.drop(1).map { it.id },
                    fromPathIndex = -1,
                    toPathIndex = 0,
                    stepPath = listOf(homeCoord),
                    targetCoord = homeCoord,
                    capturedPieceIds = emptyList(),
                    reachesGoal = false
                )
            }
        }

        val hardBigFormed = if (gameLevel == GameLevel.HARD) hasFormedJuvvaRank(pieces, effectiveOwner, JuvvaRank.BIG_JUVVA) else true
        val hardSmallFormed = if (gameLevel == GameLevel.HARD) hasFormedJuvvaRank(pieces, effectiveOwner, JuvvaRank.SMALL_JUVVA) else true
        val hardBigIdx = if (gameLevel == GameLevel.HARD) activeJuvvaIndex(pieces, effectiveOwner, JuvvaRank.BIG_JUVVA) else null
        val hardSmallIdx = if (gameLevel == GameLevel.HARD) activeJuvvaIndex(pieces, effectiveOwner, JuvvaRank.SMALL_JUVVA) else null
        val seenJuvvaGroups = mutableSetOf<String>()

        for (piece in myPieces) {
            if (piece.isInStagingYard) {
                continue
            } else if (piece.isCapturedWaiting) {
                val canReEnter = when {
                    gameLevel == GameLevel.HARD -> score in HARD_ENTRY_SCORES
                    piece.type == PieceType.PAWN -> score == 4 || score == 8
                    else -> score == 8
                }
                if (canReEnter) {
                    val homeCoord = playerPath[0]
                    val leftover = if (gameLevel != GameLevel.HARD && piece.type == PieceType.PAWN && score == 8) {
                        listOf(4)
                    } else emptyList()
                    moves += LegalMove(
                        pieceId = piece.id,
                        scoreUsed = score,
                        consumedScores = listOf(score),
                        producedScores = leftover,
                        isReEntry = true,
                        isYardEntry = false,
                        fromPathIndex = -1,
                        toPathIndex = 0,
                        stepPath = listOf(homeCoord),
                        targetCoord = homeCoord,
                        capturedPieceIds = emptyList(),
                        reachesGoal = false
                    )
                }
            } else if (piece.isActiveOnBoard) {
                // Hard Level Juvva group movement (moves all 4 or 2 pawns together)
                if (gameLevel == GameLevel.HARD && piece.juvvaGroupId != null && piece.juvvaRank != JuvvaRank.SINGLE) {
                    if (!seenJuvvaGroups.add(piece.juvvaGroupId)) continue
                    val members = myPieces.filter { it.juvvaGroupId == piece.juvvaGroupId && it.isActiveOnBoard }
                    computeHardJuvvaMove(
                        leadPiece = piece,
                        members = members,
                        pieces = pieces,
                        currentTurn = currentTurn,
                        score = score,
                        consumedScores = listOf(score),
                        matchMode = matchMode
                    )?.let { moves += it }
                    continue
                }

                val steps = stepsForPiece(piece.type, score)
                if (steps <= 0) continue

                val targetIndex: Int
                val stepPath: List<BoardCoord>

                if (gameLevel == GameLevel.HARD && !hasUnlockedInner && piece.pathIndex <= HARD_RING0_LAST_INDEX) {
                    // Rule 3: Without at least 1 kill, pawns keep circling outer Ring 0 (0..31) — never wait!
                    val rawTarget = piece.pathIndex + steps
                    targetIndex = if (rawTarget > HARD_RING0_LAST_INDEX) rawTarget % HARD_RING0_SIZE else rawTarget
                    stepPath = (1..steps).map { s -> playerPath[(piece.pathIndex + s) % HARD_RING0_SIZE] }
                } else {
                    targetIndex = piece.pathIndex + steps
                    if (targetIndex > goalIndex) continue

                    if (gameLevel == GameLevel.MEDIUM && !hasUnlockedInner && targetIndex > INNER_ENTRY_INDEX) {
                        continue
                    }

                    // Rule 3b: Pawns cannot leave Zuvva point in isolation until Big Juvva (4) then Small Juvva (2) are formed
                    if (gameLevel == GameLevel.HARD && (!hardBigFormed || !hardSmallFormed)) {
                        if (piece.pathIndex == HARD_JUVVA_POINT_INDEX) continue
                        if (piece.pathIndex < HARD_JUVVA_POINT_INDEX && targetIndex > HARD_JUVVA_POINT_INDEX) continue
                    }

                    // Rules 4 & 5: Single pawns cannot move ahead of Big Juvva or Small Juvva
                    if (gameLevel == GameLevel.HARD) {
                        if (hardBigIdx != null && targetIndex > hardBigIdx) continue
                        if (hardSmallIdx != null && targetIndex > hardSmallIdx) continue
                    }

                    stepPath = (piece.pathIndex + 1..targetIndex).map { playerPath[it] }
                }

                val targetCoord = playerPath[targetIndex]
                val safeCell = isSafeHouse(targetCoord, gameLevel)

                val occupantsAtTarget = pieces.filter { other ->
                    other.id != piece.id &&
                        other.isActiveOnBoard &&
                        coordForPiece(other, gameLevel) == targetCoord
                }

                if (!safeCell) {
                    val hasBlockingPiece = occupantsAtTarget.any { other ->
                        if (gameLevel == GameLevel.HARD) {
                            areAllies(other.owner, currentTurn, matchMode) ||
                                other.juvvaRank.size > piece.juvvaRank.size
                        } else {
                            areAllies(other.owner, currentTurn, matchMode) || other.type != piece.type
                        }
                    }
                    if (hasBlockingPiece) continue
                }

                val capturedIds = checkCollisionAndCaptures(
                    movingPiece = piece,
                    targetCoord = targetCoord,
                    allPieces = pieces,
                    matchMode = matchMode,
                    gameLevel = gameLevel
                )

                // Rule 10: A score of 7 in Hard Level can NEVER be used to kill
                if (gameLevel == GameLevel.HARD && score == 7 && capturedIds.isNotEmpty()) {
                    continue
                }

                moves += LegalMove(
                    pieceId = piece.id,
                    scoreUsed = score,
                    isReEntry = false,
                    isYardEntry = false,
                    fromPathIndex = piece.pathIndex,
                    toPathIndex = targetIndex,
                    stepPath = stepPath,
                    targetCoord = targetCoord,
                    capturedPieceIds = capturedIds,
                    reachesGoal = targetIndex == goalIndex
                )
            }
        }
        return moves
    }

    internal fun nextRemainingScores(
        scores: List<Int>,
        consumed: List<Int>,
        produced: List<Int> = emptyList()
    ): List<Int> {
        val mutable = scores.toMutableList()
        for (s in consumed) {
            mutable.remove(s)
        }
        mutable.addAll(produced)
        return mutable
    }

    private fun twoFoursKingReEntryMove(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY
    ): LegalMove? {
        val effectiveOwner = controlledPieceOwner(currentTurn, matchMode)
        val capturedKing = pieces.firstOrNull {
            it.owner == effectiveOwner && it.isCapturedWaiting && it.type == PieceType.KING
        } ?: return null
        val homeCoord = pathFor(effectiveOwner, gameLevel)[0]
        return LegalMove(
            pieceId = capturedKing.id,
            scoreUsed = 8,
            consumedScores = listOf(4, 4),
            isReEntry = true,
            fromPathIndex = -1,
            toPathIndex = 0,
            stepPath = listOf(homeCoord),
            targetCoord = homeCoord,
            capturedPieceIds = emptyList(),
            reachesGoal = false
        )
    }

    fun canCompleteAllScores(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        remainingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): Boolean {
        if (remainingScores.isEmpty()) return true

        val effectiveHasStarted = playerHasStarted || remainingScores.any { isEntryScore(it, gameLevel) }

        val distinctScores = remainingScores.distinct()
        for (score in distinctScores) {
            val moves = computeLegalMovesForScore(
                pieces = pieces,
                currentTurn = currentTurn,
                score = score,
                playerHasStarted = effectiveHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner
            )
            if (moves.isEmpty()) continue

            val nextHasStarted = playerHasStarted || isEntryScore(score, gameLevel)

            for (move in moves) {
                val nextPieces = applyMove(pieces, move, gameLevel)
                val nextRemaining = nextRemainingScores(remainingScores, move.consumedScores, move.producedScores)
                val nextUnlockedInner = hasUnlockedInner || move.capturedPieceIds.isNotEmpty()
                if (canCompleteAllScores(
                        pieces = nextPieces,
                        currentTurn = currentTurn,
                        remainingScores = nextRemaining,
                        playerHasStarted = nextHasStarted,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = nextUnlockedInner
                    )
                ) {
                    return true
                }
            }
        }

        if (gameLevel == GameLevel.HARD && remainingScores.count { it == 6 } >= 2) {
            for (juvvaMove in twoSixesHardJuvvaMoves(pieces, currentTurn, matchMode)) {
                val nextPieces = applyMove(pieces, juvvaMove, gameLevel)
                val nextRemaining = nextRemainingScores(remainingScores, juvvaMove.consumedScores, juvvaMove.producedScores)
                val nextUnlockedInner = hasUnlockedInner || juvvaMove.capturedPieceIds.isNotEmpty()
                if (canCompleteAllScores(
                        pieces = nextPieces,
                        currentTurn = currentTurn,
                        remainingScores = nextRemaining,
                        playerHasStarted = true,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = nextUnlockedInner
                    )
                ) {
                    return true
                }
            }
        }

        if (remainingScores.count { it == 4 } >= 2) {
            val kingMove = twoFoursKingReEntryMove(pieces, currentTurn, matchMode, gameLevel)
            if (kingMove != null) {
                val nextPieces = applyMove(pieces, kingMove, gameLevel)
                val nextRemaining = nextRemainingScores(remainingScores, kingMove.consumedScores, kingMove.producedScores)
                if (canCompleteAllScores(
                        pieces = nextPieces,
                        currentTurn = currentTurn,
                        remainingScores = nextRemaining,
                        playerHasStarted = true,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = hasUnlockedInner
                    )
                ) {
                    return true
                }
            }
        }
        return false
    }

    fun computeValidatedMovesForScore(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        scoreToPlay: Int,
        remainingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): List<LegalMove> {
        val effectiveHasStarted = playerHasStarted || remainingScores.any { isEntryScore(it, gameLevel) }
        val candidates = computeLegalMovesForScore(
            pieces = pieces,
            currentTurn = currentTurn,
            score = scoreToPlay,
            playerHasStarted = effectiveHasStarted,
            matchMode = matchMode,
            gameLevel = gameLevel,
            hasUnlockedInner = hasUnlockedInner
        ).toMutableList()

        if (gameLevel == GameLevel.HARD && scoreToPlay == 6 && remainingScores.count { it == 6 } >= 2) {
            candidates.addAll(twoSixesHardJuvvaMoves(pieces, currentTurn, matchMode))
        }

        if (scoreToPlay == 4 && remainingScores.count { it == 4 } >= 2) {
            twoFoursKingReEntryMove(pieces, currentTurn, matchMode, gameLevel)?.let { candidates.add(it) }
        }

        return candidates.filter { move ->
            val nextPieces = applyMove(pieces, move, gameLevel)
            val nextRemaining = nextRemainingScores(remainingScores, move.consumedScores, move.producedScores)
            val nextHasStarted = playerHasStarted || move.consumedScores.any { isEntryScore(it, gameLevel) }
            val nextUnlockedInner = hasUnlockedInner || move.capturedPieceIds.isNotEmpty()
            canCompleteAllScores(
                pieces = nextPieces,
                currentTurn = currentTurn,
                remainingScores = nextRemaining,
                playerHasStarted = nextHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = nextUnlockedInner
            )
        }
    }

    fun computePlayableScoreIndices(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        remainingScores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): Set<Int> {
        if (remainingScores.isEmpty()) return emptySet()
        val playableByValue = mutableMapOf<Int, Boolean>()
        val result = mutableSetOf<Int>()
        for (idx in remainingScores.indices) {
            val score = remainingScores[idx]
            val canPlay = playableByValue.getOrPut(score) {
                computeValidatedMovesForScore(
                    pieces = pieces,
                    currentTurn = currentTurn,
                    scoreToPlay = score,
                    remainingScores = remainingScores,
                    playerHasStarted = playerHasStarted,
                    matchMode = matchMode,
                    gameLevel = gameLevel,
                    hasUnlockedInner = hasUnlockedInner
                ).isNotEmpty()
            }
            if (canPlay) result += idx
        }
        return result
    }

    fun checkCollisionAndCaptures(
        movingPiece: GamePiece,
        targetCoord: BoardCoord,
        allPieces: List<GamePiece>,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY
    ): List<String> {
        if (isSafeHouse(targetCoord, gameLevel)) return emptyList()

        return allPieces.filter { other ->
            other.id != movingPiece.id &&
                !areAllies(other.owner, movingPiece.owner, matchMode) &&
                other.isActiveOnBoard &&
                coordForPiece(other, gameLevel) == targetCoord &&
                if (gameLevel == GameLevel.HARD) {
                    // Rules 6-8: Big Juvva kills Big/Small/Single; Small Juvva kills Small/Single; Single kills Single only.
                    movingPiece.juvvaRank.size >= other.juvvaRank.size
                } else {
                    other.type == movingPiece.type
                }
        }.map { it.id }
    }

    fun applyMove(
        pieces: List<GamePiece>,
        move: LegalMove,
        gameLevel: GameLevel = GameLevel.EASY
    ): List<GamePiece> {
        val capturedSet = move.capturedPieceIds.toSet()
        val movingSet = move.allMovingPieceIds.toSet()
        val moved = pieces.map { piece ->
            when {
                piece.id in movingSet -> piece.copy(
                    pathIndex = move.toPathIndex,
                    needsReEntry = false,
                    isFinished = move.reachesGoal
                )
                piece.id in capturedSet -> piece.copy(
                    pathIndex = -1,
                    needsReEntry = true,
                    isFinished = false,
                    juvvaGroupId = null,
                    juvvaRank = JuvvaRank.SINGLE
                )
                else -> piece
            }
        }
        if (gameLevel != GameLevel.HARD) return moved
        val moverOwner = pieces.firstOrNull { it.id == move.pieceId }?.owner ?: return moved
        return formPendingJuvvasAtPoint(moved, moverOwner)
    }

    fun countCenterPieces(pieces: List<GamePiece>, playerId: PlayerId, gameLevel: GameLevel = GameLevel.EASY): Int {
        val goalIndex = centerGoalIndexFor(gameLevel)
        return pieces.count { it.owner == playerId && (it.isFinished || it.pathIndex == goalIndex) }
    }

    fun totalCenterPieces(pieces: List<GamePiece>, gameLevel: GameLevel = GameLevel.EASY): Int {
        val goalIndex = centerGoalIndexFor(gameLevel)
        return pieces.count { it.isFinished || it.pathIndex == goalIndex }
    }

    fun hasPlayerFinishedAllPieces(
        pieces: List<GamePiece>,
        playerId: PlayerId,
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY
    ): Boolean {
        val effectiveOwner = controlledPieceOwner(playerId, matchMode)
        val owned = pieces.filter { it.owner == effectiveOwner }
        val targetCount = pawnsPerPlayerFor(gameLevel)
        if (owned.size < targetCount) return false
        val goalIndex = centerGoalIndexFor(gameLevel)
        val finished = owned.filter { it.isFinished || it.pathIndex == goalIndex }
        return finished.count { it.type == PieceType.PAWN } == targetCount
    }

    fun isMediumDrawDeadlock(
        pieces: List<GamePiece>,
        matchMode: MatchMode,
        innerUnlockedPlayers: Set<PlayerId>
    ): Boolean {
        val coinSetOwners = if (matchMode == MatchMode.TWO_TEAMS) {
            listOf(PlayerId.ONE, PlayerId.TWO)
        } else {
            activePlayersFor(matchMode)
        }
        if (coinSetOwners.isEmpty()) return false
        if (coinSetOwners.any { it in innerUnlockedPlayers }) return false

        return coinSetOwners.all { owner ->
            val owned = pieces.filter { it.owner == owner }
            owned.size == 4 &&
                owned.all { it.isActiveOnBoard } &&
                owned.map { it.pathIndex }.toSet() == INNER_WAITING_QUEUE_INDICES
        }
    }

    fun checkWinner(pieces: List<GamePiece>, gameLevel: GameLevel = GameLevel.EASY): PlayerId? {
        return PlayerId.entries.firstOrNull { hasPlayerFinishedAllPieces(pieces, it, gameLevel = gameLevel) }
    }

    fun checkMatchWinner(
        pieces: List<GamePiece>,
        matchMode: MatchMode,
        playerNames: Map<PlayerId, String>,
        team1Name: String,
        team2Name: String,
        gameLevel: GameLevel = GameLevel.EASY,
        innerUnlockedPlayers: Set<PlayerId> = emptySet()
    ): MatchWinner? {
        if (matchMode == MatchMode.TWO_TEAMS) {
            val team1Done = hasPlayerFinishedAllPieces(pieces, PlayerId.ONE, matchMode, gameLevel)
            if (team1Done) {
                return MatchWinner(winningTeam = 1, winningPlayer = PlayerId.ONE, displayTitle = team1Name)
            }
            val team2Done = hasPlayerFinishedAllPieces(pieces, PlayerId.TWO, matchMode, gameLevel)
            if (team2Done) {
                return MatchWinner(winningTeam = 2, winningPlayer = PlayerId.TWO, displayTitle = team2Name)
            }
        } else {
            val winner = activePlayersFor(matchMode).firstOrNull {
                hasPlayerFinishedAllPieces(pieces, it, matchMode, gameLevel)
            }
            if (winner != null) {
                return MatchWinner(
                    winningTeam = null,
                    winningPlayer = winner,
                    displayTitle = playerNames[winner] ?: winner.defaultName
                )
            }
        }

        if (gameLevel == GameLevel.MEDIUM && isMediumDrawDeadlock(pieces, matchMode, innerUnlockedPlayers)) {
            return MatchWinner(
                winningTeam = null,
                winningPlayer = null,
                displayTitle = "Match Drawn",
                isDraw = true,
                drawReason = "All pawns lined up behind their inner-square entry gates with zero captures, blocking inner entry for every side."
            )
        }
        return null
    }

    fun progressPercentage(pieces: List<GamePiece>, playerId: PlayerId, gameLevel: GameLevel = GameLevel.EASY): Float {
        val owned = pieces.filter { it.owner == playerId }
        if (owned.isEmpty()) return 0f
        val goalIndex = centerGoalIndexFor(gameLevel)
        val totalPawns = pawnsPerPlayerFor(gameLevel).toFloat()
        val total = owned.sumOf { piece ->
            when {
                piece.isFinished -> goalIndex
                piece.isActiveOnBoard -> piece.pathIndex
                else -> 0
            }
        }
        return (total / (goalIndex * totalPawns)).coerceIn(0f, 1f)
    }

    fun teamProgressPercentage(pieces: List<GamePiece>, team: Int, gameLevel: GameLevel = GameLevel.EASY): Float {
        val coinSetOwner = if (team == 1) PlayerId.ONE else PlayerId.TWO
        return progressPercentage(pieces, coinSetOwner, gameLevel)
    }
}
