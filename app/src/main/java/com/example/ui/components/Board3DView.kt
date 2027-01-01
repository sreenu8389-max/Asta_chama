package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.JiggyEngine
import com.example.model.BoardCoord
import com.example.model.BoardMoveAnimation
import com.example.model.BoardStyle
import com.example.model.CoinStyle
import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.HardBoardFinish
import com.example.model.LegalMove
import com.example.model.MatchMode
import com.example.model.PlayerId
import com.example.model.PushpaGoalCelebration
import com.example.model.SafeHouseKind
import com.example.model.paletteForPlayer
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CenterGoalGreen
import com.example.ui.theme.CobaltGrid
import com.example.ui.theme.PlayerFourTeal
import com.example.ui.theme.PlayerOneCrimson
import com.example.ui.theme.PlayerThreeAmber
import com.example.ui.theme.PlayerTwoSapphire
import com.example.ui.theme.SafeCrossOrange

private data class BoardPalette(
    val slabColors: List<Color>,
    val frameColors: List<Color>,
    val rimColors: List<Color>,
    val baseSurface: Color,
    val tileEven: Color,
    val tileOdd: Color,
    val centerTile: Color,
    val p1HomeTile: Color,
    val p2HomeTile: Color,
    val p3HomeTile: Color,
    val p4HomeTile: Color,
    val fallbackSafeTile: Color,
    val topBevelColor: Color,
    val bottomBevelColor: Color,
    val gridLineColor: Color,
    val sideCrossColor: Color,
    val centerCrossColor: Color,
    val goalLabelColor: Color,
    val drawMarbleVeins: Boolean = false
)

private fun boardPaletteFor(style: BoardStyle, activePlayers: List<PlayerId>): BoardPalette = when (style) {
    BoardStyle.CARVED_TEAK_IVORY -> BoardPalette(
        slabColors = listOf(Color(0xFF422112), Color(0xFF210E06)),
        frameColors = listOf(
            Color(0xFF8C5130),
            Color(0xFF5D311B),
            Color(0xFF703B20),
            Color(0xFF4B2614)
        ),
        rimColors = listOf(BrightGold.copy(alpha = 0.7f), BurnishedGold.copy(alpha = 0.35f)),
        baseSurface = Color(0xFFFDF8EE),
        tileEven = Color(0xFFFDF9F0),
        tileOdd = Color(0xFFF5ECE0),
        centerTile = Color(0xFFE4F4E7),
        p1HomeTile = Color(0xFFFFEFEA),
        p2HomeTile = Color(0xFFEAF3FE),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFFFFF7E4) else Color(0xFFFFF5EA),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFFE5F6F3) else Color(0xFFFFF5EA),
        fallbackSafeTile = Color(0xFFFFF5EA),
        topBevelColor = Color.White.copy(alpha = 0.72f),
        bottomBevelColor = Color(0xFFDCCBB4).copy(alpha = 0.55f),
        gridLineColor = CobaltGrid,
        sideCrossColor = SafeCrossOrange,
        centerCrossColor = CenterGoalGreen,
        goalLabelColor = CenterGoalGreen.copy(alpha = 0.88f)
    )

    BoardStyle.GREEN_MARBLE_BRASS -> BoardPalette(
        slabColors = listOf(Color(0xFF1A3A2B), Color(0xFF0A1D14)),
        frameColors = listOf(
            Color(0xFFC59B43),
            Color(0xFF8A651D),
            Color(0xFFA87F2B),
            Color(0xFF6B4C11)
        ),
        rimColors = listOf(Color(0xFFFFF1B8), Color(0xFFD4A742)),
        baseSurface = Color(0xFFEBF5EE),
        tileEven = Color(0xFFF4FAF6),
        tileOdd = Color(0xFFDCEEE2),
        centerTile = Color(0xFFCBEBDA),
        p1HomeTile = Color(0xFFFCE8E6),
        p2HomeTile = Color(0xFFE2EFFD),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFFFCF2D6) else Color(0xFFECF6EE),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFFD8F3EE) else Color(0xFFECF6EE),
        fallbackSafeTile = Color(0xFFECF6EE),
        topBevelColor = Color.White.copy(alpha = 0.78f),
        bottomBevelColor = Color(0xFF9EC3AD).copy(alpha = 0.65f),
        gridLineColor = Color(0xFF195940),
        sideCrossColor = Color(0xFFC77800),
        centerCrossColor = Color(0xFF0E6B4F),
        goalLabelColor = Color(0xFF0E6B4F),
        drawMarbleVeins = true
    )

    BoardStyle.OBSIDIAN_GOLD -> BoardPalette(
        slabColors = listOf(Color(0xFF0E121D), Color(0xFF05070B)),
        frameColors = listOf(
            Color(0xFF2D3548),
            Color(0xFF181D29),
            Color(0xFF252C3D),
            Color(0xFF121620)
        ),
        rimColors = listOf(Color(0xFFF8D06F), Color(0xFFB58024)),
        baseSurface = Color(0xFF181E2B),
        tileEven = Color(0xFF202736),
        tileOdd = Color(0xFF171C28),
        centerTile = Color(0xFF123029),
        p1HomeTile = Color(0xFF331B20),
        p2HomeTile = Color(0xFF17273D),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFF332815) else Color(0xFF262229),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFF132D2E) else Color(0xFF262229),
        fallbackSafeTile = Color(0xFF262229),
        topBevelColor = Color(0xFFFFE599).copy(alpha = 0.24f),
        bottomBevelColor = Color.Black.copy(alpha = 0.65f),
        gridLineColor = Color(0xFFE0B24F),
        sideCrossColor = Color(0xFFFF8A3D),
        centerCrossColor = Color(0xFF36D99F),
        goalLabelColor = Color(0xFF66F2C2)
    )

    BoardStyle.SACRED_WATERFALL_TEMPLE -> BoardPalette(
        slabColors = listOf(Color(0xFF4E2A14), Color(0xFF1F0E06)),
        frameColors = listOf(
            Color(0xFFC58A3A),
            Color(0xFF7A4B1B),
            Color(0xFFA66E29),
            Color(0xFF563210)
        ),
        rimColors = listOf(Color(0xFFFFE79E), Color(0xFF42E8FF)),
        baseSurface = Color(0xFFF6E7CE),
        tileEven = Color(0xFFF5E6C8),
        tileOdd = Color(0xFFE6CFA9),
        centerTile = Color(0xFFC8EFEA),
        p1HomeTile = Color(0xFFFADBD4),
        p2HomeTile = Color(0xFFD6ECFA),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFFFCEBC4) else Color(0xFFEEE0C4),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFFCDEEE9) else Color(0xFFEEE0C4),
        fallbackSafeTile = Color(0xFFEEE0C4),
        topBevelColor = Color(0xFFFFF8E1).copy(alpha = 0.80f),
        bottomBevelColor = Color(0xFFB58A52).copy(alpha = 0.65f),
        gridLineColor = Color(0xFF6E3B16),
        sideCrossColor = Color(0xFFC65A11),
        centerCrossColor = Color(0xFF00796B),
        goalLabelColor = Color(0xFF00695C),
        drawMarbleVeins = true
    )

    BoardStyle.COSMIC_HERO_ARENA -> BoardPalette(
        slabColors = listOf(Color(0xFF0A1426), Color(0xFF040812)),
        frameColors = listOf(
            Color(0xFF283E62),
            Color(0xFF13223A),
            Color(0xFF1F3354),
            Color(0xFF0C172B)
        ),
        rimColors = listOf(Color(0xFF40E8FF), Color(0xFFFFD54F)),
        baseSurface = Color(0xFF101D33),
        tileEven = Color(0xFF192B47),
        tileOdd = Color(0xFF122038),
        centerTile = Color(0xFF0D3A4F),
        p1HomeTile = Color(0xFF3A1A26),
        p2HomeTile = Color(0xFF123052),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFF3B2D14) else Color(0xFF1D2A42),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFF103630) else Color(0xFF1D2A42),
        fallbackSafeTile = Color(0xFF1D2A42),
        topBevelColor = Color(0xFF40E8FF).copy(alpha = 0.28f),
        bottomBevelColor = Color.Black.copy(alpha = 0.72f),
        gridLineColor = Color(0xFF38D4FF),
        sideCrossColor = Color(0xFFFFCA28),
        centerCrossColor = Color(0xFF00E5FF),
        goalLabelColor = Color(0xFF80F8FF)
    )

    BoardStyle.TURBO_MECHA_SPEEDWAY -> BoardPalette(
        slabColors = listOf(Color(0xFF16181F), Color(0xFF07080B)),
        frameColors = listOf(
            Color(0xFF39414E),
            Color(0xFF1E232B),
            Color(0xFF2F3642),
            Color(0xFF12151B)
        ),
        rimColors = listOf(Color(0xFFFF6D00), Color(0xFF00E5FF)),
        baseSurface = Color(0xFF1A1D24),
        tileEven = Color(0xFF262B35),
        tileOdd = Color(0xFF1D2129),
        centerTile = Color(0xFF16323B),
        p1HomeTile = Color(0xFF3D1920),
        p2HomeTile = Color(0xFF162944),
        p3HomeTile = if (PlayerId.THREE in activePlayers) Color(0xFF3D2A12) else Color(0xFF242830),
        p4HomeTile = if (PlayerId.FOUR in activePlayers) Color(0xFF133330) else Color(0xFF242830),
        fallbackSafeTile = Color(0xFF242830),
        topBevelColor = Color(0xFFFF9100).copy(alpha = 0.25f),
        bottomBevelColor = Color.Black.copy(alpha = 0.75f),
        gridLineColor = Color(0xFFFF8F00),
        sideCrossColor = Color(0xFFFF5722),
        centerCrossColor = Color(0xFF00E5FF),
        goalLabelColor = Color(0xFFFFD180)
    )
}

private const val MEDIUM_BOARD_GRID_LEFT_FRAC = 0.1096f
private const val MEDIUM_BOARD_GRID_TOP_FRAC = 0.1250f
private const val MEDIUM_BOARD_GRID_SIZE_FRAC = 0.7796f

@Composable
fun Board3DView(
    pieces: List<GamePiece>,
    activePlayers: List<PlayerId>,
    matchMode: MatchMode,
    currentTurn: PlayerId,
    legalMoves: List<LegalMove>,
    selectedPieceId: String?,
    onCellClick: (BoardCoord) -> Unit,
    onPieceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    gameLevel: GameLevel = GameLevel.EASY,
    hardBoardFinish: HardBoardFinish = HardBoardFinish.GOLD,
    innerUnlockedPlayers: Set<PlayerId> = emptySet(),
    boardStyle: BoardStyle = BoardStyle.CARVED_TEAK_IVORY,
    coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    perspectiveSeat: PlayerId? = null,
    activeMoveAnimation: BoardMoveAnimation? = null,
    activeGoalCelebration: PushpaGoalCelebration? = null
) {
    val pulseTransition = rememberInfiniteTransition(label = "board_pulse")
    val targetPulse by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "target_pulse"
    )

    val bp = remember(boardStyle, activePlayers) {
        boardPaletteFor(boardStyle, activePlayers)
    }

    val selectedMove = remember(legalMoves, selectedPieceId) {
        selectedPieceId?.let { id -> legalMoves.firstOrNull { id in it.allMovingPieceIds } }
    }
    val stepPathCoords = remember(selectedMove) {
        selectedMove?.stepPath?.toSet() ?: emptySet()
    }
    val movablePieceIds = remember(legalMoves) {
        legalMoves.flatMap { it.allMovingPieceIds }.toSet()
    }
    val allTargetCoords = remember(legalMoves, selectedMove) {
        if (selectedMove != null) {
            setOf(selectedMove.targetCoord)
        } else {
            legalMoves.map { it.targetCoord }.toSet()
        }
    }
    val captureTargetCoords = remember(legalMoves, selectedMove) {
        val relevant = if (selectedMove != null) listOf(selectedMove) else legalMoves
        relevant.filter { it.capturedPieceIds.isNotEmpty() }.map { it.targetCoord }.toSet()
    }

    val animatingPieceId = activeMoveAnimation?.pieceId
    val piecesByCoord = remember(pieces, animatingPieceId, gameLevel) {
        pieces
            .filter { it.pathIndex >= 0 && it.id != animatingPieceId }
            .groupBy { JiggyEngine.coordForPiece(it, gameLevel) }
    }

    val rotationTurnsCW = remember(perspectiveSeat, matchMode) {
        JiggyEngine.boardRotationQuarterTurnsCW(perspectiveSeat, matchMode)
    }

    val activePathOwner = remember(selectedPieceId, selectedMove, pieces, currentTurn, matchMode) {
        val targetPieceId = selectedMove?.pieceId ?: selectedPieceId
        val selectedOwner = targetPieceId?.let { id -> pieces.firstOrNull { it.id == id }?.owner }
        val rawOwner = selectedOwner ?: currentTurn
        JiggyEngine.controlledPieceOwner(rawOwner, matchMode)
    }
    val activePathColor = remember(activePathOwner) {
        paletteForPlayer(activePathOwner).main
    }
    val activePlayerPath = remember(activePathOwner, gameLevel) {
        JiggyEngine.pathFor(activePathOwner, gameLevel)
    }
    val isActivePathInnerUnlocked = remember(activePathOwner, gameLevel, innerUnlockedPlayers) {
        gameLevel == GameLevel.EASY || activePathOwner in innerUnlockedPlayers
    }
    val selectedPieceStartIndex = remember(selectedPieceId, selectedMove, pieces) {
        val id = selectedMove?.pieceId ?: selectedPieceId
        id?.let { pid -> pieces.firstOrNull { it.id == pid }?.pathIndex }
    }
    val highlightedStepCoords = remember(selectedMove, legalMoves) {
        if (selectedMove != null) {
            selectedMove.stepPath.toSet()
        } else {
            legalMoves.flatMap { it.stepPath }.toSet()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("jiggy_3d_board"),
        contentAlignment = Alignment.Center
    ) {
        val boardSize = minOf(maxWidth, maxHeight)

        if (gameLevel == GameLevel.HARD) {
            val isGold = hardBoardFinish == HardBoardFinish.GOLD
            val framePad = (boardSize * 0.032f).coerceAtLeast(10.dp)
            val gridAreaSize = boardSize - framePad * 2
            val slabColors = if (isGold) {
                listOf(Color(0xFF5B3B05), Color(0xFF281802))
            } else {
                listOf(Color(0xFF454C56), Color(0xFF1D2229))
            }
            val frameColors = if (isGold) {
                listOf(Color(0xFFFFE082), Color(0xFFB8860B), Color(0xFFDAA520), Color(0xFF7B5800))
            } else {
                listOf(Color(0xFFF3F6FA), Color(0xFF8A94A3), Color(0xFFC6CFD9), Color(0xFF596270))
            }
            val rimColors = if (isGold) {
                listOf(Color(0xFFFFF5CC), Color(0xFFAA7C11))
            } else {
                listOf(Color(0xFFFFFFFF), Color(0xFF76808E))
            }
            val boardResId = if (isGold) R.drawable.board_hard_gold else R.drawable.board_hard_silver
            val hardGrid = JiggyEngine.HARD_GRID_SIZE

            // 3D drop shadow slab behind the metallic Gold / Silver Hard Level board
            Box(
                modifier = Modifier
                    .size(boardSize)
                    .offset(y = 6.dp)
                    .shadow(20.dp, RoundedCornerShape(16.dp))
                    .background(
                        brush = Brush.verticalGradient(colors = slabColors),
                        shape = RoundedCornerShape(16.dp)
                    )
            )

                // Beveled Gold or Silver Metallic Frame holding the 1:1 cropped 9x9 embossed board
                Box(
                    modifier = Modifier
                        .size(boardSize)
                        .clip(RoundedCornerShape(16.dp))
                        .background(brush = Brush.linearGradient(colors = frameColors))
                        .border(
                            width = 1.8.dp,
                            brush = Brush.linearGradient(colors = rimColors),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .testTag("hard_level_board_${hardBoardFinish.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(gridAreaSize)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        Image(
                            painter = painterResource(id = boardResId),
                            contentDescription = if (isGold) {
                                "Pedda Asta Chamma 9x9 ornate gold board"
                            } else {
                                "Pedda Asta Chamma 9x9 ornate silver board"
                            },
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Player-colored transparent path highlight + crisp target rings on 9x9 embossed cells
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cellW = size.width / hardGrid
                            val cellH = size.height / hardGrid

                            drawPlayerPathHighlight(
                                path = activePlayerPath,
                                playerColor = activePathColor,
                                gameLevel = GameLevel.HARD,
                                innerUnlocked = isActivePathInnerUnlocked,
                                rotationTurnsCW = rotationTurnsCW,
                                selectedPieceIndex = selectedPieceStartIndex,
                                activeStepTrail = highlightedStepCoords,
                                targetCoords = allTargetCoords,
                                isTexturedBoard = true
                            )

                            for (vr in 0 until hardGrid) {
                                for (vc in 0 until hardGrid) {
                                    val coord = JiggyEngine.visualToLogicalCoord(BoardCoord(vr, vc), rotationTurnsCW, hardGrid)
                                    val topLeft = Offset(vc * cellW, vr * cellH)

                                    if (coord in stepPathCoords && coord !in allTargetCoords) {
                                        val center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f)
                                        drawCircle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            radius = cellW * 0.19f,
                                            center = center
                                        )
                                        drawCircle(
                                            color = activePathColor.copy(alpha = 0.94f),
                                            radius = cellW * 0.14f,
                                            center = center
                                        )
                                    }

                                    if (coord in allTargetCoords) {
                                        val isCapture = coord in captureTargetCoords
                                        val highlightColor = if (isCapture) Color(0xFFFF1744) else activePathColor
                                        drawRoundRect(
                                            color = highlightColor.copy(alpha = 0.34f * targetPulse),
                                            topLeft = Offset(topLeft.x + 1.5f, topLeft.y + 1.5f),
                                            size = Size(cellW - 3f, cellH - 3f),
                                            cornerRadius = CornerRadius(5f, 5f)
                                        )
                                        drawRoundRect(
                                            color = highlightColor.copy(alpha = 0.96f * targetPulse),
                                            topLeft = Offset(topLeft.x + 2f, topLeft.y + 2f),
                                            size = Size(cellW - 4f, cellH - 4f),
                                            cornerRadius = CornerRadius(5f, 5f),
                                            style = Stroke(width = 3.5f)
                                        )
                                    }
                                }
                            }
                        }

                        BoardInteractiveCellsGrid(
                            innerBoardSize = gridAreaSize,
                            activePlayers = activePlayers,
                            matchMode = matchMode,
                            gameLevel = GameLevel.HARD,
                            innerUnlockedPlayers = innerUnlockedPlayers,
                            currentTurn = currentTurn,
                            piecesByCoord = piecesByCoord,
                            allTargetCoords = allTargetCoords,
                            captureTargetCoords = captureTargetCoords,
                            movablePieceIds = movablePieceIds,
                            selectedPieceId = selectedPieceId,
                            coinStyle = coinStyle,
                            rotationTurnsCW = rotationTurnsCW,
                            isDarkBoard = true,
                            goalLabelColor = if (isGold) Color(0xFF4E2A00) else Color(0xFF1F2937),
                            showCenterGoalLabel = true,
                            onCellClick = onCellClick,
                            onPieceClick = onPieceClick
                        )
                    }

                    // Unclipped animation overlay aligned directly over the 9x9 grid
                    if (activeMoveAnimation != null || activeGoalCelebration != null) {
                        Box(modifier = Modifier.size(gridAreaSize)) {
                            if (activeMoveAnimation != null) {
                                BoardMoveAnimationOverlay(
                                    animation = activeMoveAnimation,
                                    coinStyle = coinStyle,
                                    rotationTurnsCW = rotationTurnsCW,
                                    gameLevel = GameLevel.HARD
                                )
                            }
                            if (activeGoalCelebration != null) {
                                PushpaGoalCelebrationOverlay(
                                    celebration = activeGoalCelebration,
                                    coinStyle = coinStyle
                                )
                            }
                        }
                    }
                }
            return@BoxWithConstraints
        }

        if (gameLevel == GameLevel.MEDIUM) {
            val gridOffsetX = boardSize * MEDIUM_BOARD_GRID_LEFT_FRAC
            val gridOffsetY = boardSize * MEDIUM_BOARD_GRID_TOP_FRAC
            val gridSize = boardSize * MEDIUM_BOARD_GRID_SIZE_FRAC

            // 3D drop shadow slab behind the carved wooden Medium Level board
            Box(
                modifier = Modifier
                    .size(boardSize)
                    .offset(y = 6.dp)
                    .shadow(18.dp, RoundedCornerShape(14.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF4A2A14), Color(0xFF221106))
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
            )

            // Carved Wooden Medium Level Board Container
            Box(
                modifier = Modifier
                    .size(boardSize)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("medium_level_wood_board"),
                contentAlignment = Alignment.TopStart
            ) {
                Image(
                    painter = painterResource(id = R.drawable.medium_board_wood),
                    contentDescription = "Medium Level Carved Wooden Asta Chamma Board",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )

                // Left empty wooden border strip: Trident Rider icon + full Varanasi logo
                BoardLeftVaranasiBorderStamp(
                    stripWidth = boardSize * 0.082f,
                    stripHeight = gridSize * 0.88f,
                    modifier = Modifier
                        .offset(x = boardSize * 0.024f, y = gridOffsetY + gridSize * 0.06f)
                )

                // Right empty wooden border strip: Ad contact notice (tappable mailto)
                BoardRightAdBorderStamp(
                    stripWidth = boardSize * 0.082f,
                    stripHeight = gridSize * 0.90f,
                    textColor = Color(0xFF2D190C),
                    emailColor = Color(0xFF7C2D12),
                    modifier = Modifier
                        .offset(x = boardSize * 0.896f, y = gridOffsetY + gridSize * 0.05f)
                )

                // Calibrated 5x5 interactive grid aligned to the carved wooden squares
                Box(
                    modifier = Modifier
                        .offset(x = gridOffsetX, y = gridOffsetY)
                        .size(gridSize)
                ) {
                    // Translucent player-colored path highlight, target rings, and directional inner-entry hints
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellW = size.width / JiggyEngine.GRID_SIZE
                        val cellH = size.height / JiggyEngine.GRID_SIZE

                        drawPlayerPathHighlight(
                            path = activePlayerPath,
                            playerColor = activePathColor,
                            gameLevel = GameLevel.MEDIUM,
                            innerUnlocked = isActivePathInnerUnlocked,
                            rotationTurnsCW = rotationTurnsCW,
                            selectedPieceIndex = selectedPieceStartIndex,
                            activeStepTrail = highlightedStepCoords,
                            targetCoords = allTargetCoords,
                            isTexturedBoard = true
                        )

                        for (vr in 0 until JiggyEngine.GRID_SIZE) {
                            for (vc in 0 until JiggyEngine.GRID_SIZE) {
                                val coord = JiggyEngine.visualToLogicalCoord(BoardCoord(vr, vc), rotationTurnsCW)
                                val topLeft = Offset(vc * cellW, vr * cellH)

                                if (coord in stepPathCoords && coord !in allTargetCoords) {
                                    val center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f)
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.85f),
                                        radius = cellW * 0.18f,
                                        center = center
                                    )
                                    drawCircle(
                                        color = activePathColor.copy(alpha = 0.94f),
                                        radius = cellW * 0.13f,
                                        center = center
                                    )
                                }

                                if (coord in allTargetCoords) {
                                    val isCapture = coord in captureTargetCoords
                                    val highlightColor = if (isCapture) Color(0xFFFF3D3D) else activePathColor
                                    drawRoundRect(
                                        color = highlightColor.copy(alpha = 0.30f * targetPulse),
                                        topLeft = Offset(topLeft.x + 3f, topLeft.y + 3f),
                                        size = Size(cellW - 6f, cellH - 6f),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                    drawRoundRect(
                                        color = highlightColor.copy(alpha = 0.96f * targetPulse),
                                        topLeft = Offset(topLeft.x + 4f, topLeft.y + 4f),
                                        size = Size(cellW - 8f, cellH - 8f),
                                        cornerRadius = CornerRadius(8f, 8f),
                                        style = Stroke(width = 5f)
                                    )
                                }
                            }
                        }

                        fun rotateBoardOffset(pt: Offset): Offset = when (Math.floorMod(rotationTurnsCW, 4)) {
                            1 -> Offset(size.height - pt.y, pt.x)
                            2 -> Offset(size.width - pt.x, size.height - pt.y)
                            3 -> Offset(pt.y, size.width - pt.x)
                            else -> pt
                        }

                        val showBottomTopOnly = matchMode == MatchMode.TWO_TEAMS
                        if (PlayerId.ONE in activePlayers) {
                            val unlocked = PlayerId.ONE in innerUnlockedPlayers
                            drawArrowHint(
                                from = rotateBoardOffset(Offset(cellW * 1.5f, cellH * 4.14f)),
                                to = rotateBoardOffset(Offset(cellW * 1.5f, cellH * 3.82f)),
                                color = if (unlocked) Color(0xFF00C853) else PlayerOneCrimson.copy(alpha = 0.78f)
                            )
                        }
                        if (PlayerId.TWO in activePlayers) {
                            val unlocked = PlayerId.TWO in innerUnlockedPlayers
                            drawArrowHint(
                                from = rotateBoardOffset(Offset(cellW * 3.5f, cellH * 0.86f)),
                                to = rotateBoardOffset(Offset(cellW * 3.5f, cellH * 1.18f)),
                                color = if (unlocked) Color(0xFF00C853) else PlayerTwoSapphire.copy(alpha = 0.78f)
                            )
                        }
                        if (!showBottomTopOnly && PlayerId.THREE in activePlayers) {
                            val unlocked = PlayerId.THREE in innerUnlockedPlayers
                            drawArrowHint(
                                from = rotateBoardOffset(Offset(cellW * 4.14f, cellH * 3.5f)),
                                to = rotateBoardOffset(Offset(cellW * 3.82f, cellH * 3.5f)),
                                color = if (unlocked) Color(0xFF00C853) else PlayerThreeAmber.copy(alpha = 0.86f)
                            )
                        }
                        if (!showBottomTopOnly && PlayerId.FOUR in activePlayers) {
                            val unlocked = PlayerId.FOUR in innerUnlockedPlayers
                            drawArrowHint(
                                from = rotateBoardOffset(Offset(cellW * 0.86f, cellH * 1.5f)),
                                to = rotateBoardOffset(Offset(cellW * 1.18f, cellH * 1.5f)),
                                color = if (unlocked) Color(0xFF00C853) else PlayerFourTeal.copy(alpha = 0.78f)
                            )
                        }
                    }

                    BoardInteractiveCellsGrid(
                        innerBoardSize = gridSize,
                        activePlayers = activePlayers,
                        matchMode = matchMode,
                        gameLevel = GameLevel.MEDIUM,
                        innerUnlockedPlayers = innerUnlockedPlayers,
                        currentTurn = currentTurn,
                        piecesByCoord = piecesByCoord,
                        allTargetCoords = allTargetCoords,
                        captureTargetCoords = captureTargetCoords,
                        movablePieceIds = movablePieceIds,
                        selectedPieceId = selectedPieceId,
                        coinStyle = coinStyle,
                        rotationTurnsCW = rotationTurnsCW,
                        isDarkBoard = true,
                        goalLabelColor = Color.White,
                        showCenterGoalLabel = false,
                        onCellClick = onCellClick,
                        onPieceClick = onPieceClick
                    )
                }

                // Unclipped animation layer aligned identically with the carved wooden 5x5 grid
                if (activeMoveAnimation != null || activeGoalCelebration != null) {
                    Box(
                        modifier = Modifier
                            .offset(x = gridOffsetX, y = gridOffsetY)
                            .size(gridSize)
                    ) {
                        if (activeMoveAnimation != null) {
                            BoardMoveAnimationOverlay(
                                animation = activeMoveAnimation,
                                coinStyle = coinStyle,
                                rotationTurnsCW = rotationTurnsCW
                            )
                        }
                        if (activeGoalCelebration != null) {
                            PushpaGoalCelebrationOverlay(
                                celebration = activeGoalCelebration,
                                coinStyle = coinStyle
                            )
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }

        val framePadding = (boardSize * 0.084f).coerceAtLeast(24.dp)
        val innerBoardSize = boardSize - framePadding * 2
        val borderTextColor = when (boardStyle) {
            BoardStyle.CARVED_TEAK_IVORY -> Color(0xFFFFF0D4)
            BoardStyle.GREEN_MARBLE_BRASS -> Color(0xFF1F1606)
            BoardStyle.OBSIDIAN_GOLD -> Color(0xFFF5E6C4)
            BoardStyle.SACRED_WATERFALL_TEMPLE -> Color(0xFFFFF5DC)
            BoardStyle.COSMIC_HERO_ARENA -> Color(0xFFD8F6FF)
            BoardStyle.TURBO_MECHA_SPEEDWAY -> Color(0xFFFFE7C2)
        }
        val borderEmailColor = when (boardStyle) {
            BoardStyle.CARVED_TEAK_IVORY -> Color(0xFFFFD54F)
            BoardStyle.GREEN_MARBLE_BRASS -> Color(0xFF6A1B09)
            BoardStyle.OBSIDIAN_GOLD -> Color(0xFFFFD54F)
            BoardStyle.SACRED_WATERFALL_TEMPLE -> Color(0xFF80F8FF)
            BoardStyle.COSMIC_HERO_ARENA -> Color(0xFFFFD54F)
            BoardStyle.TURBO_MECHA_SPEEDWAY -> Color(0xFF00E5FF)
        }

        // 3D Extruded Slab Base (depth thickness at bottom)
        Box(
            modifier = Modifier
                .size(boardSize)
                .offset(y = 8.dp)
                .shadow(20.dp, RoundedCornerShape(20.dp))
                .background(
                    brush = Brush.verticalGradient(colors = bp.slabColors),
                    shape = RoundedCornerShape(20.dp)
                )
        )

        // Top 3D Beveled Board Frame with metallic inlay border + all 4 matching brand strips
        Box(
            modifier = Modifier
                .size(boardSize)
                .background(
                    brush = Brush.linearGradient(colors = bp.frameColors),
                    shape = RoundedCornerShape(20.dp)
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(colors = bp.rimColors),
                    shape = RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // Top border: Vikasit Bharat Technologies
            BoardHorizontalBorderLabel(
                text = stringResource(R.string.board_top_vikasit),
                stripHeight = framePadding,
                textColor = borderTextColor,
                testTag = "board_border_top_vikasit",
                modifier = Modifier.align(Alignment.TopCenter)
            )
            // Bottom border: 123pdfworld.com
            BoardHorizontalBorderLabel(
                text = stringResource(R.string.board_bottom_123pdf),
                stripHeight = framePadding,
                textColor = borderTextColor,
                testTag = "board_border_bottom_123pdf",
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            // Left border: Trident Rider icon + full Varanasi movie logo
            BoardLeftVaranasiBorderStamp(
                stripWidth = framePadding,
                stripHeight = innerBoardSize * 0.96f,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            // Right border: Contact ceo@123pdfworld.com to place your Ad here
            BoardRightAdBorderStamp(
                stripWidth = framePadding,
                stripHeight = innerBoardSize * 0.96f,
                textColor = borderTextColor,
                emailColor = borderEmailColor,
                modifier = Modifier.align(Alignment.CenterEnd)
            )

            // Recessed Board Surface + 3D Tile Bevels + 5x5 Grid + X Marks
            Box(
                modifier = Modifier
                    .size(innerBoardSize)
                    .shadow(4.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(bp.baseSurface)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cellW = size.width / JiggyEngine.GRID_SIZE
                    val cellH = size.height / JiggyEngine.GRID_SIZE

                    for (vr in 0 until JiggyEngine.GRID_SIZE) {
                        for (vc in 0 until JiggyEngine.GRID_SIZE) {
                            val coord = JiggyEngine.visualToLogicalCoord(BoardCoord(vr, vc), rotationTurnsCW)
                            val topLeft = Offset(vc * cellW, vr * cellH)
                            val safeKind = JiggyEngine.safeHouseKindAt(coord)

                            val tileColor = when (safeKind) {
                                SafeHouseKind.CENTER_GOAL -> bp.centerTile
                                SafeHouseKind.SIDE_SAFE -> when (coord) {
                                    JiggyEngine.PLAYER_ONE_HOME -> bp.p1HomeTile
                                    JiggyEngine.PLAYER_TWO_HOME -> bp.p2HomeTile
                                    JiggyEngine.PLAYER_THREE_HOME -> bp.p3HomeTile
                                    JiggyEngine.PLAYER_FOUR_HOME -> bp.p4HomeTile
                                    else -> bp.fallbackSafeTile
                                }
                                SafeHouseKind.INNER_SAFE,
                                SafeHouseKind.NONE -> {
                                    if ((vr + vc) % 2 == 0) bp.tileEven else bp.tileOdd
                                }
                            }

                            drawRect(
                                color = tileColor,
                                topLeft = topLeft,
                                size = Size(cellW, cellH)
                            )

                            if (bp.drawMarbleVeins) {
                                val veinColor = Color(0xFF467D62).copy(alpha = 0.11f)
                                drawLine(
                                    color = veinColor,
                                    start = Offset(topLeft.x + cellW * 0.12f, topLeft.y + cellH * 0.78f),
                                    end = Offset(topLeft.x + cellW * 0.85f, topLeft.y + cellH * 0.18f),
                                    strokeWidth = 1.6f
                                )
                                drawLine(
                                    color = Color.White.copy(alpha = 0.35f),
                                    start = Offset(topLeft.x + cellW * 0.25f, topLeft.y + cellH * 0.88f),
                                    end = Offset(topLeft.x + cellW * 0.92f, topLeft.y + cellH * 0.42f),
                                    strokeWidth = 1.2f
                                )
                            }

                            // 3D top-left specular bevel + bottom-right shadow inside each tile
                            drawLine(
                                color = bp.topBevelColor,
                                start = Offset(topLeft.x + 2f, topLeft.y + 2f),
                                end = Offset(topLeft.x + cellW - 2f, topLeft.y + 2f),
                                strokeWidth = 2f
                            )
                            drawLine(
                                color = bp.bottomBevelColor,
                                start = Offset(topLeft.x + 2f, topLeft.y + cellH - 2f),
                                end = Offset(topLeft.x + cellW - 2f, topLeft.y + cellH - 2f),
                                strokeWidth = 2f
                            )

                            // Center Goal subtle radial sanctuary glow
                            if (safeKind == SafeHouseKind.CENTER_GOAL) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            bp.centerCrossColor.copy(alpha = 0.24f),
                                            Color.Transparent
                                        ),
                                        center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f),
                                        radius = cellW * 0.48f
                                    ),
                                    radius = cellW * 0.48f,
                                    center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f)
                                )
                            }

                            // Highlight path step trail when a piece is selected
                            if (coord in stepPathCoords && coord !in allTargetCoords) {
                                val center = Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f)
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.80f),
                                    radius = cellW * 0.18f,
                                    center = center
                                )
                                drawCircle(
                                    color = activePathColor.copy(alpha = 0.90f),
                                    radius = cellW * 0.13f,
                                    center = center
                                )
                            }

                            // Highlight valid destination targets
                            if (coord in allTargetCoords) {
                                val isCapture = coord in captureTargetCoords
                                val highlightColor = if (isCapture) Color(0xFFEF5350) else activePathColor
                                drawRoundRect(
                                    color = highlightColor.copy(alpha = 0.28f * targetPulse),
                                    topLeft = Offset(topLeft.x + 3f, topLeft.y + 3f),
                                    size = Size(cellW - 6f, cellH - 6f),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                drawRoundRect(
                                    color = highlightColor.copy(alpha = 0.94f * targetPulse),
                                    topLeft = Offset(topLeft.x + 4f, topLeft.y + 4f),
                                    size = Size(cellW - 8f, cellH - 8f),
                                    cornerRadius = CornerRadius(8f, 8f),
                                    style = Stroke(width = 4.5f)
                                )
                            }

                            // Draw X marks (side crosses & center cross)
                            if (safeKind != SafeHouseKind.NONE) {
                                val pad = cellW * 0.16f
                                val crossColor = if (safeKind == SafeHouseKind.CENTER_GOAL) {
                                    bp.centerCrossColor
                                } else {
                                    bp.sideCrossColor
                                }
                                val strokeW = cellW * 0.085f
                                drawLine(
                                    color = crossColor,
                                    start = Offset(topLeft.x + pad, topLeft.y + pad),
                                    end = Offset(topLeft.x + cellW - pad, topLeft.y + cellH - pad),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = crossColor,
                                    start = Offset(topLeft.x + cellW - pad, topLeft.y + pad),
                                    end = Offset(topLeft.x + pad, topLeft.y + cellH - pad),
                                    strokeWidth = strokeW,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Player-colored transparent path highlight + directional ribbon for Easy 5x5
                    drawPlayerPathHighlight(
                        path = activePlayerPath,
                        playerColor = activePathColor,
                        gameLevel = GameLevel.EASY,
                        innerUnlocked = true,
                        rotationTurnsCW = rotationTurnsCW,
                        selectedPieceIndex = selectedPieceStartIndex,
                        activeStepTrail = highlightedStepCoords,
                        targetCoords = allTargetCoords,
                        isTexturedBoard = boardStyle == BoardStyle.OBSIDIAN_GOLD ||
                            boardStyle == BoardStyle.COSMIC_HERO_ARENA ||
                            boardStyle == BoardStyle.TURBO_MECHA_SPEEDWAY
                    )

                    // Directional inward entry arrows rotated to match the viewer's perspective
                    fun rotateBoardOffset(pt: Offset): Offset = when (Math.floorMod(rotationTurnsCW, 4)) {
                        1 -> Offset(size.height - pt.y, pt.x)
                        2 -> Offset(size.width - pt.x, size.height - pt.y)
                        3 -> Offset(pt.y, size.width - pt.x)
                        else -> pt
                    }

                    val showBottomTopOnly = matchMode == MatchMode.TWO_TEAMS
                    if (PlayerId.ONE in activePlayers) {
                        drawArrowHint(
                            from = rotateBoardOffset(Offset(cellW * 1.5f, cellH * 4.14f)),
                            to = rotateBoardOffset(Offset(cellW * 1.5f, cellH * 3.84f)),
                            color = PlayerOneCrimson.copy(alpha = 0.72f)
                        )
                    }
                    if (PlayerId.TWO in activePlayers) {
                        drawArrowHint(
                            from = rotateBoardOffset(Offset(cellW * 3.5f, cellH * 0.86f)),
                            to = rotateBoardOffset(Offset(cellW * 3.5f, cellH * 1.16f)),
                            color = PlayerTwoSapphire.copy(alpha = 0.72f)
                        )
                    }
                    if (!showBottomTopOnly && PlayerId.THREE in activePlayers) {
                        drawArrowHint(
                            from = rotateBoardOffset(Offset(cellW * 4.14f, cellH * 3.5f)),
                            to = rotateBoardOffset(Offset(cellW * 3.84f, cellH * 3.5f)),
                            color = PlayerThreeAmber.copy(alpha = 0.80f)
                        )
                    }
                    if (!showBottomTopOnly && PlayerId.FOUR in activePlayers) {
                        drawArrowHint(
                            from = rotateBoardOffset(Offset(cellW * 0.86f, cellH * 1.5f)),
                            to = rotateBoardOffset(Offset(cellW * 1.16f, cellH * 1.5f)),
                            color = PlayerFourTeal.copy(alpha = 0.72f)
                        )
                    }

                    // 5x5 Grid Lines
                    val gridStroke = 3.5f
                    for (i in 0..JiggyEngine.GRID_SIZE) {
                        val x = i * cellW
                        drawLine(
                            color = bp.gridLineColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = if (i == 0 || i == JiggyEngine.GRID_SIZE) gridStroke * 1.6f else gridStroke
                        )
                        val y = i * cellH
                        drawLine(
                            color = bp.gridLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = if (i == 0 || i == JiggyEngine.GRID_SIZE) gridStroke * 1.6f else gridStroke
                        )
                    }

                    // Inner 3x3 boundary bevel
                    drawRect(
                        color = bp.gridLineColor.copy(alpha = 0.30f),
                        topLeft = Offset(cellW, cellH),
                        size = Size(cellW * 3f, cellH * 3f),
                        style = Stroke(width = 6f)
                    )
                    // Bespoke Interactive 3D Theme Overlays for Premium Boards
                    when (boardStyle) {
                        BoardStyle.SACRED_WATERFALL_TEMPLE -> {
                            // Glowing sacred waterfall sanctuary halo at Center Goal
                            val centerPt = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x5542E8FF).copy(alpha = 0.25f + 0.15f * targetPulse),
                                        Color(0x33FFD54F),
                                        Color.Transparent
                                    ),
                                    center = centerPt,
                                    radius = cellW * 0.72f
                                ),
                                radius = cellW * 0.72f,
                                center = centerPt
                            )
                        }
                        BoardStyle.COSMIC_HERO_ARENA -> {
                            // Pulsing cyan holographic arc-reactor ring at Center Goal + corner tech nodes
                            val centerPt = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = Color(0xFF00E5FF).copy(alpha = 0.35f + 0.35f * targetPulse),
                                radius = cellW * 0.42f,
                                center = centerPt,
                                style = Stroke(width = 3.5f)
                            )
                            drawCircle(
                                color = Color(0xFFFFD54F).copy(alpha = 0.45f),
                                radius = cellW * 0.24f,
                                center = centerPt,
                                style = Stroke(width = 2.2f)
                            )
                        }
                        BoardStyle.TURBO_MECHA_SPEEDWAY -> {
                            // Neon speedway corner turbo strips & pulsing cyber pit center ring
                            val centerPt = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = Color(0xFFFF6D00).copy(alpha = 0.35f + 0.30f * targetPulse),
                                radius = cellW * 0.44f,
                                center = centerPt,
                                style = Stroke(width = 3.8f)
                            )
                            drawRect(
                                color = Color(0xFF00E5FF).copy(alpha = 0.26f),
                                topLeft = Offset(cellW * 0.08f, cellH * 0.08f),
                                size = Size(size.width - cellW * 0.16f, size.height - cellH * 0.16f),
                                style = Stroke(width = 2.4f)
                            )
                        }
                        else -> Unit
                    }
                }

                // Interactive cell grid overlay with Home badges & 3D pieces
                BoardInteractiveCellsGrid(
                    innerBoardSize = innerBoardSize,
                    activePlayers = activePlayers,
                    matchMode = matchMode,
                    gameLevel = gameLevel,
                    innerUnlockedPlayers = innerUnlockedPlayers,
                    currentTurn = currentTurn,
                    piecesByCoord = piecesByCoord,
                    allTargetCoords = allTargetCoords,
                    captureTargetCoords = captureTargetCoords,
                    movablePieceIds = movablePieceIds,
                    selectedPieceId = selectedPieceId,
                    coinStyle = coinStyle,
                    rotationTurnsCW = rotationTurnsCW,
                    isDarkBoard = boardStyle == BoardStyle.OBSIDIAN_GOLD ||
                        boardStyle == BoardStyle.COSMIC_HERO_ARENA ||
                        boardStyle == BoardStyle.TURBO_MECHA_SPEEDWAY,
                    goalLabelColor = bp.goalLabelColor,
                    showCenterGoalLabel = true,
                    onCellClick = onCellClick,
                    onPieceClick = onPieceClick
                )
            }

            // Unclipped live animation layer aligned directly over the 5x5 grid so soaring jumps & daggers never clip
            if (activeMoveAnimation != null || activeGoalCelebration != null) {
                Box(modifier = Modifier.size(innerBoardSize)) {
                    if (activeMoveAnimation != null) {
                        BoardMoveAnimationOverlay(
                            animation = activeMoveAnimation,
                            coinStyle = coinStyle,
                            rotationTurnsCW = rotationTurnsCW
                        )
                    }
                    if (activeGoalCelebration != null) {
                        PushpaGoalCelebrationOverlay(
                            celebration = activeGoalCelebration,
                            coinStyle = coinStyle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardInteractiveCellsGrid(
    innerBoardSize: Dp,
    activePlayers: List<PlayerId>,
    matchMode: MatchMode,
    gameLevel: GameLevel,
    innerUnlockedPlayers: Set<PlayerId>,
    currentTurn: PlayerId,
    piecesByCoord: Map<BoardCoord?, List<GamePiece>>,
    allTargetCoords: Set<BoardCoord>,
    captureTargetCoords: Set<BoardCoord>,
    movablePieceIds: Set<String>,
    selectedPieceId: String?,
    coinStyle: CoinStyle,
    rotationTurnsCW: Int,
    isDarkBoard: Boolean,
    goalLabelColor: Color,
    showCenterGoalLabel: Boolean,
    onCellClick: (BoardCoord) -> Unit,
    onPieceClick: (String) -> Unit
) {
    val gridSize = JiggyEngine.gridSizeFor(gameLevel)
    val isHard = gameLevel == GameLevel.HARD
    val cellDp = innerBoardSize / gridSize
    val p1Home = JiggyEngine.homeCoordFor(PlayerId.ONE, gameLevel)
    val p2Home = JiggyEngine.homeCoordFor(PlayerId.TWO, gameLevel)
    val p3Home = JiggyEngine.homeCoordFor(PlayerId.THREE, gameLevel)
    val p4Home = JiggyEngine.homeCoordFor(PlayerId.FOUR, gameLevel)
    val centerCoord = JiggyEngine.centerCoordFor(gameLevel)
    val allBoardPieces = remember(piecesByCoord) { piecesByCoord.values.flatten() }
    Column(modifier = Modifier.fillMaxSize()) {
        for (vr in 0 until gridSize) {
            Row(modifier = Modifier.weight(1f)) {
                for (vc in 0 until gridSize) {
                    val visualCoord = BoardCoord(vr, vc)
                    val coord = JiggyEngine.visualToLogicalCoord(visualCoord, rotationTurnsCW, gridSize)
                    val cellPieces = piecesByCoord[coord].orEmpty()
                    val isTarget = coord in allTargetCoords
                    val isCapture = coord in captureTargetCoords
                    val cellDescription = buildCellContentDescription(coord, cellPieces, isTarget, isCapture, gameLevel)
                    val badgeAlignment = when {
                        isHard -> Alignment.TopEnd
                        visualCoord == BoardCoord(4, 2) -> Alignment.BottomEnd
                        visualCoord == BoardCoord(2, 0) -> Alignment.TopStart
                        else -> Alignment.TopEnd
                    }
                    val hasLockedWaitingPawns = gameLevel == GameLevel.MEDIUM && cellPieces.any { p ->
                        JiggyEngine.isWaitingInInnerGateQueue(p, allBoardPieces, p.owner in innerUnlockedPlayers)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .testTag("board_cell_${coord.row}_${coord.col}")
                            .semantics { contentDescription = cellDescription }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onCellClick(coord)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (coord) {
                            p1Home -> if (PlayerId.ONE in activePlayers) {
                                HomeBadge(
                                    text = if (matchMode == MatchMode.TWO_TEAMS) (if (isHard) "T1" else "T1•P1/P3") else "P1",
                                    color = paletteForPlayer(PlayerId.ONE).main,
                                    isActiveTurn = if (matchMode == MatchMode.TWO_TEAMS) {
                                        currentTurn == PlayerId.ONE || currentTurn == PlayerId.THREE
                                    } else currentTurn == PlayerId.ONE,
                                    isDarkBoard = isDarkBoard,
                                    compact = isHard,
                                    modifier = Modifier.align(badgeAlignment)
                                )
                            }
                            p2Home -> if (PlayerId.TWO in activePlayers) {
                                HomeBadge(
                                    text = if (matchMode == MatchMode.TWO_TEAMS) (if (isHard) "T2" else "T2•P2/P4") else "P2",
                                    color = paletteForPlayer(PlayerId.TWO).main,
                                    isActiveTurn = if (matchMode == MatchMode.TWO_TEAMS) {
                                        currentTurn == PlayerId.TWO || currentTurn == PlayerId.FOUR
                                    } else currentTurn == PlayerId.TWO,
                                    isDarkBoard = isDarkBoard,
                                    compact = isHard,
                                    modifier = Modifier.align(badgeAlignment)
                                )
                            }
                            p3Home -> if (matchMode != MatchMode.TWO_TEAMS && PlayerId.THREE in activePlayers) {
                                HomeBadge(
                                    text = "P3",
                                    color = paletteForPlayer(PlayerId.THREE).main,
                                    isActiveTurn = currentTurn == PlayerId.THREE,
                                    isDarkBoard = isDarkBoard,
                                    compact = isHard,
                                    modifier = Modifier.align(badgeAlignment)
                                )
                            }
                            p4Home -> if (matchMode != MatchMode.TWO_TEAMS && PlayerId.FOUR in activePlayers) {
                                HomeBadge(
                                    text = "P4",
                                    color = paletteForPlayer(PlayerId.FOUR).main,
                                    isActiveTurn = currentTurn == PlayerId.FOUR,
                                    isDarkBoard = isDarkBoard,
                                    compact = isHard,
                                    modifier = Modifier.align(badgeAlignment)
                                )
                            }
                            centerCoord -> {
                                if (showCenterGoalLabel && cellPieces.isEmpty()) {
                                    Text(
                                        text = "GOAL",
                                        fontSize = if (isHard) 6.5.sp else 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = goalLabelColor,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 1.dp)
                                    )
                                }
                            }
                        }

                        if (isHard) {
                            val zuvvaOwner = when (coord) {
                                JiggyEngine.juvvaPointCoordFor(PlayerId.ONE) ->
                                    if (PlayerId.ONE in activePlayers) PlayerId.ONE else null
                                JiggyEngine.juvvaPointCoordFor(PlayerId.TWO) ->
                                    if (PlayerId.TWO in activePlayers) PlayerId.TWO else null
                                JiggyEngine.juvvaPointCoordFor(PlayerId.THREE) ->
                                    if (matchMode != MatchMode.TWO_TEAMS && PlayerId.THREE in activePlayers) PlayerId.THREE else null
                                JiggyEngine.juvvaPointCoordFor(PlayerId.FOUR) ->
                                    if (matchMode != MatchMode.TWO_TEAMS && PlayerId.FOUR in activePlayers) PlayerId.FOUR else null
                                else -> null
                            }
                            if (zuvvaOwner != null) {
                                val zColor = paletteForPlayer(zuvvaOwner).main
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(1.dp)
                                        .background(
                                            color = zColor.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                        .padding(horizontal = 2.dp, vertical = 0.5.dp)
                                ) {
                                    Text(
                                        text = "Z",
                                        fontSize = 5.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        CellPiecesCluster(
                            pieces = cellPieces,
                            cellSize = cellDp,
                            coinStyle = coinStyle,
                            movablePieceIds = movablePieceIds,
                            selectedPieceId = selectedPieceId,
                            isTargetCell = isTarget,
                            onPieceClick = onPieceClick,
                            onCellClick = { onCellClick(coord) }
                        )

                        if (hasLockedWaitingPawns && !isCapture) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 1.dp)
                                    .background(
                                        color = Color(0xCC3E2723),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 3.dp, vertical = 0.5.dp)
                            ) {
                                Text(
                                    text = "WAIT",
                                    fontSize = 6.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFE082)
                                )
                            }
                        }

                        if (isCapture) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(2.dp)
                                    .background(
                                        color = Color(0xFFD32F2F),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "HIT",
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBadge(
    text: String,
    color: Color,
    isActiveTurn: Boolean,
    isDarkBoard: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val inactiveBg = if (isDarkBoard) Color.Black.copy(alpha = 0.62f) else color.copy(alpha = 0.14f)
    val inactiveText = if (isDarkBoard) Color.White.copy(alpha = 0.96f) else color
    Box(
        modifier = modifier
            .padding(if (compact) 1.dp else 2.dp)
            .background(
                color = if (isActiveTurn) color else inactiveBg,
                shape = RoundedCornerShape(if (compact) 3.dp else 4.dp)
            )
            .padding(horizontal = if (compact) 2.dp else 3.dp, vertical = 0.5.dp)
    ) {
        Text(
            text = text,
            fontSize = if (compact) 6.sp else 8.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActiveTurn) Color.White else inactiveText
        )
    }
}

private fun DrawScope.drawPlayerPathHighlight(
    path: List<BoardCoord>,
    playerColor: Color,
    gameLevel: GameLevel,
    innerUnlocked: Boolean,
    rotationTurnsCW: Int,
    selectedPieceIndex: Int?,
    activeStepTrail: Set<BoardCoord>,
    targetCoords: Set<BoardCoord>,
    isTexturedBoard: Boolean
) {
    if (path.isEmpty()) return
    val gridSize = JiggyEngine.gridSizeFor(gameLevel)
    val cellW = size.width / gridSize
    val cellH = size.height / gridSize
    val outerRingCount = if (gameLevel == GameLevel.HARD) JiggyEngine.HARD_RING0_SIZE else 16
    val pad = if (gridSize == 9) 1.5f else 2.5f
    val corner = if (gridSize == 9) 4f else 7f

    val visualCenters = ArrayList<Offset>(path.size)

    path.forEachIndexed { idx, logical ->
        val v = JiggyEngine.logicalToVisualCoord(logical, rotationTurnsCW, gridSize)
        val topLeft = Offset(v.col * cellW, v.row * cellH)
        visualCenters.add(Offset(topLeft.x + cellW / 2f, topLeft.y + cellH / 2f))

        val isInner = idx >= outerRingCount
        val isStep = logical in activeStepTrail && logical !in targetCoords
        val isBehindSelected = selectedPieceIndex != null && selectedPieceIndex >= 0 && idx < selectedPieceIndex

        val fillAlpha = when {
            isStep -> if (isTexturedBoard) 0.32f else 0.25f
            isInner && !innerUnlocked -> if (isTexturedBoard) 0.06f else 0.04f
            isBehindSelected -> if (isTexturedBoard) 0.07f else 0.05f
            else -> if (isTexturedBoard) 0.16f else 0.12f
        }
        val borderAlpha = when {
            isStep -> 0.58f
            isInner && !innerUnlocked -> 0.10f
            isBehindSelected -> 0.12f
            else -> if (isTexturedBoard) 0.28f else 0.22f
        }

        drawRoundRect(
            color = playerColor.copy(alpha = fillAlpha),
            topLeft = Offset(topLeft.x + pad, topLeft.y + pad),
            size = Size((cellW - pad * 2f).coerceAtLeast(1f), (cellH - pad * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = playerColor.copy(alpha = borderAlpha),
            topLeft = Offset(topLeft.x + pad, topLeft.y + pad),
            size = Size((cellW - pad * 2f).coerceAtLeast(1f), (cellH - pad * 2f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = if (gridSize == 9) 1.1f else 1.6f)
        )
    }

    // Translucent directional ribbon tracing the active player's path in their exact coin color
    val ribbonWidth = (cellW * if (gridSize == 9) 0.11f else 0.09f).coerceAtLeast(2.2f)
    val outerLast = (outerRingCount - 1).coerceAtMost(visualCenters.lastIndex)

    if (outerLast >= 1) {
        val outerRibbon = Path().apply {
            moveTo(visualCenters[0].x, visualCenters[0].y)
            for (i in 1..outerLast) {
                lineTo(visualCenters[i].x, visualCenters[i].y)
            }
            if (!innerUnlocked) {
                // Loop back to Home to indicate outer ring revolves until 1 capture unlocks inner ring
                lineTo(visualCenters[0].x, visualCenters[0].y)
            }
        }
        drawPath(
            path = outerRibbon,
            color = playerColor.copy(alpha = if (isTexturedBoard) 0.30f else 0.22f),
            style = Stroke(
                width = ribbonWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }

    if (outerLast + 1 <= visualCenters.lastIndex) {
        val innerRibbon = Path().apply {
            moveTo(visualCenters[outerLast].x, visualCenters[outerLast].y)
            for (i in (outerLast + 1)..visualCenters.lastIndex) {
                lineTo(visualCenters[i].x, visualCenters[i].y)
            }
        }
        val innerAlpha = if (innerUnlocked) {
            if (isTexturedBoard) 0.32f else 0.24f
        } else {
            0.10f
        }
        drawPath(
            path = innerRibbon,
            color = playerColor.copy(alpha = innerAlpha),
            style = Stroke(
                width = ribbonWidth * (if (innerUnlocked) 1.0f else 0.72f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }

    // Subtle directional chevrons along the route so travel direction is clear at a glance
    val chevronStep = if (gridSize == 9) 5 else 3
    val chevronColor = playerColor.copy(alpha = if (isTexturedBoard) 0.56f else 0.44f)
    val chevronSize = (cellW * if (gridSize == 9) 0.14f else 0.11f).coerceAtLeast(3.2f)
    val chevronLimit = if (innerUnlocked) visualCenters.lastIndex else outerLast

    var idx = 1
    while (idx <= chevronLimit) {
        val from = visualCenters[idx - 1]
        val to = visualCenters[idx]
        drawPathChevron(
            from = from,
            to = to,
            color = chevronColor,
            headSize = chevronSize,
            strokeWidth = (ribbonWidth * 0.55f).coerceAtLeast(1.8f)
        )
        idx += chevronStep
    }
    // Always show directional chevron at the outer->inner transition gate when unlocked
    if (innerUnlocked && outerLast + 1 <= visualCenters.lastIndex) {
        drawPathChevron(
            from = visualCenters[outerLast],
            to = visualCenters[outerLast + 1],
            color = playerColor.copy(alpha = 0.72f),
            headSize = chevronSize * 1.15f,
            strokeWidth = (ribbonWidth * 0.65f).coerceAtLeast(2.0f)
        )
    }
}

private fun DrawScope.drawPathChevron(
    from: Offset,
    to: Offset,
    color: Color,
    headSize: Float,
    strokeWidth: Float
) {
    val mid = Offset((from.x + to.x) * 0.5f, (from.y + to.y) * 0.5f)
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux
    val tip = Offset(mid.x + ux * (headSize * 0.45f), mid.y + uy * (headSize * 0.45f))
    val leftWing = Offset(tip.x - ux * headSize + px * (headSize * 0.72f), tip.y - uy * headSize + py * (headSize * 0.72f))
    val rightWing = Offset(tip.x - ux * headSize - px * (headSize * 0.72f), tip.y - uy * headSize - py * (headSize * 0.72f))
    drawLine(color = color, start = leftWing, end = tip, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    drawLine(color = color, start = rightWing, end = tip, strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawArrowHint(
    from: Offset,
    to: Offset,
    color: Color
) {
    drawLine(color = color, start = from, end = to, strokeWidth = 3.2f, cap = StrokeCap.Round)
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux
    val headLen = 6f
    drawLine(
        color = color,
        start = to,
        end = Offset(to.x - ux * headLen + px * 4.5f, to.y - uy * headLen + py * 4.5f),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = to,
        end = Offset(to.x - ux * headLen - px * 4.5f, to.y - uy * headLen - py * 4.5f),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )
}

@Composable
private fun CellPiecesCluster(
    pieces: List<GamePiece>,
    cellSize: Dp,
    coinStyle: CoinStyle,
    movablePieceIds: Set<String>,
    selectedPieceId: String?,
    isTargetCell: Boolean,
    onPieceClick: (String) -> Unit,
    onCellClick: () -> Unit
) {
    if (pieces.isEmpty()) return

    if (pieces.size == 1) {
        val piece = pieces.first()
        val tokenSize = cellSize * 0.74f
        val isMovable = piece.id in movablePieceIds
        val isSelected = piece.id == selectedPieceId
        PieceTokenCanvas(
            owner = piece.owner,
            type = piece.type,
            coinStyle = coinStyle,
            isMovable = isMovable,
            isSelected = isSelected,
            modifier = Modifier
                .size(tokenSize)
                .testTag("piece_${piece.id}")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (isTargetCell) {
                        onCellClick()
                    } else if (isMovable) {
                        onPieceClick(piece.id)
                    } else {
                        onCellClick()
                    }
                }
        )
    } else {
        val tokenSize = when {
            pieces.size <= 2 -> cellSize * 0.45f
            pieces.size <= 4 -> cellSize * 0.36f
            else -> cellSize * 0.28f
        }
        val perRow = if (pieces.size > 4) 3 else 2
        val rows = pieces.chunked(perRow)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(1.dp)
        ) {
            rows.forEachIndexed { rIdx, rowPieces ->
                if (rIdx > 0) Spacer(modifier = Modifier.height(1.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowPieces.forEach { piece ->
                        val isMovable = piece.id in movablePieceIds
                        val isSelected = piece.id == selectedPieceId
                        Box(contentAlignment = Alignment.Center) {
                            PieceTokenCanvas(
                                owner = piece.owner,
                                type = piece.type,
                                coinStyle = coinStyle,
                                isMovable = isMovable,
                                isSelected = isSelected,
                                modifier = Modifier
                                    .size(tokenSize)
                                    .testTag("piece_${piece.id}")
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (isTargetCell) {
                                            onCellClick()
                                        } else if (isMovable) {
                                            onPieceClick(piece.id)
                                        } else {
                                            onCellClick()
                                        }
                                    }
                            )
                        }
                    }
                }
            }
            val leadJuvva = pieces.firstOrNull { it.juvvaRank != com.example.model.JuvvaRank.SINGLE }
            if (leadJuvva != null) {
                val badgeBg = if (leadJuvva.juvvaRank == com.example.model.JuvvaRank.BIG_JUVVA) {
                    Color(0xFFB8860B)
                } else {
                    Color(0xFF475569)
                }
                Box(
                    modifier = Modifier
                        .padding(top = 0.5.dp)
                        .background(color = badgeBg, shape = RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                ) {
                    Text(
                        text = leadJuvva.juvvaRank.shortLabel,
                        fontSize = 5.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

private fun buildCellContentDescription(
    coord: BoardCoord,
    pieces: List<GamePiece>,
    isTarget: Boolean,
    isCapture: Boolean,
    gameLevel: GameLevel = GameLevel.EASY
): String {
    val safeLabel = when (JiggyEngine.safeHouseKindAt(coord, gameLevel)) {
        SafeHouseKind.CENTER_GOAL -> "Center Goal Safe House"
        SafeHouseKind.SIDE_SAFE -> "Safe House"
        SafeHouseKind.INNER_SAFE -> "Inner Safe House"
        SafeHouseKind.NONE -> "Board cell"
    }
    val zuvvaNote = if (gameLevel == GameLevel.HARD && coord in JiggyEngine.HARD_JUVVA_POINTS) ", Zuvva point" else ""
    val pieceNames = if (pieces.isEmpty()) "empty" else pieces.joinToString { p ->
        val rankSuffix = if (p.juvvaRank != com.example.model.JuvvaRank.SINGLE) " (${p.juvvaRank.displayLabel})" else ""
        "${p.owner.name} ${p.label}$rankSuffix"
    }
    val targetNote = when {
        isCapture -> ", capture destination"
        isTarget -> ", valid move destination"
        else -> ""
    }
    return "$safeLabel$zuvvaNote row ${coord.row + 1} col ${coord.col + 1}, $pieceNames$targetNote"
}
