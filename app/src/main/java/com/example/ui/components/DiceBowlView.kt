package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BoardStyle
import com.example.model.DiceMode
import com.example.model.DieFace
import com.example.model.GameLevel
import com.example.model.HardBoardFinish
import com.example.model.MatchMode
import com.example.model.PlayerId
import com.example.model.ResolvedDiceTool
import com.example.model.RollResult
import com.example.model.TurnPhase
import com.example.model.paletteForSeat
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CenterGoalGreen
import com.example.ui.theme.CowrieDomeGold
import com.example.ui.theme.CowrieDomeOlive
import com.example.ui.theme.CowrieSlitDark
import com.example.ui.theme.CowrieVentralWhite
import com.example.ui.theme.TamarindBrownDark
import com.example.ui.theme.TamarindBrownLight
import com.example.ui.theme.TamarindWhiteFace

@Composable
fun DiceBowlView(
    matchMode: MatchMode,
    preferredDiceMode: DiceMode,
    activeToolForTurn: ResolvedDiceTool,
    faces: List<DieFace>,
    currentRoll: RollResult?,
    turnPhase: TurnPhase,
    pendingScores: List<Int>,
    selectedScoreIndex: Int,
    playableScoreIndices: Set<Int> = pendingScores.indices.toSet(),
    isRolling: Boolean,
    currentTurn: PlayerId,
    currentPlayerName: String,
    isLocalPlayersTurn: Boolean,
    isBotTurn: Boolean = false,
    hasWinner: Boolean,
    boardStyle: BoardStyle = BoardStyle.GREEN_MARBLE_BRASS,
    gameLevel: GameLevel = GameLevel.EASY,
    hardBoardFinish: HardBoardFinish = HardBoardFinish.GOLD,
    pendingRollChoiceOptions: List<Int> = emptyList(),
    onSelectRollChoice: (Int) -> Unit = {},
    canChangeOwnTool: Boolean = isLocalPlayersTurn,
    onSelectDiceMode: (DiceMode) -> Unit,
    onSelectPendingScore: (Int) -> Unit,
    onRollClick: () -> Unit,
    onSendEmoji: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val canSwitchMode = !isRolling && !hasWinner && canChangeOwnTool
    val hasPendingRollChoice = pendingRollChoiceOptions.size > 1
    val canRoll = !isRolling && !hasPendingRollChoice && turnPhase == TurnPhase.ROLLING && !hasWinner && isLocalPlayersTurn
    val playerAccent = paletteForSeat(currentTurn, matchMode).main

    val bowlScale by animateFloatAsState(
        targetValue = if (isRolling) 1.04f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "bowl_scale"
    )

    val readyPulseTransition = rememberInfiniteTransition(label = "bowl_ready_pulse")
    val readyGlowAlpha by readyPulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ready_glow"
    )

    val toolWord = if (activeToolForTurn == ResolvedDiceTool.COWRIE_SHELLS) "Shells" else "Seeds"
    val bowlPrompt = when {
        hasWinner -> "Match Complete"
        isBotTurn && isRolling -> "Bot rolling…"
        isBotTurn -> "$currentPlayerName (Bot)…"
        !isLocalPlayersTurn -> "Waiting for $currentPlayerName…"
        isRolling -> "Shuffling $toolWord…"
        hasPendingRollChoice -> "Choose your score below (${pendingRollChoiceOptions.joinToString(" or ")})"
        turnPhase == TurnPhase.MOVING && pendingScores.size > 1 ->
            "Pick any score (${pendingScores.joinToString("+")}) or move Pawn"
        turnPhase == TurnPhase.MOVING -> "Move a highlighted Pawn"
        pendingScores.isNotEmpty() -> "Tap $toolWord for Bonus Roll +"
        else -> if (gameLevel == GameLevel.HARD) "Tap 8 $toolWord to Roll" else "Tap $toolWord to Roll"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact top row: Shells / Seeds / Shuffle + Live Roll Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DiceModeChip(
                        label = "Shells",
                        selected = preferredDiceMode == DiceMode.COWRIE_SHELLS,
                        enabled = canSwitchMode,
                        onClick = { onSelectDiceMode(DiceMode.COWRIE_SHELLS) },
                        testTag = "dice_mode_shells"
                    )
                    DiceModeChip(
                        label = "Seeds",
                        selected = preferredDiceMode == DiceMode.TAMARIND_SEEDS,
                        enabled = canSwitchMode,
                        onClick = { onSelectDiceMode(DiceMode.TAMARIND_SEEDS) },
                        testTag = "dice_mode_seeds"
                    )
                    DiceModeChip(
                        label = "Shuffle",
                        selected = preferredDiceMode == DiceMode.RANDOM_SHUFFLE,
                        enabled = canSwitchMode,
                        showShuffleIcon = true,
                        onClick = { onSelectDiceMode(DiceMode.RANDOM_SHUFFLE) },
                        testTag = "dice_mode_shuffle"
                    )
                }

                if (currentRoll != null) {
                    val badgeColor = if (currentRoll.allSameSide || hasPendingRollChoice) CenterGoalGreen else playerAccent
                    val badgeText = when {
                        hasPendingRollChoice -> pendingRollChoiceOptions.joinToString(" OR ")
                        gameLevel == GameLevel.HARD && currentRoll.score == 16 -> "16 • ALL DOWN"
                        gameLevel == GameLevel.HARD && currentRoll.score == 8 -> "8 • ALL UP"
                        gameLevel == GameLevel.HARD && currentRoll.score == 7 -> "7 • NO KILL"
                        gameLevel == GameLevel.HARD && currentRoll.score in setOf(4, 6, 11) -> "${currentRoll.score} • BONUS"
                        currentRoll.score == 8 -> "8 • ALL DOWN"
                        currentRoll.score == 4 -> "4 • ALL UP"
                        else -> "SCORE ${currentRoll.score}"
                    }
                    Surface(
                        color = badgeColor,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    Text(
                        text = currentPlayerName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = playerAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Hard Level dual-choice score selector (1 or 11, or 2 or 12 + Bonus)
            if (hasPendingRollChoice && isLocalPlayersTurn) {
                val upCount = faces.count { it.isFaceUp }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF8E1),
                    border = BorderStroke(1.5.dp, Color(0xFFD97706)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hard_roll_choice_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "$upCount up! Choose your score:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF78350F)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pendingRollChoiceOptions.forEach { option ->
                                val grantsBonus = com.example.engine.JiggyEngine.isBonusScore(option, gameLevel)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (grantsBonus) CenterGoalGreen else playerAccent,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = "Use score $option"
                                        ) { onSelectRollChoice(option) }
                                        .testTag("roll_choice_option_$option")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (grantsBonus) "$option • +Roll" else "$option",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pending Turn Score Selector (tappable in ANY valid order when 2+ scores exist)
            if (pendingScores.isNotEmpty()) {
                val canPickScore = turnPhase == TurnPhase.MOVING && isLocalPlayersTurn
                val showAnyOrderHint = canPickScore && pendingScores.size > 1
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (showAnyOrderHint) {
                        playerAccent.copy(alpha = 0.08f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = if (showAnyOrderHint) {
                        BorderStroke(1.dp, playerAccent.copy(alpha = 0.35f))
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    turnPhase == TurnPhase.ROLLING -> "Scores queued (${pendingScores.joinToString(" + ")}):"
                                    showAnyOrderHint -> "Tap any score to move first:"
                                    else -> "Score to play:"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (showAnyOrderHint) playerAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (turnPhase == TurnPhase.ROLLING) {
                                Text(
                                    text = "Roll $toolWord again!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CenterGoalGreen,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (showAnyOrderHint) {
                                Text(
                                    text = "Any order",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CenterGoalGreen
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            pendingScores.forEachIndexed { idx, score ->
                                val isSelected = turnPhase == TurnPhase.MOVING && idx == selectedScoreIndex
                                val isPlayableNow = turnPhase != TurnPhase.MOVING || idx in playableScoreIndices
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = if (canPickScore) 40.dp else 30.dp)
                                        .widthIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (canPickScore) {
                                                Modifier.clickable(
                                                    role = Role.Button,
                                                    onClickLabel = "Use score $score first"
                                                ) { onSelectPendingScore(idx) }
                                            } else Modifier
                                        )
                                        .testTag("pending_score_chip_$idx")
                                        .semantics {
                                            contentDescription = when {
                                                isSelected -> "Score $score selected to move first"
                                                canPickScore && isPlayableNow -> "Tap to move score $score first"
                                                canPickScore -> "Score $score requires another score first"
                                                else -> "Queued score $score"
                                            }
                                        },
                                    color = when {
                                        isSelected -> playerAccent
                                        canPickScore && isPlayableNow -> MaterialTheme.colorScheme.surface
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    },
                                    border = when {
                                        isSelected -> BorderStroke(2.dp, BrightGold)
                                        canPickScore && isPlayableNow -> BorderStroke(1.5.dp, playerAccent.copy(alpha = 0.72f))
                                        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
                                    },
                                    shadowElevation = if (isSelected) 3.dp else if (canPickScore && isPlayableNow) 1.dp else 0.dp,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = "$score",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                isSelected -> Color.White
                                                canPickScore && isPlayableNow -> playerAccent
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Direct Touch-to-Roll Resized & Theme-Harmonized Bowl Ribbon + Collapsible Emoji Button
            val (outerColors, innerColors, innerStrokeColor) = if (gameLevel == GameLevel.HARD) {
                if (hardBoardFinish == HardBoardFinish.GOLD) {
                    Triple(
                        listOf(Color(0xFFB8860B), Color(0xFF7B5800), Color(0xFF3E2900)),
                        listOf(Color(0xFF5A3D08), Color(0xFF3B2704), Color(0xFF211501)),
                        Color(0xFFFFD54F)
                    )
                } else {
                    Triple(
                        listOf(Color(0xFF9AA4B2), Color(0xFF5B6573), Color(0xFF2C333D)),
                        listOf(Color(0xFF4A5360), Color(0xFF303742), Color(0xFF1A1F26)),
                        Color(0xFFE5EAF0)
                    )
                }
            } else when (boardStyle) {
                BoardStyle.GREEN_MARBLE_BRASS -> Triple(
                    listOf(Color(0xFF287E62), Color(0xFF145440), Color(0xFF0A2E23)),
                    listOf(Color(0xFF1A654D), Color(0xFF0E4131), Color(0xFF062119)),
                    Color(0xFFD6B15E)
                )
                BoardStyle.OBSIDIAN_GOLD -> Triple(
                    listOf(Color(0xFF3A4458), Color(0xFF1F2636), Color(0xFF101521)),
                    listOf(Color(0xFF293142), Color(0xFF161C29), Color(0xFF0B0F18)),
                    Color(0xFFE5C169)
                )
                BoardStyle.CARVED_TEAK_IVORY -> Triple(
                    listOf(Color(0xFF5A6D5C), Color(0xFF334738), Color(0xFF1C2920)),
                    listOf(Color(0xFF435746), Color(0xFF243528), Color(0xFF131E16)),
                    Color(0xFFCFA85C)
                )
                BoardStyle.SACRED_WATERFALL_TEMPLE -> Triple(
                    listOf(Color(0xFF7D4E1D), Color(0xFF4D2B0D), Color(0xFF281506)),
                    listOf(Color(0xFF0E6862), Color(0xFF084440), Color(0xFF042624)),
                    Color(0xFFFFD54F)
                )
                BoardStyle.COSMIC_HERO_ARENA -> Triple(
                    listOf(Color(0xFF223C66), Color(0xFF12233E), Color(0xFF081122)),
                    listOf(Color(0xFF162C4F), Color(0xFF0C1A32), Color(0xFF060E1B)),
                    Color(0xFF40E8FF)
                )
                BoardStyle.TURBO_MECHA_SPEEDWAY -> Triple(
                    listOf(Color(0xFF3B4250), Color(0xFF222730), Color(0xFF111419)),
                    listOf(Color(0xFF2B303B), Color(0xFF191D24), Color(0xFF0C0E12)),
                    Color(0xFFFF8F00)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (faces.size > 4) 76.dp else 66.dp)
                        .shadow(if (canRoll) 6.dp else 2.dp, RoundedCornerShape(33.dp))
                        .clip(RoundedCornerShape(33.dp))
                        .then(
                            if (canRoll) {
                                Modifier.border(
                                    width = 2.dp,
                                    color = BrightGold.copy(alpha = readyGlowAlpha),
                                    shape = RoundedCornerShape(33.dp)
                                )
                            } else {
                                Modifier.border(
                                    width = 1.dp,
                                    color = innerStrokeColor.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(33.dp)
                                )
                            }
                        )
                        .clickable(
                            enabled = canRoll,
                            role = Role.Button,
                            onClickLabel = "Roll $toolWord",
                            onClick = onRollClick
                        )
                        .testTag("roll_dice_button")
                        .semantics {
                            val faceDesc = faces.joinToString { if (it.isFaceUp) "up" else "down" }
                            contentDescription = "$bowlPrompt. ${faces.size} $toolWord, faces: $faceDesc"
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width * bowlScale
                        val h = size.height * bowlScale
                        val cx = size.width / 2f
                        val cy = size.height / 2f

                        // Sleek marble / brass outer ribbon
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = outerColors,
                                center = Offset(cx, cy * 0.72f),
                                radius = w * 0.70f
                            ),
                            topLeft = Offset(0f, 0f),
                            size = size,
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )

                        // Inner recessed velvet/marble tray
                        val rim = 5.5.dp.toPx()
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = innerColors,
                                center = Offset(cx, cy),
                                radius = w * 0.52f
                            ),
                            topLeft = Offset(rim, rim * 0.78f),
                            size = Size(size.width - rim * 2f, size.height - rim * 1.56f),
                            cornerRadius = CornerRadius((size.height - rim * 1.56f) / 2f, (size.height - rim * 1.56f) / 2f)
                        )
                        drawRoundRect(
                            color = innerStrokeColor.copy(alpha = 0.55f),
                            topLeft = Offset(rim, rim * 0.78f),
                            size = Size(size.width - rim * 2f, size.height - rim * 1.56f),
                            cornerRadius = CornerRadius((size.height - rim * 1.56f) / 2f, (size.height - rim * 1.56f) / 2f),
                            style = Stroke(width = 1.6f)
                        )

                        val isEightDice = faces.size > 4
                        val itemSize = (size.height - rim * 2.2f) * if (isEightDice) 0.28f else 0.43f
                        val usableHalfW = (size.width - rim * 3.8f) * if (isEightDice) 0.45f else 0.44f
                        val usableHalfH = (size.height - rim * 2.6f) * if (isEightDice) 0.34f else 0.25f

                        faces.forEach { die ->
                            val itemCenter = Offset(
                                x = cx + die.offsetXFraction * usableHalfW,
                                y = cy - (if (isEightDice) 6.dp.toPx() else 4.dp.toPx()) + die.offsetYFraction * usableHalfH
                            )
                            rotate(degrees = die.rotationDeg, pivot = itemCenter) {
                                if (activeToolForTurn == ResolvedDiceTool.COWRIE_SHELLS) {
                                    drawCowrieShell(
                                        center = itemCenter,
                                        radius = itemSize,
                                        isFaceUp = die.isFaceUp
                                    )
                                } else {
                                    drawTamarindSeed(
                                        center = itemCenter,
                                        radius = itemSize,
                                        isFaceUp = die.isFaceUp
                                    )
                                }
                            }
                        }
                    }

                    // Crisp floating hint pill at bottom of the bowl so touch-to-roll is obvious
                    Surface(
                        color = if (canRoll) {
                            playerAccent.copy(alpha = 0.92f)
                        } else {
                            Color.Black.copy(alpha = 0.50f)
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 3.dp)
                    ) {
                        Text(
                            text = bowlPrompt,
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 1.5.dp)
                        )
                    }
                }

                if (onSendEmoji != null) {
                    CollapsibleEmojiPickerButton(onSendEmoji = onSendEmoji)
                }
            }
        }
    }
}

@Composable
private fun DiceModeChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    showShuffleIcon: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (showShuffleIcon) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun MiniDiceRow(
    roll: RollResult,
    itemSize: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        roll.faces.forEach { die ->
            Canvas(modifier = Modifier.size(itemSize)) {
                val r = size.minDimension * 0.42f
                val c = Offset(size.width / 2f, size.height / 2f)
                rotate(degrees = 25f, pivot = c) {
                    if (roll.tool == ResolvedDiceTool.COWRIE_SHELLS) {
                        drawCowrieShell(c, r, die.isFaceUp)
                    } else {
                        drawTamarindSeed(c, r, die.isFaceUp)
                    }
                }
            }
        }
    }
}

fun DrawScope.drawCowrieShell(
    center: Offset,
    radius: Float,
    isFaceUp: Boolean
) {
    val w = radius * 1.98f
    val h = radius * 1.44f
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)

    // Cast shadow in bowl
    drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(topLeft.x + 2.5f, topLeft.y + 4.5f),
        size = Size(w, h)
    )

    if (isFaceUp) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(CowrieVentralWhite, Color(0xFFE7DEC9)),
                center = Offset(center.x - w * 0.1f, center.y - h * 0.15f),
                radius = w * 0.72f
            ),
            topLeft = topLeft,
            size = Size(w, h)
        )
        drawOval(
            color = Color(0xFFBBA984),
            topLeft = topLeft,
            size = Size(w, h),
            style = Stroke(width = radius * 0.09f)
        )

        val slitHalf = w * 0.34f
        drawLine(
            color = CowrieSlitDark,
            start = Offset(center.x - slitHalf, center.y),
            end = Offset(center.x + slitHalf, center.y),
            strokeWidth = h * 0.14f,
            cap = StrokeCap.Round
        )

        for (i in -2..2) {
            val tx = center.x + (i / 2.6f) * slitHalf * 1.8f
            drawLine(
                color = Color(0xFF8C7D65),
                start = Offset(tx, center.y - h * 0.24f),
                end = Offset(tx, center.y - h * 0.08f),
                strokeWidth = radius * 0.07f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF8C7D65),
                start = Offset(tx, center.y + h * 0.08f),
                end = Offset(tx, center.y + h * 0.24f),
                strokeWidth = radius * 0.07f,
                cap = StrokeCap.Round
            )
        }
    } else {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF3E29F), CowrieDomeGold, CowrieDomeOlive),
                center = Offset(center.x - w * 0.18f, center.y - h * 0.22f),
                radius = w * 0.80f
            ),
            topLeft = topLeft,
            size = Size(w, h)
        )
        drawOval(
            color = Color(0xFF746334),
            topLeft = topLeft,
            size = Size(w, h),
            style = Stroke(width = radius * 0.08f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.48f),
            topLeft = Offset(center.x - w * 0.26f, center.y - h * 0.28f),
            size = Size(w * 0.36f, h * 0.20f)
        )
    }
}

fun DrawScope.drawTamarindSeed(
    center: Offset,
    radius: Float,
    isFaceUp: Boolean
) {
    val w = radius * 1.72f
    val h = radius * 1.48f
    val corner = CornerRadius(radius * 0.55f, radius * 0.55f)
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(topLeft.x + 2.5f, topLeft.y + 4.5f),
        size = Size(w, h),
        cornerRadius = corner
    )

    if (isFaceUp) {
        drawRoundRect(
            color = TamarindBrownDark,
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = corner
        )
        val inset = radius * 0.16f
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, TamarindWhiteFace, Color(0xFFE7D8C2)),
                center = Offset(center.x - w * 0.1f, center.y - h * 0.1f),
                radius = w * 0.7f
            ),
            topLeft = Offset(topLeft.x + inset, topLeft.y + inset),
            size = Size(w - inset * 2, h - inset * 2),
            cornerRadius = CornerRadius(radius * 0.42f, radius * 0.42f)
        )
        drawCircle(
            color = Color(0xFFD5C3AA),
            radius = radius * 0.13f,
            center = center
        )
    } else {
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(TamarindBrownLight, TamarindBrownDark, Color(0xFF2B1306)),
                center = Offset(center.x - w * 0.18f, center.y - h * 0.2f),
                radius = w * 0.8f
            ),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0xFF2E1508),
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = radius * 0.08f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.30f),
            topLeft = Offset(center.x - w * 0.24f, center.y - h * 0.24f),
            size = Size(w * 0.34f, h * 0.20f)
        )
    }
}
