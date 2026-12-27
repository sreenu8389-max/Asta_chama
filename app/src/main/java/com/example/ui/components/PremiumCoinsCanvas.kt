package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.CoinStyle
import com.example.model.PlayerId
import com.example.model.PlayerPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PawnFacing {
    FRONT,
    BACK,
    SIDE_RIGHT,
    SIDE_LEFT
}

fun CoinStyle.isCustom3DPack(): Boolean =
    this == CoinStyle.SHIVA_WARRIOR || this == CoinStyle.COSMIC_HEROES || this == CoinStyle.MECHA_RACERS

/**
 * Unified positioning wrapper so any of the 3 Premium 3D Coin Packs can be drawn
 * at any board tile center, animation waypoint, or goal celebration with elevation, tilt & scale.
 */
fun DrawScope.drawPremiumCoinPack(
    center: Offset,
    sizePx: Float,
    owner: PlayerId,
    palette: PlayerPalette,
    coinStyle: CoinStyle,
    alphaMult: Float = 1f,
    elevationFraction: Float = 0f,
    tiltDeg: Float = 0f,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    isMovable: Boolean = false,
    isSelected: Boolean = false,
    facing: PawnFacing = PawnFacing.FRONT,
    movePhase: Float = 0f,
    isAnimatingMove: Boolean = false,
    isRunning: Boolean = false,
    isJumping: Boolean = false
) {
    val liftPx = elevationFraction.coerceAtLeast(0f) * sizePx * 0.66f
    val localScale = sizePx / size.minDimension.coerceAtLeast(1f)
    val effectivePalette = if (alphaMult < 0.99f) {
        PlayerPalette(
            main = palette.main.copy(alpha = palette.main.alpha * alphaMult),
            dark = palette.dark.copy(alpha = palette.dark.alpha * alphaMult),
            light = palette.light.copy(alpha = palette.light.alpha * alphaMult)
        )
    } else {
        palette
    }
    withTransform({
        translate(
            left = center.x - size.width / 2f,
            top = center.y - size.height / 2f - liftPx
        )
        rotate(degrees = tiltDeg, pivot = Offset(size.width / 2f, size.height / 2f))
        scale(
            scaleX = localScale * scaleX,
            scaleY = localScale * scaleY,
            pivot = Offset(size.width / 2f, size.height / 2f)
        )
    }) {
        when (coinStyle) {
            CoinStyle.SHIVA_WARRIOR -> drawShivaLingaWarriorPawn(
                palette = effectivePalette,
                isSelected = isSelected,
                isHighlighted = isMovable,
                isAnimatingMove = isAnimatingMove,
                facing = facing,
                movePhase = movePhase,
                isJumping = isJumping,
                isRunning = isRunning
            )
            CoinStyle.COSMIC_HEROES -> drawSuperGuardianPawn(
                owner = owner,
                palette = effectivePalette,
                isSelected = isSelected,
                isHighlighted = isMovable,
                isAnimatingMove = isAnimatingMove,
                facing = facing,
                movePhase = movePhase,
                isJumping = isJumping,
                isRunning = isRunning
            )
            CoinStyle.MECHA_RACERS -> drawTurboMechaCarPawn(
                palette = effectivePalette,
                isSelected = isSelected,
                isHighlighted = isMovable,
                isAnimatingMove = isAnimatingMove,
                facing = facing,
                movePhase = movePhase,
                isJumping = isJumping,
                isRunning = isRunning
            )
            else -> Unit
        }
    }
}

/**
 * Interactive 3D Canvas renderers for Asta Chamma Premium Coin Packs:
 * 1. SHIVA_WARRIOR — Epic warrior carrying a glowing sacred Shiva Linga on his shoulder
 * 2. COSMIC_HEROES — 4 unique 3D superhero figurines (Tech Armor, Star-Shield, Thunder Hammer, Power Titan)
 * 3. MECHA_RACERS  — Sleek 3D supercars with spinning wheels & nitro flames that morph to Mecha-Bot on 8-jump / capture!
 */

fun DrawScope.drawShivaLingaWarriorPawn(
    palette: PlayerPalette,
    isSelected: Boolean,
    isHighlighted: Boolean,
    isAnimatingMove: Boolean = false,
    facing: PawnFacing = PawnFacing.FRONT,
    movePhase: Float = 0f,
    isJumping: Boolean = false,
    isRunning: Boolean = false
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val baseY = h * 0.87f
    val r = minOf(w, h) * 0.44f

    val stride = if (isAnimatingMove) sin(movePhase * 2f * PI.toFloat()) else 0f
    val bounce = if (isAnimatingMove) kotlin.math.abs(cos(movePhase * 2f * PI.toFloat())) * r * (if (isRunning) 0.12f else 0.06f) else 0f
    val mirrorX = if (facing == PawnFacing.SIDE_LEFT) -1f else 1f
    val isBack = facing == PawnFacing.BACK

    // Ground shadow + glowing waterfall mist aura
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(cx - r * 0.90f, baseY - r * 0.16f),
        size = Size(r * 1.80f, r * 0.40f)
    )
    if (isSelected || isHighlighted || isJumping) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xAA42E8FF), Color(0x55FFD54F), Color.Transparent),
                center = Offset(cx, baseY),
                radius = r * 1.15f
            ),
            topLeft = Offset(cx - r * 1.15f, baseY - r * 0.42f),
            size = Size(r * 2.30f, r * 0.84f)
        )
    }

    // 3D Carved Temple Pedestal Base in player color + antique gold rim
    drawOval(
        brush = Brush.verticalGradient(listOf(palette.dark, Color(0xFF1A1008))),
        topLeft = Offset(cx - r * 0.84f, baseY - r * 0.24f),
        size = Size(r * 1.68f, r * 0.42f)
    )
    drawOval(
        brush = Brush.linearGradient(
            listOf(palette.light, palette.main, palette.dark),
            start = Offset(cx - r * 0.8f, baseY - r * 0.30f),
            end = Offset(cx + r * 0.8f, baseY + r * 0.12f)
        ),
        topLeft = Offset(cx - r * 0.80f, baseY - r * 0.30f),
        size = Size(r * 1.60f, r * 0.36f)
    )
    drawOval(
        color = Color(0xFFFFD54F),
        topLeft = Offset(cx - r * 0.80f, baseY - r * 0.30f),
        size = Size(r * 1.60f, r * 0.36f),
        style = Stroke(width = r * 0.06f)
    )

    withTransform({
        scale(scaleX = mirrorX, scaleY = 1f, pivot = Offset(cx, baseY))
        translate(top = -bounce)
    }) {
        val skinTone = Color(0xFFC98755)
        val skinShadow = Color(0xFF8C532B)
        val gold = Color(0xFFFFD15C)
        val darkHair = Color(0xFF1E130D)

        // Flowing royal warrior cape / sash behind torso
        val capePath = Path().apply {
            val flutter = if (isAnimatingMove) stride * r * 0.14f else 0f
            moveTo(cx - r * 0.34f, baseY - r * 1.12f)
            quadraticTo(cx - r * 0.85f - flutter, baseY - r * 0.72f, cx - r * 0.62f - flutter, baseY - r * 0.22f)
            lineTo(cx - r * 0.16f, baseY - r * 0.28f)
            close()
        }
        drawPath(
            path = capePath,
            brush = Brush.linearGradient(listOf(palette.light, palette.main, palette.dark))
        )

        // Muscular legs & player-colored royal dhoti
        val leftLegShift = stride * r * 0.16f
        val rightLegShift = -stride * r * 0.16f
        drawLine(
            color = skinShadow,
            start = Offset(cx - r * 0.20f, baseY - r * 0.56f),
            end = Offset(cx - r * 0.24f + leftLegShift, baseY - r * 0.16f),
            strokeWidth = r * 0.22f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = skinTone,
            start = Offset(cx + r * 0.18f, baseY - r * 0.56f),
            end = Offset(cx + r * 0.24f + rightLegShift, baseY - r * 0.16f),
            strokeWidth = r * 0.22f,
            cap = StrokeCap.Round
        )
        // Royal dhoti wrap with golden border
        val dhoti = Path().apply {
            moveTo(cx - r * 0.34f, baseY - r * 0.70f)
            lineTo(cx + r * 0.34f, baseY - r * 0.70f)
            lineTo(cx + r * 0.42f, baseY - r * 0.30f)
            lineTo(cx - r * 0.40f, baseY - r * 0.30f)
            close()
        }
        drawPath(dhoti, brush = Brush.linearGradient(listOf(palette.light, palette.main, palette.dark)))
        drawLine(
            color = gold,
            start = Offset(cx - r * 0.35f, baseY - r * 0.68f),
            end = Offset(cx + r * 0.35f, baseY - r * 0.68f),
            strokeWidth = r * 0.08f
        )

        // Broad muscular torso
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(skinTone, Color(0xFFB57242), skinShadow),
                start = Offset(cx - r * 0.34f, baseY - r * 1.18f),
                end = Offset(cx + r * 0.34f, baseY - r * 0.66f)
            ),
            topLeft = Offset(cx - r * 0.33f, baseY - r * 1.18f),
            size = Size(r * 0.66f, r * 0.54f),
            cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
        )
        // Diagonal golden royal chest band & player crest
        drawLine(
            color = gold,
            start = Offset(cx - r * 0.28f, baseY - r * 1.14f),
            end = Offset(cx + r * 0.26f, baseY - r * 0.72f),
            strokeWidth = r * 0.09f,
            cap = StrokeCap.Round
        )

        // Warrior Head + Royal Bun / Crown
        val headCy = baseY - r * 1.36f
        drawCircle(
            brush = Brush.radialGradient(listOf(skinTone, skinShadow), center = Offset(cx, headCy), radius = r * 0.24f),
            radius = r * 0.22f,
            center = Offset(cx - r * 0.06f, headCy)
        )
        // Hair & warrior top-knot
        drawArc(
            color = darkHair,
            startAngle = 160f,
            sweepAngle = 220f,
            useCenter = true,
            topLeft = Offset(cx - r * 0.30f, headCy - r * 0.25f),
            size = Size(r * 0.48f, r * 0.38f)
        )
        drawCircle(color = darkHair, radius = r * 0.11f, center = Offset(cx - r * 0.14f, headCy - r * 0.24f))
        if (!isBack) {
            // Tilak & intense warrior eyes
            drawLine(
                color = Color(0xFFFF5722),
                start = Offset(cx - r * 0.05f, headCy - r * 0.11f),
                end = Offset(cx - r * 0.05f, headCy - r * 0.02f),
                strokeWidth = r * 0.045f,
                cap = StrokeCap.Round
            )
            // Beard jaw silhouette
            drawArc(
                color = darkHair,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.24f, headCy - r * 0.06f),
                size = Size(r * 0.36f, r * 0.28f),
                style = Stroke(width = r * 0.09f, cap = StrokeCap.Round)
            )
        }

        // SACRED SHIVA LINGA carried high on the warrior's right shoulder!
        val lingaCx = cx + r * 0.36f
        val lingaBaseY = baseY - r * 1.14f
        val lingaW = r * 0.56f
        val lingaH = r * 0.72f

        // Divine waterfall-teal & golden halo behind the Shiva Linga
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x99FFF176), Color(0x554DD0E1), Color.Transparent),
                center = Offset(lingaCx, lingaBaseY - lingaH * 0.45f),
                radius = r * 0.58f
            ),
            radius = r * 0.58f,
            center = Offset(lingaCx, lingaBaseY - lingaH * 0.45f)
        )

        // Stone Yonipitha pedestal on shoulder
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF5D626B), Color(0xFF23272F), Color(0xFF101318))),
            topLeft = Offset(lingaCx - lingaW * 0.65f, lingaBaseY - r * 0.14f),
            size = Size(lingaW * 1.30f, r * 0.20f),
            cornerRadius = CornerRadius(r * 0.08f, r * 0.08f)
        )
        drawLine(
            color = gold,
            start = Offset(lingaCx - lingaW * 0.58f, lingaBaseY - r * 0.04f),
            end = Offset(lingaCx + lingaW * 0.58f, lingaBaseY - r * 0.04f),
            strokeWidth = r * 0.045f
        )

        // Glossy black sacred Shiva Linga dome
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF4A4E59), Color(0xFF16181F), Color(0xFF07080B)),
                start = Offset(lingaCx - lingaW * 0.38f, lingaBaseY - lingaH),
                end = Offset(lingaCx + lingaW * 0.38f, lingaBaseY)
            ),
            topLeft = Offset(lingaCx - lingaW * 0.38f, lingaBaseY - lingaH),
            size = Size(lingaW * 0.76f, lingaH - r * 0.06f),
            cornerRadius = CornerRadius(lingaW * 0.38f, lingaW * 0.38f)
        )
        // Specular stone shine
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(lingaCx - lingaW * 0.18f, lingaBaseY - lingaH * 0.78f),
            end = Offset(lingaCx - lingaW * 0.18f, lingaBaseY - lingaH * 0.28f),
            strokeWidth = r * 0.055f,
            cap = StrokeCap.Round
        )
        // Three sacred white Tripundra stripes + vermilion bindu
        for (i in 0..2) {
            val stripeY = lingaBaseY - lingaH * (0.64f - i * 0.11f)
            drawLine(
                color = Color(0xFFF7F7FA),
                start = Offset(lingaCx - lingaW * 0.22f, stripeY),
                end = Offset(lingaCx + lingaW * 0.22f, stripeY),
                strokeWidth = r * 0.036f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = Color(0xFFFF3D00),
            radius = r * 0.045f,
            center = Offset(lingaCx, lingaBaseY - lingaH * 0.53f)
        )

        // Raised muscular arms gripping & hoisting the Shiva Linga
        drawLine(
            color = skinTone,
            start = Offset(cx + r * 0.22f, baseY - r * 1.06f),
            end = Offset(lingaCx + r * 0.10f, lingaBaseY + r * 0.02f),
            strokeWidth = r * 0.17f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = skinTone,
            start = Offset(cx - r * 0.24f, baseY - r * 1.06f),
            end = Offset(cx + r * 0.08f, lingaBaseY - r * 0.04f),
            strokeWidth = r * 0.16f,
            cap = StrokeCap.Round
        )
        // Player-colored golden gauntlets
        drawCircle(color = palette.main, radius = r * 0.09f, center = Offset(lingaCx + r * 0.08f, lingaBaseY + r * 0.02f))
        drawCircle(color = gold, radius = r * 0.09f, center = Offset(lingaCx + r * 0.08f, lingaBaseY + r * 0.02f), style = Stroke(r * 0.03f))
    }
}

fun DrawScope.drawSuperGuardianPawn(
    owner: PlayerId,
    palette: PlayerPalette,
    isSelected: Boolean,
    isHighlighted: Boolean,
    isAnimatingMove: Boolean = false,
    facing: PawnFacing = PawnFacing.FRONT,
    movePhase: Float = 0f,
    isJumping: Boolean = false,
    isRunning: Boolean = false
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val baseY = h * 0.87f
    val r = minOf(w, h) * 0.44f

    val stride = if (isAnimatingMove) sin(movePhase * 2f * PI.toFloat()) else 0f
    val hoverOffset = if (isJumping) r * 0.22f else if (isAnimatingMove) kotlin.math.abs(cos(movePhase * 2f * PI.toFloat())) * r * 0.10f else 0f
    val mirrorX = if (facing == PawnFacing.SIDE_LEFT) -1f else 1f
    val isBack = facing == PawnFacing.BACK

    // Energy glow base + shadow
    drawOval(
        color = Color(0x55000000),
        topLeft = Offset(cx - r * 0.88f, baseY - r * 0.16f),
        size = Size(r * 1.76f, r * 0.38f)
    )
    drawOval(
        brush = Brush.linearGradient(listOf(Color(0xFF283448), Color(0xFF101724))),
        topLeft = Offset(cx - r * 0.80f, baseY - r * 0.28f),
        size = Size(r * 1.60f, r * 0.36f)
    )
    drawOval(
        color = if (isSelected || isHighlighted) Color(0xFF40E8FF) else palette.light,
        topLeft = Offset(cx - r * 0.80f, baseY - r * 0.28f),
        size = Size(r * 1.60f, r * 0.36f),
        style = Stroke(width = r * 0.07f)
    )

    withTransform({
        scale(scaleX = mirrorX, scaleY = 1f, pivot = Offset(cx, baseY))
        translate(top = -hoverOffset)
    }) {
        when (owner) {
            PlayerId.ONE -> {
                // Crimson Tech-Armor Hero (Arc Core + Repulsor Jets)
                if (isRunning || isJumping) {
                    drawOval(
                        brush = Brush.radialGradient(listOf(Color(0xFF80F8FF), Color(0x8800B0FF), Color.Transparent)),
                        topLeft = Offset(cx - r * 0.36f, baseY - r * 0.26f),
                        size = Size(r * 0.72f, r * 0.34f)
                    )
                }
                // Armored boots
                drawLine(Color(0xFF8F141A), Offset(cx - r * 0.18f, baseY - r * 0.56f), Offset(cx - r * 0.22f + stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                drawLine(Color(0xFFC62828), Offset(cx + r * 0.18f, baseY - r * 0.56f), Offset(cx + r * 0.22f - stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                // Metallic crimson/gold chest armor
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFFFF5252), Color(0xFFC62828), Color(0xFF6A0F14))),
                    topLeft = Offset(cx - r * 0.36f, baseY - r * 1.20f),
                    size = Size(r * 0.72f, r * 0.64f),
                    cornerRadius = CornerRadius(r * 0.20f, r * 0.20f)
                )
                // Gold shoulder pauldrons
                drawCircle(Color(0xFFFFD54F), r * 0.16f, Offset(cx - r * 0.36f, baseY - r * 1.06f))
                drawCircle(Color(0xFFFFD54F), r * 0.16f, Offset(cx + r * 0.36f, baseY - r * 1.06f))
                // Glowing cyan arc-core on chest
                if (!isBack) {
                    drawCircle(Color(0x6600E5FF), r * 0.20f, Offset(cx, baseY - r * 0.92f))
                    drawCircle(Color(0xFFE0FFFF), r * 0.11f, Offset(cx, baseY - r * 0.92f))
                }
                // Tech helmet with gold faceplate & glowing visor
                val headCy = baseY - r * 1.44f
                drawOval(
                    brush = Brush.linearGradient(listOf(Color(0xFFFF5252), Color(0xFFB71C1C))),
                    topLeft = Offset(cx - r * 0.25f, headCy - r * 0.26f),
                    size = Size(r * 0.50f, r * 0.52f)
                )
                if (!isBack) {
                    drawRoundRect(
                        color = Color(0xFFFFD54F),
                        topLeft = Offset(cx - r * 0.17f, headCy - r * 0.15f),
                        size = Size(r * 0.34f, r * 0.33f),
                        cornerRadius = CornerRadius(r * 0.10f, r * 0.10f)
                    )
                    drawLine(Color(0xFF80F8FF), Offset(cx - r * 0.12f, headCy - r * 0.03f), Offset(cx - r * 0.03f, headCy - r * 0.03f), r * 0.05f, StrokeCap.Round)
                    drawLine(Color(0xFF80F8FF), Offset(cx + r * 0.03f, headCy - r * 0.03f), Offset(cx + r * 0.12f, headCy - r * 0.03f), r * 0.05f, StrokeCap.Round)
                }
            }

            PlayerId.TWO -> {
                // Sapphire Star-Shield Captain
                drawLine(Color(0xFF7B1F1F), Offset(cx - r * 0.18f, baseY - r * 0.54f), Offset(cx - r * 0.22f + stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                drawLine(Color(0xFF9E2A2B), Offset(cx + r * 0.18f, baseY - r * 0.54f), Offset(cx + r * 0.22f - stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                // Sapphire tactical suit
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFF42A5F5), Color(0xFF1565C0), Color(0xFF0D2F66))),
                    topLeft = Offset(cx - r * 0.34f, baseY - r * 1.18f),
                    size = Size(r * 0.68f, r * 0.64f),
                    cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
                )
                // Helmet
                val headCy = baseY - r * 1.42f
                drawCircle(Color(0xFF1565C0), r * 0.24f, Offset(cx, headCy))
                if (!isBack) {
                    drawArc(Color(0xFFE6B68A), 15f, 150f, true, Offset(cx - r * 0.19f, headCy - r * 0.08f), Size(r * 0.38f, r * 0.30f))
                    // White emblem on helmet
                    drawCircle(Color.White, r * 0.06f, Offset(cx, headCy - r * 0.12f))
                }
                // Iconic concentric vibranium-style Star Shield held proudly
                val shieldCenter = Offset(cx + r * 0.34f, baseY - r * 0.88f)
                drawCircle(Color(0xFFD32F2F), r * 0.36f, shieldCenter)
                drawCircle(Color(0xFFF5F7FA), r * 0.27f, shieldCenter)
                drawCircle(Color(0xFFD32F2F), r * 0.19f, shieldCenter)
                drawCircle(Color(0xFF1565C0), r * 0.12f, shieldCenter)
                drawCircle(Color.White, r * 0.055f, shieldCenter)
            }

            PlayerId.THREE -> {
                // Golden Thunder Hammer Champion
                // Flowing crimson cape
                val cape = Path().apply {
                    moveTo(cx - r * 0.34f, baseY - r * 1.14f)
                    lineTo(cx - r * 0.70f, baseY - r * 0.22f)
                    lineTo(cx + r * 0.56f, baseY - r * 0.22f)
                    lineTo(cx + r * 0.34f, baseY - r * 1.14f)
                    close()
                }
                drawPath(cape, brush = Brush.verticalGradient(listOf(Color(0xFFD32F2F), Color(0xFF7F1212))))
                // Armored legs & dark-gold battle tunic
                drawLine(Color(0xFF3E2D1A), Offset(cx - r * 0.18f, baseY - r * 0.54f), Offset(cx - r * 0.20f + stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                drawLine(Color(0xFF5D4325), Offset(cx + r * 0.18f, baseY - r * 0.54f), Offset(cx + r * 0.20f - stride * r * 0.14f, baseY - r * 0.14f), r * 0.20f, StrokeCap.Round)
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFFFFCA28), Color(0xFFB27600), Color(0xFF3B2809))),
                    topLeft = Offset(cx - r * 0.34f, baseY - r * 1.18f),
                    size = Size(r * 0.68f, r * 0.64f),
                    cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
                )
                // Silver chest discs
                if (!isBack) {
                    drawCircle(Color(0xFFE3F2FD), r * 0.08f, Offset(cx - r * 0.14f, baseY - r * 0.98f))
                    drawCircle(Color(0xFFE3F2FD), r * 0.08f, Offset(cx + r * 0.14f, baseY - r * 0.98f))
                }
                // Winged storm helm
                val headCy = baseY - r * 1.42f
                drawCircle(Color(0xFFEAB88C), r * 0.22f, Offset(cx, headCy))
                drawArc(Color(0xFFB0BEC5), 180f, 180f, true, Offset(cx - r * 0.25f, headCy - r * 0.26f), Size(r * 0.50f, r * 0.34f))
                // Helm wings
                drawLine(Color(0xFFECEFF1), Offset(cx - r * 0.22f, headCy - r * 0.12f), Offset(cx - r * 0.42f, headCy - r * 0.32f), r * 0.09f, StrokeCap.Round)
                drawLine(Color(0xFFECEFF1), Offset(cx + r * 0.22f, headCy - r * 0.12f), Offset(cx + r * 0.42f, headCy - r * 0.32f), r * 0.09f, StrokeCap.Round)
                // Lightning-charged war-hammer raised high
                drawLine(Color(0xFF795548), Offset(cx + r * 0.36f, baseY - r * 0.82f), Offset(cx + r * 0.48f, baseY - r * 1.38f), r * 0.08f, StrokeCap.Round)
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(Color(0xFFCFD8DC), Color(0xFF607D8B))),
                    topLeft = Offset(cx + r * 0.26f, baseY - r * 1.56f),
                    size = Size(r * 0.44f, r * 0.26f),
                    cornerRadius = CornerRadius(r * 0.06f, r * 0.06f)
                )
                drawCircle(Color(0x8880F8FF), r * 0.24f, Offset(cx + r * 0.48f, baseY - r * 1.42f))
            }

            PlayerId.FOUR -> {
                // Emerald Power Titan (Huge muscular hero + shockwave fists)
                if (isJumping || isRunning) {
                    drawOval(
                        color = Color(0x8800E676),
                        topLeft = Offset(cx - r * 0.95f, baseY - r * 0.32f),
                        size = Size(r * 1.90f, r * 0.48f),
                        style = Stroke(r * 0.07f)
                    )
                }
                // Purple battle shorts & massive green legs
                drawLine(Color(0xFF1B5E20), Offset(cx - r * 0.22f, baseY - r * 0.54f), Offset(cx - r * 0.26f + stride * r * 0.14f, baseY - r * 0.14f), r * 0.26f, StrokeCap.Round)
                drawLine(Color(0xFF2E7D32), Offset(cx + r * 0.22f, baseY - r * 0.54f), Offset(cx + r * 0.26f - stride * r * 0.14f, baseY - r * 0.14f), r * 0.26f, StrokeCap.Round)
                drawRoundRect(
                    color = Color(0xFF6A1B9A),
                    topLeft = Offset(cx - r * 0.38f, baseY - r * 0.72f),
                    size = Size(r * 0.76f, r * 0.30f),
                    cornerRadius = CornerRadius(r * 0.08f, r * 0.08f)
                )
                // Massive broad emerald shoulders & chest
                drawOval(
                    brush = Brush.radialGradient(listOf(Color(0xFF66BB6A), Color(0xFF2E7D32), Color(0xFF144519))),
                    topLeft = Offset(cx - r * 0.54f, baseY - r * 1.32f),
                    size = Size(r * 1.08f, r * 0.72f)
                )
                // Giant raised fists
                drawCircle(Color(0xFF43A047), r * 0.21f, Offset(cx - r * 0.52f, baseY - r * 0.92f))
                drawCircle(Color(0xFF43A047), r * 0.21f, Offset(cx + r * 0.52f, baseY - r * 0.92f))
                // Titan head + dark spiky hair
                val headCy = baseY - r * 1.44f
                drawCircle(Color(0xFF4CAF50), r * 0.22f, Offset(cx, headCy))
                drawArc(Color(0xFF111914), 175f, 190f, true, Offset(cx - r * 0.24f, headCy - r * 0.26f), Size(r * 0.48f, r * 0.30f))
            }
        }
    }
}

fun DrawScope.drawTurboMechaCarPawn(
    palette: PlayerPalette,
    isSelected: Boolean,
    isHighlighted: Boolean,
    isAnimatingMove: Boolean = false,
    facing: PawnFacing = PawnFacing.FRONT,
    movePhase: Float = 0f,
    isJumping: Boolean = false,
    isRunning: Boolean = false
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val baseY = h * 0.86f
    val r = minOf(w, h) * 0.44f

    // Ground shadow + neon underglow
    drawOval(
        color = Color(0x66000000),
        topLeft = Offset(cx - r * 0.94f, baseY - r * 0.18f),
        size = Size(r * 1.88f, r * 0.40f)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                if (isJumping) Color(0xCC00E5FF) else palette.light.copy(alpha = 0.7f),
                Color.Transparent
            ),
            center = Offset(cx, baseY),
            radius = r * 1.05f
        ),
        topLeft = Offset(cx - r * 1.05f, baseY - r * 0.32f),
        size = Size(r * 2.10f, r * 0.64f)
    )

    // On an 8-Jump, the Supercar MORPHS into an airborne Transforming Mecha-Bot!
    if (isJumping) {
        val hover = r * 0.20f
        withTransform({ translate(top = -hover) }) {
            // Thruster jets under mecha feet
            drawOval(
                brush = Brush.radialGradient(listOf(Color(0xFFFFF176), Color(0xFFFF6D00), Color.Transparent)),
                topLeft = Offset(cx - r * 0.42f, baseY - r * 0.24f),
                size = Size(r * 0.84f, r * 0.36f)
            )
            // Wing doors unfolded behind shoulders (classic transforming car doors!)
            val leftWing = Path().apply {
                moveTo(cx - r * 0.32f, baseY - r * 1.16f)
                lineTo(cx - r * 0.96f, baseY - r * 1.54f)
                lineTo(cx - r * 0.72f, baseY - r * 0.86f)
                close()
            }
            val rightWing = Path().apply {
                moveTo(cx + r * 0.32f, baseY - r * 1.16f)
                lineTo(cx + r * 0.96f, baseY - r * 1.54f)
                lineTo(cx + r * 0.72f, baseY - r * 0.86f)
                close()
            }
            drawPath(leftWing, brush = Brush.linearGradient(listOf(palette.light, palette.main, palette.dark)))
            drawPath(rightWing, brush = Brush.linearGradient(listOf(palette.light, palette.main, palette.dark)))

            // Articulated robotic legs
            drawRoundRect(Color(0xFF37474F), Offset(cx - r * 0.34f, baseY - r * 0.68f), Size(r * 0.24f, r * 0.56f), CornerRadius(r * 0.06f, r * 0.06f))
            drawRoundRect(Color(0xFF37474F), Offset(cx + r * 0.10f, baseY - r * 0.68f), Size(r * 0.24f, r * 0.56f), CornerRadius(r * 0.06f, r * 0.06f))
            // Car-hood chest plate with glowing cyber matrix core
            drawRoundRect(
                brush = Brush.linearGradient(listOf(palette.light, palette.main, palette.dark)),
                topLeft = Offset(cx - r * 0.44f, baseY - r * 1.24f),
                size = Size(r * 0.88f, r * 0.60f),
                cornerRadius = CornerRadius(r * 0.14f, r * 0.14f)
            )
            drawRoundRect(
                color = Color(0xFF00E5FF),
                topLeft = Offset(cx - r * 0.18f, baseY - r * 1.06f),
                size = Size(r * 0.36f, r * 0.20f),
                cornerRadius = CornerRadius(r * 0.06f, r * 0.06f)
            )
            // Mecha head with V-crest & glowing blue battle optics
            val headCy = baseY - r * 1.44f
            drawRoundRect(
                color = Color(0xFF263238),
                topLeft = Offset(cx - r * 0.22f, headCy - r * 0.20f),
                size = Size(r * 0.44f, r * 0.38f),
                cornerRadius = CornerRadius(r * 0.08f, r * 0.08f)
            )
            drawLine(Color(0xFFFFD54F), Offset(cx, headCy - r * 0.16f), Offset(cx - r * 0.22f, headCy - r * 0.32f), r * 0.06f, StrokeCap.Round)
            drawLine(Color(0xFFFFD54F), Offset(cx, headCy - r * 0.16f), Offset(cx + r * 0.22f, headCy - r * 0.32f), r * 0.06f, StrokeCap.Round)
            drawLine(Color(0xFF00E5FF), Offset(cx - r * 0.13f, headCy - r * 0.02f), Offset(cx + r * 0.13f, headCy - r * 0.02f), r * 0.07f, StrokeCap.Round)
        }
        return
    }

    // Standard / Walk / Run 3D Supercar Mode (directional!)
    val wheelSpinAngle = if (isAnimatingMove) movePhase * 720f else 0f
    val rumbleY = if (isAnimatingMove) sin(movePhase * 6f * PI.toFloat()) * r * 0.03f else 0f

    if (facing == PawnFacing.SIDE_RIGHT || facing == PawnFacing.SIDE_LEFT) {
        val mirrorX = if (facing == PawnFacing.SIDE_LEFT) -1f else 1f
        withTransform({
            scale(scaleX = mirrorX, scaleY = 1f, pivot = Offset(cx, baseY))
            translate(top = rumbleY)
        }) {
            // Twin nitro exhaust flames when running (roll 4)
            if (isRunning) {
                val flameLen = r * (0.45f + 0.18f * sin(movePhase * 12f))
                val flamePath = Path().apply {
                    moveTo(cx - r * 0.86f, baseY - r * 0.42f)
                    lineTo(cx - r * 0.86f - flameLen, baseY - r * 0.34f)
                    lineTo(cx - r * 0.86f, baseY - r * 0.24f)
                    close()
                }
                drawPath(flamePath, brush = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF9100), Color(0xFFFFF176))))
            }

            // Sleek aerodynamic supercar body profile
            val bodyPath = Path().apply {
                moveTo(cx - r * 0.90f, baseY - r * 0.26f)
                lineTo(cx - r * 0.88f, baseY - r * 0.62f) // rear spoiler deck
                lineTo(cx - r * 0.46f, baseY - r * 0.66f)
                lineTo(cx - r * 0.16f, baseY - r * 0.96f) // sleek roof
                lineTo(cx + r * 0.26f, baseY - r * 0.92f)
                lineTo(cx + r * 0.62f, baseY - r * 0.62f) // aerodynamic hood
                lineTo(cx + r * 0.94f, baseY - r * 0.44f) // nose cone
                lineTo(cx + r * 0.92f, baseY - r * 0.24f)
                close()
            }
            drawPath(
                bodyPath,
                brush = Brush.verticalGradient(listOf(palette.light, palette.main, palette.dark))
            )
            drawPath(bodyPath, color = Color.White.copy(alpha = 0.4f), style = Stroke(r * 0.04f))

            // Rear racing wing
            drawLine(palette.dark, Offset(cx - r * 0.86f, baseY - r * 0.62f), Offset(cx - r * 0.96f, baseY - r * 0.82f), r * 0.09f, StrokeCap.Round)
            // Tinted glass cockpit
            val canopy = Path().apply {
                moveTo(cx - r * 0.36f, baseY - r * 0.66f)
                lineTo(cx - r * 0.12f, baseY - r * 0.90f)
                lineTo(cx + r * 0.24f, baseY - r * 0.88f)
                lineTo(cx + r * 0.48f, baseY - r * 0.64f)
                close()
            }
            drawPath(canopy, brush = Brush.linearGradient(listOf(Color(0xFF80DEEA), Color(0xFF102027))))

            // Glowing LED Headlight & Tail-light
            drawCircle(Color(0xFFE0F7FA), r * 0.09f, Offset(cx + r * 0.86f, baseY - r * 0.42f))
            drawCircle(Color(0xFFFF1744), r * 0.07f, Offset(cx - r * 0.86f, baseY - r * 0.50f))

            // Spinning alloy wheels
            listOf(cx - r * 0.52f, cx + r * 0.52f).forEach { wx ->
                val wy = baseY - r * 0.24f
                drawCircle(Color(0xFF111418), r * 0.24f, Offset(wx, wy))
                drawCircle(Color(0xFFCFD8DC), r * 0.13f, Offset(wx, wy))
                val rad = wheelSpinAngle * PI.toFloat() / 180f
                drawLine(
                    color = Color(0xFF263238),
                    start = Offset(wx - cos(rad) * r * 0.11f, wy - sin(rad) * r * 0.11f),
                    end = Offset(wx + cos(rad) * r * 0.11f, wy + sin(rad) * r * 0.11f),
                    strokeWidth = r * 0.05f
                )
            }
        }
    } else {
        // Front-facing (idle / moving down) or Back-facing (moving up) 3D Supercar View
        val isBack = facing == PawnFacing.BACK
        withTransform({ translate(top = rumbleY) }) {
            // Wide stance tires
            drawRoundRect(Color(0xFF111418), Offset(cx - r * 0.78f, baseY - r * 0.54f), Size(r * 0.24f, r * 0.44f), CornerRadius(r * 0.06f, r * 0.06f))
            drawRoundRect(Color(0xFF111418), Offset(cx + r * 0.54f, baseY - r * 0.54f), Size(r * 0.24f, r * 0.44f), CornerRadius(r * 0.06f, r * 0.06f))

            // Sculpted supercar chassis
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(palette.light, palette.main, palette.dark),
                    start = Offset(cx - r * 0.70f, baseY - r * 0.94f),
                    end = Offset(cx + r * 0.70f, baseY - r * 0.16f)
                ),
                topLeft = Offset(cx - r * 0.70f, baseY - r * 0.86f),
                size = Size(r * 1.40f, r * 0.66f),
                cornerRadius = CornerRadius(r * 0.22f, r * 0.22f)
            )
            // Center racing stripe
            drawRect(
                color = Color.White.copy(alpha = 0.82f),
                topLeft = Offset(cx - r * 0.11f, baseY - r * 0.86f),
                size = Size(r * 0.22f, r * 0.64f)
            )
            // Cabin roof & windshield
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF80DEEA), Color(0xFF102027))),
                topLeft = Offset(cx - r * 0.46f, baseY - r * 1.18f),
                size = Size(r * 0.92f, r * 0.42f),
                cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
            )

            if (isBack) {
                // Rear spoiler + glowing red cyber tail-lights + dual nitro pipes
                drawRoundRect(palette.dark, Offset(cx - r * 0.74f, baseY - r * 1.14f), Size(r * 1.48f, r * 0.12f), CornerRadius(r * 0.04f, r * 0.04f))
                drawRoundRect(Color(0xFFFF1744), Offset(cx - r * 0.60f, baseY - r * 0.66f), Size(r * 0.28f, r * 0.12f), CornerRadius(r * 0.04f, r * 0.04f))
                drawRoundRect(Color(0xFFFF1744), Offset(cx + r * 0.32f, baseY - r * 0.66f), Size(r * 0.28f, r * 0.12f), CornerRadius(r * 0.04f, r * 0.04f))
                if (isRunning) {
                    drawCircle(Color(0xFF00E5FF), r * 0.12f, Offset(cx - r * 0.26f, baseY - r * 0.34f))
                    drawCircle(Color(0xFF00E5FF), r * 0.12f, Offset(cx + r * 0.26f, baseY - r * 0.34f))
                }
            } else {
                // Aggressive front intake grille + glowing cyan/white LED headlights
                drawRoundRect(Color(0xFF12161C), Offset(cx - r * 0.36f, baseY - r * 0.48f), Size(r * 0.72f, r * 0.18f), CornerRadius(r * 0.06f, r * 0.06f))
                drawRoundRect(Color(0xFFE0F7FA), Offset(cx - r * 0.60f, baseY - r * 0.64f), Size(r * 0.26f, r * 0.12f), CornerRadius(r * 0.05f, r * 0.05f))
                drawRoundRect(Color(0xFFE0F7FA), Offset(cx + r * 0.34f, baseY - r * 0.64f), Size(r * 0.26f, r * 0.12f), CornerRadius(r * 0.05f, r * 0.05f))
            }

            if (isSelected || isHighlighted) {
                drawRoundRect(
                    color = Color(0xFFFFD54F),
                    topLeft = Offset(cx - r * 0.72f, baseY - r * 0.88f),
                    size = Size(r * 1.44f, r * 0.70f),
                    cornerRadius = CornerRadius(r * 0.22f, r * 0.22f),
                    style = Stroke(r * 0.06f)
                )
            }
        }
    }
}
