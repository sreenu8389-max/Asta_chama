package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.PlayerId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class RiderAttireTarget(
    val hueDeg: Float,
    val satScale: Float,
    val valScale: Float
)

private fun attireTargetFor(owner: PlayerId): RiderAttireTarget = when (owner) {
    PlayerId.ONE -> RiderAttireTarget(hueDeg = 355f, satScale = 1.15f, valScale = 0.96f)   // Royal Crimson
    PlayerId.TWO -> RiderAttireTarget(hueDeg = 214f, satScale = 1.14f, valScale = 1.06f)   // Sapphire Blue
    PlayerId.THREE -> RiderAttireTarget(hueDeg = 42f, satScale = 1.16f, valScale = 1.22f)  // Royal Amber Gold
    PlayerId.FOUR -> RiderAttireTarget(hueDeg = 168f, satScale = 1.12f, valScale = 0.98f)  // Emerald Teal
}

private data class RecolorKey(
    val owner: PlayerId,
    val pose: BullRiderPose,
    val srcWidth: Int,
    val srcHeight: Int
)

private val recoloredCache = ConcurrentHashMap<RecolorKey, ImageBitmap>()

/**
 * Recolors ONLY the Trident Rider's shirt, trousers, flying scarf, and bull harness rope
 * to match the owning player's team color — preserving the cream bull coat, golden trident,
 * golden horns, boots, skin tones, and dark hair/beard.
 */
fun recolorBullRiderBitmap(
    source: ImageBitmap,
    owner: PlayerId,
    pose: BullRiderPose
): ImageBitmap {
    val key = RecolorKey(owner, pose, source.width, source.height)
    recoloredCache[key]?.let { return it }

    val target = attireTargetFor(owner)
    val androidSrc = source.asAndroidBitmap()
    val w = androidSrc.width
    val h = androidSrc.height
    val pixels = IntArray(w * h)
    androidSrc.getPixels(pixels, 0, w, 0, 0, w, h)

    val isSide = pose == BullRiderPose.SIDE_WALK ||
        pose == BullRiderPose.SIDE_RUN ||
        pose == BullRiderPose.SIDE_JUMP
    val isBack = pose == BullRiderPose.BACK_WALK || pose == BullRiderPose.BACK_JUMP

    // Vertical guards keep rider's hair/face natural and bull hooves/boots warm brown
    val hairTopCutoff = when {
        isSide -> (h * 0.21f).toInt()
        isBack -> (h * 0.20f).toInt()
        else -> (h * 0.25f).toInt()
    }
    val lowerBodyCutoff = when {
        isSide -> (h * 0.62f).toInt()
        else -> (h * 0.72f).toInt()
    }

    val hsv = FloatArray(3)
    for (idx in pixels.indices) {
        val c = pixels[idx]
        val alpha = (c ushr 24) and 0xFF
        if (alpha < 12) continue

        AndroidColor.colorToHSV(c, hsv)
        val hDeg = hsv[0]
        val s = hsv[1]
        val v = hsv[2]

        val py = idx / w
        val px = idx % w

        // 1. Flying scarf (bright vivid vermilion orange-red)
        val isScarf = hDeg in 3f..24f && s >= 0.72f && v >= 0.46f
        // 2. Bull harness rope (saturated crimson red)
        val isRope = (hDeg <= 10f || hDeg >= 346f) && s >= 0.65f && v >= 0.34f
        // 3. Shirt & trousers (warm dark/mid russet brown, excluding golden trident, horns, skin, hair)
        val isGoldTridentZone = isSide && px > (w * 0.76f) && py < (h * 0.42f)
        val isAttire = !isGoldTridentZone &&
            py in hairTopCutoff..lowerBodyCutoff &&
            hDeg in 10f..29f &&
            s >= 0.54f &&
            v in 0.18f..0.68f &&
            !(hDeg >= 23f && s < 0.62f && v > 0.54f)

        // Avoid recoloring bull's dark belly shadow on side profile
        val inBullBellyShadow = isSide && py > (h * 0.58f) && px < (w * 0.65f)

        if ((isScarf || isRope || isAttire) && !inBullBellyShadow) {
            hsv[0] = target.hueDeg
            hsv[1] = (s * target.satScale).coerceIn(0.38f, 1.0f)
            hsv[2] = (v * target.valScale).coerceIn(0.14f, 0.98f)
            pixels[idx] = AndroidColor.HSVToColor(alpha, hsv)
        }
    }

    val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    outBitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    val imageBitmap = outBitmap.asImageBitmap()
    recoloredCache[key] = imageBitmap
    return imageBitmap
}

/**
 * Draws the clearly visible Rudraksha mala necklace with black oval Shivlinga pendant
 * (golden cap, white triple Tripundra stripes, red bindi dot) that swings realistically
 * with the bull's gallop & jump motion.
 */
fun DrawScope.drawSwingingRudrakshaShivlinga(
    pose: BullRiderPose,
    spriteLeft: Float,
    spriteTop: Float,
    spriteSize: Float,
    motionPhase: Float,
    isMoving: Boolean,
    isRunning: Boolean,
    alphaMult: Float
) {
    if (pose == BullRiderPose.BACK_WALK || pose == BullRiderPose.BACK_JUMP) return

    val isSide = pose == BullRiderPose.SIDE_WALK ||
        pose == BullRiderPose.SIDE_RUN ||
        pose == BullRiderPose.SIDE_JUMP

    // Anchor neck/collar point relative to each sprite artwork's rider chest
    val anchorX = spriteLeft + spriteSize * when (pose) {
        BullRiderPose.IDLE_FRONT -> 0.452f
        BullRiderPose.FRONT_RUN -> 0.492f
        BullRiderPose.SIDE_WALK,
        BullRiderPose.SIDE_RUN,
        BullRiderPose.SIDE_JUMP -> 0.582f
        else -> 0.50f
    }
    val anchorY = spriteTop + spriteSize * when (pose) {
        BullRiderPose.IDLE_FRONT -> 0.278f
        BullRiderPose.FRONT_RUN -> 0.292f
        BullRiderPose.SIDE_WALK,
        BullRiderPose.SIDE_RUN,
        BullRiderPose.SIDE_JUMP -> 0.258f
        else -> 0.28f
    }

    val malaLen = spriteSize * (if (isSide) 0.135f else 0.125f)
    val ampMult = when {
        isRunning -> 1.35f
        isMoving -> 1.0f
        else -> 0.35f
    }
    val swingAngleDeg = (sin(motionPhase * 2f * PI * 2.5f).toFloat() * 19f * ampMult) +
        (if (isSide && isMoving) -22f * ampMult else 0f)
    val bounceY = -kotlin.math.abs(sin(motionPhase * 2f * PI * 2.5f)).toFloat() *
        spriteSize * (if (isMoving) 0.024f else 0.004f)

    val beadRadius = (spriteSize * 0.011f).coerceAtLeast(1.3f)
    val beadColor = Color(0xFF6B3410).copy(alpha = alphaMult)
    val beadHighlight = Color(0xFFA85C28).copy(alpha = alphaMult)
    val malaHalfW = spriteSize * (if (isSide) 0.026f else 0.036f)

    withTransform({
        translate(left = 0f, top = bounceY)
        rotate(degrees = swingAngleDeg, pivot = Offset(anchorX, anchorY))
    }) {
        // Beaded U-loop Rudraksha mala
        val beadCount = 9
        for (i in 0..beadCount) {
            val t = i.toFloat() / beadCount
            val bx = anchorX + (t * 2f - 1f) * malaHalfW
            val drop = sin(t * PI).toFloat()
            val by = anchorY + malaLen * (0.28f + 0.72f * drop)
            drawCircle(
                color = beadColor,
                radius = beadRadius,
                center = Offset(bx, by)
            )
            drawCircle(
                color = beadHighlight,
                radius = beadRadius * 0.42f,
                center = Offset(bx - beadRadius * 0.25f, by - beadRadius * 0.25f)
            )
        }

        // Subtle golden bail connecting mala bottom to Shivlinga pendant
        val pendantCenter = Offset(anchorX, anchorY + malaLen + spriteSize * 0.022f)
        val lingaW = (spriteSize * 0.056f).coerceAtLeast(4.5f)
        val lingaH = (spriteSize * 0.072f).coerceAtLeast(5.8f)

        // Subtle sacred aura shimmer while moving
        if (isMoving) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFD54F).copy(alpha = 0.55f * alphaMult),
                        Color.Transparent
                    ),
                    center = pendantCenter,
                    radius = lingaH * 1.15f
                ),
                radius = lingaH * 1.15f,
                center = pendantCenter
            )
        }

        // Gold top cap & yoni rim base
        drawOval(
            color = Color(0xFFFFD54F).copy(alpha = alphaMult),
            topLeft = Offset(pendantCenter.x - lingaW * 0.62f, pendantCenter.y + lingaH * 0.16f),
            size = Size(lingaW * 1.24f, lingaH * 0.34f)
        )
        // Black sacred stone Shivlinga oval body
        drawOval(
            color = Color(0xFF161318).copy(alpha = alphaMult),
            topLeft = Offset(pendantCenter.x - lingaW * 0.5f, pendantCenter.y - lingaH * 0.52f),
            size = Size(lingaW, lingaH * 0.92f)
        )
        drawOval(
            color = Color(0xFFFFCA28).copy(alpha = 0.92f * alphaMult),
            topLeft = Offset(pendantCenter.x - lingaW * 0.5f, pendantCenter.y - lingaH * 0.52f),
            size = Size(lingaW, lingaH * 0.92f),
            style = Stroke(width = (spriteSize * 0.008f).coerceAtLeast(0.9f))
        )

        // Three crisp white Tripundra ash stripes + central crimson bindi dot
        val stripeStroke = (lingaH * 0.075f).coerceAtLeast(0.75f)
        for (row in -1..1) {
            val sy = pendantCenter.y - lingaH * 0.10f + row * (lingaH * 0.125f)
            drawLine(
                color = Color(0xFFF5F5F5).copy(alpha = 0.96f * alphaMult),
                start = Offset(pendantCenter.x - lingaW * 0.30f, sy),
                end = Offset(pendantCenter.x + lingaW * 0.30f, sy),
                strokeWidth = stripeStroke,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = Color(0xFFFF3D00).copy(alpha = alphaMult),
            radius = (lingaW * 0.13f).coerceAtLeast(0.9f),
            center = Offset(pendantCenter.x, pendantCenter.y - lingaH * 0.10f)
        )
    }
}

/**
 * Draws glistening saliva foam & flying droplets streaming back from the charging bull's muzzle
 * while running (SIDE_RUN / FRONT_RUN / isRunning).
 */
fun DrawScope.drawBullRunningSaliva(
    pose: BullRiderPose,
    spriteLeft: Float,
    spriteTop: Float,
    spriteSize: Float,
    motionPhase: Float,
    alphaMult: Float
) {
    val isFront = pose == BullRiderPose.FRONT_RUN || pose == BullRiderPose.IDLE_FRONT
    val isSide = pose == BullRiderPose.SIDE_RUN || pose == BullRiderPose.SIDE_WALK || pose == BullRiderPose.SIDE_JUMP
    if (!isFront && !isSide) return

    val foamColor = Color(0xFFF4FAFF).copy(alpha = 0.92f * alphaMult)
    val dropColor = Color(0xFFDCF2FF).copy(alpha = 0.85f * alphaMult)

    if (isSide) {
        val mouthX = spriteLeft + spriteSize * 0.855f
        val mouthY = spriteTop + spriteSize * 0.495f

        // Frothy white saliva strand whipping back past the bull's jaw
        val whipLen = spriteSize * (0.14f + 0.05f * sin(motionPhase * 2f * PI * 3f).toFloat())
        val strand = Path().apply {
            moveTo(mouthX, mouthY)
            quadraticTo(
                mouthX - whipLen * 0.5f,
                mouthY + spriteSize * 0.035f,
                mouthX - whipLen,
                mouthY + spriteSize * 0.015f
            )
        }
        drawPath(
            path = strand,
            color = foamColor,
            style = Stroke(width = (spriteSize * 0.016f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
        )

        // Trailing sparkling saliva droplets flying backward
        for (i in 0 until 5) {
            val cycle = (motionPhase * 3.2f + i * 0.21f) % 1f
            val dx = -cycle * spriteSize * 0.24f - i * spriteSize * 0.015f
            val dy = -sin(cycle * PI).toFloat() * spriteSize * 0.03f + cycle * spriteSize * 0.06f + (i % 2) * spriteSize * 0.015f
            val r = (spriteSize * (0.015f - 0.008f * cycle)).coerceAtLeast(1.0f)
            val a = (1f - cycle).coerceIn(0f, 1f) * alphaMult
            drawCircle(
                color = dropColor.copy(alpha = a * 0.9f),
                radius = r,
                center = Offset(mouthX + dx, mouthY + dy)
            )
        }
    } else {
        // FRONT_RUN: dual saliva streams spraying outward from both sides of the bull's mouth
        val mouthCenterX = spriteLeft + spriteSize * 0.50f
        val mouthY = spriteTop + spriteSize * 0.745f

        for (dir in listOf(-1f, 1f)) {
            val originX = mouthCenterX + dir * spriteSize * 0.036f
            val sway = sin(motionPhase * 2f * PI * 3f + dir).toFloat() * spriteSize * 0.018f
            val strand = Path().apply {
                moveTo(originX, mouthY)
                quadraticTo(
                    originX + dir * spriteSize * 0.055f,
                    mouthY + spriteSize * 0.025f + sway,
                    originX + dir * spriteSize * 0.115f,
                    mouthY - spriteSize * 0.01f + sway
                )
            }
            drawPath(
                path = strand,
                color = foamColor,
                style = Stroke(width = (spriteSize * 0.015f).coerceAtLeast(1.3f), cap = StrokeCap.Round)
            )

            for (i in 0 until 4) {
                val cycle = (motionPhase * 3.0f + i * 0.26f + (if (dir > 0) 0.12f else 0f)) % 1f
                val dx = dir * (spriteSize * 0.03f + cycle * spriteSize * 0.16f)
                val dy = -sin(cycle * PI).toFloat() * spriteSize * 0.035f + cycle * spriteSize * 0.05f
                val r = (spriteSize * (0.014f - 0.008f * cycle)).coerceAtLeast(1.0f)
                val a = (1f - cycle).coerceIn(0f, 1f) * alphaMult
                drawCircle(
                    color = dropColor.copy(alpha = a * 0.9f),
                    radius = r,
                    center = Offset(originX + dx, mouthY + dy)
                )
            }
        }
    }
}
