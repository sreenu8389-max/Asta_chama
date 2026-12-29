package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original mythic/heroic weapon & power arsenal for cinematic capture sequences
 * (matching the Web/Desktop Three.js 3D Armory weapon roster).
 */
enum class CaptureWeaponType(
    val displayTitle: String,
    val callout: String,
    val emoji: String,
    val accent: Color,
    val secondary: Color
) {
    STORM_HAMMER(
        displayTitle = "Storm Hammer",
        callout = "STORM HAMMER!",
        emoji = "🔨",
        accent = Color(0xFF60C8FF),
        secondary = Color(0xFFF5D061)
    ),
    THUNDER_AXE(
        displayTitle = "Thunder Axe",
        callout = "THUNDER AXE!",
        emoji = "🪓",
        accent = Color(0xFF38F9D7),
        secondary = Color(0xFFFFD166)
    ),
    GOLDEN_TRIDENT(
        displayTitle = "Golden Trident",
        callout = "GOLDEN TRIDENT!",
        emoji = "🔱",
        accent = Color(0xFFF7C948),
        secondary = Color(0xFF2DD4BF)
    ),
    SHADOW_DAGGER(
        displayTitle = "Shadow Daggers",
        callout = "SHADOW DAGGERS!",
        emoji = "🗡️",
        accent = Color(0xFFFF4D6D),
        secondary = Color(0xFFFFB703)
    ),
    PLASMA_ARROW(
        displayTitle = "Plasma Arrow",
        callout = "PLASMA ARROW!",
        emoji = "🏹",
        accent = Color(0xFFA78BFA),
        secondary = Color(0xFF22D3EE)
    ),
    COSMIC_BEAM(
        displayTitle = "Cosmic Beam",
        callout = "COSMIC BEAM!",
        emoji = "💥",
        accent = Color(0xFFFB923C),
        secondary = Color(0xFFFEF08A)
    );

    companion object {
        fun forSeed(seed: String): CaptureWeaponType {
            val all = entries
            val idx = (seed.hashCode() and 0x7FFFFFFF) % all.size
            return all[idx]
        }
    }
}

/**
 * Draws the movie-style flying/blasting weapon, energy trails, lightning arcs,
 * expanding shockwave rings, X-slash flash, and radial spark shards.
 */
fun DrawScope.drawCinematicWeaponStrike(
    weapon: CaptureWeaponType,
    attackerCenter: Offset,
    targetCenter: Offset,
    stabProgress: Float,
    tokenSize: Float
) {
    val dx = targetCenter.x - attackerCenter.x
    val dy = targetCenter.y - attackerCenter.y
    val dist = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val dirX = dx / dist
    val dirY = dy / dist
    // Launch well off-side behind attacker for a sweeping movie projectile arc
    val launchPt = Offset(
        x = targetCenter.x - dirX * (size.minDimension * 0.44f),
        y = targetCenter.y - dirY * (size.minDimension * 0.36f) - tokenSize * 0.65f
    )
    val impactPt = Offset(targetCenter.x, targetCenter.y - tokenSize * 0.12f)
    val travelAngleDeg = (atan2((impactPt.y - launchPt.y).toDouble(), (impactPt.x - launchPt.x).toDouble()) * 180.0 / PI).toFloat()

    val impactMoment = 0.42f

    if (stabProgress < impactMoment) {
        val t = (stabProgress / impactMoment).coerceIn(0f, 1f)
        val easedT = t * t * (2f - t)
        val arcLift = if (weapon == CaptureWeaponType.PLASMA_ARROW || weapon == CaptureWeaponType.COSMIC_BEAM) {
            0f
        } else {
            sin(t * PI).toFloat() * tokenSize * 0.9f
        }
        val curPos = Offset(
            x = launchPt.x + (impactPt.x - launchPt.x) * easedT,
            y = launchPt.y + (impactPt.y - launchPt.y) * easedT - arcLift
        )

        // Glowing trail from launch to projectile
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    weapon.accent.copy(alpha = 0.65f),
                    weapon.secondary.copy(alpha = 0.95f)
                ),
                start = launchPt,
                end = curPos
            ),
            start = launchPt,
            end = curPos,
            strokeWidth = tokenSize * (if (weapon == CaptureWeaponType.COSMIC_BEAM) 0.48f else 0.14f),
            cap = StrokeCap.Round
        )

        // Electric lightning arcs for Hammer, Axe, Trident
        if (weapon == CaptureWeaponType.STORM_HAMMER ||
            weapon == CaptureWeaponType.THUNDER_AXE ||
            weapon == CaptureWeaponType.GOLDEN_TRIDENT
        ) {
            drawJaggedLightning(launchPt, curPos, weapon.accent, tokenSize * 0.28f, seed = (t * 25f).toInt())
            drawJaggedLightning(launchPt, curPos, Color.White.copy(alpha = 0.85f), tokenSize * 0.14f, seed = (t * 37f).toInt() + 3)
        }

        // Core bright beam for Cosmic Beam & Plasma Arrow
        if (weapon == CaptureWeaponType.COSMIC_BEAM) {
            drawLine(
                color = Color.White.copy(alpha = 0.92f),
                start = launchPt,
                end = curPos,
                strokeWidth = tokenSize * (0.14f + 0.12f * t),
                cap = StrokeCap.Round
            )
            // Emitter core glow ring
            drawCircle(
                color = weapon.secondary.copy(alpha = 0.95f),
                radius = tokenSize * (0.42f + 0.18f * sin(t * 14f)),
                center = launchPt,
                style = Stroke(width = tokenSize * 0.08f)
            )
            drawCircle(
                color = Color.White,
                radius = tokenSize * 0.22f,
                center = launchPt
            )
        }

        // Draw rich metallic procedural weapon sprite
        drawWeaponProjectile(
            weapon = weapon,
            center = curPos,
            sizePx = tokenSize * (1.28f + 0.28f * t),
            baseAngleDeg = travelAngleDeg,
            spinPhase = t,
            alpha = 1f
        )
    } else {
        // Impact, recoil, shockwave rings, flash, X-slash & spark explosion
        val imp = ((stabProgress - impactMoment) / (1f - impactMoment)).coerceIn(0f, 1f)
        val fade = (1f - imp).coerceIn(0f, 1f)

        // Screen impact flash burst
        if (imp < 0.35f) {
            val flashAlpha = (1f - imp / 0.35f) * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = flashAlpha),
                        weapon.accent.copy(alpha = flashAlpha * 0.72f),
                        Color.Transparent
                    ),
                    center = impactPt,
                    radius = tokenSize * (1.8f + imp * 3.2f)
                ),
                radius = tokenSize * (1.8f + imp * 3.2f),
                center = impactPt
            )
        }

        // Remaining Cosmic Beam fade after impact
        if (weapon == CaptureWeaponType.COSMIC_BEAM && imp < 0.55f) {
            val bAlpha = (1f - imp / 0.55f)
            drawLine(
                color = weapon.accent.copy(alpha = 0.85f * bAlpha),
                start = launchPt,
                end = impactPt,
                strokeWidth = tokenSize * (0.62f * bAlpha),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.95f * bAlpha),
                start = launchPt,
                end = impactPt,
                strokeWidth = tokenSize * (0.24f * bAlpha),
                cap = StrokeCap.Round
            )
        }

        // Multi-layer expanding shockwave rings
        for (ringIdx in 0..2) {
            val rp = ((imp * 1.35f) - ringIdx * 0.16f).coerceIn(0f, 1f)
            if (rp > 0f) {
                val rAlpha = (1f - rp) * 0.9f
                val rColor = if (ringIdx % 2 == 0) weapon.accent else weapon.secondary
                drawCircle(
                    color = rColor.copy(alpha = rAlpha),
                    radius = tokenSize * (0.24f + rp * (1.45f + ringIdx * 0.48f)),
                    center = impactPt,
                    style = Stroke(width = tokenSize * (0.095f - ringIdx * 0.02f) * rAlpha)
                )
            }
        }

        // Razor X-slash flash
        val slashLen = tokenSize * (0.62f + 0.95f * imp)
        drawLine(
            color = weapon.accent.copy(alpha = fade),
            start = Offset(impactPt.x - slashLen * 0.72f, impactPt.y - slashLen * 0.72f),
            end = Offset(impactPt.x + slashLen * 0.72f, impactPt.y + slashLen * 0.72f),
            strokeWidth = tokenSize * 0.13f * fade,
            cap = StrokeCap.Round
        )
        drawLine(
            color = weapon.secondary.copy(alpha = fade),
            start = Offset(impactPt.x + slashLen * 0.68f, impactPt.y - slashLen * 0.68f),
            end = Offset(impactPt.x - slashLen * 0.68f, impactPt.y + slashLen * 0.68f),
            strokeWidth = tokenSize * 0.10f * fade,
            cap = StrokeCap.Round
        )

        // Linger weapon embedded/recoiling briefly with fade-out
        if (imp < 0.75f && weapon != CaptureWeaponType.COSMIC_BEAM) {
            drawWeaponProjectile(
                weapon = weapon,
                center = impactPt,
                sizePx = tokenSize * (1.42f - imp * 0.42f),
                baseAngleDeg = travelAngleDeg,
                spinPhase = 1f,
                alpha = (1f - imp / 0.75f).coerceIn(0f, 1f)
            )
        }

        // High-energy spark explosion (18 glowing shards)
        for (i in 0 until 18) {
            val angle = (i * 20.0 + imp * 18.0) * PI / 180.0
            val speed = 0.75f + (i % 4) * 0.34f
            val radiusDist = tokenSize * (0.2f + 1.45f * imp * speed)
            val sp = Offset(
                x = impactPt.x + cos(angle).toFloat() * radiusDist,
                y = impactPt.y + sin(angle).toFloat() * radiusDist
            )
            val c = if (i % 3 == 0) Color.White else if (i % 2 == 0) weapon.secondary else weapon.accent
            drawCircle(
                color = c.copy(alpha = fade),
                radius = tokenSize * (0.068f - (i % 3) * 0.012f) * fade,
                center = sp
            )
        }
    }
}

private fun DrawScope.drawJaggedLightning(
    start: Offset,
    end: Offset,
    color: Color,
    jitter: Float,
    seed: Int
) {
    val segs = 7
    val path = Path().apply { moveTo(start.x, start.y) }
    for (i in 1 until segs) {
        val f = i.toFloat() / segs
        val pseudo = sin((seed * 13 + i * 7.3)).toFloat()
        val px = start.x + (end.x - start.x) * f + pseudo * jitter
        val py = start.y + (end.y - start.y) * f + cos((seed * 11 + i * 5.7)).toFloat() * jitter * 0.6f
        path.lineTo(px, py)
    }
    path.lineTo(end.x, end.y)
    drawPath(path = path, color = color, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
}

private fun DrawScope.drawWeaponProjectile(
    weapon: CaptureWeaponType,
    center: Offset,
    sizePx: Float,
    baseAngleDeg: Float,
    spinPhase: Float,
    alpha: Float
) {
    val spinDeg = when (weapon) {
        CaptureWeaponType.STORM_HAMMER -> baseAngleDeg + spinPhase * 720f
        CaptureWeaponType.THUNDER_AXE -> baseAngleDeg + spinPhase * 1080f
        CaptureWeaponType.SHADOW_DAGGER -> baseAngleDeg + spinPhase * 540f
        CaptureWeaponType.GOLDEN_TRIDENT,
        CaptureWeaponType.PLASMA_ARROW,
        CaptureWeaponType.COSMIC_BEAM -> baseAngleDeg
    }

    rotate(degrees = spinDeg, pivot = center) {
        when (weapon) {
            CaptureWeaponType.STORM_HAMMER -> {
                // Handle
                drawLine(
                    color = Color(0xFF6B4020).copy(alpha = alpha),
                    start = Offset(center.x - sizePx * 0.56f, center.y),
                    end = Offset(center.x + sizePx * 0.08f, center.y),
                    strokeWidth = sizePx * 0.13f,
                    cap = StrokeCap.Round
                )
                // Forged metallic hammer head
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFE2E8F0).copy(alpha = alpha),
                            Color(0xFF64748B).copy(alpha = alpha),
                            Color(0xFFCBD5E1).copy(alpha = alpha)
                        )
                    ),
                    topLeft = Offset(center.x - sizePx * 0.02f, center.y - sizePx * 0.42f),
                    size = Size(sizePx * 0.52f, sizePx * 0.84f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(sizePx * 0.08f)
                )
                // Glowing thunder rune inlay
                drawLine(
                    color = weapon.accent.copy(alpha = alpha),
                    start = Offset(center.x + sizePx * 0.24f, center.y - sizePx * 0.24f),
                    end = Offset(center.x + sizePx * 0.24f, center.y + sizePx * 0.24f),
                    strokeWidth = sizePx * 0.08f,
                    cap = StrokeCap.Round
                )
            }

            CaptureWeaponType.THUNDER_AXE -> {
                drawLine(
                    color = Color(0xFF5D3A1A).copy(alpha = alpha),
                    start = Offset(center.x - sizePx * 0.62f, center.y),
                    end = Offset(center.x + sizePx * 0.52f, center.y),
                    strokeWidth = sizePx * 0.09f,
                    cap = StrokeCap.Round
                )
                val axePath = Path().apply {
                    moveTo(center.x + sizePx * 0.08f, center.y - sizePx * 0.08f)
                    quadraticTo(center.x + sizePx * 0.44f, center.y - sizePx * 0.54f, center.x + sizePx * 0.14f, center.y - sizePx * 0.66f)
                    quadraticTo(center.x + sizePx * 0.04f, center.y - sizePx * 0.28f, center.x + sizePx * 0.08f, center.y - sizePx * 0.08f)
                    moveTo(center.x + sizePx * 0.08f, center.y + sizePx * 0.08f)
                    quadraticTo(center.x + sizePx * 0.44f, center.y + sizePx * 0.54f, center.x + sizePx * 0.14f, center.y + sizePx * 0.66f)
                    quadraticTo(center.x + sizePx * 0.04f, center.y + sizePx * 0.28f, center.x + sizePx * 0.08f, center.y + sizePx * 0.08f)
                }
                drawPath(axePath, color = Color(0xFFE2E8F0).copy(alpha = alpha))
                drawPath(axePath, color = weapon.accent.copy(alpha = alpha), style = Stroke(width = 4f))
            }

            CaptureWeaponType.GOLDEN_TRIDENT -> {
                val gCol = Color(0xFFF7C948).copy(alpha = alpha)
                drawLine(gCol, Offset(center.x - sizePx * 0.68f, center.y), Offset(center.x + sizePx * 0.62f, center.y), sizePx * 0.085f, StrokeCap.Round)
                drawLine(gCol, Offset(center.x + sizePx * 0.16f, center.y - sizePx * 0.34f), Offset(center.x + sizePx * 0.54f, center.y - sizePx * 0.30f), sizePx * 0.065f, StrokeCap.Round)
                drawLine(gCol, Offset(center.x + sizePx * 0.16f, center.y + sizePx * 0.34f), Offset(center.x + sizePx * 0.54f, center.y + sizePx * 0.30f), sizePx * 0.065f, StrokeCap.Round)
                drawLine(gCol, Offset(center.x + sizePx * 0.16f, center.y - sizePx * 0.34f), Offset(center.x + sizePx * 0.16f, center.y + sizePx * 0.34f), sizePx * 0.075f, StrokeCap.Round)
                drawCircle(weapon.secondary.copy(alpha = alpha), sizePx * 0.11f, Offset(center.x + sizePx * 0.16f, center.y))
            }

            CaptureWeaponType.SHADOW_DAGGER -> {
                // Twin crossed obsidian blades
                for (offsetY in listOf(-sizePx * 0.16f, sizePx * 0.16f)) {
                    val dagger = Path().apply {
                        moveTo(center.x + sizePx * 0.58f, center.y + offsetY)
                        lineTo(center.x - sizePx * 0.12f, center.y + offsetY - sizePx * 0.11f)
                        lineTo(center.x - sizePx * 0.12f, center.y + offsetY + sizePx * 0.11f)
                        close()
                    }
                    drawPath(dagger, color = Color(0xFF1F2433).copy(alpha = alpha))
                    drawPath(dagger, color = weapon.accent.copy(alpha = alpha), style = Stroke(width = 3.5f))
                    drawLine(
                        color = Color(0xFFF5D061).copy(alpha = alpha),
                        start = Offset(center.x - sizePx * 0.14f, center.y + offsetY - sizePx * 0.18f),
                        end = Offset(center.x - sizePx * 0.14f, center.y + offsetY + sizePx * 0.18f),
                        strokeWidth = sizePx * 0.06f
                    )
                }
            }

            CaptureWeaponType.PLASMA_ARROW -> {
                drawLine(
                    color = weapon.secondary.copy(alpha = alpha),
                    start = Offset(center.x - sizePx * 0.72f, center.y),
                    end = Offset(center.x + sizePx * 0.42f, center.y),
                    strokeWidth = sizePx * 0.065f,
                    cap = StrokeCap.Round
                )
                val head = Path().apply {
                    moveTo(center.x + sizePx * 0.72f, center.y)
                    lineTo(center.x + sizePx * 0.24f, center.y - sizePx * 0.20f)
                    lineTo(center.x + sizePx * 0.34f, center.y)
                    lineTo(center.x + sizePx * 0.24f, center.y + sizePx * 0.20f)
                    close()
                }
                drawPath(head, color = weapon.accent.copy(alpha = alpha))
                drawPath(head, color = Color.White.copy(alpha = alpha), style = Stroke(width = 2.5f))
            }

            CaptureWeaponType.COSMIC_BEAM -> {
                drawCircle(
                    color = weapon.accent.copy(alpha = alpha),
                    radius = sizePx * 0.36f,
                    center = center,
                    style = Stroke(width = sizePx * 0.08f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = sizePx * 0.20f,
                    center = center
                )
            }
        }
    }
}
