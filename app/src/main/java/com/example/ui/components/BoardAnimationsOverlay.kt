package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.JiggyEngine
import com.example.model.BoardCoord
import com.example.model.BoardMoveAnimation
import com.example.model.CoinStyle
import com.example.model.GameLevel
import com.example.model.MoveAnimKind
import com.example.model.PlayerPalette
import com.example.model.PushpaGoalCelebration
import com.example.model.paletteForPlayer
import com.example.ui.theme.BrightGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class MoveAnimTiming(
    val moveMs: Long,
    val stabMs: Long
) {
    val totalMs: Long get() = moveMs + stabMs
}

const val PUSHPA_GOAL_CELEBRATION_MS = 1750L

fun computeMoveAnimationTiming(anim: BoardMoveAnimation): MoveAnimTiming {
    val moveMs = when (anim.kind) {
        MoveAnimKind.WALK -> ((anim.waypoints.size - 1).coerceAtLeast(1) * 260L)
        MoveAnimKind.RUN -> ((anim.waypoints.size - 1).coerceAtLeast(1) * 145L).coerceIn(480L, 660L)
        MoveAnimKind.JUMP -> if (anim.scoreUsed >= 8) 820L else 600L
        MoveAnimKind.RE_ENTRY -> 460L
    }
    val stabMs = if (anim.capturedVictims.isNotEmpty()) 1300L else 0L
    return MoveAnimTiming(moveMs = moveMs, stabMs = stabMs)
}

@Composable
fun BoardMoveAnimationOverlay(
    animation: BoardMoveAnimation,
    coinStyle: CoinStyle,
    rotationTurnsCW: Int,
    gameLevel: GameLevel = GameLevel.EASY,
    modifier: Modifier = Modifier
) {
    val gridSize = JiggyEngine.gridSizeFor(gameLevel)
    val timing = remember(animation.id) { computeMoveAnimationTiming(animation) }
    val progress = remember(animation.id) { Animatable(0f) }
    val isBullRider = coinStyle == CoinStyle.BULL_RIDER
    val isCustom3DPack = coinStyle.isCustom3DPack()
    val bullSprites = if (isBullRider) rememberBullRiderSprites() else null

    LaunchedEffect(animation.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = timing.totalMs.toInt().coerceAtLeast(120),
                easing = LinearEasing
            )
        )
    }

    val moveFraction = (timing.moveMs.toFloat() / timing.totalMs.toFloat().coerceAtLeast(1f))
        .coerceIn(0.15f, 1f)
    val rawP = progress.value
    val isStabPhase = animation.capturedVictims.isNotEmpty() && rawP > moveFraction
    val stabP = if (isStabPhase) {
        ((rawP - moveFraction) / (1f - moveFraction).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
    } else 0f

    val attackerPalette = remember(animation.owner) { paletteForPlayer(animation.owner) }
    val rotatedWaypoints = remember(animation.waypoints, rotationTurnsCW, gridSize) {
        animation.waypoints.map { JiggyEngine.logicalToVisualCoord(it, rotationTurnsCW, gridSize) }
    }
    val rotatedVictims = remember(animation.capturedVictims, rotationTurnsCW, gridSize) {
        animation.capturedVictims.map { it to JiggyEngine.logicalToVisualCoord(it.coord, rotationTurnsCW, gridSize) }
    }
    val strikeWeapon = remember(animation.id) { CaptureWeaponType.forSeed(animation.id) }

    // Movie-style camera zoom-in -> impact shake -> smooth zoom-out during captures
    val targetFocusX = rotatedVictims.firstOrNull()?.second?.let { (it.col + 0.5f) / gridSize } ?: 0.5f
    val targetFocusY = rotatedVictims.firstOrNull()?.second?.let { (it.row + 0.5f) / gridSize } ?: 0.5f
    val cinemaZoom = if (isStabPhase) {
        when {
            stabP < 0.36f -> 1f + 0.42f * smoothStep(stabP / 0.36f)
            stabP < 0.68f -> 1.42f
            else -> 1.42f - 0.42f * smoothStep((stabP - 0.68f) / 0.32f)
        }
    } else 1f
    val shakeAmp = if (isStabPhase && stabP in 0.42f..0.72f) {
        val decay = 1f - ((stabP - 0.42f) / 0.30f)
        decay * decay * 18f
    } else 0f
    val shakeX = if (shakeAmp > 0f) sin(stabP * 140f) * shakeAmp else 0f
    val shakeY = if (shakeAmp > 0f) cos(stabP * 175f) * shakeAmp * 0.7f else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("board_move_animation_overlay")
    ) {
        // Subtle cinematic vignette dark frame during movie capture zoom
        if (isStabPhase) {
            val vigAlpha = when {
                stabP < 0.22f -> stabP / 0.22f
                stabP > 0.78f -> (1f - stabP) / 0.22f
                else -> 1f
            }.coerceIn(0f, 1f) * 0.42f
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = vigAlpha)),
                        center = Offset(size.width * targetFocusX, size.height * targetFocusY),
                        radius = size.maxDimension * 0.75f
                    )
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = cinemaZoom
                    scaleY = cinemaZoom
                    translationX = shakeX
                    translationY = shakeY
                    transformOrigin = TransformOrigin(targetFocusX.coerceIn(0.15f, 0.85f), targetFocusY.coerceIn(0.15f, 0.85f))
                    cameraDistance = 14f * density
                }
        ) {
            val cellW = size.width / gridSize
            val cellH = size.height / gridSize
            val tokenSize = minOf(cellW, cellH) * 0.82f

            fun centerOf(vc: BoardCoord): Offset = Offset(
                x = (vc.col + 0.5f) * cellW,
                y = (vc.row + 0.5f) * cellH
            )

            if (rotatedWaypoints.isEmpty()) return@Canvas

            val moveP = (rawP / moveFraction).coerceIn(0f, 1f)

            // Default travel direction from overall path delta
            val overallStart = centerOf(rotatedWaypoints.first())
            val overallEnd = centerOf(rotatedWaypoints.last())
            val defaultDir = travelDirBetween(overallStart, overallEnd, fallback = TravelDir.DOWN)
            val finalApproachDir = if (rotatedWaypoints.size >= 2) {
                travelDirBetween(
                    from = centerOf(rotatedWaypoints[rotatedWaypoints.lastIndex - 1]),
                    to = centerOf(rotatedWaypoints.last()),
                    fallback = defaultDir
                )
            } else {
                defaultDir
            }

            // 1. Compute piece position, elevation, stride, tilt, scale, and 4-way facing
            var attackerPos = overallEnd
            var attackerElev = 0f
            var attackerTilt = 0f
            var attackerScaleX = 1f
            var attackerScaleY = 1f
            var attackerStride = 0f
            var attackerSwordRaise = 0f
            var activeDir = defaultDir
            var activeBullPose = bullPoseFor(animation.kind, activeDir)

            when (animation.kind) {
                MoveAnimKind.WALK -> {
                    val segCount = (rotatedWaypoints.size - 1).coerceAtLeast(1)
                    val scaled = moveP * segCount
                    val segIdx = scaled.toInt().coerceIn(0, segCount - 1)
                    val localT = (scaled - segIdx).coerceIn(0f, 1f)
                    val easedT = smoothStep(localT)
                    val fromPt = centerOf(rotatedWaypoints[segIdx])
                    val toPt = centerOf(rotatedWaypoints[(segIdx + 1).coerceAtMost(rotatedWaypoints.lastIndex)])
                    attackerPos = lerpOffset(fromPt, toPt, easedT)
                    activeDir = travelDirBetween(fromPt, toPt, fallback = defaultDir)
                    activeBullPose = bullPoseFor(MoveAnimKind.WALK, activeDir)

                    val prevDir = if (segIdx > 0) {
                        travelDirBetween(
                            centerOf(rotatedWaypoints[segIdx - 1]),
                            fromPt,
                            fallback = activeDir
                        )
                    } else {
                        activeDir
                    }
                    val isTurningCorner = segIdx > 0 && prevDir != activeDir
                    val cornerSquash = if (isTurningCorner && localT < 0.24f) {
                        sin((localT / 0.24f) * PI).toFloat()
                    } else 0f

                    val (ux, uy) = unitDirOf(activeDir)
                    val isHorizontal = activeDir == TravelDir.RIGHT || activeDir == TravelDir.LEFT
                    val stepArc = sin(localT * PI).toFloat()
                    val sideSign = if (segIdx % 2 == 0) 1f else -1f
                    val rhythm = sin(localT * PI * 2.0).toFloat()

                    // Subtle depth perspective when riding toward viewer (DOWN) vs away (UP)
                    val depthScale = when (activeDir) {
                        TravelDir.DOWN -> 1f + 0.045f * moveP
                        TravelDir.UP -> 1f - 0.045f * moveP
                        TravelDir.RIGHT, TravelDir.LEFT -> 1f
                    }

                    attackerElev = (if (isBullRider) 0.14f else 0.16f) * stepArc
                    attackerTilt = if (isBullRider) {
                        when (activeDir) {
                            TravelDir.RIGHT -> 3.8f * rhythm
                            TravelDir.LEFT -> -3.8f * rhythm
                            TravelDir.DOWN -> 5.0f * sideSign * stepArc
                            TravelDir.UP -> -5.2f * sideSign * stepArc
                        }
                    } else {
                        sideSign * 9f * stepArc
                    }
                    attackerStride = rhythm * sideSign
                    attackerSwordRaise = -8f * stepArc
                    attackerScaleX = depthScale * (1f - 0.032f * stepArc + 0.10f * cornerSquash)
                    attackerScaleY = depthScale * (1f + 0.042f * stepArc - 0.09f * cornerSquash)

                    // Directional hoof/corner dust puffs strictly behind the bull
                    if (localT in 0.06f..0.76f) {
                        val dustAlpha = (1f - (localT - 0.06f) / 0.70f).coerceIn(0f, 1f) *
                            (if (isTurningCorner && localT < 0.35f) 0.68f else 0.46f)
                        val dustR = tokenSize * (0.075f + 0.11f * localT)
                        val baseDust = Offset(
                            attackerPos.x - ux * tokenSize * (if (isHorizontal) 0.24f else 0.16f),
                            attackerPos.y + tokenSize * 0.35f - uy * tokenSize * (if (isHorizontal) 0f else 0.10f)
                        )
                        drawCircle(
                            color = Color(0xFFFFF3D1).copy(alpha = dustAlpha),
                            radius = dustR,
                            center = baseDust
                        )
                        drawCircle(
                            color = Color(0xFFE0C99E).copy(alpha = dustAlpha * 0.75f),
                            radius = dustR * 0.68f,
                            center = baseDust + Offset(-ux * tokenSize * 0.11f + uy * tokenSize * 0.05f, -uy * tokenSize * 0.08f + tokenSize * 0.03f)
                        )
                    }
                }

                MoveAnimKind.RUN -> {
                    // Thrilling full gallop across all 4 squares for score 4!
                    val segCount = (rotatedWaypoints.size - 1).coerceAtLeast(1)
                    val scaled = moveP * segCount
                    val segIdx = scaled.toInt().coerceIn(0, segCount - 1)
                    val localT = (scaled - segIdx).coerceIn(0f, 1f)
                    val fromPt = centerOf(rotatedWaypoints[segIdx])
                    val toPt = centerOf(rotatedWaypoints[(segIdx + 1).coerceAtMost(rotatedWaypoints.lastIndex)])
                    attackerPos = lerpOffset(fromPt, toPt, localT)
                    activeDir = travelDirBetween(fromPt, toPt, fallback = defaultDir)
                    activeBullPose = bullPoseFor(MoveAnimKind.RUN, activeDir)

                    val prevDir = if (segIdx > 0) {
                        travelDirBetween(
                            centerOf(rotatedWaypoints[segIdx - 1]),
                            fromPt,
                            fallback = activeDir
                        )
                    } else {
                        activeDir
                    }
                    val isTurningCorner = segIdx > 0 && prevDir != activeDir
                    val cornerSquash = if (isTurningCorner && localT < 0.28f) {
                        sin((localT / 0.28f) * PI).toFloat()
                    } else 0f

                    val (ux, uy) = unitDirOf(activeDir)
                    val isHorizontal = activeDir == TravelDir.RIGHT || activeDir == TravelDir.LEFT
                    val gallopBeat = sin(moveP * PI * segCount * 2.0).toFloat()
                    val depthScale = when (activeDir) {
                        TravelDir.DOWN -> 1f + 0.06f * moveP
                        TravelDir.UP -> 1f - 0.06f * moveP
                        TravelDir.RIGHT, TravelDir.LEFT -> 1f
                    }

                    attackerElev = 0.23f * abs(gallopBeat)
                    attackerTilt = if (isBullRider) {
                        when (activeDir) {
                            TravelDir.RIGHT -> 7.5f + 4.2f * gallopBeat
                            TravelDir.LEFT -> -7.5f - 4.2f * gallopBeat
                            TravelDir.DOWN -> 6.5f * gallopBeat
                            TravelDir.UP -> -6.5f * gallopBeat
                        }
                    } else {
                        (if (activeDir == TravelDir.LEFT) -1f else 1f) * (12f + 4f * gallopBeat)
                    }
                    attackerStride = gallopBeat
                    attackerSwordRaise = -22f
                    attackerScaleX = depthScale * (1.06f + 0.045f * (1f - abs(gallopBeat)) + 0.11f * cornerSquash)
                    attackerScaleY = depthScale * (0.96f + 0.065f * abs(gallopBeat) - 0.10f * cornerSquash)

                    // Speed wind streaks aligned strictly opposite the travel direction (row OR column!)
                    val perpX = -uy
                    val perpY = ux
                    val streakColor = Color(0xFFFFD54F)
                    for (i in 0..2) {
                        val lateral = (i - 1) * tokenSize * 0.16f
                        val startBack = tokenSize * (0.28f + i * 0.08f)
                        val streakLen = tokenSize * (0.36f + 0.22f * (i % 2))
                        val sStart = Offset(
                            x = attackerPos.x - ux * startBack + perpX * lateral,
                            y = attackerPos.y - uy * startBack + perpY * lateral
                        )
                        val sEnd = Offset(
                            x = sStart.x - ux * streakLen,
                            y = sStart.y - uy * streakLen
                        )
                        drawLine(
                            color = streakColor.copy(alpha = 0.62f - i * 0.14f),
                            start = sStart,
                            end = sEnd,
                            strokeWidth = tokenSize * (0.042f - i * 0.008f),
                            cap = StrokeCap.Round
                        )
                    }

                    // Kicked-up gallop dust puffs trailing behind hooves along velocity vector
                    val dustAlpha = (1f - localT * 0.50f).coerceIn(0.18f, 0.78f) *
                        (if (isTurningCorner && localT < 0.35f) 0.76f else 0.56f)
                    val dustBase = Offset(
                        x = attackerPos.x - ux * tokenSize * (if (isHorizontal) 0.34f else 0.18f),
                        y = attackerPos.y + tokenSize * 0.34f - uy * tokenSize * (if (isHorizontal) 0f else 0.20f)
                    )
                    drawCircle(
                        color = Color(0xFFFFE6B8).copy(alpha = dustAlpha),
                        radius = tokenSize * (0.10f + 0.08f * localT),
                        center = dustBase
                    )
                    drawCircle(
                        color = Color(0xFFD7B98E).copy(alpha = dustAlpha * 0.8f),
                        radius = tokenSize * (0.07f + 0.09f * localT),
                        center = dustBase - Offset(ux * tokenSize * 0.14f, uy * tokenSize * 0.14f)
                    )
                }

                MoveAnimKind.JUMP -> {
                    val isDoubleVault = animation.scoreUsed >= 8 && rotatedWaypoints.size >= 4
                    val startPt = centerOf(rotatedWaypoints.first())
                    val endPt = centerOf(rotatedWaypoints.last())

                    if (isDoubleVault) {
                        // Split right at the real board corner (if any) so each leap follows its true row/column!
                        val cornerIdx = findCornerWaypointIndex(rotatedWaypoints)
                        val splitIdx = cornerIdx ?: (rotatedWaypoints.size / 2)
                        val splitFraction = (splitIdx.toFloat() / (rotatedWaypoints.size - 1).coerceAtLeast(1))
                            .coerceIn(0.28f, 0.72f)
                        val midPt = centerOf(rotatedWaypoints[splitIdx])
                        val isFirstHop = moveP < splitFraction
                        val hopT = if (isFirstHop) {
                            (moveP / splitFraction).coerceIn(0f, 1f)
                        } else {
                            ((moveP - splitFraction) / (1f - splitFraction).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                        }
                        val fromPt = if (isFirstHop) startPt else midPt
                        val toPt = if (isFirstHop) midPt else endPt
                        val eased = smoothStep(hopT)
                        attackerPos = lerpOffset(fromPt, toPt, eased)
                        activeDir = travelDirBetween(fromPt, toPt, fallback = defaultDir)
                        activeBullPose = bullPoseFor(MoveAnimKind.JUMP, activeDir)

                        val (ux, _) = unitDirOf(activeDir)
                        val peak = if (isFirstHop) 1.06f else 1.40f
                        val arc = sin(hopT * PI).toFloat()
                        attackerElev = peak * arc
                        val depthScale = when (activeDir) {
                            TravelDir.DOWN -> 1f + 0.06f * hopT
                            TravelDir.UP -> 1f - 0.06f * hopT
                            TravelDir.RIGHT, TravelDir.LEFT -> 1f
                        }
                        attackerTilt = when (activeDir) {
                            TravelDir.RIGHT -> (if (isBullRider) 10f else 14f) * cos(hopT * PI).toFloat()
                            TravelDir.LEFT -> -(if (isBullRider) 10f else 14f) * cos(hopT * PI).toFloat()
                            TravelDir.DOWN -> 4.5f * cos(hopT * PI).toFloat()
                            TravelDir.UP -> -4.5f * cos(hopT * PI).toFloat()
                        }
                        attackerStride = 0.85f * arc * (if (ux < 0f) -1f else 1f)
                        attackerSwordRaise = -34f * arc

                        when {
                            hopT < 0.14f -> {
                                attackerScaleX = depthScale * 1.15f; attackerScaleY = depthScale * 0.85f
                            }
                            hopT > 0.88f -> {
                                val sq = sin(((hopT - 0.88f) / 0.12f) * PI).toFloat()
                                attackerScaleX = depthScale * (1f + 0.18f * sq)
                                attackerScaleY = depthScale * (1f - 0.16f * sq)
                            }
                            else -> {
                                attackerScaleX = depthScale * 0.92f; attackerScaleY = depthScale * 1.12f
                            }
                        }

                        if (!isFirstHop && hopT < 0.45f) {
                            val ringP = hopT / 0.45f
                            drawCircle(
                                color = BrightGold.copy(alpha = (1f - ringP) * 0.78f),
                                radius = tokenSize * (0.28f + 0.48f * ringP),
                                center = Offset(midPt.x, midPt.y + tokenSize * 0.34f),
                                style = Stroke(width = 4.5f * (1f - ringP))
                            )
                        }

                        drawJumpArcTrail(
                            fromPt = fromPt,
                            toPt = toPt,
                            currentT = hopT,
                            peakElevation = peak,
                            tokenSize = tokenSize,
                            color = BrightGold
                        )
                    } else {
                        val eased = smoothStep(moveP)
                        attackerPos = lerpOffset(startPt, endPt, eased)
                        activeDir = travelDirBetween(startPt, endPt, fallback = defaultDir)
                        activeBullPose = bullPoseFor(MoveAnimKind.JUMP, activeDir)
                        val (ux, _) = unitDirOf(activeDir)
                        val arc = sin(moveP * PI).toFloat()
                        val peak = 1.24f
                        attackerElev = peak * arc
                        val depthScale = when (activeDir) {
                            TravelDir.DOWN -> 1f + 0.06f * moveP
                            TravelDir.UP -> 1f - 0.06f * moveP
                            TravelDir.RIGHT, TravelDir.LEFT -> 1f
                        }
                        attackerTilt = when (activeDir) {
                            TravelDir.RIGHT -> 12f * cos(moveP * PI).toFloat()
                            TravelDir.LEFT -> -12f * cos(moveP * PI).toFloat()
                            TravelDir.DOWN -> 4.5f * cos(moveP * PI).toFloat()
                            TravelDir.UP -> -4.5f * cos(moveP * PI).toFloat()
                        }
                        attackerStride = 0.78f * arc * (if (ux < 0f) -1f else 1f)
                        attackerSwordRaise = -30f * arc

                        when {
                            moveP < 0.12f -> {
                                attackerScaleX = depthScale * 1.14f; attackerScaleY = depthScale * 0.86f
                            }
                            moveP > 0.88f -> {
                                val sq = sin(((moveP - 0.88f) / 0.12f) * PI).toFloat()
                                attackerScaleX = depthScale * (1f + 0.17f * sq)
                                attackerScaleY = depthScale * (1f - 0.15f * sq)
                            }
                            else -> {
                                attackerScaleX = depthScale * 0.92f; attackerScaleY = depthScale * 1.12f
                            }
                        }

                        drawJumpArcTrail(
                            fromPt = startPt,
                            toPt = endPt,
                            currentT = moveP,
                            peakElevation = peak,
                            tokenSize = tokenSize,
                            color = BrightGold
                        )
                    }

                    if (moveP > 0.84f) {
                        val landP = ((moveP - 0.84f) / 0.16f).coerceIn(0f, 1f)
                        drawCircle(
                            color = BrightGold.copy(alpha = (1f - landP) * 0.85f),
                            radius = tokenSize * (0.25f + 0.55f * landP),
                            center = Offset(endPt.x, endPt.y + tokenSize * 0.34f),
                            style = Stroke(width = 5.5f * (1f - landP * 0.6f))
                        )
                    }
                }

                MoveAnimKind.RE_ENTRY -> {
                    val targetPt = centerOf(rotatedWaypoints.last())
                    attackerPos = targetPt
                    activeDir = TravelDir.DOWN
                    activeBullPose = BullRiderPose.IDLE_FRONT
                    val dropT = moveP.coerceIn(0f, 1f)
                    attackerElev = if (dropT < 0.72f) {
                        (1f - dropT / 0.72f) * 1.15f
                    } else {
                        sin(((dropT - 0.72f) / 0.28f) * PI).toFloat() * 0.22f
                    }
                    attackerSwordRaise = -22f * (1f - dropT)
                    if (dropT > 0.62f) {
                        val ringP = ((dropT - 0.62f) / 0.38f).coerceIn(0f, 1f)
                        drawCircle(
                            color = Color(0xFF43A047).copy(alpha = (1f - ringP) * 0.82f),
                            radius = tokenSize * (0.28f + 0.45f * ringP),
                            center = Offset(targetPt.x, targetPt.y + tokenSize * 0.34f),
                            style = Stroke(width = 4.5f)
                        )
                    }
                }
            }

            // 2. Draw enemy victim pieces during approach & capture recoil
            val impactTargetPt = centerOf(rotatedWaypoints.last())
            rotatedVictims.forEachIndexed { idx, (victim, vCoord) ->
                val vPalette = paletteForPlayer(victim.owner)
                val baseVictimPos = centerOf(vCoord) + Offset(
                    x = if (isStabPhase) tokenSize * 0.22f else tokenSize * 0.04f * idx,
                    y = 0f
                )

                if (!isStabPhase) {
                    val shake = if (moveP > 0.75f) sin(moveP * 70f) * tokenSize * 0.04f else 0f
                    if (isBullRider && bullSprites != null) {
                        drawBullRiderSprite(
                            bitmap = recolorBullRiderBitmap(bullSprites.idleFront, victim.owner, BullRiderPose.IDLE_FRONT),
                            pose = BullRiderPose.IDLE_FRONT,
                            center = baseVictimPos + Offset(shake, 0f),
                            sizePx = tokenSize * 0.94f,
                            palette = vPalette
                        )
                    } else if (isCustom3DPack) {
                        drawPremiumCoinPack(
                            center = baseVictimPos + Offset(shake, 0f),
                            sizePx = tokenSize * 0.94f,
                            owner = victim.owner,
                            palette = vPalette,
                            coinStyle = coinStyle,
                            facing = PawnFacing.FRONT
                        )
                    } else {
                        drawRealisticPawn(
                            center = baseVictimPos + Offset(shake, 0f),
                            sizePx = tokenSize * 0.94f,
                            palette = vPalette,
                            coinStyle = coinStyle
                        )
                    }
                } else {
                    val hitStart = 0.38f
                    if (stabP < hitStart) {
                        val shiver = sin(stabP * 90f) * tokenSize * 0.045f
                        if (isBullRider && bullSprites != null) {
                            drawBullRiderSprite(
                                bitmap = recolorBullRiderBitmap(bullSprites.idleFront, victim.owner, BullRiderPose.IDLE_FRONT),
                                pose = BullRiderPose.IDLE_FRONT,
                                center = baseVictimPos + Offset(shiver, 0f),
                                sizePx = tokenSize * 0.94f,
                                palette = vPalette,
                                isStruck = stabP > 0.30f
                            )
                        } else if (isCustom3DPack) {
                            drawPremiumCoinPack(
                                center = baseVictimPos + Offset(shiver, 0f),
                                sizePx = tokenSize * 0.94f,
                                owner = victim.owner,
                                palette = vPalette,
                                coinStyle = coinStyle,
                                facing = PawnFacing.FRONT
                            )
                        } else {
                            drawRealisticPawn(
                                center = baseVictimPos + Offset(shiver, 0f),
                                sizePx = tokenSize * 0.94f,
                                palette = vPalette,
                                coinStyle = coinStyle,
                                isStruck = stabP > 0.30f
                            )
                        }
                    } else {
                        val recoilP = ((stabP - hitStart) / (1f - hitStart)).coerceIn(0f, 1f)
                        val knockX = tokenSize * 0.88f * recoilP * (if (idx % 2 == 0) 1f else -1f)
                        val knockY = -tokenSize * 0.65f * sin(recoilP * PI).toFloat() - tokenSize * 0.25f * recoilP
                        val fade = (1f - recoilP).coerceIn(0f, 1f)
                        val spin = recoilP * 420f * (if (idx % 2 == 0) 1f else -1f)
                        val shrink = (1f - recoilP * 0.55f).coerceIn(0.3f, 1f)

                        if (isBullRider && bullSprites != null) {
                            drawBullRiderSprite(
                                bitmap = recolorBullRiderBitmap(bullSprites.idleFront, victim.owner, BullRiderPose.IDLE_FRONT),
                                pose = BullRiderPose.IDLE_FRONT,
                                center = baseVictimPos + Offset(knockX, knockY),
                                sizePx = tokenSize * 0.92f * shrink,
                                palette = vPalette,
                                alphaMult = fade,
                                elevationFraction = sin(recoilP * PI).toFloat() * 0.8f,
                                tiltDeg = spin,
                                isStruck = recoilP < 0.45f
                            )
                        } else if (isCustom3DPack) {
                            drawPremiumCoinPack(
                                center = baseVictimPos + Offset(knockX, knockY),
                                sizePx = tokenSize * 0.92f * shrink,
                                owner = victim.owner,
                                palette = vPalette,
                                coinStyle = coinStyle,
                                alphaMult = fade,
                                elevationFraction = sin(recoilP * PI).toFloat() * 0.8f,
                                tiltDeg = spin,
                                facing = PawnFacing.FRONT
                            )
                        } else {
                            drawRealisticPawn(
                                center = baseVictimPos + Offset(knockX, knockY),
                                sizePx = tokenSize * 0.92f * shrink,
                                palette = vPalette,
                                coinStyle = coinStyle,
                                alphaMult = fade,
                                elevationFraction = sin(recoilP * PI).toFloat() * 0.8f,
                                walkTiltDeg = spin,
                                isStruck = recoilP < 0.45f
                            )
                        }
                    }
                }
            }

            // 3. Draw attacking piece (direction-aware charging bull lunge or soldier sword stab)
            var finalAttackerPos = attackerPos
            var finalAttackerTilt = attackerTilt
            var finalStride = attackerStride
            var finalBullPose = activeBullPose
            var finalFacingRight = activeDir != TravelDir.LEFT
            val (stabUx, stabUy) = unitDirOf(finalApproachDir)
            if (isStabPhase) {
                val lungeShift = when {
                    stabP < 0.25f -> -tokenSize * 0.26f * (stabP / 0.25f)
                    stabP < 0.45f -> {
                        val t = (stabP - 0.25f) / 0.20f
                        -tokenSize * 0.26f + tokenSize * 0.48f * t
                    }
                    stabP < 0.72f -> tokenSize * 0.22f * (1f - (stabP - 0.45f) / 0.27f)
                    else -> 0f
                }
                finalAttackerPos = if (isBullRider) {
                    impactTargetPt + Offset(lungeShift * stabUx, lungeShift * stabUy)
                } else {
                    impactTargetPt + Offset(lungeShift, 0f)
                }
                finalAttackerTilt = if (isBullRider) {
                    val dirTilt = when (finalApproachDir) {
                        TravelDir.LEFT -> -1f
                        TravelDir.RIGHT -> 1f
                        TravelDir.DOWN, TravelDir.UP -> 0.35f
                    }
                    when {
                        stabP < 0.25f -> -10f * dirTilt * (stabP / 0.25f)
                        stabP < 0.52f -> 13f * dirTilt
                        else -> 13f * dirTilt * (1f - (stabP - 0.52f) / 0.48f)
                    }
                } else {
                    when {
                        stabP < 0.25f -> -12f * (stabP / 0.25f)
                        stabP < 0.52f -> 15f
                        else -> 15f * (1f - (stabP - 0.52f) / 0.48f)
                    }
                }
                finalStride = if (stabP < 0.65f) 0.75f else 0f
                finalBullPose = when (finalApproachDir) {
                    TravelDir.RIGHT, TravelDir.LEFT -> BullRiderPose.SIDE_RUN
                    TravelDir.DOWN -> BullRiderPose.FRONT_RUN
                    TravelDir.UP -> BullRiderPose.BACK_JUMP
                }
                finalFacingRight = finalApproachDir != TravelDir.LEFT
            }

            if (isBullRider && bullSprites != null) {
                val isRunMotion = animation.kind == MoveAnimKind.RUN ||
                    finalBullPose == BullRiderPose.SIDE_RUN ||
                    finalBullPose == BullRiderPose.FRONT_RUN ||
                    isStabPhase
                val activePhase = if (isStabPhase) (1f + stabP * 0.8f) else moveP
                drawBullRiderSprite(
                    bitmap = recolorBullRiderBitmap(bullSprites.forPose(finalBullPose), animation.owner, finalBullPose),
                    pose = finalBullPose,
                    center = finalAttackerPos,
                    sizePx = tokenSize,
                    palette = attackerPalette,
                    elevationFraction = if (isStabPhase) 0.14f * sin(stabP * PI).toFloat() else attackerElev,
                    tiltDeg = finalAttackerTilt,
                    scaleX = if (isStabPhase) 1.06f else attackerScaleX,
                    scaleY = if (isStabPhase) 0.98f else attackerScaleY,
                    facingRight = finalFacingRight,
                    isSelected = true,
                    pulseScale = 1.05f,
                    motionPhase = activePhase,
                    isMoving = true,
                    isRunning = isRunMotion
                )
            } else if (isCustom3DPack) {
                val activeFacing = (if (isStabPhase) finalApproachDir else activeDir).toPawnFacing()
                val activePhase = if (isStabPhase) (1f + stabP * 0.8f) else moveP
                drawPremiumCoinPack(
                    center = finalAttackerPos,
                    sizePx = tokenSize,
                    owner = animation.owner,
                    palette = attackerPalette,
                    coinStyle = coinStyle,
                    elevationFraction = if (isStabPhase) 0.14f * sin(stabP * PI).toFloat() else attackerElev,
                    tiltDeg = finalAttackerTilt,
                    scaleX = if (isStabPhase) 1.06f else attackerScaleX,
                    scaleY = if (isStabPhase) 0.98f else attackerScaleY,
                    isSelected = true,
                    facing = activeFacing,
                    movePhase = activePhase,
                    isAnimatingMove = true,
                    isRunning = animation.kind == MoveAnimKind.RUN || isStabPhase,
                    isJumping = animation.kind == MoveAnimKind.JUMP
                )
            } else {
                drawRealisticPawn(
                    center = finalAttackerPos,
                    sizePx = tokenSize,
                    palette = attackerPalette,
                    coinStyle = coinStyle,
                    elevationFraction = if (isStabPhase) 0.08f * sin(stabP * PI).toFloat() else attackerElev,
                    walkTiltDeg = finalAttackerTilt,
                    scaleX = if (isStabPhase) 1f else attackerScaleX,
                    scaleY = if (isStabPhase) 1f else attackerScaleY,
                    isSelected = true,
                    pulseScale = 1.05f,
                    strideSwing = finalStride,
                    swordRaiseDeg = attackerSwordRaise,
                    hideHeldSword = isStabPhase
                )
            }

            // 4. Cinematic heroic weapon projectile / power blast + shockwave + sparks
            if (isStabPhase) {
                val slashOffset = if (isBullRider || isCustom3DPack) {
                    Offset(tokenSize * 0.22f * stabUx, tokenSize * 0.22f * stabUy)
                } else {
                    Offset(tokenSize * 0.22f, 0f)
                }
                drawCinematicWeaponStrike(
                    weapon = strikeWeapon,
                    attackerCenter = finalAttackerPos,
                    targetCenter = impactTargetPt + slashOffset,
                    stabProgress = stabP,
                    tokenSize = tokenSize
                )
            }
        }

        // Crisp floating heroic weapon callout badge during impact phase
        if (isStabPhase && stabP in 0.36f..0.95f) {
            val badgeP = ((stabP - 0.36f) / 0.59f).coerceIn(0f, 1f)
            val badgeAlpha = if (badgeP < 0.22f) (badgeP / 0.22f) else (1f - (badgeP - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val badgeScale = 0.82f + 0.30f * sin(badgeP * PI).toFloat()
            Surface(
                color = Color(0xFF140F0A).copy(alpha = 0.92f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(2.dp, strikeWeapon.accent),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .offset(y = (-12f * badgeP).dp)
                    .scale(badgeScale)
                    .alpha(badgeAlpha)
            ) {
                Text(
                    text = "${strikeWeapon.emoji} ${strikeWeapon.callout}",
                    color = strikeWeapon.secondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawJumpArcTrail(
    fromPt: Offset,
    toPt: Offset,
    currentT: Float,
    peakElevation: Float,
    tokenSize: Float,
    color: Color
) {
    val trailDots = 6
    for (i in 1..trailDots) {
        val sampleT = (currentT - i * 0.055f).coerceIn(0f, 1f)
        if (sampleT <= 0.01f) continue
        val eased = smoothStep(sampleT)
        val pt = lerpOffset(fromPt, toPt, eased)
        val elev = peakElevation * sin(sampleT * PI).toFloat()
        val lift = elev * tokenSize * 0.66f
        val alpha = (1f - i.toFloat() / (trailDots + 1)) * 0.72f
        val r = tokenSize * (0.095f - i * 0.011f).coerceAtLeast(0.025f)
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = r,
            center = Offset(pt.x, pt.y - lift)
        )
    }
}

private fun DrawScope.drawSoldierSwordStabAndSlash(
    attackerCenter: Offset,
    targetCenter: Offset,
    attackerPalette: PlayerPalette,
    stabProgress: Float,
    tokenSize: Float,
    drawSwordArm: Boolean = true
) {
    if (drawSwordArm) {
        // Extended sword arm + gleaming Army Sword thrusting straight into the opponent!
        val thrustExt = when {
            stabProgress < 0.25f -> -0.14f * (stabProgress / 0.25f)
            stabProgress < 0.44f -> -0.14f + 0.56f * ((stabProgress - 0.25f) / 0.19f)
            stabProgress < 0.78f -> 0.42f * (1f - (stabProgress - 0.44f) / 0.34f).coerceAtLeast(0f)
            else -> 0f
        }
        val shoulder = Offset(
            x = attackerCenter.x + tokenSize * 0.14f,
            y = attackerCenter.y - tokenSize * 0.12f
        )
        val handPos = Offset(
            x = attackerCenter.x + tokenSize * (0.24f + thrustExt),
            y = attackerCenter.y - tokenSize * 0.10f
        )
        val swordAngle = when {
            stabProgress < 0.25f -> -22f
            stabProgress < 0.55f -> -6f // Horizontal straight stab thrust!
            else -> -6f - 64f * ((stabProgress - 0.55f) / 0.45f)
        }

        // Soldier's uniformed sword arm lunging forward
        drawLine(
            color = attackerPalette.dark,
            start = shoulder,
            end = handPos,
            strokeWidth = tokenSize * 0.082f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = attackerPalette.main,
            start = shoulder,
            end = handPos,
            strokeWidth = tokenSize * 0.058f,
            cap = StrokeCap.Round
        )
        drawArmySword(
            gripCenter = handPos,
            swordLength = tokenSize * 0.68f,
            angleDeg = swordAngle
        )
        drawCircle(
            color = Color(0xFFDA9E6F),
            radius = tokenSize * 0.044f,
            center = handPos
        )
    }

    // Impact Crimson-Gold X-Slash, Shockwave Ring & Radial Sparks on stab contact!
    if (stabProgress >= 0.34f) {
        val imp = ((stabProgress - 0.34f) / 0.66f).coerceIn(0f, 1f)
        val slashAlpha = (1f - imp).coerceIn(0f, 1f)
        val impactPt = Offset(targetCenter.x, targetCenter.y - tokenSize * 0.14f)
        val slashLen = tokenSize * (0.44f + 0.42f * imp)

        drawCircle(
            color = Color(0xFFFF1744).copy(alpha = slashAlpha * 0.85f),
            radius = tokenSize * (0.20f + 0.66f * imp),
            center = impactPt,
            style = Stroke(width = tokenSize * 0.075f * slashAlpha)
        )
        drawCircle(
            color = BrightGold.copy(alpha = slashAlpha * 0.74f),
            radius = tokenSize * (0.14f + 0.48f * imp),
            center = impactPt,
            style = Stroke(width = tokenSize * 0.042f * slashAlpha)
        )

        drawLine(
            color = Color(0xFFFF1744).copy(alpha = slashAlpha),
            start = Offset(impactPt.x - slashLen * 0.7f, impactPt.y - slashLen * 0.7f),
            end = Offset(impactPt.x + slashLen * 0.7f, impactPt.y + slashLen * 0.7f),
            strokeWidth = tokenSize * 0.10f * slashAlpha,
            cap = StrokeCap.Round
        )
        drawLine(
            color = BrightGold.copy(alpha = slashAlpha),
            start = Offset(impactPt.x + slashLen * 0.62f, impactPt.y - slashLen * 0.62f),
            end = Offset(impactPt.x - slashLen * 0.62f, impactPt.y + slashLen * 0.62f),
            strokeWidth = tokenSize * 0.08f * slashAlpha,
            cap = StrokeCap.Round
        )

        for (i in 0 until 10) {
            val angle = (i * 36.0) * PI / 180.0
            val dist = tokenSize * (0.18f + 0.72f * imp)
            val sparkPos = Offset(
                x = impactPt.x + cos(angle).toFloat() * dist,
                y = impactPt.y + sin(angle).toFloat() * dist
            )
            drawCircle(
                color = (if (i % 2 == 0) BrightGold else Color(0xFFFF5252)).copy(alpha = slashAlpha),
                radius = tokenSize * 0.055f * slashAlpha,
                center = sparkPos
            )
        }
    }
}

/**
 * Pushpa movie / Nitish Kumar Reddy style "THAGGEDE LE" Goal Celebration:
 * - Fiery sandalwood-orange & gold swirling aura + rising embers around Center Goal
 * - Heroic Army Soldier Pawn in signature Pushpa tilted-shoulder swagger pose with gold-rimmed shades
 * - Iconic Nitish-Reddy-style SWORD SWIPING UNDER THE CHIN (soldier's right arm grips the gleaming
 *   sword and briskly swipes the blade right across under the chin twice with a blazing fire arc!)
 * - Bold celebratory "🔥⚔️ THAGGEDE LE! ⚔️🔥" banner
 */
@Composable
fun PushpaGoalCelebrationOverlay(
    celebration: PushpaGoalCelebration,
    coinStyle: CoinStyle,
    modifier: Modifier = Modifier
) {
    val progress = remember(celebration.id) { Animatable(0f) }
    val isBullRider = coinStyle == CoinStyle.BULL_RIDER
    val isCustom3DPack = coinStyle.isCustom3DPack()
    val bullSprites = if (isBullRider) rememberBullRiderSprites() else null

    LaunchedEffect(celebration.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = PUSHPA_GOAL_CELEBRATION_MS.toInt(),
                easing = LinearEasing
            )
        )
    }

    val p = progress.value
    val fadeEnvelope = when {
        p < 0.10f -> p / 0.10f
        p > 0.86f -> (1f - p) / 0.14f
        else -> 1f
    }.coerceIn(0f, 1f)

    val popScale = when {
        p < 0.16f -> 0.55f + 0.55f * smoothStep(p / 0.16f)
        p < 0.25f -> 1.10f - 0.10f * ((p - 0.16f) / 0.09f)
        else -> 1.0f
    }

    val palette = remember(celebration.owner) { paletteForPlayer(celebration.owner) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("pushpa_goal_celebration"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val heroSize = size.minDimension * 0.42f * popScale
            val heroCenter = Offset(center.x, center.y - heroSize * 0.02f)

            // 1. Fiery sandalwood-orange & gold aura burst around Center Goal
            val auraR = size.minDimension * (0.30f + 0.12f * sin(p * 3f * PI).toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFD54F).copy(alpha = 0.68f * fadeEnvelope),
                        Color(0xFFFF6D00).copy(alpha = 0.46f * fadeEnvelope),
                        Color(0xFFD50000).copy(alpha = 0.22f * fadeEnvelope),
                        Color.Transparent
                    ),
                    center = center,
                    radius = auraR
                ),
                radius = auraR,
                center = center
            )

            // Expanding fiery gold shock rings
            for (ringIdx in 0..1) {
                val rp = ((p * 1.4f - ringIdx * 0.25f) % 1f).coerceIn(0f, 1f)
                drawCircle(
                    color = BrightGold.copy(alpha = (1f - rp) * 0.72f * fadeEnvelope),
                    radius = size.minDimension * (0.12f + 0.35f * rp),
                    center = center,
                    style = Stroke(width = 4.5f * (1f - rp))
                )
            }

            // 2. Rising fiery embers & sparks
            for (i in 0 until 20) {
                val seedAngle = (i * 137.5) * PI / 180.0
                val spread = size.minDimension * (0.10f + (i % 5) * 0.065f)
                val rise = size.minDimension * 0.30f * p * (0.65f + (i % 3) * 0.25f)
                val ex = center.x + cos(seedAngle).toFloat() * spread + sin(p * 8f + i).toFloat() * 10f
                val ey = center.y + sin(seedAngle).toFloat() * spread * 0.55f - rise + size.minDimension * 0.08f
                val sparkColor = when (i % 3) {
                    0 -> Color(0xFFFFEA00)
                    1 -> Color(0xFFFF6D00)
                    else -> Color(0xFFFF3D00)
                }
                drawCircle(
                    color = sparkColor.copy(alpha = fadeEnvelope * (0.95f - p * 0.35f).coerceIn(0f, 1f)),
                    radius = (4.5f + (i % 3) * 2.5f) * fadeEnvelope,
                    center = Offset(ex, ey)
                )
            }

            // 3. Hero Piece Celebration (front-facing Bull Rider sprite OR Pushpa Army Soldier)
            if (isBullRider && bullSprites != null) {
                val heroBounce = 0.08f * sin(p * 3f * PI).toFloat().coerceAtLeast(0f)
                val heroTilt = sin(p * 4f * PI).toFloat() * 4.5f
                drawBullRiderSprite(
                    bitmap = recolorBullRiderBitmap(bullSprites.idleFront, celebration.owner, BullRiderPose.IDLE_FRONT),
                    pose = BullRiderPose.IDLE_FRONT,
                    center = heroCenter,
                    sizePx = heroSize,
                    palette = palette,
                    alphaMult = fadeEnvelope,
                    elevationFraction = heroBounce,
                    tiltDeg = heroTilt,
                    isSelected = true,
                    pulseScale = 1.08f,
                    motionPhase = p,
                    isMoving = true,
                    isRunning = false
                )
            } else if (isCustom3DPack) {
                val heroBounce = 0.09f * sin(p * 3f * PI).toFloat().coerceAtLeast(0f)
                val heroTilt = sin(p * 4f * PI).toFloat() * 5f
                drawPremiumCoinPack(
                    center = heroCenter,
                    sizePx = heroSize,
                    owner = celebration.owner,
                    palette = palette,
                    coinStyle = coinStyle,
                    alphaMult = fadeEnvelope,
                    elevationFraction = heroBounce,
                    tiltDeg = heroTilt,
                    isSelected = true,
                    facing = PawnFacing.FRONT,
                    movePhase = p,
                    isAnimatingMove = true,
                    isJumping = true
                )
            } else {
                val swaggerTilt = -9f + sin(p * 4f * PI).toFloat() * 3.0f
                drawRealisticPawn(
                    center = heroCenter,
                    sizePx = heroSize,
                    palette = palette,
                    coinStyle = coinStyle,
                    alphaMult = fadeEnvelope,
                    elevationFraction = 0.06f * sin(p * 2f * PI).toFloat().coerceAtLeast(0f),
                    walkTiltDeg = swaggerTilt,
                    isSelected = true,
                    pulseScale = 1.06f,
                    isSwaggerPose = true,
                    hideHeldSword = true
                )

                // 4. Nitish Reddy / Pushpa "THAGGEDE LE" SWORD SWIPING UNDER THE CHIN!
                val groundY = heroCenter.y + heroSize * 0.40f
                val shoulderPt = Offset(heroCenter.x + heroSize * 0.14f, groundY - heroSize * 0.52f)
                val chinY = groundY - heroSize * 0.585f

                val swipeT = when {
                    p < 0.14f -> 0f
                    p < 0.46f -> smoothStep((p - 0.14f) / 0.32f)
                    p < 0.54f -> 1f - smoothStep((p - 0.46f) / 0.08f)
                    p < 0.86f -> smoothStep((p - 0.54f) / 0.32f)
                    else -> 1f
                }

                val isActiveSwipe = (p in 0.14f..0.46f) || (p in 0.54f..0.86f)
                val startHandX = heroCenter.x - heroSize * 0.22f
                val endHandX = heroCenter.x + heroSize * 0.30f
                val handX = startHandX + (endHandX - startHandX) * swipeT
                val handY = chinY + heroSize * 0.06f + sin(swipeT * PI).toFloat() * heroSize * 0.03f
                val handPt = Offset(handX, handY)

                if (isActiveSwipe && swipeT > 0.05f) {
                    val trailStartX = heroCenter.x - heroSize * 0.32f
                    val trailEndX = handX + heroSize * 0.26f
                    val fireTrail = Path().apply {
                        moveTo(trailStartX, chinY + heroSize * 0.02f)
                        quadraticTo(
                            heroCenter.x, chinY + heroSize * 0.10f,
                            trailEndX, chinY - heroSize * 0.03f
                        )
                    }
                    drawPath(
                        path = fireTrail,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFF3D00).copy(alpha = 0.80f * fadeEnvelope),
                                Color(0xFFFF9100).copy(alpha = 0.92f * fadeEnvelope),
                                Color(0xFFFFEA00).copy(alpha = 0.98f * fadeEnvelope)
                            ),
                            startX = trailStartX,
                            endX = trailEndX.coerceAtLeast(trailStartX + 1f)
                        ),
                        style = Stroke(width = heroSize * 0.070f, cap = StrokeCap.Round)
                    )
                }

                val elbowPt = Offset(
                    x = shoulderPt.x + heroSize * 0.12f,
                    y = shoulderPt.y + heroSize * 0.12f
                )
                drawLine(
                    color = palette.dark.copy(alpha = fadeEnvelope),
                    start = shoulderPt,
                    end = elbowPt,
                    strokeWidth = heroSize * 0.084f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.main.copy(alpha = fadeEnvelope),
                    start = shoulderPt,
                    end = elbowPt,
                    strokeWidth = heroSize * 0.060f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.dark.copy(alpha = fadeEnvelope),
                    start = elbowPt,
                    end = handPt,
                    strokeWidth = heroSize * 0.078f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = palette.main.copy(alpha = fadeEnvelope),
                    start = elbowPt,
                    end = handPt,
                    strokeWidth = heroSize * 0.056f,
                    cap = StrokeCap.Round
                )

                val swordAngle = -26f + swipeT * 28f
                drawArmySword(
                    gripCenter = handPt,
                    swordLength = heroSize * 0.64f,
                    angleDeg = swordAngle,
                    alphaMult = fadeEnvelope
                )

                drawCircle(
                    color = Color(0xFFDA9E6F).copy(alpha = fadeEnvelope),
                    radius = heroSize * 0.046f,
                    center = handPt
                )

                if (isActiveSwipe) {
                    val bladeSparkRad = swordAngle * PI / 180.0
                    val sparkPt = Offset(
                        x = handPt.x + cos(bladeSparkRad).toFloat() * heroSize * 0.44f,
                        y = handPt.y + sin(bladeSparkRad).toFloat() * heroSize * 0.44f
                    )
                    drawCircle(
                        color = Color(0xFFFFF59D).copy(alpha = fadeEnvelope),
                        radius = heroSize * 0.058f,
                        center = sparkPt
                    )
                    drawCircle(
                        color = Color(0xFFFF6D00).copy(alpha = 0.78f * fadeEnvelope),
                        radius = heroSize * 0.095f,
                        center = sparkPt,
                        style = Stroke(width = heroSize * 0.022f)
                    )
                }
            }
        }

        // 5. Bold Cinematic Pushpa "THAGGEDE LE" Ribbon Banner
        Surface(
            color = Color(0xFF1A0D06).copy(alpha = 0.94f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 2.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFFF6D00), BrightGold, Color(0xFFFF3D00))
                )
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .scale(popScale)
                .alpha(fadeEnvelope)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "🔥⚔️ THAGGEDE LE! ⚔️🔥",
                    color = BrightGold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "${celebration.playerName} reached GOAL! • Never Back Down",
                    color = Color(0xFFFFE0B2),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private enum class TravelDir {
    RIGHT,
    LEFT,
    DOWN,
    UP
}

private fun TravelDir.toPawnFacing(): PawnFacing = when (this) {
    TravelDir.RIGHT -> PawnFacing.SIDE_RIGHT
    TravelDir.LEFT -> PawnFacing.SIDE_LEFT
    TravelDir.DOWN -> PawnFacing.FRONT
    TravelDir.UP -> PawnFacing.BACK
}

private fun travelDirBetween(from: Offset, to: Offset, fallback: TravelDir): TravelDir {
    val dx = to.x - from.x
    val dy = to.y - from.y
    if (abs(dx) < 2f && abs(dy) < 2f) return fallback
    return if (abs(dx) >= abs(dy)) {
        if (dx >= 0f) TravelDir.RIGHT else TravelDir.LEFT
    } else {
        if (dy > 0f) TravelDir.DOWN else TravelDir.UP
    }
}

private fun unitDirOf(dir: TravelDir): Pair<Float, Float> = when (dir) {
    TravelDir.RIGHT -> 1f to 0f
    TravelDir.LEFT -> -1f to 0f
    TravelDir.DOWN -> 0f to 1f
    TravelDir.UP -> 0f to -1f
}

private fun bullPoseFor(kind: MoveAnimKind, dir: TravelDir): BullRiderPose = when (dir) {
    TravelDir.RIGHT, TravelDir.LEFT -> when (kind) {
        MoveAnimKind.WALK -> BullRiderPose.SIDE_WALK
        MoveAnimKind.RUN -> BullRiderPose.SIDE_RUN
        MoveAnimKind.JUMP -> BullRiderPose.SIDE_JUMP
        MoveAnimKind.RE_ENTRY -> BullRiderPose.IDLE_FRONT
    }
    TravelDir.DOWN -> when (kind) {
        MoveAnimKind.WALK -> BullRiderPose.IDLE_FRONT
        MoveAnimKind.RUN, MoveAnimKind.JUMP -> BullRiderPose.FRONT_RUN
        MoveAnimKind.RE_ENTRY -> BullRiderPose.IDLE_FRONT
    }
    TravelDir.UP -> when (kind) {
        MoveAnimKind.WALK, MoveAnimKind.RUN -> BullRiderPose.BACK_WALK
        MoveAnimKind.JUMP -> BullRiderPose.BACK_JUMP
        MoveAnimKind.RE_ENTRY -> BullRiderPose.IDLE_FRONT
    }
}

private fun findCornerWaypointIndex(waypoints: List<BoardCoord>): Int? {
    if (waypoints.size < 3) return null
    val firstDr = waypoints[1].row - waypoints[0].row
    val firstDc = waypoints[1].col - waypoints[0].col
    for (i in 1 until waypoints.lastIndex) {
        val dr = waypoints[i + 1].row - waypoints[i].row
        val dc = waypoints[i + 1].col - waypoints[i].col
        if ((dr != 0) != (firstDr != 0) || (dc != 0) != (firstDc != 0)) {
            return i
        }
    }
    return null
}

private fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset = Offset(
    x = a.x + (b.x - a.x) * t,
    y = a.y + (b.y - a.y) * t
)

