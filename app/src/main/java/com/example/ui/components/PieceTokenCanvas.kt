package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.model.CoinStyle
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.PlayerPalette
import com.example.model.paletteForPlayer
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BullRiderPose {
    IDLE_FRONT,
    FRONT_RUN,
    BACK_WALK,
    BACK_JUMP,
    SIDE_WALK,
    SIDE_RUN,
    SIDE_JUMP
}

data class BullRiderSprites(
    val idleFront: ImageBitmap,
    val frontRun: ImageBitmap,
    val backWalk: ImageBitmap,
    val backJump: ImageBitmap,
    val sideWalk: ImageBitmap,
    val sideRun: ImageBitmap,
    val sideJump: ImageBitmap
) {
    fun forPose(pose: BullRiderPose): ImageBitmap = when (pose) {
        BullRiderPose.IDLE_FRONT -> idleFront
        BullRiderPose.FRONT_RUN -> frontRun
        BullRiderPose.BACK_WALK -> backWalk
        BullRiderPose.BACK_JUMP -> backJump
        BullRiderPose.SIDE_WALK -> sideWalk
        BullRiderPose.SIDE_RUN -> sideRun
        BullRiderPose.SIDE_JUMP -> sideJump
    }
}

@Composable
fun rememberBullRiderSprites(): BullRiderSprites {
    val idle = ImageBitmap.imageResource(R.drawable.coin_bull_idle_front)
    val frontRun = ImageBitmap.imageResource(R.drawable.coin_bull_front_run)
    val backWalk = ImageBitmap.imageResource(R.drawable.coin_bull_back_walk)
    val backJump = ImageBitmap.imageResource(R.drawable.coin_bull_back_jump)
    val walk = ImageBitmap.imageResource(R.drawable.coin_bull_side_walk)
    val run = ImageBitmap.imageResource(R.drawable.coin_bull_side_run)
    val jump = ImageBitmap.imageResource(R.drawable.coin_bull_side_jump)
    return remember(idle, frontRun, backWalk, backJump, walk, run, jump) {
        BullRiderSprites(
            idleFront = idle,
            frontRun = frontRun,
            backWalk = backWalk,
            backJump = backJump,
            sideWalk = walk,
            sideRun = run,
            sideJump = jump
        )
    }
}

@Composable
fun PieceTokenCanvas(
    owner: PlayerId,
    type: PieceType,
    modifier: Modifier = Modifier,
    coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    isMovable: Boolean = false,
    isSelected: Boolean = false,
    dimmed: Boolean = false
) {
    val pulseTransition = rememberInfiniteTransition(label = "piece_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val palette = paletteForPlayer(owner)
    val rawBullIdle = if (coinStyle == CoinStyle.BULL_RIDER) {
        ImageBitmap.imageResource(R.drawable.coin_bull_idle_front)
    } else {
        null
    }
    val bullIdleBitmap = remember(rawBullIdle, owner) {
        rawBullIdle?.let { recolorBullRiderBitmap(it, owner, BullRiderPose.IDLE_FRONT) }
    }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        val alphaMult = if (dimmed) 0.38f else 1f
        if (coinStyle == CoinStyle.BULL_RIDER && bullIdleBitmap != null) {
            drawBullRiderSprite(
                bitmap = bullIdleBitmap,
                pose = BullRiderPose.IDLE_FRONT,
                center = center,
                sizePx = minDim,
                palette = palette,
                alphaMult = alphaMult,
                isMovable = isMovable,
                isSelected = isSelected,
                pulseScale = pulseScale,
                motionPhase = (pulseScale - 0.92f) / 0.16f,
                isMoving = isMovable || isSelected,
                isRunning = false
            )
        } else if (coinStyle.isCustom3DPack()) {
            drawPremiumCoinPack(
                center = center,
                sizePx = minDim * 0.96f,
                owner = owner,
                palette = palette,
                coinStyle = coinStyle,
                alphaMult = alphaMult,
                isMovable = isMovable,
                isSelected = isSelected,
                facing = PawnFacing.FRONT,
                movePhase = (pulseScale - 0.92f) / 0.16f,
                isAnimatingMove = isMovable || isSelected
            )
        } else {
            drawRealisticPawn(
                center = center,
                sizePx = minDim,
                palette = palette,
                coinStyle = coinStyle,
                alphaMult = alphaMult,
                isMovable = isMovable,
                isSelected = isSelected,
                pulseScale = pulseScale
            )
        }
    }
}

/**
 * Renders the Trident Rider on a Charging Bull figurine coin.
 * - IDLE_FRONT uses the front-facing uploaded artwork resting on a team-colored pedestal disc.
 * - SIDE_WALK / SIDE_RUN / SIDE_JUMP use matching right-facing side profiles, horizontally
 *   flipped when moving left.
 */
fun DrawScope.drawBullRiderSprite(
    bitmap: ImageBitmap,
    pose: BullRiderPose,
    center: Offset,
    sizePx: Float,
    palette: PlayerPalette,
    alphaMult: Float = 1f,
    elevationFraction: Float = 0f,
    tiltDeg: Float = 0f,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    facingRight: Boolean = true,
    isMovable: Boolean = false,
    isSelected: Boolean = false,
    pulseScale: Float = 1f,
    isStruck: Boolean = false,
    motionPhase: Float = 0f,
    isMoving: Boolean = false,
    isRunning: Boolean = false
) {
    val s = sizePx
    val groundY = center.y + s * 0.40f
    val elev = elevationFraction.coerceAtLeast(0f)

    // 1. Grounded cast shadow (shrinks and softens while jumping)
    val shadowScale = (1f - elev * 0.32f).coerceIn(0.45f, 1.05f)
    val shadowAlpha = (0.36f * (1f - elev * 0.38f)).coerceIn(0.10f, 0.38f) * alphaMult
    val isSide = pose == BullRiderPose.SIDE_WALK ||
        pose == BullRiderPose.SIDE_RUN ||
        pose == BullRiderPose.SIDE_JUMP
    val shadowRx = s * (if (isSide) 0.42f else 0.36f) * shadowScale
    val shadowRy = s * 0.12f * shadowScale
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha * 0.55f),
        topLeft = Offset(center.x - shadowRx * 1.12f + s * 0.02f, groundY - shadowRy * 0.72f + s * 0.03f),
        size = Size(shadowRx * 2.24f, shadowRy * 1.72f)
    )
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha),
        topLeft = Offset(center.x - shadowRx + s * 0.01f, groundY - shadowRy * 0.62f + s * 0.015f),
        size = Size(shadowRx * 2f, shadowRy * 1.38f)
    )

    // 2. Pulsing movable / selected ground ring
    if (isSelected || isMovable) {
        val ringRx = s * (if (isSelected) 0.47f else 0.43f) * pulseScale
        val ringRy = s * (if (isSelected) 0.17f else 0.155f) * pulseScale
        val ringColor = if (isSelected) BrightGold else Color(0xFFFFCA28)
        drawOval(
            color = ringColor.copy(alpha = if (isSelected) 0.36f else 0.24f),
            topLeft = Offset(center.x - ringRx, groundY - ringRy * 0.78f),
            size = Size(ringRx * 2f, ringRy * 1.6f)
        )
        drawOval(
            color = ringColor.copy(alpha = if (isSelected) 0.96f else 0.84f),
            topLeft = Offset(center.x - ringRx, groundY - ringRy * 0.78f),
            size = Size(ringRx * 2f, ringRy * 1.6f),
            style = Stroke(width = s * 0.044f)
        )
    }

    val liftPx = elev * s * 0.66f
    val flipX = if (isSide && !facingRight) -1f else 1f

    withTransform({
        translate(left = 0f, top = -liftPx)
        rotate(degrees = tiltDeg, pivot = Offset(center.x, groundY))
        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(center.x, groundY))
    }) {
        // 3. Sculpted team-colored pedestal base disc (clearly identifies P1/P2/P3/P4!)
        val baseRx = s * (if (isSide) 0.39f else 0.33f)
        val baseRy = s * 0.105f
        val baseY = groundY - s * 0.025f
        drawOval(
            color = palette.dark.copy(alpha = alphaMult),
            topLeft = Offset(center.x - baseRx, baseY - baseRy + s * 0.032f),
            size = Size(baseRx * 2f, baseRy * 2f)
        )
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(palette.dark, palette.light, palette.main, palette.dark),
                startX = center.x - baseRx,
                endX = center.x + baseRx
            ),
            topLeft = Offset(center.x - baseRx, baseY - baseRy),
            size = Size(baseRx * 2f, baseRy * 2f),
            alpha = alphaMult
        )
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(BurnishedGold, Color(0xFFFFF6C2), BrightGold, BurnishedGold),
                startX = center.x - baseRx,
                endX = center.x + baseRx
            ),
            topLeft = Offset(center.x - baseRx, baseY - baseRy),
            size = Size(baseRx * 2f, baseRy * 2f),
            alpha = alphaMult,
            style = Stroke(width = s * 0.026f)
        )

        // Subtle team aura halo behind the figurine for instant player recognition
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.main.copy(alpha = 0.28f * alphaMult),
                    palette.light.copy(alpha = 0.12f * alphaMult),
                    Color.Transparent
                ),
                center = Offset(center.x, center.y - s * 0.04f),
                radius = s * 0.46f
            ),
            radius = s * 0.46f,
            center = Offset(center.x, center.y - s * 0.04f)
        )

        // 4. Figurine sprite (front idle/charge, rear walk/jump, or side walk/run/jump)
        val spriteSize = s * when (pose) {
            BullRiderPose.SIDE_WALK, BullRiderPose.SIDE_RUN, BullRiderPose.SIDE_JUMP -> 1.06f
            BullRiderPose.FRONT_RUN -> 1.05f
            BullRiderPose.BACK_JUMP -> 1.04f
            BullRiderPose.IDLE_FRONT, BullRiderPose.BACK_WALK -> 1.02f
        }
        val spriteTop = groundY - spriteSize * 0.94f
        val spriteLeft = center.x - spriteSize / 2f
        val colorFilter = if (isStruck) ColorFilter.tint(Color(0x99FF1744)) else null

        withTransform({
            scale(scaleX = flipX, scaleY = 1f, pivot = Offset(center.x, center.y))
        }) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset(spriteLeft.roundToInt(), spriteTop.roundToInt()),
                dstSize = IntSize(spriteSize.roundToInt(), spriteSize.roundToInt()),
                alpha = alphaMult,
                colorFilter = colorFilter
            )

            // 5. Swinging Rudraksha mala & black Shivlinga pendant clearly visible on front/side poses
            drawSwingingRudrakshaShivlinga(
                pose = pose,
                spriteLeft = spriteLeft,
                spriteTop = spriteTop,
                spriteSize = spriteSize,
                motionPhase = motionPhase,
                isMoving = isMoving,
                isRunning = isRunning || pose == BullRiderPose.FRONT_RUN || pose == BullRiderPose.SIDE_RUN,
                alphaMult = alphaMult
            )

            // 6. Glistening saliva spray streaming from the bull's mouth while running
            if (isRunning || pose == BullRiderPose.FRONT_RUN || pose == BullRiderPose.SIDE_RUN) {
                drawBullRunningSaliva(
                    pose = pose,
                    spriteLeft = spriteLeft,
                    spriteTop = spriteTop,
                    spriteSize = spriteSize,
                    motionPhase = motionPhase,
                    alphaMult = alphaMult
                )
            }
        }
    }
}

/**
 * Renders a detailed 3D Army Human Soldier Pawn wielding a gleaming battle sword,
 * standing on a tactical team-colored pedestal base.
 * Supports animated walking leg/arm stride, jump elevation, stabbing sword pose, and
 * Pushpa-style swagger pose with gold-rimmed shades.
 */
fun DrawScope.drawRealisticPawn(
    center: Offset,
    sizePx: Float,
    palette: PlayerPalette,
    coinStyle: CoinStyle,
    alphaMult: Float = 1f,
    elevationFraction: Float = 0f,
    walkTiltDeg: Float = 0f,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    isMovable: Boolean = false,
    isSelected: Boolean = false,
    pulseScale: Float = 1f,
    isSwaggerPose: Boolean = false,
    isStruck: Boolean = false,
    strideSwing: Float = 0f,
    swordRaiseDeg: Float = 0f,
    hideHeldSword: Boolean = false
) {
    val s = sizePx
    val groundY = center.y + s * 0.40f
    val elev = elevationFraction.coerceAtLeast(0f)

    // 1. Grounded cast shadow (shrinks and softens realistically during jumps)
    val shadowScale = (1f - elev * 0.32f).coerceIn(0.45f, 1.05f)
    val shadowAlpha = (0.34f * (1f - elev * 0.38f)).coerceIn(0.10f, 0.36f) * alphaMult
    val shadowRx = s * 0.35f * shadowScale
    val shadowRy = s * 0.115f * shadowScale
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha * 0.55f),
        topLeft = Offset(center.x - shadowRx * 1.15f + s * 0.03f, groundY - shadowRy * 0.72f + s * 0.035f),
        size = Size(shadowRx * 2.30f, shadowRy * 1.75f)
    )
    drawOval(
        color = Color.Black.copy(alpha = shadowAlpha),
        topLeft = Offset(center.x - shadowRx + s * 0.02f, groundY - shadowRy * 0.62f + s * 0.02f),
        size = Size(shadowRx * 2f, shadowRy * 1.40f)
    )

    // 2. Pulsing movable / selected ground ring beneath the soldier's base
    if (isSelected || isMovable) {
        val ringRx = s * (if (isSelected) 0.44f else 0.40f) * pulseScale
        val ringRy = s * (if (isSelected) 0.16f else 0.145f) * pulseScale
        val ringColor = if (isSelected) BrightGold else Color(0xFFFFCA28)
        drawOval(
            color = ringColor.copy(alpha = if (isSelected) 0.34f else 0.22f),
            topLeft = Offset(center.x - ringRx, groundY - ringRy * 0.78f),
            size = Size(ringRx * 2f, ringRy * 1.6f)
        )
        drawOval(
            color = ringColor.copy(alpha = if (isSelected) 0.96f else 0.82f),
            topLeft = Offset(center.x - ringRx, groundY - ringRy * 0.78f),
            size = Size(ringRx * 2f, ringRy * 1.6f),
            style = Stroke(width = s * 0.044f)
        )
    }

    val liftPx = elev * s * 0.66f

    // Style-specific military armor metallic trim
    val trimHighlight: Color
    val trimMid: Color
    val trimShadow: Color
    when (coinStyle) {
        CoinStyle.LACQUERED_CROWN -> {
            trimHighlight = Color(0xFFFFF6C2)
            trimMid = BrightGold
            trimShadow = BurnishedGold
        }
        CoinStyle.FACETED_GEM -> {
            trimHighlight = Color(0xFFF6FAFF)
            trimMid = Color(0xFFC2D0E2)
            trimShadow = Color(0xFF687A96)
        }
        CoinStyle.CARVED_WOOD_SHIELD,
        CoinStyle.BULL_RIDER,
        CoinStyle.SHIVA_WARRIOR,
        CoinStyle.COSMIC_HEROES,
        CoinStyle.MECHA_RACERS -> {
            trimHighlight = Color(0xFFFFEBC8)
            trimMid = Color(0xFFD6A463)
            trimShadow = Color(0xFF7D5224)
        }
    }

    val uniformLight = if (isStruck) Color(0xFFFFCDD2) else palette.light
    val uniformMain = if (isStruck) Color(0xFFFF1744) else palette.main
    val uniformDark = if (isStruck) Color(0xFF8E0000) else palette.dark
    val skinLight = if (isStruck) Color(0xFFFFAB91) else Color(0xFFF4C59B)
    val skinMain = if (isStruck) Color(0xFFE57373) else Color(0xFFDA9E6F)
    val skinShadow = if (isStruck) Color(0xFFB71C1C) else Color(0xFFA86F47)
    val bootColor = Color(0xFF231915)
    val strapColor = Color(0xFF3E2723)

    withTransform({
        translate(left = 0f, top = -liftPx)
        rotate(degrees = walkTiltDeg, pivot = Offset(center.x, groundY))
        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset(center.x, groundY))
    }) {
        // 3. Compact Tactical Army Base Disc (anchors the miniature soldier cleanly on the 5x5 cell)
        val baseRx = s * 0.295f
        val baseRy = s * 0.088f
        val baseY = groundY - s * 0.025f
        drawOval(
            color = uniformDark.copy(alpha = alphaMult),
            topLeft = Offset(center.x - baseRx, baseY - baseRy + s * 0.028f),
            size = Size(baseRx * 2f, baseRy * 2f)
        )
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(uniformDark, uniformLight, uniformMain, uniformDark),
                startX = center.x - baseRx,
                endX = center.x + baseRx
            ),
            topLeft = Offset(center.x - baseRx, baseY - baseRy),
            size = Size(baseRx * 2f, baseRy * 2f),
            alpha = alphaMult
        )
        drawOval(
            brush = Brush.horizontalGradient(
                colors = listOf(trimShadow, trimHighlight, trimMid, trimShadow),
                startX = center.x - baseRx,
                endX = center.x + baseRx
            ),
            topLeft = Offset(center.x - baseRx, baseY - baseRy),
            size = Size(baseRx * 2f, baseRy * 2f),
            alpha = alphaMult,
            style = Stroke(width = s * 0.024f)
        )

        // Key vertical body landmarks
        val hipY = groundY - s * 0.285f
        val waistY = groundY - s * 0.34f
        val shoulderY = groundY - s * 0.57f
        val headCenterY = groundY - s * 0.725f
        val headR = s * 0.132f

        // 4. Army Combat Legs & Boots (animated stride during walking / jumping)
        val clampedSwing = strideSwing.coerceIn(-1f, 1f)
        val leftFootShiftX = -clampedSwing * s * 0.085f
        val rightFootShiftX = clampedSwing * s * 0.085f
        val leftFootLift = (clampedSwing.coerceAtLeast(0f)) * s * 0.05f
        val rightFootLift = ((-clampedSwing).coerceAtLeast(0f)) * s * 0.05f

        val leftHip = Offset(center.x - s * 0.082f, hipY)
        val rightHip = Offset(center.x + s * 0.082f, hipY)
        val leftAnkle = Offset(center.x - s * 0.095f + leftFootShiftX, baseY - s * 0.03f - leftFootLift)
        val rightAnkle = Offset(center.x + s * 0.095f + rightFootShiftX, baseY - s * 0.03f - rightFootLift)

        // Trousers / legs
        drawLine(
            color = uniformDark.copy(alpha = alphaMult),
            start = leftHip,
            end = leftAnkle,
            strokeWidth = s * 0.095f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uniformMain.copy(alpha = alphaMult),
            start = leftHip,
            end = leftAnkle,
            strokeWidth = s * 0.068f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uniformDark.copy(alpha = alphaMult),
            start = rightHip,
            end = rightAnkle,
            strokeWidth = s * 0.095f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uniformMain.copy(alpha = alphaMult),
            start = rightHip,
            end = rightAnkle,
            strokeWidth = s * 0.068f,
            cap = StrokeCap.Round
        )

        // Combat boots
        drawRoundRect(
            color = bootColor.copy(alpha = alphaMult),
            topLeft = Offset(leftAnkle.x - s * 0.065f, leftAnkle.y - s * 0.025f),
            size = Size(s * 0.125f, s * 0.068f),
            cornerRadius = CornerRadius(s * 0.025f, s * 0.025f)
        )
        drawRoundRect(
            color = bootColor.copy(alpha = alphaMult),
            topLeft = Offset(rightAnkle.x - s * 0.055f, rightAnkle.y - s * 0.025f),
            size = Size(s * 0.125f, s * 0.068f),
            cornerRadius = CornerRadius(s * 0.025f, s * 0.025f)
        )

        // 5. Left Arm (counterswings naturally when walking)
        val leftShoulder = Offset(center.x - s * 0.165f, shoulderY + s * 0.04f)
        val leftElbow = Offset(
            center.x - s * 0.225f + clampedSwing * s * 0.045f,
            shoulderY + s * 0.17f - abs(clampedSwing) * s * 0.02f
        )
        val leftHand = Offset(
            center.x - s * 0.195f + clampedSwing * s * 0.08f,
            shoulderY + s * 0.27f - clampedSwing * s * 0.03f
        )
        drawLine(
            color = uniformDark.copy(alpha = alphaMult),
            start = leftShoulder,
            end = leftElbow,
            strokeWidth = s * 0.086f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uniformMain.copy(alpha = alphaMult),
            start = leftShoulder,
            end = leftElbow,
            strokeWidth = s * 0.062f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uniformMain.copy(alpha = alphaMult),
            start = leftElbow,
            end = leftHand,
            strokeWidth = s * 0.058f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = skinMain.copy(alpha = alphaMult),
            radius = s * 0.040f,
            center = leftHand
        )

        // 6. Army Soldier Armored Torso / Tactical Jacket
        val torsoTopW = s * 0.178f
        val torsoBotW = s * 0.138f
        val torsoPath = Path().apply {
            moveTo(center.x - torsoTopW, shoulderY + s * 0.02f)
            quadraticTo(center.x, shoulderY - s * 0.03f, center.x + torsoTopW, shoulderY + s * 0.02f)
            lineTo(center.x + torsoBotW, hipY + s * 0.02f)
            quadraticTo(center.x, hipY + s * 0.06f, center.x - torsoBotW, hipY + s * 0.02f)
            close()
        }
        drawPath(
            path = torsoPath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to uniformDark.copy(alpha = alphaMult),
                    0.28f to uniformLight.copy(alpha = alphaMult),
                    0.56f to uniformMain.copy(alpha = alphaMult),
                    0.90f to uniformDark.copy(alpha = alphaMult),
                    1.00f to uniformDark.copy(alpha = alphaMult)
                ),
                startX = center.x - torsoTopW,
                endX = center.x + torsoTopW
            )
        )
        drawPath(
            path = torsoPath,
            color = uniformDark.copy(alpha = 0.85f * alphaMult),
            style = Stroke(width = s * 0.020f)
        )

        // Tactical Chest Armor Plate / Cross-Chest Bandolier Strap
        drawLine(
            color = strapColor.copy(alpha = 0.90f * alphaMult),
            start = Offset(center.x - torsoTopW * 0.72f, shoulderY + s * 0.015f),
            end = Offset(center.x + torsoBotW * 0.78f, waistY),
            strokeWidth = s * 0.040f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = trimMid.copy(alpha = 0.85f * alphaMult),
            start = Offset(center.x - torsoTopW * 0.72f, shoulderY + s * 0.015f),
            end = Offset(center.x + torsoBotW * 0.78f, waistY),
            strokeWidth = s * 0.014f,
            cap = StrokeCap.Round
        )

        // Shoulder Epaulettes (military rank shoulder pads)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(trimShadow, trimHighlight, trimMid)),
            topLeft = Offset(center.x - torsoTopW * 1.06f, shoulderY - s * 0.01f),
            size = Size(s * 0.095f, s * 0.040f),
            cornerRadius = CornerRadius(s * 0.018f, s * 0.018f),
            alpha = alphaMult
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(trimMid, trimHighlight, trimShadow)),
            topLeft = Offset(center.x + torsoTopW * 1.06f - s * 0.095f, shoulderY - s * 0.01f),
            size = Size(s * 0.095f, s * 0.040f),
            cornerRadius = CornerRadius(s * 0.018f, s * 0.018f),
            alpha = alphaMult
        )

        // Military Utility Belt & Buckle
        drawRoundRect(
            color = strapColor.copy(alpha = alphaMult),
            topLeft = Offset(center.x - torsoBotW * 1.02f, waistY - s * 0.022f),
            size = Size(torsoBotW * 2.04f, s * 0.048f),
            cornerRadius = CornerRadius(s * 0.014f, s * 0.014f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(trimHighlight, trimMid, trimShadow)),
            topLeft = Offset(center.x - s * 0.040f, waistY - s * 0.028f),
            size = Size(s * 0.080f, s * 0.060f),
            cornerRadius = CornerRadius(s * 0.012f, s * 0.012f),
            alpha = alphaMult
        )

        // Style-specific chest armor emblem
        when (coinStyle) {
            CoinStyle.LACQUERED_CROWN -> {
                // Gold Commander Chevron V on chest
                val chevY = shoulderY + s * 0.11f
                drawLine(
                    color = trimHighlight.copy(alpha = alphaMult),
                    start = Offset(center.x - s * 0.055f, chevY - s * 0.02f),
                    end = Offset(center.x, chevY + s * 0.025f),
                    strokeWidth = s * 0.024f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = trimHighlight.copy(alpha = alphaMult),
                    start = Offset(center.x + s * 0.055f, chevY - s * 0.02f),
                    end = Offset(center.x, chevY + s * 0.025f),
                    strokeWidth = s * 0.024f,
                    cap = StrokeCap.Round
                )
            }
            CoinStyle.FACETED_GEM -> {
                // Steel Commando Diamond Breastplate Shield
                val cy = shoulderY + s * 0.115f
                val d = s * 0.058f
                val plate = Path().apply {
                    moveTo(center.x, cy - d)
                    lineTo(center.x + d * 0.75f, cy)
                    lineTo(center.x, cy + d)
                    lineTo(center.x - d * 0.75f, cy)
                    close()
                }
                drawPath(plate, color = trimHighlight.copy(alpha = 0.85f * alphaMult))
                drawPath(plate, color = trimShadow.copy(alpha = alphaMult), style = Stroke(width = s * 0.014f))
            }
            CoinStyle.CARVED_WOOD_SHIELD,
            CoinStyle.BULL_RIDER,
            CoinStyle.SHIVA_WARRIOR,
            CoinStyle.COSMIC_HEROES,
            CoinStyle.MECHA_RACERS -> {
                // Heritage Warrior Bronze Medallion Clasp
                drawCircle(
                    color = trimMid.copy(alpha = alphaMult),
                    radius = s * 0.044f,
                    center = Offset(center.x, shoulderY + s * 0.115f)
                )
                drawCircle(
                    color = trimHighlight.copy(alpha = alphaMult),
                    radius = s * 0.018f,
                    center = Offset(center.x, shoulderY + s * 0.115f)
                )
            }
        }

        // 7. Neck, Human Head, Face & Jawline/Chin
        drawRoundRect(
            color = skinShadow.copy(alpha = alphaMult),
            topLeft = Offset(center.x - s * 0.045f, shoulderY - s * 0.055f),
            size = Size(s * 0.090f, s * 0.075f),
            cornerRadius = CornerRadius(s * 0.02f, s * 0.02f)
        )

        val headCenter = Offset(center.x, headCenterY)
        // Human face oval with sculpted chin
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    skinLight.copy(alpha = alphaMult),
                    skinMain.copy(alpha = alphaMult),
                    skinShadow.copy(alpha = alphaMult)
                ),
                center = Offset(headCenter.x - headR * 0.25f, headCenter.y - headR * 0.15f),
                radius = headR * 1.45f
            ),
            topLeft = Offset(headCenter.x - headR * 0.92f, headCenter.y - headR * 0.96f),
            size = Size(headR * 1.84f, headR * 2.04f)
        )

        // Subtle sculpted soldier beard / jawline shadow (also frames the chin for the Pushpa sword swipe!)
        drawArc(
            color = Color(0xFF2B1B14).copy(alpha = 0.62f * alphaMult),
            startAngle = 22f,
            sweepAngle = 136f,
            useCenter = false,
            topLeft = Offset(headCenter.x - headR * 0.78f, headCenter.y - headR * 0.45f),
            size = Size(headR * 1.56f, headR * 1.46f),
            style = Stroke(width = headR * 0.22f, cap = StrokeCap.Round)
        )

        // Eyes / Sunglasses
        if (isSwaggerPose) {
            val glassW = headR * 0.76f
            val glassH = headR * 0.44f
            val glassY = headCenter.y - headR * 0.10f
            drawRoundRect(
                color = Color(0xFF141010).copy(alpha = alphaMult),
                topLeft = Offset(headCenter.x - glassW * 1.08f, glassY),
                size = Size(glassW, glassH),
                cornerRadius = CornerRadius(glassH * 0.30f, glassH * 0.30f)
            )
            drawRoundRect(
                color = Color(0xFF141010).copy(alpha = alphaMult),
                topLeft = Offset(headCenter.x + glassW * 0.08f, glassY),
                size = Size(glassW, glassH),
                cornerRadius = CornerRadius(glassH * 0.30f, glassH * 0.30f)
            )
            drawRoundRect(
                color = BrightGold.copy(alpha = alphaMult),
                topLeft = Offset(headCenter.x - glassW * 1.08f, glassY),
                size = Size(glassW, glassH),
                cornerRadius = CornerRadius(glassH * 0.30f, glassH * 0.30f),
                style = Stroke(width = s * 0.015f)
            )
            drawRoundRect(
                color = BrightGold.copy(alpha = alphaMult),
                topLeft = Offset(headCenter.x + glassW * 0.08f, glassY),
                size = Size(glassW, glassH),
                cornerRadius = CornerRadius(glassH * 0.30f, glassH * 0.30f),
                style = Stroke(width = s * 0.015f)
            )
            drawLine(
                color = BrightGold.copy(alpha = alphaMult),
                start = Offset(headCenter.x - glassW * 0.08f, glassY + glassH * 0.35f),
                end = Offset(headCenter.x + glassW * 0.08f, glassY + glassH * 0.35f),
                strokeWidth = s * 0.018f
            )
            // Fiery diagonal glints on shades
            drawLine(
                color = Color(0xFFFFE082).copy(alpha = 0.88f * alphaMult),
                start = Offset(headCenter.x - glassW * 0.86f, glassY + glassH * 0.72f),
                end = Offset(headCenter.x - glassW * 0.44f, glassY + glassH * 0.16f),
                strokeWidth = s * 0.015f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFFE082).copy(alpha = 0.88f * alphaMult),
                start = Offset(headCenter.x + glassW * 0.28f, glassY + glassH * 0.72f),
                end = Offset(headCenter.x + glassW * 0.70f, glassY + glassH * 0.16f),
                strokeWidth = s * 0.015f,
                cap = StrokeCap.Round
            )
        } else {
            val eyeY = headCenter.y + headR * 0.04f
            // Determined soldier eyes
            drawCircle(
                color = Color(0xFF1A120E).copy(alpha = alphaMult),
                radius = headR * 0.125f,
                center = Offset(headCenter.x - headR * 0.34f, eyeY)
            )
            drawCircle(
                color = Color(0xFF1A120E).copy(alpha = alphaMult),
                radius = headR * 0.125f,
                center = Offset(headCenter.x + headR * 0.34f, eyeY)
            )
            // Focused eyebrows
            drawLine(
                color = Color(0xFF2B1B14).copy(alpha = alphaMult),
                start = Offset(headCenter.x - headR * 0.56f, eyeY - headR * 0.24f),
                end = Offset(headCenter.x - headR * 0.14f, eyeY - headR * 0.16f),
                strokeWidth = headR * 0.11f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF2B1B14).copy(alpha = alphaMult),
                start = Offset(headCenter.x + headR * 0.56f, eyeY - headR * 0.24f),
                end = Offset(headCenter.x + headR * 0.14f, eyeY - headR * 0.16f),
                strokeWidth = headR * 0.11f,
                cap = StrokeCap.Round
            )
        }

        // Bold moustache / heroic smile line
        drawLine(
            color = Color(0xFF2B1B14).copy(alpha = 0.85f * alphaMult),
            start = Offset(headCenter.x - headR * 0.34f, headCenter.y + headR * 0.45f),
            end = Offset(headCenter.x + headR * 0.34f, headCenter.y + headR * 0.45f),
            strokeWidth = headR * 0.14f,
            cap = StrokeCap.Round
        )

        // 8. Army Combat Helmet
        val helmetRx = headR * 1.18f
        val helmetRy = headR * 1.05f
        val helmetTopY = headCenter.y - headR * 1.18f
        val helmetRimY = headCenter.y - headR * 0.18f

        val helmetDome = Path().apply {
            moveTo(headCenter.x - helmetRx, helmetRimY)
            cubicTo(
                headCenter.x - helmetRx * 1.02f, helmetTopY - headR * 0.06f,
                headCenter.x + helmetRx * 1.02f, helmetTopY - headR * 0.06f,
                headCenter.x + helmetRx, helmetRimY
            )
            quadraticTo(headCenter.x, helmetRimY + headR * 0.26f, headCenter.x - helmetRx, helmetRimY)
            close()
        }
        drawPath(
            path = helmetDome,
            brush = Brush.radialGradient(
                colors = listOf(
                    uniformLight.copy(alpha = alphaMult),
                    uniformMain.copy(alpha = alphaMult),
                    uniformDark.copy(alpha = alphaMult)
                ),
                center = Offset(headCenter.x - helmetRx * 0.28f, helmetTopY + helmetRy * 0.38f),
                radius = helmetRx * 1.6f
            )
        )
        drawPath(
            path = helmetDome,
            color = uniformDark.copy(alpha = 0.90f * alphaMult),
            style = Stroke(width = s * 0.018f)
        )

        // Helmet tactical band & metallic visor rim
        drawArc(
            brush = Brush.horizontalGradient(listOf(trimShadow, trimHighlight, trimMid, trimShadow)),
            startAngle = 12f,
            sweepAngle = 156f,
            useCenter = false,
            topLeft = Offset(headCenter.x - helmetRx * 0.98f, helmetRimY - headR * 0.24f),
            size = Size(helmetRx * 1.96f, headR * 0.46f),
            alpha = alphaMult,
            style = Stroke(width = s * 0.026f, cap = StrokeCap.Round)
        )

        // Helmet front crest / rank star emblem
        drawCircle(
            color = trimHighlight.copy(alpha = 0.95f * alphaMult),
            radius = s * 0.028f,
            center = Offset(headCenter.x, helmetTopY + helmetRy * 0.56f)
        )
        // Specular shine on army helmet dome
        drawOval(
            color = Color.White.copy(alpha = 0.40f * alphaMult),
            topLeft = Offset(headCenter.x - helmetRx * 0.56f, helmetTopY + helmetRy * 0.16f),
            size = Size(helmetRx * 0.45f, helmetRy * 0.22f)
        )

        // 9. Right Sword-Wielding Arm + Gleaming Army Sword
        if (!hideHeldSword) {
            val rightShoulder = Offset(center.x + s * 0.165f, shoulderY + s * 0.04f)
            val totalSwordAngle = swordRaiseDeg - clampedSwing * 14f
            withTransform({
                rotate(degrees = totalSwordAngle, pivot = rightShoulder)
            }) {
                val rightElbow = Offset(center.x + s * 0.245f, shoulderY + s * 0.15f)
                val rightHand = Offset(center.x + s * 0.295f, shoulderY + s * 0.08f)

                drawLine(
                    color = uniformDark.copy(alpha = alphaMult),
                    start = rightShoulder,
                    end = rightElbow,
                    strokeWidth = s * 0.086f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = uniformMain.copy(alpha = alphaMult),
                    start = rightShoulder,
                    end = rightElbow,
                    strokeWidth = s * 0.062f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = uniformMain.copy(alpha = alphaMult),
                    start = rightElbow,
                    end = rightHand,
                    strokeWidth = s * 0.058f,
                    cap = StrokeCap.Round
                )

                // Draw gleaming Army Battle Sword held upward-forward in right hand!
                drawArmySword(
                    gripCenter = rightHand,
                    swordLength = s * 0.50f,
                    angleDeg = -72f,
                    hiltPrimary = trimMid,
                    hiltHighlight = trimHighlight,
                    alphaMult = alphaMult
                )

                // Gloved/skin fist wrapping sword grip
                drawCircle(
                    color = skinMain.copy(alpha = alphaMult),
                    radius = s * 0.042f,
                    center = rightHand
                )
            }
        }
    }
}

/**
 * Shared gleaming Army Sword renderer (ornate pommel, leather grip, metallic crossguard,
 * tapered double-edge steel blade with fuller highlight ridge).
 * Angle 0° points straight RIGHT (+X); -90° points straight UP (-Y).
 */
fun DrawScope.drawArmySword(
    gripCenter: Offset,
    swordLength: Float,
    angleDeg: Float,
    hiltPrimary: Color = BrightGold,
    hiltHighlight: Color = Color(0xFFFFF6C2),
    alphaMult: Float = 1f
) {
    val handleLen = swordLength * 0.24f
    val bladeLen = swordLength * 0.76f
    val bladeHalfW = swordLength * 0.088f
    val guardHalfW = swordLength * 0.19f

    withTransform({
        rotate(degrees = angleDeg, pivot = gripCenter)
    }) {
        // Pommel cap
        drawCircle(
            color = hiltPrimary.copy(alpha = alphaMult),
            radius = bladeHalfW * 0.88f,
            center = Offset(gripCenter.x - handleLen * 0.85f, gripCenter.y)
        )
        // Leather-wrapped sword grip
        drawRoundRect(
            color = Color(0xFF3E2723).copy(alpha = alphaMult),
            topLeft = Offset(gripCenter.x - handleLen * 0.78f, gripCenter.y - bladeHalfW * 0.55f),
            size = Size(handleLen * 0.96f, bladeHalfW * 1.10f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        // Metallic crossguard
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(hiltHighlight, hiltPrimary, BurnishedGold),
                startY = gripCenter.y - guardHalfW,
                endY = gripCenter.y + guardHalfW
            ),
            topLeft = Offset(gripCenter.x + handleLen * 0.12f, gripCenter.y - guardHalfW),
            size = Size(swordLength * 0.068f, guardHalfW * 2f),
            cornerRadius = CornerRadius(3f, 3f),
            alpha = alphaMult
        )
        // Tapered gleaming steel sword blade
        val bladeStartX = gripCenter.x + handleLen * 0.12f + swordLength * 0.062f
        val bladeTipX = bladeStartX + bladeLen
        val bladePath = Path().apply {
            moveTo(bladeStartX, gripCenter.y - bladeHalfW)
            lineTo(bladeStartX + bladeLen * 0.80f, gripCenter.y - bladeHalfW * 0.76f)
            lineTo(bladeTipX, gripCenter.y)
            lineTo(bladeStartX + bladeLen * 0.80f, gripCenter.y + bladeHalfW * 0.76f)
            lineTo(bladeStartX, gripCenter.y + bladeHalfW)
            close()
        }
        drawPath(
            path = bladePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = alphaMult),
                    Color(0xFFE3F2FD).copy(alpha = alphaMult),
                    Color(0xFF90A4AE).copy(alpha = alphaMult),
                    Color(0xFF546E7A).copy(alpha = alphaMult)
                ),
                startY = gripCenter.y - bladeHalfW,
                endY = gripCenter.y + bladeHalfW
            )
        )
        // Crisp dark steel blade outline for strong readability on light ivory tiles
        drawPath(
            path = bladePath,
            color = Color(0xFF263238).copy(alpha = 0.78f * alphaMult),
            style = Stroke(width = (swordLength * 0.018f).coerceAtLeast(1.2f))
        )
        // Hot specular blade center fuller glint
        drawLine(
            color = Color.White.copy(alpha = 0.96f * alphaMult),
            start = Offset(bladeStartX + swordLength * 0.03f, gripCenter.y - bladeHalfW * 0.16f),
            end = Offset(bladeTipX - swordLength * 0.08f, gripCenter.y - bladeHalfW * 0.05f),
            strokeWidth = (swordLength * 0.028f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )
    }
}
